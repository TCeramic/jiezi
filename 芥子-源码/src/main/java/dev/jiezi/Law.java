package dev.jiezi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** 唯一的法则：小世界 = 大世界绕莲心缩小六十四倍。 */
public final class Law {
    public static final double SCALE = 64.0;
    /** 莲心离地高度。小世界里的莲座、大世界外的莲座，都在这一点重合。 */
    public static final double PIVOT = 0.72;
    /** 小世界所容纳的半径（方块）。 */
    public static final int RADIUS = 92;
    public static final int GROW_TICKS = 200;
    /** 外面的世界比这里慢半拍。 */
    public static final int POKE_DELAY = 46;
    public static final int TRAVEL_IN = 112, SWAP_IN = 62, TRAVEL_OUT = 104, SWAP_OUT = 44;

    private Law() {}

    public static Vec3 pivot(BlockPos seat) { return new Vec3(seat.getX() + 0.5, seat.getY() + PIVOT, seat.getZ() + 0.5); }
    /** 大世界 → 小世界。 */
    public static Vec3 shrink(BlockPos seat, Vec3 w) { Vec3 p = pivot(seat); return p.add(w.subtract(p).scale(1 / SCALE)); }
    /** 小世界 → 大世界（亦即：这里 → 外面）。 */
    public static Vec3 expand(BlockPos seat, Vec3 m) { Vec3 p = pivot(seat); return p.add(m.subtract(p).scale(SCALE)); }
    public static double flat(BlockPos seat, Vec3 w) { double x = w.x - seat.getX() - 0.5, z = w.z - seat.getZ() - 0.5; return Math.sqrt(x * x + z * z); }
}
