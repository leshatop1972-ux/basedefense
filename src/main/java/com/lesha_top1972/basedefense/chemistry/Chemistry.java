package com.lesha_top1972.basedefense.chemistry;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.entity.enemy.bloodthirster.BloodKin;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;

import java.util.ArrayList;
import java.util.List;

/** Independent chemistry registry. No combat, event director or mob behavior changes. */
public final class Chemistry {
    public static final List<Mineral> MINERALS = List.of(
            mineral("sulfur", true), mineral("rock_salt", true),
            mineral("bauxite", false), mineral("apatite", true),
            mineral("sphalerite", true), mineral("cassiterite", true),
            mineral("magnesite", true), mineral("pyrolusite", true));

    public record Mineral(String id, Item raw, Block ore, Block deepOre) {}

    public static final Fluid BIOFLUID = Registry.register(Registries.FLUID, id("hematic_fluid"), new HematicFluid());
    public static final Block HEMATIC_FLUID = deposit("hematic_fluid", 2, MapColor.DARK_RED, BIOFLUID, BlockSoundGroup.SLIME);
    public static final Block ORGANIC_FILM = deposit("organic_film", 2, MapColor.DARK_GREEN, null, BlockSoundGroup.SLIME);
    // Retain the existing id for saved worlds. This block is no longer generated or spawned.
    public static final Block BLOOD_COAGULATE = deposit("blood_coagulate", 5, MapColor.DARK_RED, null, BlockSoundGroup.SLIME);
    public static final Block FUNGAL_GROWTH = deposit("fungal_growth", 6, MapColor.TERRACOTTA_BROWN, null, BlockSoundGroup.FUNGUS);
    public static final Block MINERAL_GROWTH = sourceBlock("mineral_growth", new MineralGrowthBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_YELLOW).noCollision().nonOpaque()
                    .strength(0.4f).sounds(BlockSoundGroup.AMETHYST_CLUSTER).dropsNothing()));

    public static final Fluid MINERAL_WATER_FLUID = Registry.register(Registries.FLUID, id("mineral_water"), new StillChemistryFluid(() -> Chemistry.MINERAL_WATER, 14));
    public static final Block MINERAL_WATER = reservoir("mineral_water", MapColor.WATER_BLUE, MINERAL_WATER_FLUID);
    public static final Fluid BRINE_FLUID = Registry.register(Registries.FLUID, id("brine"), new StillChemistryFluid(() -> Chemistry.BRINE, 14));
    public static final Block BRINE = reservoir("brine", MapColor.CYAN, BRINE_FLUID);
    public static final Fluid OIL_FLUID = Registry.register(Registries.FLUID, id("crude_oil"), new StillChemistryFluid(() -> Chemistry.CRUDE_OIL, 14));
    public static final Block CRUDE_OIL = reservoir("crude_oil", MapColor.BLACK, OIL_FLUID);

    public static final Block GEOTHERMAL_VENT = gasVent("geothermal_vent", GasVentBlock.Kind.GEOTHERMAL);
    public static final Block CARBON_DIOXIDE_VENT = gasVent("carbon_dioxide_vent", GasVentBlock.Kind.CARBON_DIOXIDE);
    public static final Block NATURAL_GAS_VENT = gasVent("natural_gas_vent", GasVentBlock.Kind.NATURAL_GAS);

    // Include the retired coagulate for old worlds and old journal entries.
    public static final List<Block> FORMATIONS = List.of(HEMATIC_FLUID, ORGANIC_FILM, BLOOD_COAGULATE,
            FUNGAL_GROWTH, MINERAL_GROWTH, MINERAL_WATER, BRINE, CRUDE_OIL,
            GEOTHERMAL_VENT, CARBON_DIOXIDE_VENT, NATURAL_GAS_VENT);
    public static final Item JOURNAL = registerItem("chemistry_journal", new ChemistryJournalItem(new Item.Settings().maxCount(1)));

    private Chemistry() {}

    public static Identifier id(String path) {
        return new Identifier(Basedefense.MOD_ID, path);
    }

    private static Mineral mineral(String name, boolean deep) {
        Item raw = registerItem("raw_" + name, new Item(new Item.Settings()));
        Block ore = ore(name + "_ore", Blocks.IRON_ORE);
        Block deepOre = deep ? ore("deepslate_" + name + "_ore", Blocks.DEEPSLATE_IRON_ORE) : null;
        return new Mineral(name, raw, ore, deepOre);
    }

    private static Block ore(String name, Block template) {
        Block block = Registry.register(Registries.BLOCK, id(name), new Block(AbstractBlock.Settings.copy(template)));
        registerItem(name, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static Block deposit(String name, int height, MapColor color, Fluid fluid, BlockSoundGroup sounds) {
        AbstractBlock.Settings settings = AbstractBlock.Settings.create().mapColor(color)
                .noCollision().nonOpaque().strength(0.1f).sounds(sounds).dropsNothing();
        if (fluid != null) settings.liquid();
        return sourceBlock(name, new OrganicFormationBlock(settings, height, fluid));
    }

    private static Block reservoir(String name, MapColor color, Fluid fluid) {
        return sourceBlock(name, new ReservoirBlock(AbstractBlock.Settings.create().mapColor(color)
                .noCollision().nonOpaque().strength(.1f).sounds(BlockSoundGroup.SLIME).dropsNothing().liquid(), fluid));
    }

    private static Block gasVent(String name, GasVentBlock.Kind kind) {
        Identifier soundId = id("chemistry." + name);
        SoundEvent sound = Registry.register(Registries.SOUND_EVENT, soundId, SoundEvent.of(soundId));
        return sourceBlock(name, new GasVentBlock(AbstractBlock.Settings.copy(Blocks.STONE).dropsNothing(), kind, sound));
    }

    private static Block sourceBlock(String name, Block block) {
        Registry.register(Registries.BLOCK, id(name), block);
        // Creative/test access only. In survival collecting requires future sampling equipment.
        registerItem(name, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, id(name), item);
    }

    public static void init() {
        ChemistrySamples.init();
        LabEquipment.init();
        Registry.register(Registries.ITEM_GROUP, id("chemistry"), FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.basedefense.chemistry"))
                .icon(() -> new ItemStack(JOURNAL)).entries((context, entries) -> {
                    entries.add(JOURNAL);
                    ChemistrySamples.tools().forEach(entries::add);
                    ChemistrySamples.samples().forEach(entries::add);
                    LabEquipment.items().forEach(entries::add);
                    LabData.substances().forEach(s -> entries.add(s.item()));
                    for (Mineral mineral : MINERALS) entries.add(LabData.powder(mineral.id()));
                    for (Mineral mineral : MINERALS) {
                        entries.add(mineral.raw());
                        entries.add(mineral.ore());
                        if (mineral.deepOre() != null) entries.add(mineral.deepOre());
                    }
                    for (Block source : FORMATIONS) if (source != BLOOD_COAGULATE) entries.add(source);
                }).build());

        for (Mineral mineral : MINERALS) {
            feature(BiomeSelectors.foundInOverworld(), mineral.id());
        }
        feature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_OCEAN)), "rock_salt_ocean");
        feature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.includeByKey(
                BiomeKeys.DESERT, BiomeKeys.SAVANNA, BiomeKeys.SAVANNA_PLATEAU, BiomeKeys.WINDSWEPT_SAVANNA,
                BiomeKeys.JUNGLE, BiomeKeys.BAMBOO_JUNGLE, BiomeKeys.SPARSE_JUNGLE,
                BiomeKeys.BADLANDS, BiomeKeys.WOODED_BADLANDS, BiomeKeys.ERODED_BADLANDS)), "bauxite_warm");

        NaturalSourceFeature.registerAll();

        // AFTER_DEATH fires once for an actual server-side death, not on discard/hatching/retreat.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof BloodKin && entity.getWorld() instanceof ServerWorld world) {
                spawnFormations(world, entity);
            }
        });
        // All players, including late joiners, use one overworld PersistentState.
        var sampleBits = new java.util.IdentityHashMap<Item, Integer>();
        for (int i = 0; i < MINERALS.size(); i++) {
            Mineral mineral = MINERALS.get(i);
            sampleBits.put(mineral.raw(), 1 << i);
            sampleBits.put(mineral.ore().asItem(), 1 << i);
            if (mineral.deepOre() != null) sampleBits.put(mineral.deepOre().asItem(), 1 << i);
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0 || server.getCurrentPlayerCount() == 0) return;
            ChemistryJournalState state = ChemistryJournalState.get(server);
            int missing = 0;
            for (int i = 0; i < MINERALS.size(); i++) {
                if (!state.isSampled(MINERALS.get(i).id())) missing |= 1 << i;
            }
            if (missing == 0) return;
            boolean changed = false;
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (player.isSpectator() || player.isCreative()) continue;
                var inventory = player.getInventory();
                int found = 0;
                for (int slot = 0; slot < inventory.size() && found != missing; slot++) {
                    found |= sampleBits.getOrDefault(inventory.getStack(slot).getItem(), 0) & missing;
                }
                // Preserve both player priority and the journal's mineral order.
                while (found != 0) {
                    int i = Integer.numberOfTrailingZeros(found);
                    if (state.acquire(MINERALS.get(i).id(), player)) {
                        changed = true;
                        missing &= ~(1 << i);
                    }
                    found &= found - 1;
                }
                if (missing == 0) break;
            }
            if (changed) ChemistryJournalState.broadcast(server, state);
        });
    }

    private static void feature(java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> biomes, String name) {
        BiomeModifications.addFeature(biomes, GenerationStep.Feature.UNDERGROUND_ORES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id(name)));
    }

    public static String sourceId(Block block) {
        for (Mineral mineral : MINERALS) {
            if (block == mineral.ore() || block == mineral.deepOre()) return mineral.id();
        }
        if (FORMATIONS.contains(block)) return Registries.BLOCK.getId(block).getPath();
        return null;
    }

    /** Ordinary water has context-dependent origin without replacing vanilla water blocks. */
    public static String sourceId(World world, BlockPos pos) {
        String custom = sourceId(world.getBlockState(pos).getBlock());
        if (custom != null) return custom;
        if (!world.getFluidState(pos).isIn(FluidTags.WATER)) return null;
        var biome = world.getBiome(pos);
        if (biome.isIn(BiomeTags.IS_OCEAN)) return "seawater";
        if (biome.matchesKey(BiomeKeys.SWAMP) || biome.matchesKey(BiomeKeys.MANGROVE_SWAMP)) return "swamp_water";
        return "freshwater";
    }

    public static ItemStack sourceIcon(String source) {
        if (source.equals("freshwater") || source.equals("seawater") || source.equals("swamp_water")) {
            return new ItemStack(Items.WATER_BUCKET);
        }
        if (source.equals("atmospheric_air")) return new ItemStack(Items.GLASS_BOTTLE);
        for (Mineral mineral : MINERALS) if (mineral.id().equals(source)) return new ItemStack(mineral.raw());
        for (Block formation : FORMATIONS) {
            if (Registries.BLOCK.getId(formation).getPath().equals(source)) return new ItemStack(formation);
        }
        return LabData.vanillaIcon(source);
    }

    public static boolean knownSource(String source) {
        return !sourceIcon(source).isEmpty();
    }

    private static void spawnFormations(ServerWorld world, LivingEntity entity) {
        Random random = world.getRandom();
        if (random.nextInt(10) != 0) return;
        int count = 1 + random.nextInt(3);
        BlockPos origin = entity.getBlockPos();
        List<BlockPos> candidates = new ArrayList<>();
        // One position per ground column, only empty cells on solid support within 3 blocks.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 9) continue;
                for (int dy : new int[]{0, 1, -1, 2, -2}) {
                    BlockPos p = origin.add(dx, dy, dz);
                    if (!world.isInBuildLimit(p) || !world.getWorldBorder().contains(p)
                            || !world.isChunkLoaded(p) || !world.isAir(p)) continue;
                    if (!world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), Direction.UP)) continue;
                    candidates.add(p.toImmutable());
                    break;
                }
            }
        }
        for (int n = 0; n < count && !candidates.isEmpty(); n++) {
            BlockPos p = candidates.remove(random.nextInt(candidates.size()));
            Block block = HEMATIC_FLUID;
            if (world.isAir(p) && block.getDefaultState().canPlaceAt(world, p)) {
                world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
    }
}
