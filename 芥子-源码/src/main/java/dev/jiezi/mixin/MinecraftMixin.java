package dev.jiezi.mixin;

import dev.jiezi.client.Hand;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void jiezi$use(CallbackInfo ci) { if (Hand.use((Minecraft) (Object) this)) ci.cancel(); }
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void jiezi$tap(CallbackInfoReturnable<Boolean> ci) { if (Hand.attack()) ci.setReturnValue(true); }
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void jiezi$hold(boolean down, CallbackInfo ci) { if (down && Hand.reaching()) ci.cancel(); }
}
