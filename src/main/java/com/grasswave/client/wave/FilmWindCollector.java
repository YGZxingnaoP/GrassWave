package com.grasswave.client.wave;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.form.WindRegionForm;
import com.grasswave.form.WindSphereForm;
import com.grasswave.wave.RegionRegistry;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 每帧从胶片收集风球 / 风箱（遍历胶片所有启用中的 actor 实体，镜头外也持续生效）。
 * 优先读渲染器反解的真实世界变换（含 Anchor / 父级 BodyPart），出屏超过 500ms 未渲染时
 * 用 BBS 的 FilmMatrices + form.transform 合成兜底变换，保留平移、旋转与缩放。
 */
public final class FilmWindCollector {
    private static final FormWorldCache.Entry FALLBACK = new FormWorldCache.Entry();
    private static final Vector3f TEMP_DIR = new Vector3f();

    private FilmWindCollector() {}

    public static void onFilmRender(BaseFilmController controller, WorldRenderContext context) {
        Vec3d camera = context.camera().getPos();

        WaveRegistry.beginFrame(camera.x, camera.y, camera.z);
        RegionRegistry.beginFrame(camera.x, camera.y, camera.z);

        collect(controller, context.tickDelta(), camera.x, camera.y, camera.z);

        WaveRegistry.endFrame(GrassWaveSettings.maxSpheres());
        RegionRegistry.endFrame();
    }

    private static void collect(BaseFilmController controller, float delta, double camX, double camY, double camZ) {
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

            FormWorldCache.Entry worldPose = FormWorldCache.get(entity, form);

            if (worldPose == null) {
                worldPose = computeFallbackPose(entity, form, delta, camX, camY, camZ);
            }

            if (form instanceof WindSphereForm) {
                submitSphere(entity, (WindSphereForm) form, worldPose);
            } else {
                submitRegion(entity, (WindRegionForm) form, worldPose);
            }
        }
    }

    /** 出屏超过 STALE_MS 时的兜底世界变换：先扣相机原点保持大坐标精度，再叠加 form.transform。 */
    private static FormWorldCache.Entry computeFallbackPose(IEntity entity, Form form, float delta, double camX, double camY, double camZ) {
        Matrix4f m = FilmMatrices.getMatrixForRenderWithRotation(entity, camX, camY, camZ, delta);
        Transform transform = transform(form);

        if (transform != null) {
            m.mul(transform.createMatrix());
        }

        FormWorldCache.decompose(m, camX, camY, camZ, FALLBACK);

        return FALLBACK;
    }

    private static void submitSphere(IEntity entity, WindSphereForm sphere, FormWorldCache.Entry pose) {
        /* 球体各向同性，半径乘三轴缩放均值，与参考线大小严格同步 */
        float radius = sphere.radius.get() * ((pose.sx + pose.sy + pose.sz) / 3.0F);
        float speed = frontSpeed(entity, pose.x, pose.y, pose.z, radius);

        WaveRegistry.submit(entity, pose.x, pose.y, pose.z, radius, sphere.strength.get(),
                            sphere.falloff.get(), sphere.shell.get(), speed);
    }

    private static void submitRegion(IEntity entity, WindRegionForm region, FormWorldCache.Entry pose) {
        int flags = (region.box.get() ? 1 : 0) | (region.fill.get() ? 2 : 0) | (region.replace.get() ? 4 : 0);
        float base = WindRegionForm.BASE_HALF;

        Quaternionf rot = pose.rot;
        Vector3f dir = region.windVector(TEMP_DIR);

        /* 局部风向：将风箱自身局部方向旋转到世界空间，随箱体旋转丝滑转向、不经过 0 */
        if (region.localDir.get() && dir.lengthSquared() > 1.0E-10F) {
            rot.transform(dir);
        }

        RegionRegistry.submit(entity, pose.x, pose.y, pose.z,
                              base * pose.sx, base * pose.sy, base * pose.sz,
                              dir.x, dir.y, dir.z,
                              rot.x, rot.y, rot.z, rot.w,
                              region.falloff.get(), region.shell.get(), region.spread.get(), flags);
    }

    /** actor 对应的 replay 是否启用（被禁用的 actor 不该继续吹风）。 */
    private static boolean isActive(BaseFilmController controller, String replayId) {
        Replay replay = controller.film.replays.getById(replayId);

        return replay == null || replay.enabled == null || Boolean.TRUE.equals(replay.enabled.get());
    }

    /* ── 波前速度（标量）：帧差 + 0.15s EMA，WeakHashMap 避免旧胶片实体滞留 ── */

    private static final Map<Object, Probe> PROBES = new WeakHashMap<>();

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
                float a = (float) Math.min(1.0, dt / 0.15);

                p.speed += (raw - p.speed) * a;
            }
        }

        p.x = x;
        p.y = y;
        p.z = z;
        p.radius = radius;
        p.time = now;

        return p.speed;
    }

    private static final class Probe {
        double x, y, z;
        float radius;
        long time;
        float speed;
    }

    private static Transform transform(Form form) {
        Object value = form.transform == null ? null : form.transform.get();

        return value instanceof Transform ? (Transform) value : null;
    }
}
