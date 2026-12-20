package dev.jiezi.client;

import dev.jiezi.Jiezi;
import dev.jiezi.net.Net;
import dev.jiezi.world.SeatBlockEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class JieziClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        EntityRendererRegistry.register(Jiezi.DRIFTING_SEED, NoopRenderer::new); EntityRendererRegistry.register(Jiezi.GOLDEN_THREAD, NoopRenderer::new);
        BuiltinItemRendererRegistry.INSTANCE.register(Jiezi.SEED, SeedView::render);
        ParticleFactoryRegistry.getInstance().register(Jiezi.DUST, s -> new Puff.Maker(s, false)); ParticleFactoryRegistry.getInstance().register(Jiezi.MOTE, s -> new Puff.Maker(s, true));
        SeatBlockEntity.seen = Seats::add; ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((b, l) -> { if (b instanceof SeatBlockEntity s) Seats.add(s); });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((b, l) -> { if (b instanceof SeatBlockEntity s) Seats.remove(s); });
        ClientChunkEvents.CHUNK_LOAD.register((l, c) -> { Seats.Seat a = Seats.active(); if (a != null && a.mini != null) a.mini.touch(c.getPos().x, c.getPos().z); });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (mc.isPaused()) return; Seats.tick(mc); Travel.tick(mc); Hand.tick(mc); Director.tick(mc); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> { Seats.clear(); Director.clear(); Travel.clear(); }));
        ClientPlayNetworking.registerGlobalReceiver(Net.Reach.TYPE, (m, c) -> { if (c.client().level != null) Beyond.onReach(c.client(), m); });
        ClientPlayNetworking.registerGlobalReceiver(Net.Travel.TYPE, (m, c) -> { if (c.client().level != null) Travel.begin(c.client(), m); });
        ClientPlayNetworking.registerGlobalReceiver(Net.Thud.TYPE, (m, c) -> { if (c.client().level != null && c.client().player != null) Director.thud(c.client(), m); });
        ClientPlayNetworking.registerGlobalReceiver(Net.Innocent.TYPE, (m, c) -> Director.innocent(m.value()));
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(Frame::render); WorldRenderEvents.LAST.register(c -> Frame.mist(c.tickCounter().getGameTimeDeltaPartialTick(true)));
        WorldRenderEvents.BLOCK_OUTLINE.register((c, o) -> !o.blockState().is(Jiezi.SEAT) && !o.blockState().is(Jiezi.PART));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public ResourceLocation getFabricId() { return Jiezi.id("canvas"); }
            @Override public void onResourceManagerReload(ResourceManager m) { Minecraft.getInstance().execute(Frame::invalidate); SeedView.forget(); }
        });
    }
}
