package dev.jiezi.client;

import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.net.Net;
import dev.jiezi.world.DriftingSeed;
import dev.jiezi.world.GoldenThread;
import dev.jiezi.world.SeatBlockEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 你的手与小世界之间的一切来往。 */
public final class Hand {
    record Pick(Vec3 at, Entity who, int offering) {}
    static Pick pick; private static Entity holding; private static int cool; private static float ring; private static boolean latched;
    private Hand() {}

    static void tick(Minecraft mc) {
        if (cool > 0) cool--; if (!mc.options.keyUse.isDown()) latched = false; Seats.Seat s = Seats.active(); LocalPlayer p = mc.player; pick = null;
        if (p == null || s == null || !s.alive() || s.mini == null || p.isSpectator() || Travel.active() || mc.screen != null) { if (holding != null) drop(s); ring(null); return; }
        pick = look(mc, p, s); ring(pick);
        if (holding != null) {
            if (!holding.isAlive() || !mc.options.keyUse.isDown()) { drop(s); return; }
            if (pick != null) { int g = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(pick.at.x), Mth.floor(pick.at.z)); send(Net.Act.CARRY, s.pos, new Vec3(pick.at.x, Math.max(g, pick.at.y) + 11, pick.at.z), holding.getId()); } else send(Net.Act.CARRY, s.pos, holding.position(), holding.getId());
        }
    }
    private static void ring(Pick p) { ring += ((p == null ? 0 : 1) - ring) * .3F; if (p != null) { Seats.Seat s = Seats.active(); Frame.hit.set((float) (p.at.x - s.pos.getX() - .5), (float) (p.at.y - s.pos.getY()), (float) (p.at.z - s.pos.getZ() - .5), 0); } Frame.hit.w = ring < .02F ? 0 : ring * .55F; }
    private static void drop(Seats.Seat s) { Entity h = holding; holding = null; if (s != null && h != null) send(Net.Act.DROP, s.pos, h.position(), h.getId()); }

    private static Pick look(Minecraft mc, LocalPlayer p, Seats.Seat s) {
        Vec3 o = p.getEyePosition(), d = p.getViewVector(1), c = s.pivot(); if (o.distanceTo(c) > 5.2) return null; double r = s.mini.radius;
        Vec3 O = Law.expand(s.pos, o).subtract(c); double a = d.x * d.x + d.z * d.z, b = O.x * d.x + O.z * d.z, q = O.x * O.x + O.z * O.z - r * r, di = b * b - a * q; if (di <= 0 || a < 1e-6) { if (q > 0) return null; }
        double t0 = a < 1e-6 ? 0 : (-b - Math.sqrt(Math.max(0, di))) / a, t1 = a < 1e-6 ? 400 : (-b + Math.sqrt(Math.max(0, di))) / a; t0 = Math.max(0, t0); if (t1 < t0) return null;
        double top = 190; if (O.y + d.y * t0 > top) { if (d.y >= 0) return null; t0 = Math.max(t0, (top - O.y) / d.y); } if (d.y < 0) t1 = Math.min(t1, (-44 - O.y) / d.y); if (t1 <= t0) return null;
        Vec3 A = O.add(c).add(d.scale(t0)), B = O.add(c).add(d.scale(t1)); BlockHitResult h = mc.level.clip(new ClipContext(A, B, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, p)); boolean solid = h.getType() == HitResult.Type.BLOCK; Vec3 at = solid ? h.getLocation() : B; double best = at.distanceTo(A);
        // 真实世界里有东西挡在前面，就不算碰到小世界
        double real = Law.shrink(s.pos, at).distanceTo(o); if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS && !ours(mc, mc.hitResult, s.pos) && mc.hitResult.getLocation().distanceTo(o) < real - .05) return null;
        Entity who = null; for (Entity e : mc.level.getEntities(p, new AABB(A, B).inflate(2), x -> (x instanceof LivingEntity || x instanceof ItemEntity) && !(x instanceof Player) && !(x instanceof DriftingSeed) && !(x instanceof GoldenThread) && x.isAlive())) { if (Law.flat(s.pos, e.position()) > r) continue; var hit = e.getBoundingBox().inflate(.9).clip(A, B); if (hit.isPresent()) { double q2 = hit.get().distanceTo(A) - 2.5; if (q2 < best) { best = q2; who = e; } } }
        int off = -1; List<SeatBlockEntity.Offering> l = s.be.offerings(); double od = .17; for (int i = 0; i < l.size(); i++) { Vec3 m = Law.shrink(s.pos, l.get(i).at()).add(0, .10, 0).subtract(o); double k = m.dot(d); double dd = m.subtract(d.scale(k)).length(); if (k > 0 && dd < od) { od = dd; off = i; } }
        if (!solid && who == null && off < 0) return null; return new Pick(who != null && holding == null ? who.position() : at, who, off);
    }
    private static boolean ours(Minecraft mc, HitResult h, BlockPos seat) { if (!(h instanceof BlockHitResult b)) return false; BlockPos p = b.getBlockPos(); return Math.abs(p.getX() - seat.getX()) <= 1 && Math.abs(p.getZ() - seat.getZ()) <= 1 && p.getY() == seat.getY() && (mc.level.getBlockState(p).is(Jiezi.SEAT) || mc.level.getBlockState(p).is(Jiezi.PART)); }

    /** 右键。返回 true 表示这一下归小世界。 */
    public static boolean use(Minecraft mc) {
        if (Travel.active() || holding != null) return true; if (pick == null) return latched; if (cool > 0 || latched) return true; cool = 6; latched = true; Director.hasten(); Seats.Seat s = Seats.active(); LocalPlayer p = mc.player; ItemStack h = p.getMainHandItem();
        if (p.isShiftKeyDown()) { send(Net.Act.ENTER, s.pos, pick.at, 0); cool = 20; return true; }
        if (pick.who != null) { holding = pick.who; send(Net.Act.GRAB, s.pos, pick.who.position(), pick.who.getId()); return true; }
        if (pick.offering >= 0 && h.isEmpty()) { send(Net.Act.TAKE, s.pos, pick.at, pick.offering); return true; }
        if (h.isEmpty()) { send(Net.Act.POKE, s.pos, pick.at, 0); cool = 14; return true; }
        if (h.is(Jiezi.SEED) || s.be.offerings().size() >= SeatBlockEntity.MAX_OFFERINGS && !h.is(net.minecraft.world.item.Items.WATER_BUCKET)) return true;
        Vec3 ground = new Vec3(pick.at.x, Math.max(pick.at.y, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(pick.at.x), Mth.floor(pick.at.z))), pick.at.z); send(Net.Act.GIVE, s.pos, ground, 0); return true;
    }
    public static boolean attack() { if (Travel.active()) return true; if (pick == null) return false; if (cool <= 0) { cool = 14; Director.hasten(); send(Net.Act.POKE, Seats.active().pos, pick.at, 0); } return true; }
    public static boolean reaching() { return Travel.active() || pick != null; }
    public static boolean busy() { Minecraft mc = Minecraft.getInstance(); return Travel.active() || mc.player != null && mc.level != null && Beyond.reaching(mc.player.getId()); }
    static void send(byte k, BlockPos seat, Vec3 at, int ref) { if (ClientPlayNetworking.canSend(Net.Act.TYPE)) ClientPlayNetworking.send(new Net.Act(k, seat, at, ref)); }
    static void clear() { holding = null; pick = null; latched = false; }
}
