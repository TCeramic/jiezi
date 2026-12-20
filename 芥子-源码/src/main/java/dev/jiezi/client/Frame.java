package dev.jiezi.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.jiezi.Law;
import dev.jiezi.client.gl.Gl;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 主画面：莲台、小世界，以及放大六十四倍后立在天边的同一座莲台。 */
public final class Frame {
    private static boolean loaded, broken, stale; private static int vao;
    private static Gl.Prog mini, miniSh, lotus, lotusSh, blur, comp, mist; private static Gl.Mesh seat, petal, hoop, stamen, bead, seed; private static final int[][] tex = new int[5][3]; private static final String[] TEX = {"seat", "petal", "hoop", "stamen", "seed"};
    private static Gl.Target ms, hdr, b1, b2, shLotus, shMini; private static Mini shadowOf; private static long shadowTime; private static final Vector3f shadowDir = new Vector3f();
    static final Matrix4f vp = new Matrix4f(), view = new Matrix4f(), proj = new Matrix4f(), shM = new Matrix4f(), loM = new Matrix4f(); static Vec3 cam = Vec3.ZERO; static float pt;
    /** 外面的世界显露了几分。 */
    static float reveal; static final Vector4f held = new Vector4f(), hit = new Vector4f();
    private static final Matrix4f[] NOBONES = {};
    private Frame() {}

