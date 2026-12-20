package dev.jiezi.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.jiezi.Law;
import dev.jiezi.client.gl.Gl;
import dev.jiezi.net.Net;
import dev.jiezi.world.DriftingSeed;
import dev.jiezi.world.GoldenThread;
import dev.jiezi.world.SeatBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** 法则的两端：小世界里的众生，与天边放大六十四倍、慢了半拍的我们。 */
public final class Beyond {
    record Shot(long t, Vec3 pos, float body, float head, float pitch, float limb, float speed, float attack, Pose pose, boolean ground) {}
    static final class Reach { byte kind; BlockPos seat; int player, ref; Vec3 at, atO; long start, end = -1; ItemStack held = ItemStack.EMPTY; }
    private static final Map<Integer, ArrayDeque<Shot>> PAST = new HashMap<>(); static final List<Reach> REACHES = new ArrayList<>();
    private static RenderTarget far; private static Gl.Prog prog; private static int vao; private static final MultiBufferSource.BufferSource BUF = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 18));
    /** 外面比这里慢多少拍。 */
    static float lag = 30; public static Entity posing; public static Pose pose; public static boolean armless, nameless;
    private Beyond() {}

    static void free() { if (prog != null) { prog.close(); prog = null; com.mojang.blaze3d.platform.GlStateManager._glDeleteVertexArrays(vao); } }
    static void clear() { PAST.clear(); REACHES.clear(); lag = 30; }

    // ------------------------------------------------------------ 记录：外面看到的是片刻之前的我们
    static void tick(Minecraft mc, Seats.Seat s) {
        ClientLevel l = mc.level; long now = l.getGameTime(); Set<Integer> live = new HashSet<>();
        if (s != null) for (Entity e : l.entitiesForRendering()) {
            if (!(e instanceof LivingEntity v) || s.pivot().distanceToSqr(e.position()) > 81 || e.isSpectator()) continue; live.add(e.getId());
            ArrayDeque<Shot> q = PAST.computeIfAbsent(e.getId(), k -> new ArrayDeque<>()); boolean mine = e == mc.player;
            q.addLast(new Shot(now, e.position(), v.yBodyRot, v.yHeadRot, mine ? e.getXRot() : v.getXRot(), v.walkAnimation.position, v.walkAnimation.speed, v.attackAnim, e.getPose(), e.onGround())); while (q.size() > 120) q.removeFirst();
            if (Frame.reveal > .5F && q.size() > lag + 2) footfall(mc, s, e, at(q, now - lag), at(q, now - lag - 1));
        }
        PAST.entrySet().removeIf(en -> !live.contains(en.getKey()) && (en.getValue().isEmpty() || now - en.getValue().getLast().t > 100));
        for (Iterator<Reach> it = REACHES.iterator(); it.hasNext(); ) { Reach r = it.next(); r.atO = r.atO == null ? r.at : r.atO.lerp(r.at, .45); if (now - r.start > 400 && r.end < 0 && r.kind != Net.Act.GRAB || r.end >= 0 && now - r.end > 60 || now - r.start > 130 && r.kind != Net.Act.GRAB) it.remove(); }
    }
    private static Shot at(ArrayDeque<Shot> q, double t) {
        Shot a = q.getFirst(); for (Iterator<Shot> it = q.descendingIterator(); it.hasNext(); ) { Shot s = it.next(); if (s.t <= t) { a = s; break; } } final Shot lo = a; Shot hi = lo; for (Shot s : q) if (s.t > lo.t) { hi = s; break; }
        float k = hi == lo ? 0 : (float) Mth.clamp((t - lo.t) / (hi.t - lo.t), 0, 1);
        return new Shot((long) t, lo.pos.lerp(hi.pos, k), Mth.rotLerp(k, lo.body, hi.body), Mth.rotLerp(k, lo.head, hi.head), Mth.lerp(k, lo.pitch, hi.pitch), Mth.lerp(k, lo.limb, hi.limb), Mth.lerp(k, lo.speed, hi.speed), Mth.lerp(k, lo.attack, hi.attack < lo.attack ? lo.attack : hi.attack), lo.pose, lo.ground);
    }
    private static void footfall(Minecraft mc, Seats.Seat s, Entity e, Shot a, Shot b) {
        if (!a.ground || a.speed < .12F || (int) (a.limb / 4.72F) == (int) (b.limb / 4.72F)) return; float mass = Mth.clamp(e.getBbHeight() / 1.8F, .2F, 1.6F);
        Vec3 g = Law.expand(s.pos, a.pos), d = g.subtract(mc.player.position()); double n = d.length(); if (n > 420) return;
        Director.at("giant_step", mc.player.position().add(d.scale(Math.min(1, 13 / n))), (float) Mth.clamp(1.35 - n / 420, .25, 1.1) * Math.min(1, mass), 1.12F - .16F * mass + mc.level.random.nextFloat() * .06F); Director.shake((float) (.55 * mass * Math.exp(-n / 190)), 12);
    }
    static void onReach(Minecraft mc, Net.Reach m) {
        long now = mc.level.getGameTime();
        if (m.kind() == Net.Act.CARRY) { for (Reach r : REACHES) if (r.player == m.player() && r.kind == Net.Act.GRAB && r.end < 0) { r.at = m.at(); return; } return; }
        if (m.kind() == Net.Act.DROP) { for (Reach r : REACHES) if (r.player == m.player() && r.kind == Net.Act.GRAB && r.end < 0) r.end = now; Director.at("release", Law.shrink(m.seat(), m.at()), .7F, 1); return; }
        REACHES.removeIf(r -> r.player == m.player() && r.kind != Net.Act.GRAB && now - r.start > 70); Reach r = new Reach(); r.kind = m.kind(); r.seat = m.seat(); r.player = m.player(); r.at = r.atO = m.at(); r.ref = m.ref(); r.start = now;
        if (m.kind() == Net.Act.GIVE && mc.level.getEntity(m.player()) instanceof LivingEntity p) r.held = m.ref() == 1 ? new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET) : ItemStack.EMPTY;
        REACHES.add(r); Vec3 near = Law.shrink(m.seat(), m.at());
        switch (m.kind()) {
            case Net.Act.POKE -> { Director.at("finger_tap", near, .8F, 1); Director.at("finger_fall", soft(mc, m.at()), 1.1F, 1); }
            case Net.Act.GRAB -> Director.at("pinch", near, .8F, 1);
            case Net.Act.GIVE -> { Director.at(m.ref() == 1 ? "pour" : "finger_tap", near, 1F, 1); if (m.ref() == 0) Director.at("colossus_fall", soft(mc, m.at()), 1.1F, 1); }
            case Net.Act.TAKE -> Director.at("pinch", near, .8F, .9F);
            default -> {}
        }
    }
    private static Vec3 soft(Minecraft mc, Vec3 at) { Vec3 d = at.add(0, 10, 0).subtract(mc.player.position()); double n = d.length(); return mc.player.position().add(d.scale(Math.min(1, 14 / Math.max(1, n)))); }
    static boolean reaching(int player) { Minecraft mc = Minecraft.getInstance(); for (Reach r : REACHES) if (r.player == player && small(r, mc.level.getGameTime() + Frame.pt) > .02F) return true; return false; }

    // ------------------------------------------------------------ 时间曲线
    private static float bump(double t, double in, double hold, double out) { double k = t < 0 ? 0 : t < in ? t / in : t < in + hold ? 1 : t < in + hold + out ? 1 - (t - in - hold) / out : 0; return (float) (k * k * (3 - 2 * k)); }
    private static float small(Reach r, double now) { double t = now - r.start; return r.kind == Net.Act.GRAB ? (float) Math.min(bump(t, 5, 1e9, 1), r.end < 0 ? 1 : bump(now - r.end, 0, 2, 9)) : bump(t, 5, r.kind == Net.Act.GIVE ? 6 : 5, 9); }
    private static float large(Reach r, double now) {
        double t = now - r.start; if (r.kind == Net.Act.GRAB) return (float) Math.min(bump(t - 2, 18, 1e9, 1), r.end < 0 ? 1 : bump(now - r.end, 0, 6, 40));
        if (r.kind == Net.Act.TAKE) return 0; double k = (t - 14) / (Law.POKE_DELAY - 14.0); if (k <= 0) return 0; if (k < 1) return (float) (k * k * (1.6 - .6 * k)); return bump(t - Law.POKE_DELAY, 0, 14, 52);
    }

    // ------------------------------------------------------------ 绘制
    static void render(Minecraft mc, Seats.Seat s) {
        float birth = Mth.lerp(Frame.pt, s.birthO, s.birth); RenderTarget main = mc.getMainRenderTarget(); EntityRenderDispatcher d = mc.getEntityRenderDispatcher(); double now = mc.level.getGameTime() + Frame.pt;
        Vec3 piv = s.pivot(), rel = piv.subtract(Frame.cam); nameless = true; d.setRenderShadow(false); boolean hb = d.shouldRenderHitBoxes(); d.setRenderHitBoxes(false);
        float fs = RenderSystem.getShaderFogStart(), fe = RenderSystem.getShaderFogEnd(); RenderSystem.setShaderFogStart(1e6F); RenderSystem.setShaderFogEnd(2e6F);
        try {
            if (birth > .93F && rel.length() < 11) creatures(mc, s, d, rel);
            for (Reach r : REACHES) if (r.seat.equals(s.pos)) { float e = small(r, now); if (e > .01F) arm(mc, s, r, e, 1, rel, now, false); }
            offerings(mc, s, rel, 1, now); shadows(mc, s, now); BUF.endBatch();
            if (Frame.reveal > .004F) {
                if (far == null) { far = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX); far.setClearColor(0, 0, 0, 0); } else if (far.width != main.width || far.height != main.height) far.resize(main.width, main.height, Minecraft.ON_OSX);
                far.clear(Minecraft.ON_OSX); far.bindWrite(true); Vec3 out = rel; boolean any = giants(mc, s, d, out, now);
                for (Reach r : REACHES) if (r.seat.equals(s.pos)) { float e = large(r, now); if (e > .01F) { arm(mc, s, r, e, (float) Law.SCALE, out, now, true); any = true; } }
                any |= offerings(mc, s, out, (float) Law.SCALE, now); BUF.endBatch(); main.bindWrite(true); if (any) overlay(mc, s);
            }
        } finally { d.setRenderShadow(true); d.setRenderHitBoxes(hb); RenderSystem.setShaderFogStart(fs); RenderSystem.setShaderFogEnd(fe); posing = null; armless = nameless = false; main.bindWrite(true); }
    }
    private static void creatures(Minecraft mc, Seats.Seat s, EntityRenderDispatcher d, Vec3 rel) {
        float k = 1 / (float) Law.SCALE; Vec3 p = s.pivot(); PoseStack ps = new PoseStack(); int n = 0, r = s.mini.radius;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof DriftingSeed || e instanceof GoldenThread || e.isSpectator() || e.isInvisible() || Law.flat(s.pos, e.position()) > r - 1 || e.getY() < s.pos.getY() - 30 || ++n > 220) continue;
            Vec3 w = e.getPosition(Frame.pt).subtract(p).scale(k).add(rel); ps.pushPose(); ps.translate(w.x, w.y, w.z); ps.scale(k, k, k);
            d.render(e, 0, 0, 0, Mth.lerp(Frame.pt, e.yRotO, e.getYRot()), Frame.pt, ps, BUF, d.getPackedLightCoords(e, Frame.pt)); ps.popPose();
        }
        for (BlockEntity b : s.mini.blockEntities()) {
            if (b.isRemoved()) continue; Vec3 w = Vec3.atLowerCornerOf(b.getBlockPos()).subtract(p).scale(k).add(rel); ps.pushPose(); ps.translate(w.x, w.y, w.z); ps.scale(k, k, k); mc.getBlockEntityRenderDispatcher().render(b, Frame.pt, ps, BUF); ps.popPose();
        }
        BUF.endBatch();
    }
    private static boolean giants(Minecraft mc, Seats.Seat s, EntityRenderDispatcher d, Vec3 rel, double now) {
        boolean any = false; PoseStack ps = new PoseStack(); float k = (float) Law.SCALE; Vec3 p = s.pivot();
        for (var en : PAST.entrySet()) {
            Entity e = mc.level.getEntity(en.getKey()); if (!(e instanceof LivingEntity v) || en.getValue().isEmpty()) continue; ArrayDeque<Shot> q = en.getValue(); double t = now - lag; if (q.getLast().t < t - 2 || q.getFirst().t > t) continue;
            Shot a = at(q, t); if (p.distanceTo(a.pos) > 8.5) continue; Vec3 w = a.pos.subtract(p).scale(k).add(rel); if (w.lengthSqr() < 40 * 40 && e == mc.player) continue;
            float[] old = {v.yBodyRot, v.yBodyRotO, v.yHeadRot, v.yHeadRotO, v.getXRot(), v.xRotO, v.walkAnimation.position, v.walkAnimation.speed, v.walkAnimation.speedOld, v.attackAnim, v.oAttackAnim};
            v.yBodyRot = v.yBodyRotO = a.body; v.yHeadRot = v.yHeadRotO = a.head; v.setXRot(a.pitch); v.xRotO = a.pitch; v.walkAnimation.position = a.limb; v.walkAnimation.speed = v.walkAnimation.speedOld = a.speed; v.attackAnim = v.oAttackAnim = a.attack; posing = e; pose = a.pose; armless = armOut(e.getId(), now);
            try { ps.pushPose(); ps.translate(w.x, w.y, w.z); ps.scale(k, k, k); d.render(e, 0, 0, 0, a.body, 1F, ps, BUF, LightTexture.pack(0, 15)); ps.popPose(); BUF.endBatch(); any = true; }
            finally { v.yBodyRot = old[0]; v.yBodyRotO = old[1]; v.yHeadRot = old[2]; v.yHeadRotO = old[3]; v.setXRot(old[4]); v.xRotO = old[5]; v.walkAnimation.position = old[6]; v.walkAnimation.speed = old[7]; v.walkAnimation.speedOld = old[8]; v.attackAnim = old[9]; v.oAttackAnim = old[10]; posing = null; armless = false; }
        }
        return any;
    }
    private static boolean armOut(int player, double now) { for (Reach r : REACHES) if (r.player == player && large(r, now) > .01F) return true; return false; }

    /** 一只手：肩在身上，指尖在落点。小处是你的手，大处是从云里伸下来的那一只。 */
    private static void arm(Minecraft mc, Seats.Seat s, Reach r, float e, float k, Vec3 rel, double now, boolean outer) {
        if (!(mc.level.getEntity(r.player) instanceof AbstractClientPlayer pl)) return; Vec3 p = s.pivot(), sh; boolean first = pl == mc.player && mc.options.getCameraType().isFirstPerson() && !outer; ArrayDeque<Shot> q = PAST.get(r.player);
        if (first) { float y = mc.gameRenderer.getMainCamera().getYRot() * Mth.DEG_TO_RAD; sh = Frame.cam.add(-Mth.cos(y) * .52, -.50, -Mth.sin(y) * .52).add(Mth.sin(y) * .10, 0, -Mth.cos(y) * .10); }
        else { Shot a = outer && q != null && !q.isEmpty() ? at(q, now - lag) : null; Vec3 f = a == null ? pl.getPosition(Frame.pt) : a.pos; float y = (a == null ? pl.yBodyRot : a.body) * Mth.DEG_TO_RAD; sh = f.add(-Mth.cos(y) * .34, 1.36, -Mth.sin(y) * .34); }
        Entity held = r.kind == Net.Act.GRAB ? mc.level.getEntity(r.ref) : null; Vec3 target = r.kind == Net.Act.GRAB ? (held != null && r.end < 0 ? held.getPosition(Frame.pt).add(0, held.getBbHeight() * .92, 0) : r.atO) : r.atO;
        if (r.kind == Net.Act.GIVE) target = target.add(0, 15, 0); Vec3 tip = Law.shrink(s.pos, target), rest = sh.add(tip.subtract(sh).normalize().scale(.34)).add(0, outer ? .55 : .12, 0); Vec3 now_ = rest.lerp(tip, e).add(0, Math.sin(e * Math.PI) * (outer ? .42 : .10), 0);
        if (outer && e < .02F) return; Vec3 ax = sh.subtract(now_); if (ax.length() < .05) return; ax = ax.normalize(); boolean pinch = r.kind != Net.Act.POKE; float fl = pinch ? .10F : .17F, palm = .25F;
        // 腕是弯的：前臂从肩上斜斜伸来，手指却总是自上而下地落
        Vec3 h = ax.scale(1 - .80 * e).add(0, .95 * e, 0).normalize(), wr = now_.add(h.scale(fl + palm)), fa = sh.subtract(wr); double len = Math.max(.3, fa.length()); fa = fa.scale(1 / fa.length());
        PlayerSkin skin = pl.getSkin(); boolean slim = skin.model() == PlayerSkin.Model.SLIM; float thin = first ? .84F : 1, hw = (slim ? 1.5F : 2F) / 16 * thin, hd = 2F / 16 * thin; int light = outer ? LightTexture.pack(0, 15) : mc.getEntityRenderDispatcher().getPackedLightCoords(pl, Frame.pt); VertexConsumer c = BUF.getBuffer(RenderType.entityCutoutNoCull(skin.texture())); float wd = slim ? 3 : 4; boolean sleeve = pl.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE); float g = .016F;
        PoseStack ps = new PoseStack(), fs = new PoseStack(); frame(ps, now_.subtract(p).scale(k).add(rel), k, h, fa); frame(fs, wr.subtract(p).scale(k).add(rel), k, fa, h.scale(-1));
        if (pinch) { box(ps, c, -.085F, 0, -.034F, -.030F, fl + .02F, .034F, 44, 28, 1, 3, 1, light); box(ps, c, .030F, .02F, -.034F, .085F, fl + .02F, .034F, 46, 28, 1, 3, 1, light); }
        else { float fs0 = first ? -1 : 1, z0 = fs0 * (hd - .041F), z1 = -fs0 * .04F; box(ps, c, -.034F, 0, z0 - .034F, .034F, fl, z0 + .034F, 45, 28, 1, 3, 1, light); box(ps, c, -hw + .004F, fl - .04F, z1 - .08F, hw - .004F, fl + .02F, z1 + .08F, 45, 29, 2, 2, 1, light); }
        box(ps, c, -hw, fl, -hd, hw, fl + palm + hd * .5F, hd, 40, 28, wd, 4, 4, light); box(fs, c, -hw + .002F, -hd * .55F, -hd + .002F, hw - .002F, (float) len, hd - .002F, 40, 20, wd, 10, 4, light);
        if (sleeve) { VertexConsumer t = BUF.getBuffer(RenderType.entityTranslucent(skin.texture())); box(ps, t, -hw - g, fl + .002F, -hd - g, hw + g, fl + palm + hd * .5F, hd + g, 40, 44, wd, 4, 4, light); box(fs, t, -hw - g, -hd * .55F, -hd - g, hw + g, (float) len, hd + g, 40, 36, wd, 10, 4, light); }
        if (!r.held.isEmpty() && now - r.start < (outer ? Law.POKE_DELAY + 8 : 9)) { ps.pushPose(); ps.translate(0, -.06F, 0); ps.scale(.5F, .5F, .5F); ps.mulPose(Axis.ZP.rotationDegrees(150)); mc.getItemRenderer().renderStatic(r.held, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, BUF, mc.level, 0); ps.popPose(); }
        BUF.endBatch();
    }
    /** 以 y 为骨、以 front 的反向为掌心，立一个坐标架。 */
    private static void frame(PoseStack ps, Vec3 at, float k, Vec3 y, Vec3 front) {
        Vec3 z = front.subtract(y.scale(front.dot(y))).scale(-1); z = z.lengthSqr() < 1e-6 ? y.cross(new Vec3(1, 0, 0)).normalize() : z.normalize(); Vec3 x = y.cross(z);
        ps.translate(at.x, at.y, at.z); ps.scale(k, k, k); ps.mulPose(new Quaternionf().setFromNormalized(new org.joml.Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z)));
    }
    /** 皮肤贴图长方体：y0 一端朝向手尖。u,v 为侧面左上角像素，w/h/d 为像素尺寸。 */
    private static void box(PoseStack ps, VertexConsumer c, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, float w, float h, float d, int light) {
        PoseStack.Pose m = ps.last(); float T = v, B = v + h;
        quad(m, c, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, u, T, u + d, B, -1, 0, 0, light); quad(m, c, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, u + d, T, u + d + w, B, 0, 0, 1, light);
        quad(m, c, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, u + d + w, T, u + d + w + d, B, 1, 0, 0, light); quad(m, c, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, u + 2 * d + w, T, u + 2 * d + 2 * w, B, 0, 0, -1, light);
        quad(m, c, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u + d, B - 1, u + d + w, B, 0, -1, 0, light); quad(m, c, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u + d, T, u + d + w, T + 1, 0, 1, 0, light);
    }
    private static void quad(PoseStack.Pose m, VertexConsumer c, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light) {
        vert(m, c, ax, ay, az, u0, v0, nx, ny, nz, light); vert(m, c, bx, by, bz, u0, v1, nx, ny, nz, light); vert(m, c, cx, cy, cz, u1, v1, nx, ny, nz, light); vert(m, c, dx, dy, dz, u1, v0, nx, ny, nz, light);
    }
    private static void vert(PoseStack.Pose m, VertexConsumer c, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) { c.addVertex(m, x, y, z).setColor(-1).setUv(u / 64F, v / 64F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, nx, ny, nz); }

    /** 供物：在这里是一件寻常东西，在外面是从天而降的庞然大物。 */
    private static boolean offerings(Minecraft mc, Seats.Seat s, Vec3 rel, float k, double now) {
        boolean any = false; boolean outer = k > 1; float open = Mth.clamp((s.birth - .4F) * 2, 0, 1); if (open <= 0 && !outer) return false;
        for (SeatBlockEntity.Offering o : s.be.offerings()) {
            double t = now - o.time(), fall = outer ? 58 : 9, f = Mth.clamp(t / fall, 0, 1), h = (1 - f * f) * (outer ? 3.1 : .55); if (outer && t < 10) continue;
            double settle = t > fall ? Math.exp(-(t - fall) / (outer ? 12 : 4)) * Math.sin((t - fall) / (outer ? 5.5 : 1.8)) : 0;
            Vec3 w = Law.shrink(s.pos, o.at()).subtract(s.pivot()).add(0, h, 0).scale(k).add(rel); PoseStack ps = new PoseStack(); ps.translate(w.x, w.y, w.z); ps.scale(k, k, k); ps.mulPose(Axis.YP.rotationDegrees(-o.yaw())); ItemStack i = o.stack(); float z = .46F;
            if (i.getItem() instanceof BlockItem && mc.getItemRenderer().getModel(i, mc.level, null, 0).isGui3d()) { ps.scale(z, z, z); ps.translate(0, .235 + .0, 0); ps.mulPose(Axis.YP.rotationDegrees(18)); ps.mulPose(Axis.XP.rotationDegrees((float) (settle * 6 + (1 - f) * 70))); }
            else if (i.getItem() instanceof SwordItem || i.getItem() instanceof DiggerItem || i.getItem() instanceof TridentItem) { ps.scale(z * 1.5F, z * 1.5F, z * 1.5F); ps.translate(0, .36, 0); ps.mulPose(Axis.ZP.rotationDegrees((float) (9 + settle * 7))); ps.mulPose(Axis.ZP.rotationDegrees(135)); }
            else { ps.scale(z, z, z); ps.translate(0, .036, 0); ps.mulPose(Axis.XP.rotationDegrees((float) (90 + settle * 8 + (1 - f) * 160))); }
            mc.getItemRenderer().renderStatic(i, ItemDisplayContext.FIXED, LightTexture.pack(0, 15), OverlayTexture.NO_OVERLAY, ps, BUF, mc.level, 0); any = true;
        }
        return any;
    }
    /** 将落未落之物投在大地上的影子。 */
    private static void shadows(Minecraft mc, Seats.Seat s, double now) {
        float sun = 1 - Sky.night * .6F; for (Reach r : REACHES) if (r.seat.equals(s.pos) && r.kind != Net.Act.TAKE) { float e = large(r, now); if (e > .02F) blot(mc, r.atO, 4 + 13 * (1 - e), .62F * e * sun); }
        for (SeatBlockEntity.Offering o : s.be.offerings()) { double t = now - o.time(), f = Mth.clamp(t / 58, 0, 1); if (t > 4) blot(mc, o.at(), (float) (15 + 10 * (1 - f)), (float) (.5 * f * f) * sun); }
    }
    private static void blot(Minecraft mc, Vec3 at, float rad, float alpha) {
        if (at.distanceToSqr(Frame.cam) > 120 * 120 || alpha < .01F) return; VertexConsumer c = BUF.getBuffer(RenderType.debugQuads()); int n = Math.min(18, Mth.ceil(rad)), bx = Mth.floor(at.x), bz = Mth.floor(at.z);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) { int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx + x, bz + z); float X = (float) (bx + x - Frame.cam.x), Y = (float) (y + .025 + at.distanceTo(Frame.cam) * .0016 - Frame.cam.y), Z = (float) (bz + z - Frame.cam.z);
            float a = dark(at, bx + x, bz + z, rad) * alpha, b = dark(at, bx + x, bz + z + 1, rad) * alpha, g = dark(at, bx + x + 1, bz + z + 1, rad) * alpha, h = dark(at, bx + x + 1, bz + z, rad) * alpha; if (a + b + g + h < .01F) continue;
            c.addVertex(X, Y, Z).setColor(.02F, .02F, .05F, a); c.addVertex(X, Y, Z + 1).setColor(.02F, .02F, .05F, b); c.addVertex(X + 1, Y, Z + 1).setColor(.02F, .02F, .05F, g); c.addVertex(X + 1, Y, Z).setColor(.02F, .02F, .05F, h); }
    }
    private static float dark(Vec3 at, int x, int z, float r) { double d = Math.hypot(x - at.x, z - at.z) / r; return d >= 1 ? 0 : (float) ((1 - d * d) * (1 - d * d)); }

    private static void overlay(Minecraft mc, Seats.Seat s) {
        Gl.begin(); try {
            if (prog == null) { prog = new Gl.Prog("full", "far"); vao = com.mojang.blaze3d.platform.GlStateManager._glGenVertexArrays(); } Gl.bind(0, far.getColorTextureId()); Gl.bind(1, far.getDepthTextureId());
            Matrix4f inv = new Matrix4f(Frame.vp).invert(); Vec3 lamp = Law.expand(s.pos, new Vec3(Frame.held.x, Frame.held.y, Frame.held.z).add(s.pos.getX() + .5, s.pos.getY(), s.pos.getZ() + .5)).subtract(Frame.cam); Sky.put(prog.use()).i("uTex", 0).i("uZ", 1).m("uInv", inv).f("uReveal", Frame.reveal).v("uLamp", (float) lamp.x, (float) lamp.y, (float) lamp.z, Frame.held.w * (.2F + .8F * Sky.night)); com.mojang.blaze3d.platform.GlStateManager._glBindVertexArray(vao);
            RenderSystem.enableBlend(); RenderSystem.blendFunc(1, 771); RenderSystem.depthFunc(515); org.lwjgl.opengl.GL11.glDrawArrays(4, 0, 3);
        } finally { Gl.end(); }
    }
}
