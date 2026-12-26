package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.sound.*;
import java.util.*;

public final class LabEquipment {
    public enum Kind {
        ANALYZER("analyzer", 120), MORTAR("mortar", 80), FILTER("filter", 160),
        CENTRIFUGE("centrifuge", 220), FRACTIONATOR("fractionator", 300), REACTION("reaction_bench", 120);
        public final String id;
        public final int ticks;
        Kind(String id, int ticks) { this.id = id; this.ticks = ticks; }
        public String blockId() { return "lab_" + id; }
    }
    private static final EnumMap<Kind, LabBlock> BLOCKS = new EnumMap<>(Kind.class);
    private static final EnumMap<Kind, SoundEvent> SOUNDS = new EnumMap<>(Kind.class);
    static {
        for (Kind kind : Kind.values()) {
            LabBlock block = new LabBlock(kind, AbstractBlock.Settings.create().strength(2.5f, 5f)
                    .sounds(BlockSoundGroup.METAL).nonOpaque());
            BLOCKS.put(kind, Registry.register(Registries.BLOCK, Chemistry.id(kind.blockId()), block));
            Registry.register(Registries.ITEM, Chemistry.id(kind.blockId()), new BlockItem(block, new Item.Settings()));
            var soundId = Chemistry.id("chemistry.lab_" + kind.id);
            SOUNDS.put(kind, Registry.register(Registries.SOUND_EVENT, soundId, SoundEvent.of(soundId)));
        }
    }
    public static final BlockEntityType<LabBlockEntity> ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, Chemistry.id("laboratory_device"),
            BlockEntityType.Builder.create(LabBlockEntity::new, BLOCKS.values().toArray(Block[]::new)).build(null));
    public static final ScreenHandlerType<LabScreenHandler> SCREEN = Registry.register(
            Registries.SCREEN_HANDLER, Chemistry.id("laboratory_device"),
            new ScreenHandlerType<>(LabScreenHandler::new, FeatureFlags.VANILLA_FEATURES));
    private LabEquipment() {}
    static void init() { LabData.init(); }
    public static List<Item> items() { return BLOCKS.values().stream().map(Block::asItem).toList(); }
    public static LabBlock block(Kind kind) { return BLOCKS.get(kind); }
    public static SoundEvent sound(Kind kind) { return SOUNDS.get(kind); }
}