    public static void invalidate() { stale = true; }
    private static void free() {
        if (!loaded) return; loaded = false; for (Gl.Prog p : new Gl.Prog[]{mini, miniSh, lotus, lotusSh, blur, comp, mist}) p.close(); for (Gl.Mesh m : new Gl.Mesh[]{seat, petal, hoop, stamen, bead, seed}) m.close();
        for (int[] t : tex) for (int x : t) com.mojang.blaze3d.platform.TextureUtil.releaseTextureId(x); for (Gl.Target t : new Gl.Target[]{ms, hdr, b1, b2, shLotus, shMini}) if (t != null) t.close(); ms = hdr = b1 = b2 = shLotus = shMini = null; GlStateManager._glDeleteVertexArrays(vao); Glow.free(); Beyond.free();
    }
    private static void load() {
        String[] blk = {"Position", "Color", "UV0", "UV2", "Normal"}, obj = {"Position", "UV0", "Normal", "Tangent", "Bone", "Weight"};
        mini = new Gl.Prog("mini", "mini", blk); miniSh = new Gl.Prog("minishadow", "minishadow", blk); lotus = new Gl.Prog("lotus", "lotus", obj); lotusSh = new Gl.Prog("lotusshadow", "lotusshadow", obj); blur = new Gl.Prog("full", "blur"); comp = new Gl.Prog("full", "composite"); mist = new Gl.Prog("full", "mist");
        seat = new Gl.Mesh("seat"); petal = new Gl.Mesh("petal"); hoop = new Gl.Mesh("hoop"); stamen = new Gl.Mesh("stamen"); bead = new Gl.Mesh("bead"); seed = new Gl.Mesh("seed"); String[] k = {"albedo", "normal", "orm"};
        for (int i = 0; i < TEX.length; i++) for (int j = 0; j < 3; j++) tex[i][j] = Gl.texture("textures/lotus/" + TEX[i] + "_" + k[j] + ".png", true);
        shLotus = Gl.Target.shadow(1536); shMini = Gl.Target.shadow(2048); vao = GlStateManager._glGenVertexArrays(); Glow.load(); shadowOf = null; loaded = true;
    }
    private static void size(int w, int h) {
        if (ms != null && ms.w == w && ms.h == h) return; for (Gl.Target t : new Gl.Target[]{ms, hdr, b1, b2}) if (t != null) t.close();
        ms = Gl.Target.multi(w, h, Math.min(4, GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_MAX_SAMPLES))); hdr = Gl.Target.hdr(w, h, true); b1 = Gl.Target.hdr(Math.max(1, w / 4), Math.max(1, h / 4), false); b2 = Gl.Target.hdr(Math.max(1, w / 4), Math.max(1, h / 4), false);
    }

    static void render(WorldRenderContext c) {
        Minecraft mc = Minecraft.getInstance(); if (broken || mc.level == null || mc.player == null) return;
        pt = c.tickCounter().getGameTimeDeltaPartialTick(true); cam = c.camera().getPosition(); view.set(c.positionMatrix()); proj.set(c.projectionMatrix()); vp.set(proj).mul(view);
        List<Seats.Seat> near = new ArrayList<>(); for (Seats.Seat s : Seats.all()) if (s.dist(cam) < 140) near.add(s); near.sort(Comparator.comparingDouble(s -> -s.dist(cam)));
        boolean glow = Glow.wanted(mc); if (near.isEmpty() && !glow) return; Seats.Seat act = Seats.active();
        try {
            if (stale) { free(); stale = false; } if (!loaded) load(); RenderTarget main = mc.getMainRenderTarget(); size(main.width, main.height); Sky.update(mc, pt); Gl.begin();
            if (act != null && act.mini != null) { act.mini.update(Travel.active() ? 2 : 6); miniShadow(mc, act); }
            ms.clear(0);
            for (Seats.Seat s : near) {
                Seats.pose(s, pt, Sky.time); Vec3 p = s.pivot().subtract(cam); lotusShadow(s); ms.bind(); boolean a = s == act;
                float sky = .30F + .70F * mc.level.getBrightness(LightLayer.SKY, s.pos.above()) / 15F;
                if (a && reveal > .004F) drawLotus(s, p, (float) Law.SCALE, true, 1);
                drawLotus(s, p, 1, false, sky);
                if (a && s.mini != null) { float b = Mth.lerp(pt, s.birthO, s.birth); if (b > .002F) { float in = 1 / (float) Law.SCALE; double d = Math.max(.15, p.length()); double px = main.height / (2 * Math.tan(Math.toRadians(35)));
                    drawMini(mc, s, p, in, b); if (b > .9F && 2 * 1.6 * in / d * px > 6) { drawLotus(s, p, in, false, 1); if (2 * 1.4 * in * in / d * px > 9) drawMini(mc, s, p, in * in, 1); } } }
            }
            Glow.draw(mc, near, act); ms.resolveTo(hdr); bloom(); composite(main);
        } catch (RuntimeException e) { broken = true; org.slf4j.LoggerFactory.getLogger(dev.jiezi.Jiezi.ID).error("绘制中断，芥子已停止自绘", e); }
        finally { Gl.end(); }
        if (act != null && !broken) Beyond.render(mc, act);
    }

    /** 出入之间的那层薄云。 */
    static void mist(float pt) {
        float k = Travel.mist(pt); if (k < .003F || !loaded || broken) return; Minecraft mc = Minecraft.getInstance(); RenderTarget main = mc.getMainRenderTarget(); Gl.begin();
        try { main.bindWrite(true); RenderSystem.enableBlend(); RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA); RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); Sky.put(mist.use()).f("uAmt", k).f("uAspect", main.width / (float) main.height).f("uDirn", Travel.inward() ? 1 : -1); full(); }
        finally { Gl.end(); }
    }

    private static void ortho(Matrix4f m, Vector3f d, float r, float depth, float cy) { Vector3f up = Math.abs(d.y) > .97F ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0); m.identity().ortho(-r, r, -r, r, -depth, depth).lookAlong(new Vector3f(d).negate(), up).translate(0, -cy, 0); }
    private static void miniShadow(Minecraft mc, Seats.Seat s) {
        long now = System.currentTimeMillis(); boolean moved = shadowDir.distance(Sky.dir) > .006F; if (shadowOf == s.mini && !(now - shadowTime > 240 && (s.mini.shadowDirty || moved))) return;
        shadowOf = s.mini; shadowTime = now; shadowDir.set(Sky.dir); s.mini.shadowDirty = false; ortho(shM, Sky.dir, s.mini.radius * 1.14F, 260, 8); shMini.clear(0); Gl.bind(0, mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getId());
        miniSh.use().m("uShM", shM).i("uAtlas", 0).i("uLayer", 0); s.mini.draw(miniSh, Mini.SOLID); miniSh.i("uLayer", 1); s.mini.draw(miniSh, Mini.CUTOUT);
    }
    private static void lotusShadow(Seats.Seat s) {
        ortho(loM, Sky.dir, 3.25F, 5, .85F); shLotus.clear(0); RenderSystem.enablePolygonOffset(); RenderSystem.polygonOffset(1.5F, 3F); lotusSh.use().m("uLoM", loM).i("uSkin", 0).m("uModel", s.body); seat.draw(); lotusSh.m("uModel", s.hoop); if (s.sweep >= .98F) hoop.draw(); lotusSh.i("uSkin", 1);
        for (int i = 0; i < Seats.PETALS; i++) { lotusSh.m("uModel", s.roots[i]).bones("uBones[0]", s.bones[i]); petal.draw(); } RenderSystem.polygonOffset(0, 0); RenderSystem.disablePolygonOffset();
    }
    private static void mat(int i) { for (int j = 0; j < 3; j++) Gl.bind(j, tex[i][j]); }
    private static void drawLotus(Seats.Seat s, Vec3 p, float scale, boolean outer, float sky) {
        Gl.bind(3, Minecraft.getInstance().getMainRenderTarget().getDepthTextureId()); Gl.bind(4, shLotus.depth);
        Sky.put(lotus.use()).m("uVP", vp).m("uLoM", loM).v("uPivot", p.x, p.y, p.z).f("uS", scale).i("uAlb", 0).i("uNrm", 1).i("uOrm", 2).i("uDepth", 3).i("uLoMap", 4).f("uOuter", outer ? 1 : 0).f("uReveal", reveal).f("uSkyVis", sky).v("uHeld", held.x, held.y, held.z, held.w).f("uCore", s.core).f("uGrow", 1);
        lotus.i("uSkin", 0).f("uSway", 0).f("uThin", 0).f("uSweep", 1).f("uGlow", .04F + .50F * Sky.night).m("uModel", s.body); mat(0); if (!outer) { seat.draw(); lotus.f("uSway", .55F).f("uThin", .5F).f("uGlow", .03F + .55F * Sky.night); mat(3); stamen.draw(); }
        lotus.f("uSway", 0).f("uThin", 0).f("uSweep", s.sweep).f("uGlow", .07F + .95F * Sky.night).m("uModel", s.hoop); mat(2); if (s.sweep > .01F) hoop.draw(); lotus.f("uSweep", 1).f("uGlow", scale < .5F ? .9F : 5F).m("uModel", s.bead); mat(4); if (s.sweep > .9F) bead.draw();
        lotus.i("uSkin", 1).f("uThin", .9F).f("uGlow", .05F * Sky.night + .012F); mat(1); for (int i = 0; i < Seats.PETALS; i++) { lotus.m("uModel", s.roots[i]).bones("uBones[0]", s.bones[i]); petal.draw(); }
    }
    static void drawSeed(Vec3 p, Matrix4f model, float scale) {
        Gl.bind(3, Minecraft.getInstance().getMainRenderTarget().getDepthTextureId()); Gl.bind(4, shLotus.depth); Sky.put(lotus.use()).m("uVP", vp).m("uLoM", new Matrix4f().translate(9, 9, 9)).v("uPivot", p.x, p.y, p.z).f("uS", scale).i("uAlb", 0).i("uNrm", 1).i("uOrm", 2).i("uDepth", 3).i("uLoMap", 4).f("uOuter", 0).f("uSkyVis", 1).v("uHeld", 0, 0, 0, 0).f("uCore", 0).f("uGrow", 1);
        lotus.i("uSkin", 0).f("uSway", 0).f("uThin", .6F).f("uSweep", 1).f("uGlow", 2.6F).m("uModel", new Matrix4f().translate(0, .72F, 0).mul(model)); mat(4); seed.draw();
    }
    private static void drawMini(Minecraft mc, Seats.Seat s, Vec3 p, float scale, float birth) {
        Gl.bind(0, mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getId()); Gl.bind(1, mc.getMainRenderTarget().getDepthTextureId()); Gl.bind(2, shMini.depth); Gl.bind(3, shLotus.depth);
        Sky.put(mini.use()).m("uVP", vp).m("uShM", shM).m("uLoM", loM).v("uPivot", p.x, p.y, p.z).f("uS", scale).f("uBirth", birth).f("uRad", s.mini.radius).i("uAtlas", 0).i("uDepth", 1).i("uShMap", 2).i("uLoMap", 3).v("uHeld", held.x, held.y, held.z, held.w).v("uHit", hit.x, hit.y, hit.z, hit.w).f("uRain", Sky.rain).f("uShOn", birth > .995F ? 1 : 0);
        mini.i("uLayer", 0); s.mini.draw(mini, Mini.SOLID); mini.i("uLayer", 1); s.mini.draw(mini, Mini.CUTOUT); RenderSystem.enableBlend(); RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA); mini.i("uLayer", 2); s.mini.draw(mini, Mini.WATER); RenderSystem.disableBlend();
    }
    private static void full() { com.mojang.blaze3d.vertex.BufferUploader.invalidate(); GlStateManager._glBindVertexArray(vao); GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3); }
    private static void bloom() {
        RenderSystem.disableDepthTest(); blur.use().i("uTex", 0); b1.bind(); Gl.bind(0, hdr.color); blur.i("uBright", 1).v("uDir", 1.3F / b1.w, 0F); full(); b2.bind(); Gl.bind(0, b1.color); blur.i("uBright", 0).v("uDir", 0F, 1.3F / b1.h); full();
        b1.bind(); Gl.bind(0, b2.color); blur.v("uDir", 2.9F / b1.w, 0F); full(); b2.bind(); Gl.bind(0, b1.color); blur.v("uDir", 0F, 2.9F / b1.h); full(); RenderSystem.enableDepthTest();
    }
    private static void composite(RenderTarget main) {
        main.bindWrite(true); RenderSystem.enableBlend(); RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA); RenderSystem.depthFunc(GL11.GL_LEQUAL); comp.use().i("uTex", 0).i("uBloom", 1).i("uZ", 2).f("uExposure", 1.0F); Gl.bind(0, hdr.color); Gl.bind(1, b2.color); Gl.bind(2, hdr.depth);
        RenderSystem.depthFunc(GL11.GL_ALWAYS); RenderSystem.depthMask(false); full(); RenderSystem.depthFunc(GL11.GL_LESS); RenderSystem.depthMask(true); RenderSystem.colorMask(false, false, false, false); full(); RenderSystem.colorMask(true, true, true, true); RenderSystem.disableBlend(); RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }
}
