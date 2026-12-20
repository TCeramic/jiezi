package dev.jiezi.client;

import dev.jiezi.Law;
import dev.jiezi.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** 入芥子与出芥子。两端是同一个世界，所以中间没有接缝，只有一层薄云。 */
public final class Travel {
    private static final double REST = 26;
    private static boolean on, in; private static BlockPos seat; private static Vec3 dest, from, approach; private static float yaw, yaw0, pitch0, toward; private static long start; private static boolean armed;
    private Travel() {}
    public static boolean active() { return on; }
    static void begin(Minecraft mc, Net.Travel t) {
        Camera c = mc.gameRenderer.getMainCamera(); in = t.in(); seat = t.seat(); dest = t.dest(); yaw = t.yaw(); from = c.getPosition(); yaw0 = c.getYRot(); pitch0 = c.getXRot(); start = mc.level.getGameTime(); on = true; armed = false;
        Vec3 d; if (in) d = from.subtract(Law.shrink(seat, eye(dest))); else { float r = yaw0 * Mth.DEG_TO_RAD; d = new Vec3(Mth.sin(r), 0, -Mth.cos(r)); }
        Vec3 f = new Vec3(d.x, 0, d.z); f = f.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : f.normalize(); approach = f.scale(.52).add(0, .854, 0); toward = (float) Math.toDegrees(Math.atan2(f.x, -f.z)); Director.travel(in);
    }
    private static Vec3 eye(Vec3 foot) { return foot.add(0, 1.62, 0); }
    static boolean inward() { return in; }
    static void clear() { on = false; }
    static int length() { return in ? Law.TRAVEL_IN : Law.TRAVEL_OUT; }
    static void tick(Minecraft mc) {
        if (!on) return; LocalPlayer p = mc.player; if (p == null || mc.level == null) { on = false; return; }
        long t = mc.level.getGameTime() - start; if (t >= length() || t < 0) { on = false; p.setYRot(yaw); p.yRotO = yaw; p.setXRot(in ? 4 : 24); p.xRotO = p.getXRot(); p.setYHeadRot(yaw); p.yBodyRot = yaw; }
    }
    private static double ss(double a, double b, double x) { x = Mth.clamp((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x); }
    /** 薄云的浓度。 */
    static float mist(float pt) { if (!on) return 0; double t = Minecraft.getInstance().level.getGameTime() - start + pt, s = in ? Law.SWAP_IN : Law.SWAP_OUT; return (float) (ss(s - 15, s - 2, t) * (1 - ss(s + 5, s + 24, t))); }
    static float progress(float pt) { return on ? (float) ((Minecraft.getInstance().level.getGameTime() - start + pt) / length()) : 0; }

    /** 由相机混入调用：整段旅程里镜头都听这里的。 */
    public static void camera(Camera c, float pt) {
        Minecraft mc = Minecraft.getInstance(); if (!on || mc.level == null) return; double t = mc.level.getGameTime() - start + pt; Vec3 pos; double pitch, y;
        if (in) {
            double s = Law.SWAP_IN; Vec3 small = Law.shrink(seat, eye(dest)), d0 = from.subtract(small); double l0 = d0.length();
            if (t < s) { double k = t / s, e = k * k * (1.9 - .9 * k); Vec3 dir = d0.scale(1 / l0).lerp(approach, ss(.15, 1, k)).normalize(); double len = Math.exp(Mth.lerp(e, Math.log(l0), Math.log(REST / Law.SCALE))); pos = small.add(dir.scale(len)); double want = Math.toDegrees(Math.asin(Mth.clamp(dir.y, -1, 1))); pitch = Mth.lerp(ss(0, .30, k), pitch0, want); y = yaw0 + Mth.wrapDegrees(toward - yaw0) * ss(0, .30, k); }
            else { double k = (t - s) / (Law.TRAVEL_IN - s), q = Math.pow(1 - k, 2.3); pos = eye(dest).add(approach.scale(REST * q)); pitch = Mth.lerp(ss(.42, 1, k), Math.toDegrees(Math.asin(approach.y)), 4); y = toward + Mth.wrapDegrees(yaw - toward) * ss(.2, 1, k); }
        } else {
            double s = Law.SWAP_OUT;
            if (t < s) { double k = t / s, q = k * k * (1.55 - .55 * k); pos = from.add(approach.scale(REST * q)); pitch = Mth.lerp(ss(.05, .75, k), pitch0, Math.toDegrees(Math.asin(approach.y))); y = yaw0; }
            else { double k = (t - s) / (Law.TRAVEL_OUT - s), e = 1 - Math.pow(1 - k, 2.2); Vec3 small = Law.shrink(seat, from), end = eye(dest).subtract(small); double l1 = end.length(); Vec3 dir = approach.lerp(end.scale(1 / l1), ss(0, .9, k)).normalize(); pos = small.add(dir.scale(Math.exp(Mth.lerp(e, Math.log(REST / Law.SCALE), Math.log(l1)))));
                Vec3 look = small.lerp(Law.pivot(seat), ss(.3, 1, k)).subtract(pos); double ly = Math.toDegrees(Math.atan2(-look.x, look.z)), lp = Math.toDegrees(-Math.atan2(look.y, Math.hypot(look.x, look.z))); double a = ss(0, .45, k), b = ss(.6, 1, k); y = yaw0 + Mth.wrapDegrees(ly - yaw0) * a; y += Mth.wrapDegrees(yaw - y) * b; pitch = Mth.lerp(b, Mth.lerp(a, Math.toDegrees(Math.asin(approach.y)), lp), 24); }
        }
        c.setPosition(pos.x, pos.y, pos.z); c.setRotation((float) y, (float) pitch); c.detached = mc.player != null && mc.player.getEyePosition(pt).distanceTo(pos) > 1.6;
    }
}
