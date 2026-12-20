package dev.jiezi.world;

import com.mojang.serialization.MapCodec;
import dev.jiezi.Jiezi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 须弥座的边缘，只有碰撞，没有自己的形体。 */
public final class SeatPartBlock extends Block {
    public static final MapCodec<SeatPartBlock> CODEC = simpleCodec(SeatPartBlock::new);
    public static final IntegerProperty DX = IntegerProperty.create("dx", 0, 2), DZ = IntegerProperty.create("dz", 0, 2);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 7, 16);
    public SeatPartBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(DX, 1).setValue(DZ, 1)); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(DX, DZ); }
    public static BlockState at(int x, int z) { return Jiezi.PART.defaultBlockState().setValue(DX, x + 1).setValue(DZ, z + 1); }
    public static BlockPos seat(BlockState s, BlockPos p) { return p.offset(1 - s.getValue(DX), 0, 1 - s.getValue(DZ)); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public ItemStack getCloneItemStack(LevelReader l, BlockPos p, BlockState s) { return new ItemStack(Jiezi.SEED); }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && pl.isCreative()) { BlockPos c = seat(s, p); if (l.getBlockState(c).is(Jiezi.SEAT)) l.removeBlock(c, false); }
        return super.playerWillDestroy(l, p, s, pl);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) { BlockPos c = seat(s, p); if (l.getBlockState(c).is(Jiezi.SEAT)) l.destroyBlock(c, true); }
        super.onRemove(s, l, p, n, moved);
    }
}
