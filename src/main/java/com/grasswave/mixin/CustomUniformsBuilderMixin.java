package com.grasswave.mixin;

import com.grasswave.GrassWaveClient;
import com.grasswave.wave.RegionRegistry;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.mixin.client.iris.CustomUniformsAccessor;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.custom.CustomUniforms;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.irisshaders.iris.uniforms.custom.cached.Float4VectorCachedUniform;
import net.irisshaders.iris.uniforms.custom.cached.FloatCachedUniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 把风球 / 风箱数据注册成 Iris 自定义 uniform（vec4 打包，总计 42 个 uniform）。
 * Iris 每次切换光影都会新建 CustomUniforms，因此每次 build 均注入。
 *
 * 风球（i = 1..8）：wave{i}A(X,Y,Z,R), wave{i}B(S,E,T,Spd) + waveCount
 * 风箱（i = 1..4）：rg{i}Pos(X,Y,Z,M), rg{i}Half(HX,HY,HZ,S), rg{i}Dir(DX,DY,DZ,E),
 *                   rg{i}Rot(QX,QY,QZ,QW), rg{i}Ext(T,gust,gustFreq,exitRebound),
 *                   rg{i}Vel(WX,WY,WZ,fade) + regionCount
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

                order.add(new Float4VectorCachedUniform("wave" + n + "A", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getA(idx)));
                order.add(new Float4VectorCachedUniform("wave" + n + "B", UniformUpdateFrequency.PER_FRAME, () -> WaveRegistry.getB(idx)));
            }

            order.add(new FloatCachedUniform("waveCount", UniformUpdateFrequency.PER_FRAME, WaveRegistry::count));

            for (int i = 0; i < RegionRegistry.MAX_REGIONS; i++) {
                final int idx = i;
                final String n = String.valueOf(i + 1);

                order.add(new Float4VectorCachedUniform("rg" + n + "Pos", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getPos(idx)));
                order.add(new Float4VectorCachedUniform("rg" + n + "Half", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getHalf(idx)));
                order.add(new Float4VectorCachedUniform("rg" + n + "Dir", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getDir(idx)));
                order.add(new Float4VectorCachedUniform("rg" + n + "Rot", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getRot(idx)));
                order.add(new Float4VectorCachedUniform("rg" + n + "Ext", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getExt(idx)));
                order.add(new Float4VectorCachedUniform("rg" + n + "Vel", UniformUpdateFrequency.PER_FRAME, () -> RegionRegistry.getVel(idx)));
            }

            order.add(new FloatCachedUniform("regionCount", UniformUpdateFrequency.PER_FRAME, RegionRegistry::count));

            System.out.println(GrassWaveClient.LOG + "injected shader uniforms (vec4 packed: 42 uniforms)");
        } catch (Throwable t) {
            System.out.println(GrassWaveClient.LOG + "uniform inject FAILED: " + t);
            t.printStackTrace();
        }
    }
}
