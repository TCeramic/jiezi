package dev.jiezi.mixin;

import dev.jiezi.client.Travel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void jiezi$still(boolean slow, float f, CallbackInfo ci) {
        if (!Travel.active()) return; up = down = left = right = jumping = shiftKeyDown = false; forwardImpulse = leftImpulse = 0;
    }
}
