package dev.jiezi.mixin;

import dev.jiezi.client.Beyond;
import dev.jiezi.client.Travel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
    /** 天边的那个人，姿势停在片刻之前。 */
    @Inject(method = "getPose", at = @At("HEAD"), cancellable = true)
    private void jiezi$late(CallbackInfoReturnable<Pose> ci) { if (Beyond.posing == (Object) this && Beyond.pose != null) ci.setReturnValue(Beyond.pose); }
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void jiezi$hold(double x, double y, CallbackInfo ci) { if ((Object) this instanceof LocalPlayer && Travel.active()) ci.cancel(); }
}
