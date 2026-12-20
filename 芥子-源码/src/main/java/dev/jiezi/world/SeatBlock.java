package dev.jiezi.world;

import com.mojang.serialization.MapCodec;
import dev.jiezi.Jiezi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** 须弥座之心。外形由客户端自绘，这里只负责占位、碰撞与生灭。 */
public final class SeatBlock extends BaseEntityBlock {
    public static final MapCodec<SeatBlock> CODEC = simpleCodec(SeatBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 7, 16);
    public SeatBlock(Properties p) { super(p); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new SeatBlockEntity(p, s); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return createTickerHelper(t, Jiezi.SEAT_BE, l.isClientSide ? (w, p, b, be) -> SeatBlockEntity.seen.accept(be) : SeatBlockEntity::serverTick);
    }

    public static boolean canStand(LevelAccessor l, BlockPos seat) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (!l.getBlockState(seat.offset(x, 0, z)).canBeReplaced()) return false;
        return true;
    }
    public static void raise(Level l, BlockPos seat) {
        l.setBlock(seat, Jiezi.SEAT.defaultBlockState(), 3);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (x != 0 || z != 0) l.setBlock(seat.offset(x, 0, z), SeatPartBlock.at(x, z), 3);
        if (l.getBlockEntity(seat) instanceof SeatBlockEntity be) be.sprout();
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) {
            if (l.getBlockEntity(p) instanceof SeatBlockEntity be) be.spill();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                BlockPos q = p.offset(x, 0, z);
                if ((x != 0 || z != 0) && l.getBlockState(q).is(Jiezi.PART)) l.removeBlock(q, false);
            }
        }
        super.onRemove(s, l, p, n, moved);
    }
}
