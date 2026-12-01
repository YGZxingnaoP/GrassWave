package com.grasswave.mixin;

import com.grasswave.GrassWaveClient;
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
 * 把风球数据注册成 Iris 自定义 uniform。
 *
 * 与 BBS 自己的 CustomUniformsBuilderMixin 完全一致的做法：注入
 * {@code CustomUniforms.Builder.build(CustomUniformFixedInputUniformsHolder)} 的 RETURN，
 * 往刚建好的 CustomUniforms 的 uniformOrder 里追加 uniform。
 *
 * ★ 关键点（旧版的致命 bug）：**不能**用 static 开关只注一次。
 *   Iris 每换一次光影 / 每次 reload 都会新建一个 IrisRenderingPipeline，也就新建一个
 *   CustomUniforms；static 开关会让第二次之后的 pipeline 全都拿不到 wave* uniform，
 *   表现就是"完全没效果"。这里每次 build 都注入（每个 build 产出的是不同对象，不会重复）。
 *
 * uniform 名（i = 1..8，补丁里同名引用，不能改名）：
 *   wave{i}X / wave{i}Y / wave{i}Z   球心（相机相对坐标）
 *   wave{i}R 半径    wave{i}S 强度（可负）    wave{i}E 壳体锐度
 *   waveCount                        有效球数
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

            System.out.println(GrassWaveClient.LOG + "injected shader uniforms (wave1..wave8 X/Y/Z/R/S/E/T/Spd + waveCount)");
        } catch (Throwable t) {
            /* 宁可没有风，也不能让光影编译崩掉 */
            System.out.println(GrassWaveClient.LOG + "uniform inject FAILED: " + t);
            t.printStackTrace();
        }
    }
}
