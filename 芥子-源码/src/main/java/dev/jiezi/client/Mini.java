package dev.jiezi.client;

import com.mojang.blaze3d.vertex.*;
import dev.jiezi.Jiezi;
import dev.jiezi.Law;
import dev.jiezi.client.gl.Gl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.*;

/** 小世界的血肉：把莲座周围的真实地形切成一枚浮岛，逐区块网格化，并随世界实时更新。 */
public final class Mini {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(Math.clamp(Runtime.getRuntime().availableProcessors() / 3, 1, 4), r -> { Thread t = new Thread(r, "芥子-网格"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY + 1); return t; });
    public static final int SOLID = 0, CUTOUT = 1, WATER = 2;
    final ClientLevel level; final BlockPos seat; final int radius, cx0, cz0, n;
    private final Tile[] tiles; private final Map<Long, Snap> snaps = new HashMap<>(); private final int[] bottom; private final int side;
    boolean shadowDirty = true; int ready, total; private boolean closed;

    static final class Tile { final int cx, cz; final VertexBuffer[] vb = new VertexBuffer[3]; boolean dirty = true, built; long stamp; Future<Baked> job; List<BlockEntity> bes = List.of(); Tile(int x, int z) { cx = x; cz = z; } }
    private record Baked(MeshData[] mesh, ByteBufferBuilder[] mem) { void free() { for (MeshData m : mesh) if (m != null) m.close(); for (ByteBufferBuilder b : mem) if (b != null) b.close(); } }
    private static final class Snap { PalettedContainer<BlockState>[] sec; int minSec; int[] top; long at; }

    Mini(ClientLevel level, BlockPos seat) {
        this.level = level; this.seat = seat; radius = Math.min(Law.RADIUS, Math.max(40, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 - 10));
        cx0 = SectionPos.blockToSectionCoord(seat.getX() - radius); cz0 = SectionPos.blockToSectionCoord(seat.getZ() - radius);
        n = Math.max(SectionPos.blockToSectionCoord(seat.getX() + radius) - cx0, SectionPos.blockToSectionCoord(seat.getZ() + radius) - cz0) + 1;
        List<Tile> l = new ArrayList<>();
        for (int i = 0; i < n * n; i++) { int x = cx0 + i % n, z = cz0 + i / n; double dx = Mth.clamp(seat.getX(), x * 16, x * 16 + 15) - seat.getX(), dz = Mth.clamp(seat.getZ(), z * 16, z * 16 + 15) - seat.getZ(); if (dx * dx + dz * dz <= radius * radius) l.add(new Tile(x, z)); }
        l.sort(Comparator.comparingDouble(t -> Math.hypot(t.cx * 16 + 8 - seat.getX(), t.cz * 16 + 8 - seat.getZ()))); tiles = l.toArray(Tile[]::new); total = tiles.length;
        side = radius * 2 + 3; bottom = new int[side * side];
        for (int i = 0; i < bottom.length; i++) { int x = i % side - radius - 1, z = i / side - radius - 1; bottom[i] = seat.getY() - depth(x, z); }
    }
    /** 岛底轮廓：与钵形的莲座内壁相合，边缘收薄，带一点断崖的参差。 */
    private int depth(int x, int z) {
        double r = Math.sqrt(x * x + z * z) / Law.SCALE; double[][] b = {{0, .078}, {.38, .09}, {.64, .115}, {.88, .155}, {1.08, .21}, {1.22, .275}, {1.30, .35}, {1.36, .46}, {3, .46}}; double h = .46;
        for (int i = 0; i < b.length - 1; i++) if (r >= b[i][0] && r < b[i + 1][0]) h = Mth.lerp((r - b[i][0]) / (b[i + 1][0] - b[i][0]), b[i][1], b[i + 1][1]);
        double lim = (Law.PIVOT - h - 0.045) * Law.SCALE, e = r * Law.SCALE / radius, rough = wave(x * .11, z * .11) * 4 + wave(x * .31 + 9, z * .31) * 2;
        return (int) Math.max(3, lim * (1 - 0.62 * Mth.smoothstep(Mth.clamp((e - .80) / .20, 0, 1))) - 3 - rough);
    }
    private static double wave(double x, double z) { return 0.5 + 0.25 * (Math.sin(x * 1.7 + Math.sin(z * 1.3)) + Math.sin(z * 1.9 + Math.sin(x * 1.1) * 1.4)); }
    private boolean inside(int x, int z) { long dx = x - seat.getX(), dz = z - seat.getZ(); return dx * dx + dz * dz <= (long) radius * radius; }
    private int bottomAt(int x, int z) { return bottom[(x - seat.getX() + radius + 1) + (z - seat.getZ() + radius + 1) * side]; }

