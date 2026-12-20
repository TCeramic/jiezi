package dev.jiezi.client;

import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.world.SeatBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.*;

/** 客户端眼里的每一座莲台：开合、俯身、生长，以及其中那枚小世界的生灭。 */
public final class Seats {
    public static final int PETALS = 10, BONES = 6;
    private static final float[] CLOSED = {70, 96, 118, 138, 154, 164}, OPEN = {62, 55, 44, 31, 21, 35}, BOW = {26, 0, -14, -10, 4, 22};
    private static final float LEN = 2.10F / BONES, RIM_R = 1.36F, RIM_Y = 0.43F;

    public static final class Seat {
        public final BlockPos pos; public SeatBlockEntity be;
        public float open, openO, grow = 1, birth, birthO; boolean wantOpen; final float[] bow = new float[PETALS], bowO = new float[PETALS], bowV = new float[PETALS]; private float openV;
        public Mini mini; final Matrix4f[][] bones = new Matrix4f[PETALS][BONES]; final Matrix4f[] roots = new Matrix4f[PETALS]; final Matrix4f body = new Matrix4f(), hoop = new Matrix4f(), bead = new Matrix4f(); float sweep = 1, core;
        Seat(SeatBlockEntity b) { pos = b.getBlockPos(); be = b; for (int i = 0; i < PETALS; i++) { roots[i] = new Matrix4f(); for (int j = 0; j < BONES; j++) bones[i][j] = new Matrix4f(); } }
        public Vec3 pivot() { return Law.pivot(pos); }
        public double dist(Vec3 p) { return pivot().distanceTo(p); }
        public boolean alive() { return open > 0.6F && birth > 0.6F && grow >= 1; }
    }
    private static final Map<BlockPos, Seat> ALL = new LinkedHashMap<>();
    private static Seat active; private static ClientLevel world;
    private Seats() {}
    public static Collection<Seat> all() { return ALL.values(); }
    public static Seat active() { return active; }
    static void add(SeatBlockEntity b) { Seat s = ALL.get(b.getBlockPos()); if (s == null) ALL.put(b.getBlockPos(), new Seat(b)); else s.be = b; }
    static void remove(SeatBlockEntity b) { Seat s = ALL.get(b.getBlockPos()); if (s != null && s.be == b) { ALL.remove(b.getBlockPos()); drop(s); } }
    private static void drop(Seat s) { if (s.mini != null) { Mini m = s.mini; s.mini = null; Minecraft.getInstance().execute(m::close); } if (active == s) active = null; }
    public static void blockChanged(BlockPos p) { if (active != null && active.mini != null) active.mini.touchBlock(p); }
    public static void lightChanged(int cx, int cz) { if (active != null && active.mini != null) active.mini.touchLight(cx, cz); }
    static void clear() { for (Seat s : List.copyOf(ALL.values())) drop(s); ALL.clear(); active = null; world = null; }

