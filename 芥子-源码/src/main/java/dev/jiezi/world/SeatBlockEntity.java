package dev.jiezi.world;

import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class SeatBlockEntity extends BlockEntity {
    /** 投进小世界、于是从大世界的天上落下来的东西。 */
    public record Offering(ItemStack stack, Vec3 at, float yaw, long time) {}
    public static final int MAX_OFFERINGS = 5;
    /** 客户端在此登记它看见的莲台。 */
    public static java.util.function.Consumer<SeatBlockEntity> seen = b -> {};
    private long born = Long.MIN_VALUE;
    private final List<Offering> offerings = new ArrayList<>();
    public SeatBlockEntity(BlockPos p, BlockState s) { super(Jiezi.SEAT_BE, p, s); }

    public void sprout() { born = level.getGameTime(); sync(); }
    public float growth(long now, float pt) { return born == Long.MIN_VALUE ? 1F : Math.clamp((now - born + pt) / Law.GROW_TICKS, 0F, 1F); }
    public long born() { return born; }
    public List<Offering> offerings() { return offerings; }

    public boolean offer(ItemStack one, Vec3 at, float yaw) {
        if (offerings.size() >= MAX_OFFERINGS) return false;
        offerings.add(new Offering(one, at, yaw, level.getGameTime())); sync(); return true;
    }
    public ItemStack take(int i) {
        if (i < 0 || i >= offerings.size()) return ItemStack.EMPTY;
        ItemStack s = offerings.remove(i).stack(); sync(); return s;
    }
    void spill() {
        for (Offering o : offerings) Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + .8, worldPosition.getZ() + .5, o.stack());
        offerings.clear();
    }
    static void serverTick(Level l, BlockPos p, BlockState s, SeatBlockEntity be) {
        long age = l.getGameTime() - be.born;
        if (age == 4) l.playSound(null, p, Jiezi.sound("grow"), SoundSource.BLOCKS, 1.2F, 1F);
        for (Offering o : be.offerings) if (l.getGameTime() - o.time() == 58) Deeds.thud((ServerLevel) l, o.at(), 16, 0.9, "colossus_land");
    }
    private void sync() { setChanged(); if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2); }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r); t.putLong("Born", born);
        ListTag li = new ListTag();
        for (Offering o : offerings) { CompoundTag c = new CompoundTag(); c.put("Item", o.stack().save(r)); c.putDouble("X", o.at().x); c.putDouble("Y", o.at().y); c.putDouble("Z", o.at().z); c.putFloat("Yaw", o.yaw()); c.putLong("T", o.time()); li.add(c); }
        t.put("Offerings", li);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r); born = t.contains("Born") ? t.getLong("Born") : Long.MIN_VALUE; offerings.clear();
        for (Tag x : t.getList("Offerings", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x;
            ItemStack.parse(r, c.getCompound("Item")).ifPresent(s -> offerings.add(new Offering(s, new Vec3(c.getDouble("X"), c.getDouble("Y"), c.getDouble("Z")), c.getFloat("Yaw"), c.getLong("T")))); }
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { return saveCustomOnly(r); }
}
