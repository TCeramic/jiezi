package dev.jiezi.world;

import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.net.Net;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** 服务器一侧：邂逅、触碰、提携、降雨、出入。 */
public final class Deeds {
    private record Impact(ServerLevel level, Vec3 at, long when) {}
    private static final class Carried { Entity e; Vec3 at; BlockPos seat; long seen; }
    private static final class Trip { boolean in; BlockPos seat; Vec3 dest; float yaw; int t; ServerLevel level; }
    private static final List<Impact> impacts = new ArrayList<>();
    private static final Map<UUID, Carried> carried = new HashMap<>();
    private static final Map<UUID, Trip> trips = new HashMap<>();
    private static final Map<UUID, Integer> waiting = new HashMap<>();
    private static final Map<UUID, DriftingSeed> seeds = new HashMap<>();
    private static final Map<UUID, Long> lastPoke = new HashMap<>(), softLanding = new HashMap<>();
    private Deeds() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Deeds::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { impacts.clear(); carried.clear(); trips.clear(); waiting.clear(); seeds.clear(); lastPoke.clear(); softLanding.clear(); });
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> ServerPlayNetworking.send(h.player, new Net.Innocent(!h.player.getAttachedOrElse(Jiezi.TURNED, false))));
        ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> { UUID u = h.player.getUUID(); release(u); trips.remove(u); waiting.remove(u); });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (trips.containsKey(e.getUUID())) return false;
            Long until = softLanding.get(e.getUUID());
            return until == null || !src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || e.level().getGameTime() > until;
        });
    }
    public static void award(ServerPlayer p, String name) {
        AdvancementHolder a = p.server.getAdvancements().get(Jiezi.id(name));
        if (a != null) p.getAdvancements().award(a, "done");
    }
    private static void broadcast(ServerLevel l, Vec3 at, CustomPacketPayload m) { for (ServerPlayer q : PlayerLookup.around(l, at, 200)) ServerPlayNetworking.send(q, m); }

    // ---------------------------------------------------------------- 每一拍
    private static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) welcome(p);
        for (Iterator<Impact> it = impacts.iterator(); it.hasNext(); ) { Impact i = it.next(); if (i.level.getGameTime() >= i.when) { it.remove(); thud(i.level, i.at, 8, 1.0, "finger_impact"); } }
        for (UUID u : List.copyOf(carried.keySet())) carry(s, u);
        for (Iterator<Map.Entry<UUID, Trip>> it = trips.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next(); ServerPlayer p = s.getPlayerList().getPlayer(en.getKey()); Trip t = en.getValue();
            if (p == null || p.level() != t.level || p.isDeadOrDying()) { it.remove(); continue; }
            t.t++; p.fallDistance = 0;
            if (t.t == (t.in ? Law.SWAP_IN : Law.SWAP_OUT)) { p.stopRiding(); p.teleportTo(t.level, t.dest.x, t.dest.y, t.dest.z, t.yaw, t.in ? 4F : 24F); p.setDeltaMovement(Vec3.ZERO); }
            if (t.t >= (t.in ? Law.TRAVEL_IN : Law.TRAVEL_OUT)) {
                it.remove();
                if (t.in) {
                    GoldenThread g = new GoldenThread(Jiezi.GOLDEN_THREAD, t.level); Vec3 f = Vec3.directionFromRotation(0, t.yaw);
                    Vec3 q = t.dest.add(f.scale(2.3)); int gy = t.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(q.x), Mth.floor(q.z));
                    g.setPos(q.x, Math.abs(gy - t.dest.y) < 4 ? gy : t.dest.y, q.z); g.bind(t.seat); t.level.addFreshEntity(g); award(p, "enter");
                } else award(p, "return");
            }
        }
        if (!softLanding.isEmpty() && s.getTickCount() % 200 == 0) { long now = s.overworld().getGameTime(); softLanding.values().removeIf(v -> v + 400 < now); }
    }

    private static void welcome(ServerPlayer p) {
        if (p.getAttachedOrElse(Jiezi.MET, false) || p.isSpectator() || p.isDeadOrDying()) return;
        UUID u = p.getUUID(); DriftingSeed d = seeds.get(u);
        if (d != null && !d.isRemoved()) return;
        ServerLevel l = p.serverLevel();
        if (l.dimension() != Level.OVERWORLD || p.isPassenger() || !l.canSeeSky(p.blockPosition().above())) { waiting.computeIfPresent(u, (k, v) -> Math.max(0, v - 1)); return; }
        if (waiting.merge(u, 1, Integer::sum) < 130) return;
        waiting.put(u, 60);
        BlockPos site = findSite(l, p, 18, 56); if (site == null) return;
        DriftingSeed e = new DriftingSeed(Jiezi.DRIFTING_SEED, l); Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        e.setPos(p.getEyePosition().add(f.scale(9)).add(new Vec3(-f.z, 0, f.x).scale(6)).add(0, 4, 0)); e.invite(p, site); l.addFreshEntity(e); seeds.put(u, e);
    }

    /** 选一处平坦、开阔、看得见地平线的地方。 */
    static BlockPos findSite(ServerLevel l, ServerPlayer p, int rMin, int rMax) {
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot()); BlockPos best = null; double bs = Double.MAX_VALUE; int px = p.getBlockX(), pz = p.getBlockZ();
        for (int dx = -rMax; dx <= rMax; dx += 2) for (int dz = -rMax; dz <= rMax; dz += 2) {
            double r = Math.hypot(dx, dz); if (r < rMin || r > rMax) continue;
            int x = px + dx, z = pz + dz; if (!l.hasChunkAt(new BlockPos(x - 4, 64, z - 4)) || !l.hasChunkAt(new BlockPos(x + 4, 64, z + 4))) continue;
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); double score = 0;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) score += 7 * Math.abs(l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + a, z + b) - y);
            for (int a = -3; a <= 3; a += 3) for (int b = -3; b <= 3; b += 3) { score += 2.2 * Math.abs(l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + a, z + b) - y); if (l.getHeight(Heightmap.Types.MOTION_BLOCKING, x + a, z + b) > y + 1) score += 9; if (!l.getFluidState(new BlockPos(x + a, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x + a, z + b) - 1, z + b)).isEmpty()) score += 5; }
            if (score > bs) continue;
            // 天际线：外面的人站在你背后，那一侧的天空必须敞着
            for (int k = 0; k < 16; k++) {
                double an = k * Math.PI / 8, cx = Math.cos(an), cz = Math.sin(an), worst = 0, back = -(cx * dx + cz * dz) / r;
                for (int rr : new int[]{6, 12, 20, 30, 44, 62}) { int hx = x + (int) (cx * rr), hz = z + (int) (cz * rr); if (l.hasChunkAt(new BlockPos(hx, 64, hz))) worst = Math.max(worst, Math.toDegrees(Math.atan2(l.getHeight(Heightmap.Types.MOTION_BLOCKING, hx, hz) - y - 1.6, rr))); }
                score += Math.max(0, worst - 8) * (back > .6 ? .55 : .16);
            }
            BlockState g = l.getBlockState(new BlockPos(x, y - 1, z)); if (!g.getFluidState().isEmpty()) score += 14; if (g.is(BlockTags.LOGS)) score += 30; if (g.is(Blocks.LAVA)) score += 1000;
            score += Math.abs(r - rMin) * 0.16 + Math.abs(y - p.getY()) * 0.7 - (dx * look.x + dz * look.z) / r * 2.5;
            if (score < bs) { bs = score; best = new BlockPos(x, y, z); }
        }
        return best;
    }
    /** 让出一小块地方：只动草木与雪，缺的一角补上同样的土。 */
    static void prepare(ServerLevel l, BlockPos s) {
        BlockState ground = l.getBlockState(s.below()); boolean solid = ground.isCollisionShapeFullBlock(l, s.below());
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 5; y++) {
            BlockPos q = s.offset(x, y, z); BlockState b = l.getBlockState(q); boolean core = Math.abs(x) <= 1 && Math.abs(z) <= 1;
            if (b.isAir()) continue;
            if (b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS) || (b.canBeReplaced() && b.getFluidState().isEmpty()) || b.is(BlockTags.FLOWERS) || (core && (b.is(BlockTags.DIRT) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD)))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        }
        if (solid) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { BlockPos q = s.offset(x, -1, z); if (l.getBlockState(q).canBeReplaced()) l.setBlock(q, ground, 3); }
    }

    // ---------------------------------------------------------------- 小世界上的动作
    public static void act(ServerPlayer p, Net.Act a) {
        ServerLevel l = p.serverLevel(); BlockPos seat = a.seat(); UUID u = p.getUUID();
        if (p.isSpectator() || trips.containsKey(u) || !l.isLoaded(seat) || !l.getBlockState(seat).is(Jiezi.SEAT) || p.distanceToSqr(Vec3.atCenterOf(seat)) > 64 || !(l.getBlockEntity(seat) instanceof SeatBlockEntity be)) { if (a.kind() == Net.Act.DROP) release(u); return; }
        Vec3 at = a.at(); if (!Double.isFinite(at.x + at.y + at.z) || Law.flat(seat, at) > Law.RADIUS + 6 || Math.abs(at.y - seat.getY()) > 400) return;
        long now = l.getGameTime(); Vec3 c = Law.pivot(seat);
        switch (a.kind()) {
            case Net.Act.POKE -> {
                if (now - lastPoke.getOrDefault(u, -99L) < 12) return; lastPoke.put(u, now);
                broadcast(l, c, new Net.Reach(Net.Act.POKE, seat, p.getId(), at, 0)); impacts.add(new Impact(l, at, now + Law.POKE_DELAY)); award(p, "poke");
            }
            case Net.Act.GRAB -> {
                Entity e = l.getEntity(a.ref()); if (e == null || !portable(e) || Law.flat(seat, e.position()) > Law.RADIUS + 4 || carried.containsKey(u)) return;
                for (Carried o : carried.values()) if (o.e == e) return;
                e.stopRiding(); Carried k = new Carried(); k.e = e; k.at = at; k.seat = seat; k.seen = now; carried.put(u, k);
                broadcast(l, c, new Net.Reach(Net.Act.GRAB, seat, p.getId(), at, e.getId())); award(p, "pinch");
            }
            case Net.Act.CARRY -> { Carried k = carried.get(u); if (k != null) { k.at = at; k.seen = now; broadcast(l, c, new Net.Reach(Net.Act.CARRY, seat, p.getId(), at, k.e.getId())); } }
            case Net.Act.DROP -> release(u);
            case Net.Act.GIVE -> {
                ItemStack h = p.getMainHandItem(); if (h.isEmpty() || h.is(Jiezi.SEED)) return;
                if (h.is(Items.WATER_BUCKET)) {
                    if (!p.getAbilities().instabuild) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    l.setWeatherParameters(0, 20 * 150, true, false); broadcast(l, c, new Net.Reach(Net.Act.GIVE, seat, p.getId(), at, 1)); award(p, "rain"); return;
                }
                ItemStack one = h.copyWithCount(1); if (!be.offer(one, at, p.getYRot())) return;
                h.consume(1, p); broadcast(l, c, new Net.Reach(Net.Act.GIVE, seat, p.getId(), at, 0)); award(p, "offering");
            }
            case Net.Act.TAKE -> { ItemStack s = be.take(a.ref()); if (!s.isEmpty()) { broadcast(l, c, new Net.Reach(Net.Act.TAKE, seat, p.getId(), at, 0)); if (!p.getInventory().add(s)) p.drop(s, false); } }
            case Net.Act.ENTER -> {
                Vec3 d = foothold(l, p, at); if (d == null) return;
                float yaw = p.getYRot();
                begin(p, true, seat, d, yaw);
            }
            case Net.Act.TURNED -> { p.setAttached(Jiezi.TURNED, true); award(p, "turned"); }
            case Net.Act.SUNRISE -> award(p, "torch");
            default -> {}
        }
    }
    static boolean rise(ServerPlayer p, GoldenThread g) {
        BlockPos seat = g.seat(); ServerLevel l = p.serverLevel();
        if (trips.containsKey(p.getUUID()) || !l.isLoaded(seat) || !l.getBlockState(seat).is(Jiezi.SEAT)) return false;
        Vec3 c = Law.pivot(seat); double base = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
        for (int i = 0; i < 24; i++) {
            double a = base + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 12; double x = c.x + Math.cos(a) * 2.75, z = c.z + Math.sin(a) * 2.75;
            for (int dy : new int[]{0, 1, -1, 2, -2}) {
                Vec3 d = new Vec3(x, seat.getY() + dy, z); AABB box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(d);
                if (l.noCollision(p, box) && (!l.noCollision(p, box.move(0, -0.6, 0)) || i > 12)) { begin(p, false, seat, d, (float) (Mth.atan2(-(c.x - x), c.z - z) * Mth.RAD_TO_DEG)); return true; }
            }
        }
        return false;
    }
    private static void begin(ServerPlayer p, boolean in, BlockPos seat, Vec3 d, float yaw) {
        release(p.getUUID()); Trip t = new Trip(); t.in = in; t.seat = seat; t.dest = d; t.yaw = yaw; t.level = p.serverLevel(); trips.put(p.getUUID(), t);
        ServerPlayNetworking.send(p, new Net.Travel(in, seat, d, yaw));
    }
    /** 落脚处：指着哪里就落在哪里；若那里是水面或深渊，就近挪到岸上。 */
    private static Vec3 foothold(ServerLevel l, ServerPlayer p, Vec3 at) {
        int cx = Mth.floor(at.x), cz = Mth.floor(at.z), ay = Mth.floor(at.y + .02); Vec3 poor = null;
        for (int r = 0; r <= 30; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : Math.max(1, 2 * r)) {
            BlockPos c = new BlockPos(cx + dx, 0, cz + dz); if (!l.hasChunkAt(c)) continue; int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getX(), c.getZ());
            for (int y : r == 0 ? new int[]{ay, ay + 1, top} : new int[]{top}) {
                Vec3 d = new Vec3(c.getX() + .5, y, c.getZ() + .5); AABB b = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(d); BlockPos feet = BlockPos.containing(d); BlockState under = l.getBlockState(feet.below());
                if (!l.noCollision(p, b) || !l.getFluidState(feet).isEmpty()) continue; boolean firm = !l.noCollision(p, b.move(0, -.6, 0)) && under.getFluidState().isEmpty();
                if (firm && !under.is(BlockTags.LEAVES)) return d; if (poor == null) poor = d;
            }
        }
        return poor;
    }
    private static boolean portable(Entity e) { return e.isAlive() && (e instanceof LivingEntity || e instanceof ItemEntity) && !(e instanceof Player) && !(e instanceof EnderDragon) && !(e instanceof WitherBoss); }
    private static void carry(MinecraftServer s, UUID u) {
        Carried k = carried.get(u); ServerPlayer p = s.getPlayerList().getPlayer(u);
        if (p == null || !k.e.isAlive() || p.level() != k.e.level() || k.e.level().getGameTime() - k.seen > 30 || p.distanceToSqr(Vec3.atCenterOf(k.seat)) > 81) { release(u); return; }
        Vec3 d = k.at.subtract(k.e.position()).scale(0.34); if (d.length() > 4.5) d = d.normalize().scale(4.5);
        k.e.setPos(k.e.position().add(d)); k.e.setDeltaMovement(d.scale(0.2)); k.e.fallDistance = 0; k.e.hasImpulse = true;
    }
    private static void release(UUID u) {
        Carried k = carried.remove(u); if (k == null) return;
        softLanding.put(k.e.getUUID(), k.e.level().getGameTime() + 200); k.e.setDeltaMovement(Vec3.ZERO);
        if (k.e.level() instanceof ServerLevel l) { Entity p = l.getPlayerByUUID(u); broadcast(l, Law.pivot(k.seat), new Net.Reach(Net.Act.DROP, k.seat, p == null ? -1 : p.getId(), k.at, k.e.getId())); }
    }
    static void thud(ServerLevel l, Vec3 at, double r, double power, String sound) {
        broadcast(l, at, new Net.Thud(at, (float) r, (float) power));
        l.playSound(null, at.x, at.y, at.z, Jiezi.sound(sound), SoundSource.AMBIENT, 9F, 1F);
        for (Entity e : l.getEntities((Entity) null, new AABB(at, at).inflate(r, r * .6, r), x -> x instanceof LivingEntity || x instanceof ItemEntity)) {
            Vec3 d = e.position().subtract(at); double q = Math.hypot(d.x, d.z), f = (1 - Math.min(1, q / r)) * power; if (f <= 0) continue;
            Vec3 o = q < 0.1 ? new Vec3(0.3, 0, 0) : new Vec3(d.x / q, 0, d.z / q);
            e.push(o.x * f * 0.9, 0.32 + 0.42 * f, o.z * f * 0.9); e.hurtMarked = true; softLanding.put(e.getUUID(), l.getGameTime() + 100);
        }
    }
}