    void touch(int cx, int cz) { for (Tile t : tiles) if (Math.abs(t.cx - cx) <= 1 && Math.abs(t.cz - cz) <= 1) t.dirty = true; snaps.remove(pack(cx, cz)); }
    void touchLight(int cx, int cz) { for (Tile t : tiles) if (t.cx == cx && t.cz == cz) t.dirty = true; }
    void touchBlock(BlockPos p) {
        int x = p.getX() >> 4, z = p.getZ() >> 4; snaps.remove(pack(x, z));
        for (Tile t : tiles) if (p.getX() >= t.cx * 16 - 1 && p.getX() <= t.cx * 16 + 16 && p.getZ() >= t.cz * 16 - 1 && p.getZ() <= t.cz * 16 + 16) t.dirty = true;
    }
    private static long pack(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    /** 渲染线程：收成品、派新活。 */
    void update(int budget) {
        long now = System.nanoTime() / 1_000_000; int up = 0, start = 0; ready = 0;
        for (Tile t : tiles) {
            if (t.job != null && t.job.isDone() && up < budget) {
                try { Baked b = t.job.get(); for (int i = 0; i < 3; i++) { if (t.vb[i] != null) { t.vb[i].close(); t.vb[i] = null; }
                    if (b.mesh[i] != null) { VertexBuffer v = new VertexBuffer(VertexBuffer.Usage.STATIC); v.bind(); v.upload(b.mesh[i]); t.vb[i] = v; } if (b.mem[i] != null) b.mem[i].close(); } VertexBuffer.unbind(); t.built = true; shadowDirty = true; up++; }
                catch (InterruptedException | ExecutionException e) { org.slf4j.LoggerFactory.getLogger(Jiezi.ID).warn("小世界的一角没能织好 {},{}", t.cx, t.cz, e); }
                t.job = null;
            }
            if (t.dirty && t.job == null && start < budget && now - t.stamp > 220) {
                Snap[] nb = new Snap[9]; for (int i = 0; i < 9; i++) nb[i] = snap(t.cx + i % 3 - 1, t.cz + i / 3 - 1, now);
                if (nb[4] != null) { t.dirty = false; t.stamp = now; start++; t.job = POOL.submit(() -> bake(t.cx, t.cz, nb)); LevelChunk c = level.getChunk(t.cx, t.cz); List<BlockEntity> be = new ArrayList<>(); for (BlockEntity e : c.getBlockEntities().values()) if (be.size() < 24 && inside(e.getBlockPos().getX(), e.getBlockPos().getZ()) && e.getType() != Jiezi.SEAT_BE) be.add(e); t.bes = be; }
            }
            if (t.built) ready++;
        }
        if (snaps.size() > 260) snaps.clear();
    }
    @SuppressWarnings("unchecked")
    @Nullable private Snap snap(int cx, int cz, long now) {
        long k = pack(cx, cz); Snap s = snaps.get(k); if (s != null && now - s.at < 4000) return s;
        if (!level.getChunkSource().hasChunk(cx, cz)) return null;
        LevelChunk c = level.getChunk(cx, cz); s = new Snap(); s.at = now; s.minSec = level.getMinSection(); LevelChunkSection[] ss = c.getSections(); s.sec = new PalettedContainer[ss.length]; int low = SectionPos.blockToSectionCoord(seat.getY() - 50) - s.minSec;
        for (int i = Math.max(0, low); i < ss.length; i++) if (!ss[i].hasOnlyAir()) s.sec[i] = ss[i].getStates().copy();
        s.top = new int[256]; for (int i = 0; i < 256; i++) s.top[i] = c.getHeight(Heightmap.Types.MOTION_BLOCKING, i & 15, i >> 4);
        snaps.put(k, s); return s;
    }

    private Baked bake(int cx, int cz, Snap[] nb) {
        View w = new View(cx, cz, nb); MeshData[] out = new MeshData[3]; ByteBufferBuilder[] mem = new ByteBufferBuilder[3]; BufferBuilder[] bb = new BufferBuilder[3];
        BlockRenderDispatcher d = Minecraft.getInstance().getBlockRenderer(); PoseStack ps = new PoseStack(); RandomSource rnd = RandomSource.create(); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        ModelBlockRenderer.enableCaching();
        try {
            Snap me = nb[4];
            for (int s = 0; s < me.sec.length; s++) {
                if (me.sec[s] == null) continue; int y0 = (me.minSec + s) << 4;
                for (int i = 0; i < 256; i++) {
                    int x = cx * 16 + (i & 15), z = cz * 16 + (i >> 4); if (!inside(x, z)) continue; int low = bottomAt(x, z), top = me.top[i];
                    long ex = x - seat.getX(), ez = z - seat.getZ(); boolean rim = ex * ex + ez * ez > (long) (radius - 14) * (radius - 14);
                    for (int y = Math.max(y0, low); y < y0 + 16; y++) {
                        BlockState st = me.sec[s].get(x & 15, y & 15, z & 15); if (st.isAir()) continue; p.set(x, y, z);
                        if (y < top - 2 && !rim && y > low + 12 && !lit(w, p, q)) continue;
                        FluidState f = st.getFluidState();
                        if (!f.isEmpty()) { int k = layer(ItemBlockRenderTypes.getRenderLayer(f)); d.renderLiquid(p, w, new Shift(buf(bb, mem, k), (y & ~15) - seat.getY()), st, f); }
                        if (st.getRenderShape() == RenderShape.MODEL) {
                            ps.pushPose(); ps.translate(x & 15, y - seat.getY(), z & 15); d.renderBatched(st, p, w, ps, buf(bb, mem, layer(ItemBlockRenderTypes.getChunkRenderType(st))), true, rnd); ps.popPose();
                        }
                    }
                }
            }
            for (int i = 0; i < 3; i++) if (bb[i] != null) out[i] = bb[i].build();
        } finally { ModelBlockRenderer.clearCache(); }
        return new Baked(out, mem);
    }
    private boolean lit(View w, BlockPos p, BlockPos.MutableBlockPos q) { for (Direction d : Direction.values()) { q.setWithOffset(p, d); BlockState s = w.getBlockState(q); if (!s.isSolidRender(w, q) && (w.getBrightness(LightLayer.SKY, q) > 0)) return true; } return false; }
    private static int layer(RenderType t) { return t == RenderType.solid() ? SOLID : t == RenderType.translucent() || t == RenderType.tripwire() ? WATER : CUTOUT; }
    private static BufferBuilder buf(BufferBuilder[] bb, ByteBufferBuilder[] mem, int k) { if (bb[k] == null) { mem[k] = new ByteBufferBuilder(k == 0 ? 1 << 18 : 1 << 16); bb[k] = new BufferBuilder(mem[k], VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK); } return bb[k]; }

    /** 切出来的那一小片世界：圆外与岛底以下都是空气，于是断面自然长出地层。 */
    private final class View implements BlockAndTintGetter {
        final int cx, cz; final Snap[] nb;
        View(int cx, int cz, Snap[] nb) { this.cx = cx; this.cz = cz; this.nb = nb; }
        private boolean cut(BlockPos p) { return !inside(p.getX(), p.getZ()) || p.getY() < bottomAt(p.getX(), p.getZ()); }
        @Override public BlockState getBlockState(BlockPos p) {
            if (cut(p)) return Blocks.AIR.defaultBlockState(); int i = (p.getX() >> 4) - cx + 1 + ((p.getZ() >> 4) - cz + 1) * 3; Snap s = i < 0 || i > 8 ? null : nb[i]; if (s == null) return Blocks.AIR.defaultBlockState();
            int k = (p.getY() >> 4) - s.minSec; if (k < 0 || k >= s.sec.length || s.sec[k] == null) return Blocks.AIR.defaultBlockState(); return s.sec[k].get(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
        }
        @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Nullable @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
        @Override public float getShade(Direction d, boolean b) { return 1F; }
        @Override public LevelLightEngine getLightEngine() { return level.getLightEngine(); }
        @Override public int getBrightness(LightLayer l, BlockPos p) { if (cut(p)) return l == LightLayer.SKY ? 11 : 0; return level.getLightEngine().getLayerListener(l).getLightValue(p); }
        @Override public int getBlockTint(BlockPos p, ColorResolver r) { return level.getBlockTint(p, r); }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }
    private record Shift(VertexConsumer c, float dy) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { c.addVertex(x, y + dy, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { c.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { c.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { c.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { c.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { c.setNormal(x, y, z); return this; }
    }

    void draw(Gl.Prog p, int layer) {
        for (Tile t : tiles) { VertexBuffer v = t.vb[layer]; if (v == null) continue; p.v("uTile", t.cx * 16 - seat.getX() - 0.5, 0, t.cz * 16 - seat.getZ() - 0.5); v.bind(); v.draw(); }
    }
    Iterable<BlockEntity> blockEntities() { List<BlockEntity> l = new ArrayList<>(); for (Tile t : tiles) l.addAll(t.bes); return l; }
    boolean mostlyReady() { return ready >= total * 0.72; }
    Vec3 pivot() { return Law.pivot(seat); }
    void close() {
        closed = true; for (Tile t : tiles) { for (VertexBuffer v : t.vb) if (v != null) v.close(); Arrays.fill(t.vb, null); if (t.job != null) { Future<Baked> j = t.job; POOL.submit(() -> { try { j.get().free(); } catch (Exception ignored) {} }); t.job = null; } }
    }
}
