package dev.jiezi.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jiezi.client.Beyond;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 小世界里与天边的人，头上都没有名字。 */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void jiezi$nameless(Entity e, Component c, PoseStack p, MultiBufferSource b, int l, float f, CallbackInfo ci) { if (Beyond.nameless) ci.cancel(); }
}
