package dev.jiezi.world;

import dev.jiezi.Jiezi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** 入芥子后，从天外垂下来的一根金线。拉一下，就回到外面。 */
public final class GoldenThread extends Entity {
    private static final EntityDataAccessor<BlockPos> SEAT = SynchedEntityData.defineId(GoldenThread.class, EntityDataSerializers.BLOCK_POS);
    private int life = 20 * 60 * 10;
    public GoldenThread(EntityType<?> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }
    public void bind(BlockPos seat) { entityData.set(SEAT, seat); }
    public BlockPos seat() { return entityData.get(SEAT); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(SEAT, BlockPos.ZERO); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (--life <= 0 || (tickCount % 40 == 0 && level().isLoaded(seat()) && !level().getBlockState(seat()).is(Jiezi.SEAT)))) discard();
    }
    @Override public boolean isPickable() { return true; }
    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override public InteractionResult interact(Player p, InteractionHand h) {
        if (p instanceof ServerPlayer sp && Deeds.rise(sp, this)) discard();
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) { entityData.set(SEAT, BlockPos.of(t.getLong("Seat"))); if (t.contains("Life")) life = t.getInt("Life"); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { t.putLong("Seat", seat().asLong()); t.putInt("Life", life); }
}
