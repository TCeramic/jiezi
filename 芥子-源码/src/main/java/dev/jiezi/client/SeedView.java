package dev.jiezi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.jiezi.Jiezi;
import dev.jiezi.client.gl.Gl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;

/** 握在手里、躺在格子里的那粒芥子：与世界里的是同一个模型。 */
final class SeedView {
    private static final ResourceLocation SKIN = Jiezi.id("textures/lotus/seed_albedo.png"); private static ByteBuffer mesh; private static int nv, ni;
    private SeedView() {}
    static void forget() { mesh = null; }
    static void render(ItemStack s, ItemDisplayContext mode, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (mesh == null) { byte[] d = Gl.bytes("model/seed.jzm"); mesh = BufferUtils.createByteBuffer(d.length).put(d).flip(); nv = mesh.getInt(4); ni = mesh.getInt(8); }
        float t = (net.minecraft.Util.getMillis() % 3600000) / 1000F; ps.pushPose(); ps.translate(.5F, .5F, .5F); boolean gui = mode == ItemDisplayContext.GUI;
        ps.pushPose(); if (gui || mode == ItemDisplayContext.GROUND) ps.mulPose(Axis.YP.rotationDegrees(t * 26)); ps.mulPose(Axis.ZP.rotationDegrees(18)); float k = .74F * (1 + .012F * (float) Math.sin(t * 1.7)); ps.scale(k, k, k);
        VertexConsumer c = buf.getBuffer(RenderType.entitySolid(SKIN)); PoseStack.Pose p = ps.last(); int base = 12 + nv * 32;
        for (int i = 0; i < ni; i += 3) for (int j = 0; j < 4; j++) { int o = 12 + mesh.getInt(base + (i + Math.min(j, 2)) * 4) * 32; c.addVertex(p, mesh.getFloat(o), mesh.getFloat(o + 4), mesh.getFloat(o + 8)).setColor(-1).setUv(mesh.getFloat(o + 12), mesh.getFloat(o + 16)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, mesh.get(o + 20) / 127F, mesh.get(o + 21) / 127F, mesh.get(o + 22) / 127F); }
        ps.popPose(); ps.popPose();
    }
}
