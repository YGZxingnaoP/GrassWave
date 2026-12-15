package com.grasswave.mixin;

import com.grasswave.client.render.WindSphereGuideOverlay;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 参考线的帧边界钩子：renderWorld HEAD 清空排队，render() 里 renderWorld 返回后回放。
 */
@Mixin(GameRenderer.class)
public class GameRendererGuideMixin {
    @Inject(method = "renderWorld", at = @At("HEAD"), require = 0)
    private void grasswave$beginGuideFrame(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo ci) {
        try {
            WindSphereGuideOverlay.beginFrame();
        } catch (Throwable ignored) {
        }
    }

    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(FJLnet/minecraft/client/util/math/MatrixStack;)V",
            shift = At.Shift.AFTER
        ),
        require = 0
    )
    private void grasswave$flushGuideOverlay(float tickDelta, long startTime, boolean tick, CallbackInfo ci) {
        try {
            WindSphereGuideOverlay.flush();
        } catch (Throwable ignored) {
        }
    }
}
