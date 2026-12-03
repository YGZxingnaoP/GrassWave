package com.grasswave.mixin;

import com.grasswave.GrassWaveClient;
import com.grasswave.wave.RegionRegistry;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.mixin.client.iris.CustomUniformsAccessor;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.custom.CustomUniforms;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.irisshaders.iris.uniforms.custom.cached.FloatCachedUniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 把风球 / 风箱数据注册成 Iris 自定义 uniform：注入 CustomUniforms.Builder.build 的 RETURN，
 * 往刚建好的 CustomUniforms 的 uniformOrder 里追加。
 *
 * ★ 坑：**不能**用 static 开关只注一次。Iris 每换一次光影都新建一个 CustomUniforms，
 * static 开关会让之后的 pipeline 全都拿不到 uniform（表现 = 完全没效果）。这里每次 build 都注。
 *
 * 风球 uniform（i = 1..8）：wave{i}X/Y/Z/R/S/E/T/Spd + waveCount
 * 风箱 uniform（i = 1..4）：rg{i}X/Y/Z/HX/HY/HZ/DX/DY/DZ/E/T/S/QX/QY/QZ/QW/M + regionCount
 */
@Mixin(value = CustomUniforms.Builder.class, remap = false)
public class CustomUniformsBuilderMixin {
    @Inject(
        method = "build(Lnet/irisshaders/iris/uniforms/custom/CustomUniformFixedInputUniformsHolder;)Lnet/irisshaders/iris/uniforms/custom/CustomUniforms;",
        at = @At("RETURN"),
        remap = false,
        require = 1
    )
    private void grasswave$onBuild(CallbackInfoReturnable<CustomUniforms> cir) {
        Object built = cir.getReturnValue();

        if (!(built instanceof CustomUniformsAccessor)) {
            System.out.println(GrassWaveClient.LOG + "uniform inject skipped (CustomUniformsAccessor 不可用)");

            return;
        }

        try {
            List<CachedUniform> order = ((CustomUniformsAccessor) built).bbs$uniformOrder();

            if (order == null) {
                System.out.println(GrassWaveClient.LOG + "uniform inject skipped (uniformOrder 为 null)");

                return;
            }

            for (int i = 0; i < WaveRegistry.MAX; i++) {
                final int idx = i;
                final String n = String.valueOf(i + 1);

                order.add(new FloatCachedUniform("wave" + n + "X", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getX(idx)));
                order.add(new FloatCachedUniform("wave" + n + "Y", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getY(idx)));
                order.add(new FloatCachedUniform("wave" + n + "Z", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getZ(idx)));
                order.add(new FloatCachedUniform("wave" + n + "R", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getR(idx)));
                order.add(new FloatCachedUniform("wave" + n + "S", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getS(idx)));
                order.add(new FloatCachedUniform("wave" + n + "E", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getE(idx)));
                order.add(new FloatCachedUniform("wave" + n + "T", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getT(idx)));
                order.add(new FloatCachedUniform("wave" + n + "Spd", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getSPD(idx)));
            }

            order.add(new FloatCachedUniform("waveCount", UniformUpdateFrequency.PER_FRAME, WaveRegistry::count));

            for (int i = 0; i < RegionRegistry.MAX_REGIONS; i++) {
                final int idx = i;
                final String n = String.valueOf(i + 1);

                order.add(new FloatCachedUniform("rg" + n + "X", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getX(idx)));
                order.add(new FloatCachedUniform("rg" + n + "Y", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getY(idx)));
                order.add(new FloatCachedUniform("rg" + n + "Z", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getZ(idx)));
                order.add(new FloatCachedUniform("rg" + n + "HX", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getHX(idx)));
                order.add(new FloatCachedUniform("rg" + n + "HY", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getHY(idx)));
                order.add(new FloatCachedUniform("rg" + n + "HZ", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getHZ(idx)));
                order.add(new FloatCachedUniform("rg" + n + "DX", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getDX(idx)));
                order.add(new FloatCachedUniform("rg" + n + "DY", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getDY(idx)));
                order.add(new FloatCachedUniform("rg" + n + "DZ", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getDZ(idx)));
                order.add(new FloatCachedUniform("rg" + n + "E", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getE(idx)));
                order.add(new FloatCachedUniform("rg" + n + "T", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getT(idx)));
                order.add(new FloatCachedUniform("rg" + n + "S", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getS(idx)));
                order.add(new FloatCachedUniform("rg" + n + "QX", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getQX(idx)));
                order.add(new FloatCachedUniform("rg" + n + "QY", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getQY(idx)));
                order.add(new FloatCachedUniform("rg" + n + "QZ", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getQZ(idx)));
                order.add(new FloatCachedUniform("rg" + n + "QW", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getQW(idx)));
                order.add(new FloatCachedUniform("rg" + n + "M", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getM(idx)));
            }

            order.add(new FloatCachedUniform("regionCount", UniformUpdateFrequency.PER_FRAME, RegionRegistry::count));

            System.out.println(GrassWaveClient.LOG + "injected shader uniforms (wave1..8 + count, rg1..4 + regionCount)");
        } catch (Throwable t) {
            /* 宁可没有风，也不能让光影编译崩掉 */
            System.out.println(GrassWaveClient.LOG + "uniform inject FAILED: " + t);
            t.printStackTrace();
        }
    }
}
