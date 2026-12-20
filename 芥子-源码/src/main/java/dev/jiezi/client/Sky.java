package dev.jiezi.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.jiezi.client.gl.Gl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 这一刻的天光。 */
final class Sky {
    static final Vector3f dir = new Vector3f(0, 1, 0), sun = new Vector3f(), sky = new Vector3f(), hor = new Vector3f(), gnd = new Vector3f(); static float night, time, rain;
    private static float lin(double c) { return (float) Math.pow(Math.max(0, c), 2.2); }
    static void update(Minecraft mc, float pt) {
        ClientLevel l = mc.level; double a = l.getTimeOfDay(pt) * 2 * Math.PI; float h = (float) Math.cos(a); rain = l.getRainLevel(pt); time = (l.getGameTime() % 240000 + pt) / 20F;
        float day = Mth.clamp((h + .10F) / .30F, 0, 1); day = day * day * (3 - 2 * day); night = 1 - day; boolean moon = h < -.06F;
        dir.set((float) -Math.sin(a), h, .30F); if (moon) dir.set((float) Math.sin(a), -h, .30F); if (dir.y < .10F) dir.y = .10F; dir.normalize();
        if (moon) { float m = Mth.clamp((-h - .06F) / .2F, 0, 1) * (1 - rain * .8F); sun.set(.20F, .29F, .52F).mul(.62F * m); }
        else { float w = Mth.clamp((h - .02F) / .38F, 0, 1); sun.set(1.0F, Mth.lerp(w, .50F, .955F), Mth.lerp(w, .20F, .86F)).mul(1.62F * Mth.clamp((h + .06F) / .16F, 0, 1) * (1 - rain * .78F)); }
        Vec3 s = l.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(), pt); float[] f = RenderSystem.getShaderFogColor();
        sky.set(lin(s.x) * .95F + .010F, lin(s.y) * .95F + .014F, lin(s.z) * .95F + .030F); hor.set(lin(f[0]) * .86F + .008F, lin(f[1]) * .86F + .010F, lin(f[2]) * .86F + .020F);
        gnd.set((sun.x * dir.y + sky.x) * .20F, (sun.y * dir.y + sky.y) * .19F, (sun.z * dir.y + sky.z) * .13F);
    }
    static Gl.Prog put(Gl.Prog p) { return p.v("uSunDir", dir).v("uSunCol", sun).v("uSkyCol", sky).v("uHorCol", hor).v("uGndCol", gnd).f("uNight", night).f("uTime", time); }
}
