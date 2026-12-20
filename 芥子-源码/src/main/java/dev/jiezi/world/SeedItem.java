package dev.jiezi.world;

import dev.jiezi.Jiezi;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class SeedItem extends Item {
    public SeedItem(Properties p) { super(p); }
    @Override public InteractionResult useOn(UseOnContext c) {
        Level l = c.getLevel(); BlockPos p = c.getClickedPos();
        if (!l.getBlockState(p).canBeReplaced()) p = p.relative(c.getClickedFace());
        Player pl = c.getPlayer();
        boolean free = SeatBlock.canStand(l, p) && l.noCollision(new AABB(p).inflate(1, 0, 1).setMaxY(p.getY() + 0.45));
        if (!free || (pl != null && pl.getBoundingBox().intersects(new AABB(p).inflate(1, 0, 1).setMaxY(p.getY() + 0.45)))) {
            if (pl != null && l.isClientSide) pl.displayClientMessage(Component.translatable("jiezi.need_room"), true);
            return InteractionResult.FAIL;
        }
        if (!l.isClientSide) {
            SeatBlock.raise(l, p);
            l.playSound(null, p, Jiezi.sound("seed_land"), SoundSource.BLOCKS, 1F, 1F);
            c.getItemInHand().consume(1, pl);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
