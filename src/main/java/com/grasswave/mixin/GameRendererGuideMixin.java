package com.grasswave.mixin;

import com.grasswave.client.render.WindSphereGuideOverlay;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 风球参考线的"帧边界"钩子 —— 与 irlite 的 {@code GameRendererLightMixin} 同两个注入点。
 *
 * <pre>
 *   renderWorld HEAD                      → beginFrame()   （清空本帧的排队）
 *   render() 里 renderWorld 返回之后      → flush()        （重新绑主 framebuffer 再画）
 * </pre>
 *
 * 没有这两个钩子，Iris 世界里就画不出参考线（会在 composite 里被覆盖）。
 * 两处都是 {@code require = 0}：万一哪个映射变了，注入失败也只是"没有延迟绘制"
 * —— 此时 {@link WindSphereGuideOverlay#defer} 依旧会返回 false，
 * 于是改成立刻画，退化成 v1.0.0 的行为，而不是崩游戏。
 */
@Mixin(GameRenderer.class)
public class GameRendererGuideMixin {
    @Inject(method = "renderWorld", at = @At("HEAD"), require = 0)
    private void grasswave$beginGuideFrame(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo ci) {
        try {
            WindSphereGuideOverlay.beginFrame();
        } catch (Throwable ignored) {
            /* 帧边界钩子里的异常绝不能外泄 */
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
            /* 同上 */
        }
    }
}
