package dev.jiezi.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** 两种细末：大地扬起的尘，与莲心飘出的金屑。 */
final class Puff extends TextureSheetParticle {
    private final boolean gold; private final float size, spin, phase;
    private Puff(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, boolean gold, SpriteSet s) {
        super(l, x, y, z); this.gold = gold; xd = vx; yd = vy; zd = vz; phase = random.nextFloat() * 6.283F; hasPhysics = !gold; pickSprite(s);
        if (gold) { size = .022F + random.nextFloat() * .03F; lifetime = 50 + random.nextInt(60); friction = .975F; gravity = -.004F; spin = 0; setColor(1F, .80F + random.nextFloat() * .14F, .46F + random.nextFloat() * .2F); }
        else { size = 1.5F + random.nextFloat() * 2.6F; lifetime = 46 + random.nextInt(50); friction = .915F; gravity = -.004F; spin = (random.nextFloat() - .5F) * .05F; float k = .78F + random.nextFloat() * .14F; setColor(k, k * .94F, k * .84F); roll = oRoll = random.nextFloat() * 6.283F; }
        quadSize = size; alpha = 0;
    }
    @Override public void tick() {
        super.tick(); oRoll = roll; roll += spin; float k = age / (float) lifetime; if (gold) { xd += Math.sin(age * .13 + phase) * .0011; zd += Math.cos(age * .11 + phase) * .0011; alpha = Mth.sin(k * Mth.PI) * (.65F + .35F * Mth.sin(age * .35F + phase)); }
        else alpha = Math.min(1, age / 4F) * (1 - k) * (1 - k) * .55F;
    }
    @Override public float getQuadSize(float pt) { float k = (age + pt) / lifetime; return gold ? size * (1 - k * .5F) : size * (.45F + 1.9F * (float) Math.sqrt(k)); }
    @Override public int getLightColor(float pt) { return gold ? 0xF000F0 : super.getLightColor(pt); }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    record Maker(SpriteSet set, boolean gold) implements ParticleProvider<SimpleParticleType> { @Override public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) { return new Puff(l, x, y, z, vx, vy, vz, gold, set); } }
}
