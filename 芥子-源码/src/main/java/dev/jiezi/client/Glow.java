package dev.jiezi.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.client.gl.Gl;
import dev.jiezi.world.DriftingSeed;
import dev.jiezi.world.GoldenThread;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.*;

/** 会发光的细物：风里的种子与它的五缕光丝、垂天的金线、小世界里的雨雪。 */
final class Glow {
    private static Gl.Prog prog; private static Gl.Strip strip; private static final int STRANDS = 6, NODES = 12; private static final Map<Integer, Vec3[][]> HAIR = new HashMap<>(); private static double lastT;
    private Glow() {}
    static void load() { prog = new Gl.Prog("glow", "glow", "Position", "Color", "UV0"); strip = new Gl.Strip(); }
    static void free() { prog.close(); strip.close(); }
    static boolean wanted(Minecraft mc) { for (Entity e : mc.level.entitiesForRendering()) if (e instanceof DriftingSeed || e instanceof GoldenThread) return true; HAIR.clear(); return false; }

    static void draw(Minecraft mc, List<Seats.Seat> near, Seats.Seat act) {
        double t = mc.level.getGameTime() + Frame.pt; float dt = (float) Mth.clamp(t - lastT, 0, 3); lastT = t;
        for (Entity e : mc.level.entitiesForRendering()) { if (e instanceof DriftingSeed d) seed(d, t, dt); else if (e instanceof GoldenThread g) thread(g, t, act); }
        if (act != null && act.mini != null && act.birth > .9F && Sky.rain > .05F && act.dist(Frame.cam) < 9) rain(mc, act, t);
        if (act != null && Frame.held.w > .05F && Frame.reveal > .05F) second(act);
        if (strip.empty()) return; RenderSystem.enableBlend(); RenderSystem.blendFunc(1, 771); RenderSystem.depthMask(false); Gl.bind(0, mc.getMainRenderTarget().getDepthTextureId()); prog.use().m("uVP", Frame.vp).i("uDepth", 0); strip.flush(); RenderSystem.depthMask(true); RenderSystem.disableBlend();
    }
    private static void ribbon(Vec3 a, Vec3 b, double wa, double wb, float r, float g, float bl, float aa, float ab) {
        Vec3 d = b.subtract(a), s = d.cross(a); double n = s.length(); if (n < 1e-9) return; s = s.scale(1 / n); Vec3 a0 = a.subtract(s.scale(wa)), a1 = a.add(s.scale(wa)), b0 = b.subtract(s.scale(wb)), b1 = b.add(s.scale(wb));
        strip.v(a0.x, a0.y, a0.z, r, g, bl, aa, -1, 0); strip.v(a1.x, a1.y, a1.z, r, g, bl, aa, 1, 0); strip.v(b1.x, b1.y, b1.z, r, g, bl, ab, 1, 0); strip.v(a0.x, a0.y, a0.z, r, g, bl, aa, -1, 0); strip.v(b1.x, b1.y, b1.z, r, g, bl, ab, 1, 0); strip.v(b0.x, b0.y, b0.z, r, g, bl, ab, -1, 0);
    }
    private static void halo(Vec3 c, double s, float r, float g, float b, float a) {
        Vec3 f = c.normalize(), u = Math.abs(f.y) > .99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), x = f.cross(u).normalize().scale(s), y = x.cross(f).normalize().scale(s); double[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (double[] k : q) strip.v(c.x + x.x * k[0] + y.x * k[1], c.y + x.y * k[0] + y.y * k[1], c.z + x.z * k[0] + y.z * k[1], r, g, b, a, (float) k[0], (float) k[1]);
    }
    private static void seed(DriftingSeed e, double t, float dt) {
        Vec3 w = e.getPosition(Frame.pt).add(0, .2, 0), c = w.subtract(Frame.cam); if (c.length() > 90) return; float gro = Mth.clamp((e.tickCount + Frame.pt) / 25F, 0, 1);
        Frame.drawSeed(c, new Matrix4f().scale(.16F * gro).rotateY((float) t * .11F).rotateX((float) t * .07F), 1);
        Vec3[][] h = HAIR.computeIfAbsent(e.getId(), k -> { Vec3[][] a = new Vec3[STRANDS][NODES]; for (Vec3[] s : a) Arrays.fill(s, w); return a; });
        for (int i = 0; i < STRANDS; i++) { double an = i * Math.PI * 2 / STRANDS + t * .05; Vec3 root = w.add(Math.cos(an) * .07, .07, Math.sin(an) * .07); h[i][0] = root; double seg = .085 + .012 * i;
            for (int j = 1; j < NODES; j++) { double k = j / (double) NODES; Vec3 wind = new Vec3(Math.sin(t * .11 + i * 1.3 + j * .5) * .02, .012 + Math.sin(t * .09 + i) * .008, Math.cos(t * .13 + i * 2.1 + j * .4) * .02).add(new Vec3(Math.cos(an), .9, Math.sin(an)).scale(.016 * (1 - k))); Vec3 p = h[i][j].add(wind.scale(dt)); Vec3 d = p.subtract(h[i][j - 1]); double n = d.length(); h[i][j] = n < 1e-6 ? h[i][j - 1].add(0, seg, 0) : h[i][j - 1].add(d.scale(seg / Math.max(n, seg * .6))); if (n <= seg) h[i][j] = p; }
            for (int j = 0; j < NODES - 1; j++) { float a = gro * (1 - j / (float) (NODES - 1)), b = gro * (1 - (j + 1) / (float) (NODES - 1)); ribbon(h[i][j].subtract(Frame.cam), h[i][j + 1].subtract(Frame.cam), .018, .016, 1.9F, 1.2F, .45F, a, b); }
        }
        halo(c, .55 + .04 * Math.sin(t * .2), 1.5F, .86F, .30F, .55F * gro); halo(c, 1.9, 1.3F, .66F, .20F, .14F * gro);
    }
    private static void thread(GoldenThread e, double t, Seats.Seat act) {
        Vec3 b = e.position(), c = Frame.cam; double far = b.distanceTo(c); if (far > 260) return; double w = Math.max(.015, far * .0015); Vec3 p = null; float al = 0; int n = 60;
        for (int i = 0; i <= n; i++) { double k = i / (double) n, y = .9 + Math.pow(k, 1.7) * 190; Vec3 q = b.add(Math.sin(t * .031 + y * .07) * .10 * (1 + y * .05), y, Math.cos(t * .027 + y * .06) * .10 * (1 + y * .05)).subtract(c); float pulse = (float) (.72 + .28 * Math.pow(.5 + .5 * Math.sin(y * .35 - t * .22), 6)), a = (float) ((1 - k * k) * pulse); if (p != null) { ribbon(p, q, w * 4, w * 4, 1.5F, .80F, .22F, al * .16F, a * .16F); ribbon(p, q, w, w, 1.75F, 1.08F, .34F, al, a); } p = q; al = a; }
        Vec3 knot = b.add(Math.sin(t * .031) * .10, .9, Math.cos(t * .027) * .10).subtract(c); halo(knot, .30, 1.7F, 1.0F, .40F, .55F); halo(knot, 1.1, 1.3F, .75F, .30F, .10F);
        for (int i = 0; i < 7; i++) { Vec3 q = knot; for (int j = 0; j < 4; j++) { double an = i * .9 + j * .2 + Math.sin(t * .07 + i) * .2; Vec3 r = q.add(Math.cos(an) * .02 * j, -.085, Math.sin(an) * .02 * j); ribbon(q, r, .007, .006, 1.7F, 1.1F, .45F, .9F - j * .2F, .7F - j * .2F); q = r; } }
        Frame.drawSeed(knot, new Matrix4f().scale(.085F).rotateY((float) t * .06F), 1);
        if (act != null && act.birth > .9F && act.dist(Frame.cam) < 8) { Vec3 m = Law.shrink(act.pos, b).subtract(c); ribbon(m, m.add(0, 1.5, 0), .0022, .0022, 1.9F, 1.3F, .55F, .9F, 0F); halo(m, .02, 1.8F, 1.1F, .4F, .9F); }
    }
    private static void rain(Minecraft mc, Seats.Seat s, double t) {
        Random r = new Random(7); Vec3 c = s.pivot().subtract(Frame.cam); boolean snow = mc.level.getBiome(s.pos).value().getPrecipitationAt(s.pos) == Biome.Precipitation.SNOW; int n = (int) (330 * Sky.rain); double rad = s.mini.radius / Law.SCALE;
        for (int i = 0; i < n; i++) { double a = r.nextDouble() * 6.283, q = Math.sqrt(r.nextDouble()) * rad, sp = snow ? .006 : .032 + r.nextDouble() * .012, ph = r.nextDouble(); double y = .80 * (1 - ((ph + t * sp) % 1)); Vec3 p = c.add(Math.cos(a) * q + (snow ? Math.sin(t * .05 + i) * .02 : 0), y, Math.sin(a) * q); if (snow) halo(p, .0045, 1F, 1F, 1.1F, .9F); else ribbon(p, p.add(.003, .045, 0), .0011, .0008, .62F, .74F, .95F, .55F, .05F); }
    }
    /** 巨人手中的火。 */
    private static void second(Seats.Seat s) {
        Vec3 h = new Vec3(Frame.held.x, Frame.held.y, Frame.held.z).add(s.pos.getX() + .5, s.pos.getY(), s.pos.getZ() + .5), g = Law.expand(s.pos, h).subtract(Frame.cam); if (g.length() < 50) return; float a = Frame.held.w * Frame.reveal * (.25F + .75F * Sky.night); halo(g, 11, 2.6F, 2.0F, 1.1F, a); halo(g, 26, 1.9F, 1.15F, .46F, .75F * a); halo(g, 95, 1.5F, .72F, .26F, .26F * a); halo(g, 260, 1.1F, .46F, .18F, .11F * a);
    }
}
