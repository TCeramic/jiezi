package dev.jiezi.auto;

import dev.jiezi.world.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;

/** 只在开发时使用：逐行执行 auto.txt，文件一改就重跑。 */
public final class Auto implements ClientModInitializer {
    static final Path FILE = Path.of(System.getProperty("jiezi.auto", "auto.txt")); static long stamp; static List<String> lines = new ArrayList<>(); static int wait; static BlockPos seat; static final Path LOG = Path.of("auto.log"); static boolean useHeld;
    static void log(String s) { System.out.println("[AUTO] " + s); try { Files.writeString(LOG, s + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (Exception e) {} }
    @Override public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(Auto::tick); }
    static void tick(Minecraft mc) {
        try {
            if (Files.exists(FILE) && Files.getLastModifiedTime(FILE).toMillis() != stamp) { stamp = Files.getLastModifiedTime(FILE).toMillis(); lines = new ArrayList<>(Files.readAllLines(FILE)); wait = 0; log("run " + lines.size()); }
            if (!lines.isEmpty() && mc.screen == null && mc.mouseHandler.isMouseGrabbed()) mc.mouseHandler.releaseMouse(); mc.options.pauseOnLostFocus = false;
            if (wait > 0) { wait--; return; }
            while (!lines.isEmpty() && wait == 0) { String l = lines.get(0).trim(); if (l.isEmpty() || l.startsWith("#")) { lines.remove(0); continue; } if (!run(mc, l.split(" "), l)) return; lines.remove(0); if (lines.isEmpty()) log("DONE"); }
        } catch (Exception e) { log("ERR " + e); e.printStackTrace(); lines.clear(); }
    }
    static boolean run(Minecraft mc, String[] a, String l) throws Exception {
        LocalPlayer p = mc.player; var srv = mc.getSingleplayerServer();
        switch (a[0]) {
            case "world" -> { if (mc.level != null) return true; if (!(mc.screen instanceof TitleScreen)) { if (mc.screen != null && mc.getOverlay() == null && !(mc.screen instanceof GenericMessageScreen)) mc.setScreen(new TitleScreen()); return false; } if (mc.getOverlay() != null) return false;
                if (mc.getLevelSource().levelExists(a[1])) mc.createWorldOpenFlows().openWorld(a[1], () -> {});
                else mc.createWorldOpenFlows().createFreshLevel(a[1], new LevelSettings(a[1], GameType.byName(a[3]), false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(Long.parseLong(a[2]), true, false), WorldPresets::createNormalWorldDimensions, mc.screen); return true; }
            case "ingame" -> { return p != null && mc.level != null && mc.screen == null && mc.getOverlay() == null && mc.level.hasChunkAt(p.blockPosition()); }
            case "leave" -> { mc.level.disconnect(); mc.disconnect(new GenericMessageScreen(net.minecraft.network.chat.Component.literal("x"))); mc.setScreen(new TitleScreen()); }
            case "wait" -> wait = Integer.parseInt(a[1]);
            case "cmd" -> { String c = l.substring(4); srv.execute(() -> srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().get(0).createCommandSourceStack().withPermission(4), c)); }
            case "look" -> { p.setYRot(Float.parseFloat(a[1])); p.setXRot(Float.parseFloat(a[2])); p.yRotO = p.getYRot(); p.xRotO = p.getXRot(); }
            case "turn" -> { p.turn(Double.parseDouble(a[1]) / .15, Double.parseDouble(a[2]) / .15); }
            case "shot" -> { String n = a[1]; Screenshot.grab(new java.io.File("."), n + ".png", mc.getMainRenderTarget(), c -> log("shot " + n)); }
            case "hud" -> mc.options.hideGui = a[1].equals("off");
            case "fov" -> mc.options.fov().set(Integer.parseInt(a[1]));
            case "rd" -> mc.options.renderDistance().set(Integer.parseInt(a[1]));
            case "view" -> mc.options.setCameraType(CameraType.values()[Integer.parseInt(a[1])]);
            case "raise" -> { ServerPlayer sp = srv.getPlayerList().getPlayers().get(0); boolean old = a.length > 4; BlockPos b = sp.blockPosition().offset(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])); seat = b; srv.execute(() -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 5; y++) sp.level().setBlock(b.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); SeatBlock.raise(sp.level(), b); if (old) sp.level().getBlockEntity(b); }); }
            case "findseat" -> { for (var s : dev.jiezi.client.Seats.all()) seat = s.pos; if (seat != null) log("seat " + seat); return seat != null; }
            case "around" -> { double an = Math.toRadians(Double.parseDouble(a[1])), r = Double.parseDouble(a[2]); double x = seat.getX() + .5 + Math.cos(an) * r, z = seat.getZ() + .5 + Math.sin(an) * r; double dy = a.length > 4 ? Double.parseDouble(a[4]) : 0; float yaw = (float) Math.toDegrees(Math.atan2(Math.cos(an), -Math.sin(an))), pitch = a.length > 3 ? Float.parseFloat(a[3]) : 30; ServerPlayer sp = srv.getPlayerList().getPlayers().get(0); srv.execute(() -> sp.teleportTo(sp.serverLevel(), x, seat.getY() + dy, z, yaw, pitch)); }
            case "aim" -> { Vec3 c = dev.jiezi.Law.shrink(seat, Vec3.atLowerCornerOf(seat).add(Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]))); Vec3 d = c.subtract(p.getEyePosition()); p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); p.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)))); p.yRotO = p.getYRot(); p.xRotO = p.getXRot(); }
            case "key" -> { KeyMapping k = switch (a[1]) { case "use" -> mc.options.keyUse; case "attack" -> mc.options.keyAttack; case "sneak" -> mc.options.keyShift; case "forward" -> mc.options.keyUp; default -> mc.options.keyJump; }; boolean d = a[2].equals("down"); k.setDown(d); if (d) KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString())); }
            case "slot" -> p.getInventory().selected = Integer.parseInt(a[1]);
            case "follow" -> { var l2 = mc.level.getEntitiesOfClass(DriftingSeed.class, p.getBoundingBox().inflate(80)); if (l2.isEmpty()) { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); for (var s : dev.jiezi.client.Seats.all()) { seat = s.pos; return true; } return false; } Vec3 d = l2.get(0).position().subtract(p.getEyePosition()); p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); p.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)))); boolean far = Math.hypot(d.x, d.z) > 5; mc.options.keyUp.setDown(far); mc.options.keyJump.setDown(far && p.horizontalCollision); return false; }
            case "goto" -> { var sl = srv.overworld(); ServerPlayer sp = srv.getPlayerList().getPlayers().get(0); String want = a[1]; srv.execute(() -> { var r = sl.findClosestBiome3d(b -> b.unwrapKey().map(k -> k.location().getPath().equals(want)).orElse(false), sp.blockPosition(), 6400, 32, 64); if (r == null) { log("no biome"); return; } BlockPos b = r.getFirst(); sl.getChunk(b); sp.teleportTo(sl, b.getX() + .5, sl.getHeight(Heightmap.Types.MOTION_BLOCKING, b.getX(), b.getZ()) + 1, b.getZ() + .5, 0, 0); log("at " + b); }); }
            case "site" -> { ServerPlayer sp = srv.getPlayerList().getPlayers().get(0); seat = null; srv.execute(() -> { try { var m = Deeds.class.getDeclaredMethod("findSite", net.minecraft.server.level.ServerLevel.class, ServerPlayer.class, int.class, int.class); m.setAccessible(true); BlockPos b = (BlockPos) m.invoke(null, sp.serverLevel(), sp, Integer.parseInt(a[1]), Integer.parseInt(a[2])); var q = Deeds.class.getDeclaredMethod("prepare", net.minecraft.server.level.ServerLevel.class, BlockPos.class); q.setAccessible(true); q.invoke(null, sp.serverLevel(), b); SeatBlock.raise(sp.level(), b); seat = b; log("site " + b); } catch (Exception e) { log("ERR " + e); } }); }
            case "seatok" -> { return seat != null; }
            case "give" -> { String c = l.substring(5); srv.execute(() -> srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().get(0).createCommandSourceStack().withPermission(4), "item replace entity @p weapon.mainhand with " + c)); }
            case "state" -> { var s = dev.jiezi.client.Seats.active(); log("active=" + (s == null ? null : s.pos + " open=" + s.open + " birth=" + s.birth + " grow=" + s.grow)); }
            case "reload" -> { mc.reloadResourcePacks(); wait = 60; }
            case "log" -> log(l.substring(4) + " pos=" + (p == null ? null : p.position()) + " fps=" + mc.getFps() + " xrot=" + (p == null ? 0 : p.getXRot()));
            case "quit" -> { log("QUIT"); mc.stop(); }
            default -> log("?? " + l);
        }
        return true;
    }
}
