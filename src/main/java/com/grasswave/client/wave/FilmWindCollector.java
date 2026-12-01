package com.grasswave.client.wave;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.form.WindSphereForm;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 每帧从胶片里收集风球（方案 B：不依赖渲染回调）。
 *
 * 为什么不挂在 FormUtilsClient.render 上：
 * - 那条路只在 form 被真正画出来时才触发 —— 球在镜头外 / 被视锥剔除 / 只出现在 UI 预览里，
 *   都会导致球心要么丢失、要么被 UI 预览的矩阵污染（旧版就栽在这里）；
 * - 这里遍历的是胶片当前的所有 actor 实体（{@code controller.getEntities()} 是公开 API），
 *   球心来自关键帧插值出来的实体位置，无论镜头在哪都成立。
 */
public final class FilmWindCollector {
    private FilmWindCollector() {}

    public static void onFilmRender(BaseFilmController controller, WorldRenderContext context) {
        Vec3d camera = context.camera().getPos();

        WaveRegistry.beginFrame(camera.x, camera.y, camera.z);

        collect(controller, context.tickDelta());

        WaveRegistry.endFrame(GrassWaveSettings.maxSpheres());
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

            if (!(form instanceof WindSphereForm)) {
                continue;
            }

            WindSphereForm sphere = (WindSphereForm) form;

            double x = lerp(entity.getPrevX(), entity.getX(), delta);
            double y = lerp(entity.getPrevY(), entity.getY(), delta);
            double z = lerp(entity.getPrevZ(), entity.getZ(), delta);

            Vector3f offset = translate(form);

            if (offset != null) {
                x += offset.x;
                y += offset.y;
                z += offset.z;
            }

            /* 波前速度 = |球心速度| + |半径变化率|（标量，按帧差 + EMA 平滑）。
               ★ 绝不能用逐 tick 的 (cur - prev)：那是 20 Hz 阶跃，一秒跳 20 次，
                 尾迹长度/方向跟着跳 → 顿挫。这里每帧算一次再低通，输出连续。 */
            float speed = frontSpeed(entity, x, y, z, sphere.radius.get());

            WaveRegistry.submit(entity, x, y, z, sphere.radius.get(), sphere.strength.get(),
                                sphere.falloff.get(), sphere.shell.get(), speed);
        }
    }

    /** actor 对应的 replay 是否启用（被禁用的 actor 不该继续吹风）。 */
    private static boolean isActive(BaseFilmController controller, String replayId) {
        Replay replay = controller.film.replays.getById(replayId);

        return replay == null || replay.enabled == null || Boolean.TRUE.equals(replay.enabled.get());
    }

    /* ── 波前速度（标量）───────────────────────────────────────────────
       波前在往哪走不重要，重要的是它**走多快**：内侧回落带的宽度由它决定
       （宽度 = 波前速度 × τ / 半径，见 .gw 里的注释）。
       这里只用帧差 + 指数平滑，输出是连续量，天然没有逐 tick 的阶跃。 */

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

    /** form 自身变换里的位移（大多数情况下是 0，用户挪过才算）。 */
    private static Vector3f translate(Form form) {
        Object value = form.transform == null ? null : form.transform.get();

        return value instanceof Transform ? ((Transform) value).translate : null;
    }

    private static double lerp(double from, double to, float delta) {
        return from + (to - from) * delta;
    }
}
