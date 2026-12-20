package dev.jiezi.mixin;

import dev.jiezi.client.Hand;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 手伸进小世界的时候，就不该还停在屏幕右下角。 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void jiezi$hand(Camera c, float pt, Matrix4f m, CallbackInfo ci) { if (Hand.busy()) ci.cancel(); }
}
