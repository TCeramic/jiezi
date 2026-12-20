package dev.jiezi.mixin;

import dev.jiezi.client.Director;
import dev.jiezi.client.Seats;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 大世界里动了一块砖，小世界里也要动。 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void jiezi$mirror(BlockPos p, BlockState a, BlockState b, int f, CallbackInfo ci) { Seats.blockChanged(p); }
    /** 巨人举着火俯身时，长夜便有了第二颗太阳。 */
    @Inject(method = "getSkyDarken(F)F", at = @At("RETURN"), cancellable = true)
    private void jiezi$dawn(float f, CallbackInfoReturnable<Float> ci) { float d = Director.dawn(); if (d > 0) ci.setReturnValue(Math.max(ci.getReturnValue(), ci.getReturnValue() + (.74F - ci.getReturnValue()) * d)); }
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void jiezi$dawnSky(Vec3 p, float f, CallbackInfoReturnable<Vec3> ci) { float d = Director.dawn(); if (d > 0) ci.setReturnValue(ci.getReturnValue().add(new Vec3(.30, .155, .085).scale(d))); }
    @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true)
    private void jiezi$dawnStars(float f, CallbackInfoReturnable<Float> ci) { float d = Director.dawn(); if (d > 0) ci.setReturnValue(ci.getReturnValue() * (1 - .8F * d)); }
}
