package com.grasswave.client.wave;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.form.WindRegionForm;
import com.grasswave.form.WindSphereForm;
import com.grasswave.wave.RegionRegistry;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 每帧从胶片收集风球 / 风箱（不挂在 FormUtilsClient.render 上：那条路只在 form 被真正画出来时
 * 触发，镜头外或只出现在 UI 预览时球心会丢失 / 被预览矩阵污染）。
 * 这里遍历的是胶片当前所有 actor 实体，球心来自关键帧插值出来的实体位置，与镜头无关。
 */
public final class FilmWindCollector {
    private FilmWindCollector() {}

    public static void onFilmRender(BaseFilmController controller, WorldRenderContext context) {
        Vec3d camera = context.camera().getPos();

        WaveRegistry.beginFrame(camera.x, camera.y, camera.z);
        RegionRegistry.beginFrame(camera.x, camera.y, camera.z);

        collect(controller, context.tickDelta());

        WaveRegistry.endFrame(GrassWaveSettings.maxSpheres());
        RegionRegistry.endFrame();
    }

    private static void collect(BaseFilmController controller, float delta) {
        Map<String, IEntity> entities = controller.getEntities();

        if (entities == null || entities.isEmpty()) {
            return;
        }

        for (Map.Entry<String, IEntity> entry : entities.entrySet()) {
            IEntity entity = entry.getValue();

            if (entity == null || !isActive(controller, entry.getKey())) {
                continue;
            }

            Form form = entity.getForm();

            if (!(form instanceof WindSphereForm) && !(form instanceof WindRegionForm)) {
                continue;
            }

            double x = lerp(entity.getPrevX(), entity.getX(), delta);
            double y = lerp(entity.getPrevY(), entity.getY(), delta);
            double z = lerp(entity.getPrevZ(), entity.getZ(), delta);

            Transform transform = transform(form);
            /* ★ 有渲染器反解出来的真实原点就直接用（含 translate / 旋转 / 缩放）；
               出屏没画过时才回落到实体位置 —— 绝不自己拼 translate（它不在世界轴上）。 */
            FormWorldCache.Entry origin = FormWorldCache.get(form);

            if (origin != null) {
                x = origin.x;
                y = origin.y;
                z = origin.z;
            }

            if (form instanceof WindSphereForm) {
                submitSphere(entity, (WindSphereForm) form, origin, x, y, z);
            } else {
                submitRegion(entity, (WindRegionForm) form, origin, transform, x, y, z);
            }
        }
    }

    private static void submitSphere(IEntity entity, WindSphereForm sphere, FormWorldCache.Entry origin, double x, double y, double z) {
        /* 线框画在 form 的栈里，会跟着「变换 → 缩放」一起变大；半径也要乘同一个缩放，
           否则放大后线框变大、受力范围不变。球是各向同性的，三个轴取平均。 */
        float radius = sphere.radius.get();

        if (origin != null) {
            radius *= (origin.sx + origin.sy + origin.sz) / 3.0F;
        }

        /* 波前速度 = |球心速度| + |半径变化率|。绝不能用逐 tick 的 (cur - prev)：那是 20 Hz 阶跃，
           尾迹长度每秒跳 20 次 → 顿挫。这里每帧算一次再低通，输出连续。 */
        float speed = frontSpeed(entity, x, y, z, radius);

        WaveRegistry.submit(entity, x, y, z, radius, sphere.strength.get(),
                            sphere.falloff.get(), sphere.shell.get(), speed);
    }

    private static void submitRegion(IEntity entity, WindRegionForm region, FormWorldCache.Entry origin, Transform transform, double x, double y, double z) {
        /* 尺寸：有真实缩放就用它（含 form 的 scale），否则用 transform.scale 的绝对值 */
        float sx = 1.0F;
        float sy = 1.0F;
        float sz = 1.0F;

        if (origin != null) {
            sx = origin.sx;
            sy = origin.sy;
            sz = origin.sz;
        } else if (transform != null) {
            sx = Math.abs(transform.scale.x);
            sy = Math.abs(transform.scale.y);
            sz = Math.abs(transform.scale.z);
        }

        int flags = (region.box.get() ? 1 : 0) | (region.fill.get() ? 2 : 0) | (region.replace.get() ? 4 : 0);
        float base = WindRegionForm.BASE_HALF;

        /* 旋转：直接取渲染矩阵反解出来的那个（actor / form 怎么转都跟得上） */
        float qx = 0.0F;
        float qy = 0.0F;
        float qz = 0.0F;
        float qw = 1.0F;

        if (origin != null) {
            qx = origin.rot.x;
            qy = origin.rot.y;
            qz = origin.rot.z;
            qw = origin.rot.w;
        }

        RegionRegistry.submit(entity, x, y, z,
                              base * sx, base * sy, base * sz,
                              region.dirX.get(), region.dirY.get(), region.dirZ.get(),
                              qx, qy, qz, qw,
                              region.falloff.get(), region.shell.get(), region.spread.get(), flags);
    }

    /** actor 对应的 replay 是否启用（被禁用的 actor 不该继续吹风）。 */
    private static boolean isActive(BaseFilmController controller, String replayId) {
        Replay replay = controller.film.replays.getById(replayId);

        return replay == null || replay.enabled == null || Boolean.TRUE.equals(replay.enabled.get());
    }

    /* ── 波前速度（标量）：只用帧差 + 指数平滑，输出连续，天然没有逐 tick 阶跃 ── */

    private static final Map<Object, Probe> PROBES = new IdentityHashMap<>();

    private static float frontSpeed(Object key, double x, double y, double z, float radius) {
        long now = System.nanoTime();
        Probe p = PROBES.get(key);

        if (p == null) {
            p = new Probe();
            PROBES.put(key, p);
        } else {
            double dt = (now - p.time) / 1e9;

            if (dt > 1e-4 && dt < 0.5) {
                double dx = x - p.x;
                double dy = y - p.y;
                double dz = z - p.z;

                double center = Math.sqrt(dx * dx + dy * dy + dz * dz) / dt;
                double grow = Math.abs(radius - p.radius) / dt;
                float raw = (float) (center + grow);
                /* 时间常数 0.15 秒：抹平 tick 阶跃，又不至于让"猛的一下"失去冲击感 */
                float a = (float) Math.min(1.0, dt / 0.15);

                p.speed += (raw - p.speed) * a;
            }
        }

        p.x = x;
        p.y = y;
        p.z = z;
        p.radius = radius;
        p.time = now;

        pruneProbes(now);

        return p.speed;
    }

    private static void pruneProbes(long now) {
        if (PROBES.size() <= 64) {
            return;
        }

        Iterator<Map.Entry<Object, Probe>> it = PROBES.entrySet().iterator();

        while (it.hasNext()) {
            if ((now - it.next().getValue().time) / 1e9 > 2.0) {
                it.remove();
            }
        }
    }

    private static final class Probe {
        double x, y, z;
        float radius;
        long time;
        float speed;
    }

    /** form 自身变换（大多数情况下是默认值，用户挪动 / 缩放 / 打关键帧后才有内容）。 */
    private static Transform transform(Form form) {
        Object value = form.transform == null ? null : form.transform.get();

        return value instanceof Transform ? (Transform) value : null;
    }

    private static double lerp(double from, double to, float delta) {
        return from + (to - from) * delta;
    }
}
