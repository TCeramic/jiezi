package dev.jiezi.client;

import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.net.Net;
import dev.jiezi.world.DriftingSeed;
import dev.jiezi.world.GoldenThread;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** 导演：什么时候起雾、什么时候提醒你回头、哪一声从背后来。 */
public final class Director {
    private static boolean innocent, cued, sentTorch, turnedBack; private static int gaze, sinceCue; private static float quake, quakeT, target; static float dawn; private static final Map<String, Loop> LOOPS = new HashMap<>(); private static Seats.Seat seen;
    private Director() {}
    static void innocent(boolean b) { innocent = b; }
    /** 等不及先伸了手的人，也该早一点回头。 */
    static void hasten() { gaze = Math.max(gaze, 100); }
    static void clear() { innocent = cued = sentTorch = turnedBack = false; gaze = sinceCue = 0; quake = 0; dawn = 0; Frame.reveal = 0; LOOPS.clear(); seen = null; Beyond.clear(); Hand.clear(); }

    static void at(String n, Vec3 p, float vol, float pitch) { Minecraft mc = Minecraft.getInstance(); if (mc.level != null) mc.level.playLocalSound(p.x, p.y, p.z, Jiezi.sound(n), SoundSource.AMBIENT, vol, pitch, false); }
    static void flat(String n, float vol, float pitch) { Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(Jiezi.sound(n).getLocation(), SoundSource.AMBIENT, vol, pitch, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true)); }
    static void shake(float power, int ticks) { quake = Math.max(quake, power); quakeT = Math.max(quakeT, ticks); }
    static void travel(boolean in) { flat(in ? "travel_in" : "travel_out", 1F, 1F); }
    public static float[] sway(float pt) { if (quake < .003F) return null; Minecraft mc = Minecraft.getInstance(); double t = mc.level.getGameTime() + pt; float q = quake * quake * .9F + quake * .25F; return new float[]{(float) (Math.sin(t * 2.31) * .6 + Math.sin(t * 5.17) * .4) * q * 1.7F, (float) (Math.sin(t * 2.87 + 1) * .6 + Math.sin(t * 4.43) * .4) * q * 1.7F, (float) (Math.sin(t * 3.3 + 2) * q * .05F)}; }

    static void tick(Minecraft mc) {
        LocalPlayer me = mc.player; if (me == null || mc.level == null || mc.isPaused()) return; Seats.Seat s = Seats.active(); quake *= .86F;
        if (s != seen) { seen = s; gaze = 0; }
        Beyond.tick(mc, s); target = 0;
        if (s != null && s.alive()) {
            double d = Law.flat(s.pos, me.position()); Vec3 to = s.pivot().subtract(me.getEyePosition()); double facing = to.normalize().dot(me.getViewVector(1));
            if (innocent && !cued) {
                gaze = d < 4.2 && facing > .80 && s.birth > .98F ? gaze + 1 : Math.max(0, gaze - 1);
                if (gaze > 52 && (gaze > 260 || clear(mc, me, s))) { cued = true; sinceCue = 0; Beyond.lag = 74; Vec3 v = me.getViewVector(1); at("behind_you", me.getEyePosition().subtract(v.x * 5, -1, v.z * 5), 1.5F, 1F); }
            }
            if (!innocent || cued) target = (float) Mth.clamp((Law.RADIUS + 38 - d) / 34, 0, 1) * Mth.clamp((s.open - .55F) * 3, 0, 1);
            if (cued) {
                sinceCue++; if (sinceCue == 26) mc.gui.setOverlayMessage(Component.translatable("jiezi.turn"), false);
                if (!turnedBack && sinceCue > 20 && to.multiply(1, 0, 1).normalize().dot(me.getViewVector(1).multiply(1, 0, 1).normalize()) < -.55) { turnedBack = true; sinceCue = 1000; Hand.send(Net.Act.TURNED, s.pos, me.position(), 0); innocent = false; }
                if (turnedBack && sinceCue > 1070 && Beyond.lag > 30) Beyond.lag -= .18F; if (turnedBack && Beyond.lag <= 30) cued = false;
            }
        }
        if (!innocent && s != null && Beyond.lag > 30 && !cued) Beyond.lag = Math.max(30, Beyond.lag - .2F);
        Frame.reveal += Mth.clamp(target - Frame.reveal, -.02F, cued && !turnedBack ? .022F : .012F); if (Frame.reveal < .001F) Frame.reveal = 0;
        torch(mc, s); motes(mc, s); ambience(mc, me, s); if (quakeT > 0) quakeT--;
    }
    /** 身后望得见外面的那个人吗？望不见就再等等，免得回头只看到一面山。 */
    private static boolean clear(Minecraft mc, LocalPlayer me, Seats.Seat s) {
        Vec3 eye = me.getEyePosition();
        for (double h : new double[]{1.55, 1.2}) { Vec3 d = Law.expand(s.pos, me.position().add(0, h, 0)).subtract(eye).normalize(); if (mc.level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(d.scale(110)), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, me)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) return true; }
        return false;
    }
    /** 有人举着火靠近小世界：外面便升起第二颗太阳。 */
    private static void torch(Minecraft mc, Seats.Seat s) {
        float best = 0; if (s != null && s.alive()) for (AbstractClientPlayer p : mc.level.players()) {
            if (s.pivot().distanceTo(p.getEyePosition()) > 4.2) continue; float e = Math.max(glow(p.getMainHandItem()), glow(p.getOffhandItem())); if (e <= best) continue; best = e; float y = p.yBodyRot * Mth.DEG_TO_RAD; Vec3 h = p.getEyePosition().add(p.getViewVector(1).scale(.75)).add(-Mth.cos(y) * .34, -.30, -Mth.sin(y) * .34).subtract(s.pos.getX() + .5, s.pos.getY(), s.pos.getZ() + .5);
            Frame.held.x += (h.x - Frame.held.x) * .4F; Frame.held.y += (h.y - Frame.held.y) * .4F; Frame.held.z += (h.z - Frame.held.z) * .4F; if (p == mc.player && e > .7F && Sky.night > .6F && Frame.reveal > .3F && !sentTorch) { sentTorch = true; Hand.send(Net.Act.SUNRISE, s.pos, p.position(), 0); }
        }
        Frame.held.w += (best - Frame.held.w) * .10F; if (Frame.held.w < .004F) Frame.held.w = 0; float want = Frame.held.w * Frame.reveal * Sky.night; dawn += (want - dawn) * .028F; if (dawn < .002F) dawn = 0;
    }
    private static void motes(Minecraft mc, Seats.Seat s) {
        RandomSource r = mc.level.random;
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof GoldenThread g && g.tickCount == 3) at("thread", e.position().add(0, 1, 0), 1F, 1F);
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof DriftingSeed && r.nextInt(2) == 0) mc.level.addParticle(Jiezi.MOTE, e.getX() + (r.nextDouble() - .5) * .3, e.getY() + .2 + (r.nextDouble() - .5) * .3, e.getZ() + (r.nextDouble() - .5) * .3, 0, .002, 0);
        if (s == null || s.dist(mc.player.position()) > 40) return; float g = s.grow < 1 ? 1F : Math.max(0, s.open * .16F + (s.birth > 0 && s.birth < 1 ? .8F : 0)); int n = (int) g * 3 + (r.nextFloat() < g % 1 ? 1 : 0);
        for (int i = 0; i < n; i++) { double a = r.nextDouble() * 6.283, q = .3 + r.nextDouble() * 1.5; mc.level.addParticle(Jiezi.MOTE, s.pos.getX() + .5 + Math.cos(a) * q, s.pos.getY() + .3 + r.nextDouble() * .7, s.pos.getZ() + .5 + Math.sin(a) * q, (r.nextDouble() - .5) * .01, .006 + r.nextDouble() * .014, (r.nextDouble() - .5) * .01); }
    }
    private static float glow(ItemStack i) { return i.getItem() instanceof BlockItem b ? b.getBlock().defaultBlockState().getLightEmission() / 15F : i.is(net.minecraft.world.item.Items.LAVA_BUCKET) || i.is(net.minecraft.world.item.Items.BLAZE_ROD) ? .9F : 0; }
    public static float dawn() { return dawn; }

    static void thud(Minecraft mc, Net.Thud t) {
        double d = t.at().distanceTo(mc.player.getEyePosition()); shake((float) (t.power() * 1.25 * Math.exp(-d / 55)), 24); RandomSource r = mc.level.random; int n = 190;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + r.nextDouble() * .05, q = 1.5 + r.nextDouble() * 2.5, x = t.at().x + Math.cos(a) * q, z = t.at().z + Math.sin(a) * q; int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)); double v = .22 + r.nextDouble() * .75 * t.radius() / 8;
            mc.level.addParticle(Jiezi.DUST, true, x, y + .2, z, Math.cos(a) * v, .03 + r.nextDouble() * r.nextDouble() * .42, Math.sin(a) * v);
            BlockState b = mc.level.getBlockState(net.minecraft.core.BlockPos.containing(x, y - .5, z)); if (!b.isAir() && b.getFluidState().isEmpty()) mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, b), true, x, y + .3, z, Math.cos(a) * v * 6, 2 + r.nextDouble() * 5, Math.sin(a) * v * 6); else if (!b.getFluidState().isEmpty()) mc.level.addParticle(ParticleTypes.SPLASH, true, x, y + .2, z, Math.cos(a) * v, .6, Math.sin(a) * v);
        }
    }

    // ------------------------------------------------------------ 环境声
    private static final class Loop extends AbstractTickableSoundInstance {
        private final Supplier<Vec3> where; private final DoubleSupplier vol; private final BooleanSupplier alive; private float v;
        Loop(String n, Supplier<Vec3> w, DoubleSupplier vol, BooleanSupplier a, boolean near) { super(Jiezi.sound(n), SoundSource.AMBIENT, RandomSource.create()); where = w; this.vol = vol; alive = a; looping = true; delay = 0; volume = .001F; attenuation = near ? Attenuation.LINEAR : Attenuation.NONE; relative = !near; move(); }
        private void move() { Vec3 p = where.get(); if (p != null && !relative) { x = p.x; y = p.y; z = p.z; } }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() { boolean a = alive.getAsBoolean(); float t = a ? (float) vol.getAsDouble() : 0; v += (t - v) * .07F; volume = Math.max(.001F, v); if (a) move(); if (!a && v < .004F) stop(); }
    }
    private static void loop(Minecraft mc, String n, Supplier<Vec3> w, DoubleSupplier vol, BooleanSupplier alive, boolean near) { Loop l = LOOPS.get(n); if (l != null && !l.isStopped() && mc.getSoundManager().isActive(l)) return; if (!alive.getAsBoolean()) return; l = new Loop(n, w, vol, alive, near); LOOPS.put(n, l); mc.getSoundManager().play(l); }
    private static void ambience(Minecraft mc, LocalPlayer me, Seats.Seat s) {
        if (mc.level.getGameTime() % 10 != 0) return;
        if (s != null) {
            loop(mc, "lotus_loop", s::pivot, () -> .25 + .65 * s.open, () -> Seats.active() == s && s.dist(me.position()) < 30 && !Travel.active(), true);
            loop(mc, "mini_air", s::pivot, () -> s.birth * Mth.clamp(1.5 - s.dist(me.getEyePosition()) / 3.4, 0, 1), () -> Seats.active() == s && s.dist(me.position()) < 8, true);
            loop(mc, "giant_air", () -> null, () -> Frame.reveal * .55, () -> Frame.reveal > .02F, false);
        }
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof DriftingSeed d) { loop(mc, "seed_drift", d::position, () -> 1.0, () -> !d.isRemoved(), true); break; }
    }
}