    static void tick(Minecraft mc) {
        if (mc.level != world) { for (Seat s : List.copyOf(ALL.values())) if (s.be.getLevel() != mc.level) { drop(s); ALL.remove(s.pos); } world = mc.level; }
        LocalPlayer me = mc.player; if (me == null || mc.level == null) return;
        Seat best = null; double bd = 46; Vec3 eye = me.position();
        for (Seat s : ALL.values()) { double d = s.dist(eye) - (s == active ? 4 : 0); if (d < bd) { bd = d; best = s; } }
        if (best == null && active != null && active.dist(eye) < Law.RADIUS + 30 && ALL.containsValue(active)) best = active;
        if (Travel.active() && active != null) best = active;
        if (best != active) { if (active != null) drop(active); active = best; }
        if (active != null && active.mini == null) active.mini = new Mini(mc.level, active.pos);
        for (Seat s : ALL.values()) step(mc, s);
    }
    private static void step(Minecraft mc, Seat s) {
        long now = mc.level.getGameTime(); s.grow = s.be.growth(now, 0); s.openO = s.open; s.birthO = s.birth; float near = 99; Vec3 p = s.pivot(); float[] want = new float[PETALS];
        for (AbstractClientPlayer q : mc.level.players()) {
            if (q.isSpectator() && q != mc.player) continue; double dx = q.getX() - p.x, dz = q.getZ() - p.z; float d = (float) Math.hypot(dx, dz); if (Math.abs(q.getY() - p.y) < 12) near = Math.min(near, d);
            float k = Mth.clamp((4.7F - d) / 1.5F, 0, 1); if (k <= 0 || Math.abs(q.getY() - s.pos.getY()) > 2.5) continue; double a = Math.atan2(dz, dx);
            for (int i = 0; i < PETALS; i++) { double f = Math.abs(Mth.wrapDegrees((angle(i) - a) * Mth.RAD_TO_DEG)); want[i] = Math.max(want[i], k * (float) Mth.smoothstep(Mth.clamp((62 - f) / 34, 0, 1))); }
        }
        boolean w = s.grow > 0.80F && (near < (s.wantOpen ? 20 : 15) || (Travel.active() && s == active) || (s == active && near < Law.RADIUS + 8 && s.wantOpen));
        if (w != s.wantOpen) { s.wantOpen = w; if (near < 40) Director.at(w ? "bloom" : "fold", p, w ? 1.4F : 1F, 1F); }
        s.openV += ((w ? 1 : 0) - s.open) * 0.012F; s.openV *= 0.86F; s.open = Mth.clamp(s.open + s.openV, 0, 1.06F);
        for (int i = 0; i < PETALS; i++) { s.bowO[i] = s.bow[i]; s.bowV[i] += (want[i] - s.bow[i]) * 0.055F; s.bowV[i] *= 0.74F; s.bow[i] += s.bowV[i]; }
        boolean live = s == active && s.mini != null && s.open > 0.5F && s.wantOpen && (s.mini.mostlyReady() || s.birth > 0.02F);
        s.birth = Mth.clamp(s.birth + (live ? 1 / 78F : -1 / 26F), 0, 1);
    }
    static double angle(int i) { return (i + 0.5) * 2 * Math.PI / PETALS; }
    private static float ease(float a, float b, float x) { x = Mth.clamp((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x); }

    /** 求这一帧的姿态：骨骼链在各自的径向平面里逐节展开，根先动，梢后到。 */
    static void pose(Seat s, float pt, float time) {
        float g = s.be.growth(s.be.getLevel().getGameTime(), pt), rise = ease(0F, .42F, g), bud = ease(.30F, .74F, g), o = Mth.lerp(pt, s.openO, s.open), sc = .22F + .78F * rise;
        float over = (float) Math.sin(rise * Math.PI) * .06F;
        s.body.identity().translate(0, -.52F * (1 - rise) + over, 0).rotateY((1 - rise) * 2.6F).scale(sc, Math.max(.02F, rise), sc);
        s.sweep = ease(.50F, .96F, g); s.core = .20F * ease(.05F, .3F, g) * (1.35F - .55F * Mth.clamp(o, 0, 1)) * (1 + .10F * Mth.sin(time * 1.1F));
        float ang = (float) (s.be.getLevel().getTimeOfDay(pt) * 2 * Math.PI); s.hoop.identity().translate(0, .72F, 0).scale(.6F + .4F * ease(.5F, .8F, g));
        s.bead.identity().translate(-Mth.sin(ang) * 1.80F, .72F + Mth.cos(ang) * 1.80F, 0).scale(ease(.90F, 1F, g));
        for (int i = 0; i < PETALS; i++) {
            float a = (float) angle(i), b = Mth.lerp(pt, s.bowO[i], s.bow[i]), px = 0, py = 0, ps = Math.max(.001F, bud);
            s.roots[i].identity().mul(s.body).translate(Mth.cos(a) * RIM_R, RIM_Y, Mth.sin(a) * RIM_R).rotateY(-a).scale(ps * (.85F + .15F * rise));
            float spiral = i % 2 == 0 ? 0 : .05F;
            for (int j = 0; j < BONES; j++) {
                float oj = ease(0, 1, o * 1.42F - j * .075F - spiral), th = Mth.lerp(b * Math.min(1, o), Mth.lerp(oj, CLOSED[j], OPEN[j]), BOW[j]);
                th += (Mth.sin(time * .83F + i * 1.9F - j * .55F) * 1.1F + Mth.sin(time * .37F + i * 3.1F) * .8F) * (.35F + j * .34F) * Math.min(1, o) + s.openV * 160 * (j - 2) * .4F;
                float r = th * Mth.DEG_TO_RAD, tw = Mth.sin(time * .61F + i * 2.3F - j * .4F) * .016F * j * Math.min(1, o);
                s.bones[i][j].identity().translate(px, py, i % 2 == 0 ? 0 : .0F).rotateZ(r).rotateX(tw).translate(-j * LEN, i % 2 == 0 ? .012F : -.012F, 0);
                px += Mth.cos(r) * LEN; py += Mth.sin(r) * LEN;
            }
        }
    }
}
