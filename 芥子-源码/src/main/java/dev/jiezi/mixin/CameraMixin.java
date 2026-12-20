package dev.jiezi.mixin;

import dev.jiezi.client.Director;
import dev.jiezi.client.Travel;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Inject(method = "setup", at = @At("TAIL"))
    private void jiezi$voyage(BlockGetter g, Entity e, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        Camera c = (Camera) (Object) this; if (Travel.active()) { Travel.camera(c, pt); return; }
        float[] s = Director.sway(pt); if (s != null) c.setRotation(c.getYRot() + s[0], c.getXRot() + s[1]);
    }
}
