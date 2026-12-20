package dev.jiezi;

import com.mojang.serialization.Codec;
import dev.jiezi.net.Net;
import dev.jiezi.world.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Jiezi implements ModInitializer {
    public static final String ID = "jiezi";
    public static ResourceLocation id(String p) { return ResourceLocation.fromNamespaceAndPath(ID, p); }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.5F, 1200F).sound(SoundType.CALCITE).noOcclusion()
                .lightLevel(s -> 7).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }
    public static final SeatBlock SEAT = Registry.register(BuiltInRegistries.BLOCK, id("seat"), new SeatBlock(stone()));
    public static final SeatPartBlock PART = Registry.register(BuiltInRegistries.BLOCK, id("seat_part"), new SeatPartBlock(stone().noLootTable()));
    public static final Item SEED = Registry.register(BuiltInRegistries.ITEM, id("mustard_seed"), new SeedItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final BlockEntityType<SeatBlockEntity> SEAT_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("seat"), BlockEntityType.Builder.of(SeatBlockEntity::new, SEAT).build(null));
    public static final EntityType<DriftingSeed> DRIFTING_SEED = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("drifting_seed"),
            EntityType.Builder.<DriftingSeed>of(DriftingSeed::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().build());
    public static final EntityType<GoldenThread> GOLDEN_THREAD = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("golden_thread"),
            EntityType.Builder.<GoldenThread>of(GoldenThread::new, MobCategory.MISC).sized(0.7F, 3.2F).clientTrackingRange(10).updateInterval(20).fireImmune().build());
    public static final SimpleParticleType DUST = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("dust"), FabricParticleTypes.simple(true));
    public static final SimpleParticleType MOTE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("mote"), FabricParticleTypes.simple(true));

    /** 已见过风里那粒种子 / 已回过头。 */
    public static final AttachmentType<Boolean> MET = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("met"));
    public static final AttachmentType<Boolean> TURNED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("turned"));

    public static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();
    public static final String[] SOUND_NAMES = {"seed_drift", "seed_land", "grow", "bloom", "fold", "lotus_loop", "mini_air", "behind_you", "giant_step", "giant_air",
            "finger_fall", "finger_impact", "finger_tap", "pinch", "release", "pour", "colossus_fall", "colossus_land", "travel_in", "travel_out", "thread"};
    public static SoundEvent sound(String n) { return SOUNDS.get(n); }

    @Override public void onInitialize() {
        for (String n : SOUND_NAMES) {
            ResourceLocation i = id(n);
            SOUNDS.put(n, Registry.register(BuiltInRegistries.SOUND_EVENT, i, SoundEvent.createVariableRangeEvent(i)));
        }
        Net.register();
        Deeds.register();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(e -> e.accept(SEED));
    }
}
