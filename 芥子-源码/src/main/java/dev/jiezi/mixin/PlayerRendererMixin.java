package dev.jiezi.mixin;

import dev.jiezi.client.Beyond;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private PlayerRendererMixin(EntityRendererProvider.Context c, PlayerModel<AbstractClientPlayer> m, float f) { super(c, m, f); }
    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void jiezi$reach(AbstractClientPlayer p, CallbackInfo ci) { if (Beyond.armless) { model.rightArm.visible = false; model.rightSleeve.visible = false; } }
}
