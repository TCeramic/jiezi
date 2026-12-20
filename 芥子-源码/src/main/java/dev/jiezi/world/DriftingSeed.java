package dev.jiezi.world;

import dev.jiezi.Jiezi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 风里的一粒芥子：先到你眼前打个转，再引你去一处开阔地，落下，生根。 */
public final class DriftingSeed extends Entity {
    private static final EntityDataAccessor<Boolean> LANDING = SynchedEntityData.defineId(DriftingSeed.class, EntityDataSerializers.BOOLEAN);
    private UUID guest; private BlockPos site; private int phaseTicks, waited; private boolean leading; private Vec3 vel = Vec3.ZERO;
    public DriftingSeed(EntityType<?> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }
    public void invite(ServerPlayer p, BlockPos s) { guest = p.getUUID(); site = s; }
    public boolean landing() { return entityData.get(LANDING); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(LANDING, false); }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) guide(sl);
    }
    private void guide(ServerLevel l) {
        ServerPlayer p = guest == null ? null : l.getServer().getPlayerList().getPlayer(guest);
        if (p == null || p.level() != l || site == null) { discard(); return; }
        phaseTicks++;
        double t = tickCount * 0.05;
        Vec3 flutter = new Vec3(Math.sin(t * 1.7) * 0.5 + Math.sin(t * 3.1) * 0.2, Math.sin(t * 2.3) * 0.35, Math.cos(t * 1.3) * 0.5), want; double top;
        double dSite = Math.hypot(getX() - site.getX() - .5, getZ() - site.getZ() - .5), dGuest = distanceTo(p);
        if (landing()) {
            double k = Math.min(1, phaseTicks / 46.0), sw = (1 - k) * 0.7;
            want = new Vec3(site.getX() + .5 + Math.cos(phaseTicks * .16) * sw, site.getY() + 0.12 + 2.1 * (1 - k * k), site.getZ() + .5 + Math.sin(phaseTicks * .16) * sw); top = 0.22;
            if (phaseTicks > 48) { land(l, p); return; }
        } else if (!leading) {
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            double a = phaseTicks * 0.07;
            want = p.getEyePosition().add(f.scale(4.6)).add(new Vec3(-f.z, 0, f.x).scale(Math.sin(a) * 1.7)).add(0, 0.5 + 0.35 * Math.cos(a * 1.7), 0); top = 0.42;
            if (phaseTicks > 90) { leading = true; phaseTicks = 0; }
        } else {
            boolean follow = dGuest < 9.5; waited = follow ? 0 : waited + 1;
            if (waited > 20 * 22) { site = Deeds.findSite(l, p, 5, 16); waited = 0; }
            Vec3 to = new Vec3(site.getX() + .5 - getX(), 0, site.getZ() + .5 - getZ()); double d = to.length(); Vec3 dir = d < 1e-3 ? Vec3.ZERO : to.scale(1 / d);
            double ahead = follow ? Math.min(d, 3.0) : 0;
            Vec3 at = position().add(dir.scale(ahead)); double ground = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
            want = new Vec3(at.x, Math.max(ground + 1.9, Math.min(getY(), ground + 3)), at.z).add(flutter.scale(0.6)); top = 0.23 + 0.05 * Math.sin(t);
            if (dSite < 1.4) { entityData.set(LANDING, true); phaseTicks = 0; }
        }
        Vec3 acc = want.subtract(position()).scale(landing() ? 0.25 : 0.09); vel = vel.scale(landing() ? 0.55 : 0.84).add(acc.scale(0.5));
        if (vel.length() > top) vel = vel.normalize().scale(top);
        setPos(position().add(vel)); setDeltaMovement(vel); hasImpulse = true;
    }
    private void land(ServerLevel l, ServerPlayer p) {
        Deeds.prepare(l, site); SeatBlock.raise(l, site);
        l.playSound(null, site, Jiezi.sound("seed_land"), SoundSource.BLOCKS, 1.4F, 1F);
        for (ServerPlayer q : l.players()) if (q.distanceToSqr(this) < 48 * 48) { q.setAttached(Jiezi.MET, true); Deeds.award(q, "root"); }
        p.setAttached(Jiezi.MET, true); discard();
    }
    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
