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
    private static final Vector3f TEMP_WAKE = new Vector3f();
    private static final float MAX_WAKE_BLOCKS = 24.0F;
    private static final double TELEPORT_DIST = 16.0;
    private static final double TELEPORT_SPEED = 80.0;

    private static final Map<BaseFilmController, FilmClock> CLOCKS = new WeakHashMap<>();

    private FilmWindCollector() {}

    public static void onFilmRender(BaseFilmController controller, WorldRenderContext context) {
        Vec3d camera = context.camera().getPos();
        float delta = context.tickDelta();
        Step step = advanceClock(controller, delta);

        WaveRegistry.beginFrame(camera.x, camera.y, camera.z);
        RegionRegistry.beginFrame(camera.x, camera.y, camera.z);

        collect(controller, delta, camera.x, camera.y, camera.z, step.dt, step.reset);

        WaveRegistry.endFrame(GrassWaveSettings.maxSpheres());
        RegionRegistry.endFrame(step.dt, step.reset);
    }

    private static Step advanceClock(BaseFilmController controller, float delta) {
        long now = System.nanoTime();
        double filmSec = (controller.getTick() + delta) / 20.0;
        FilmClock clock = CLOCKS.get(controller);

        if (clock == null) {
            clock = new FilmClock();
            clock.filmSec = filmSec;
            clock.wallNs = now;
            CLOCKS.put(controller, clock);

            return new Step(0.0, true);
        }

        double dt = 0.0;
        boolean reset = false;

        if (!controller.paused) {
            double df = filmSec - clock.filmSec;

            if (df < -1.0E-4 || df >= 0.5) {
                reset = true;
            } else if (df > 1.0E-4) {
                dt = df;
            }
        } else {
            if (Math.abs(filmSec - clock.filmSec) >= 0.5) {
                reset = true;
            } else {
                double wallDt = (now - clock.wallNs) / 1e9;

                if (wallDt > 1.0E-4 && wallDt < 0.25) {
                    dt = wallDt;
                }
            }
        }

        clock.filmSec = filmSec;
        clock.wallNs = now;

        return new Step(dt, reset);
    }

    private static void collect(BaseFilmController controller, float delta, double camX, double camY, double camZ,
                                double dt, boolean resetFade) {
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
                submitRegion(entity, (WindRegionForm) form, worldPose, dt, resetFade);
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
        float radius = sphere.radius.get() * ((pose.sx + pose.sy + pose.sz) / 3.0F);
        float speed = frontSpeed(entity, pose.x, pose.y, pose.z, radius);

        WaveRegistry.submit(entity, pose.x, pose.y, pose.z, radius, sphere.strength.get(),
                            sphere.falloff.get(), sphere.shell.get(), speed);
    }

    private static void submitRegion(IEntity entity, WindRegionForm region, FormWorldCache.Entry pose,
                                     double dt, boolean resetFade) {
        int flags = (region.box.get() ? 1 : 0) | (region.fill.get() ? 2 : 0) | (region.replace.get() ? 4 : 0);
        float base = WindRegionForm.BASE_HALF;
        float targetHx = Math.max(base * pose.sx, 1.0E-3F);
        float targetHy = Math.max(base * pose.sy, 1.0E-3F);
        float targetHz = Math.max(base * pose.sz, 1.0E-3F);
        float exitFade = Math.max(region.exitFade.get(), 0.0F);
        float exitRebound = Math.max(0.0F, Math.min(1.0F, region.exitRebound.get()));

        RegionProbe probe = updateRegionProbe(entity, pose.x, pose.y, pose.z, targetHx, targetHy, targetHz,
                                              exitFade, dt, resetFade);

        Quaternionf rot = pose.rot;
        Vector3f dir = region.windVector(TEMP_DIR);

        /* 局部风向：将风箱自身局部方向旋转到世界空间，随箱体旋转丝滑转向、不经过 0 */
        if (region.localDir.get() && dir.lengthSquared() > 1.0E-10F) {
            rot.transform(dir);
        }

        float wx = 0.0F;
        float wy = 0.0F;
        float wz = 0.0F;

        if (exitFade > 1.0E-4F) {
            TEMP_WAKE.set(probe.vx * exitFade, probe.vy * exitFade, probe.vz * exitFade);

            float wakeLen = TEMP_WAKE.length();

            if (wakeLen > 1.0E-3F) {
                if (wakeLen > MAX_WAKE_BLOCKS) {
                    TEMP_WAKE.mul(MAX_WAKE_BLOCKS / wakeLen);
                }

                rot.transformInverse(TEMP_WAKE);
                wx = TEMP_WAKE.x / probe.envHx;
                wy = TEMP_WAKE.y / probe.envHy;
                wz = TEMP_WAKE.z / probe.envHz;
            }
        }

        RegionRegistry.submit(entity, pose.x, pose.y, pose.z,
                              probe.envHx, probe.envHy, probe.envHz,
                              dir.x, dir.y, dir.z,
                              rot.x, rot.y, rot.z, rot.w,
                              region.falloff.get(), region.shell.get(), region.spread.get(), flags,
                              region.gust.get(), region.gustFreq.get(),
                              wx, wy, wz, exitFade, exitRebound);
    }

    private static boolean isActive(BaseFilmController controller, String replayId) {
        Replay replay = controller.film.replays.getById(replayId);

        return replay == null || replay.enabled == null || Boolean.TRUE.equals(replay.enabled.get());
    }

    /* ── 风箱运动速度 + 缩容包络（WeakHashMap 避免旧胶片实体滞留） ── */

    private static final Map<Object, RegionProbe> REGION_PROBES = new WeakHashMap<>();

    private static RegionProbe updateRegionProbe(Object key, double x, double y, double z,
                                                 float hx, float hy, float hz,
                                                 float exitFade, double dt, boolean resetFade) {
        RegionProbe p = REGION_PROBES.get(key);

        if (p == null) {
            p = new RegionProbe();
            p.snap(x, y, z, hx, hy, hz);
            REGION_PROBES.put(key, p);

            return p;
        }

        if (resetFade) {
            p.snap(x, y, z, hx, hy, hz);

            return p;
        }

        if (dt > 1.0E-4) {
            double dx = x - p.x;
            double dy = y - p.y;
            double dz = z - p.z;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

            if (dist > TELEPORT_DIST || dist / dt > TELEPORT_SPEED) {
                p.snap(x, y, z, hx, hy, hz);

                return p;
            }

            float rawVx = (float) (dx / dt);
            float rawVy = (float) (dy / dt);
            float rawVz = (float) (dz / dt);
            float rawSpd2 = rawVx * rawVx + rawVy * rawVy + rawVz * rawVz;
            float curSpd2 = p.vx * p.vx + p.vy * p.vy + p.vz * p.vz;
            double tau = rawSpd2 >= curSpd2 ? 0.08 : Math.max(0.08, exitFade * 0.4);
            float alpha = (float) Math.min(1.0, 1.0 - Math.exp(-dt / tau));

            p.vx += (rawVx - p.vx) * alpha;
            p.vy += (rawVy - p.vy) * alpha;
            p.vz += (rawVz - p.vz) * alpha;

            if (p.vx * p.vx + p.vy * p.vy + p.vz * p.vz < 1.0E-6F) {
                p.vx = 0.0F;
                p.vy = 0.0F;
                p.vz = 0.0F;
            }

            if (exitFade <= 1.0E-4F) {
                p.envHx = hx;
                p.envHy = hy;
                p.envHz = hz;
            } else {
                float shrink = (float) Math.min(1.0, 1.0 - Math.exp(-dt * 3.0 / exitFade));

                p.envHx = hx >= p.envHx ? hx : p.envHx + (hx - p.envHx) * shrink;
                p.envHy = hy >= p.envHy ? hy : p.envHy + (hy - p.envHy) * shrink;
                p.envHz = hz >= p.envHz ? hz : p.envHz + (hz - p.envHz) * shrink;
            }

            p.x = x;
            p.y = y;
            p.z = z;
        } else if (exitFade <= 1.0E-4F) {
            p.envHx = hx;
            p.envHy = hy;
            p.envHz = hz;
        }

        return p;
    }

    private static final class FilmClock {
        double filmSec;
        long wallNs;
    }

    private static final class Step {
        final double dt;
        final boolean reset;

        Step(double dt, boolean reset) {
            this.dt = dt;
            this.reset = reset;
        }
    }

    private static final class RegionProbe {
        double x, y, z;
        float vx, vy, vz;
        float envHx, envHy, envHz;

        void snap(double x, double y, double z, float hx, float hy, float hz) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = 0.0F;
            this.vy = 0.0F;
            this.vz = 0.0F;
            this.envHx = hx;
            this.envHy = hy;
            this.envHz = hz;
        }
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
