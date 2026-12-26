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
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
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
    public static final Block HEMATIC_FLUID = deposit("hematic_fluid", 2, true);
    public static final Block ORGANIC_FILM = deposit("organic_film", 2, false);
    public static final Block BLOOD_COAGULATE = deposit("blood_coagulate", 5, false);
    public static final List<Block> FORMATIONS = List.of(HEMATIC_FLUID, ORGANIC_FILM, BLOOD_COAGULATE);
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

    private static Block deposit(String name, int height, boolean liquid) {
        AbstractBlock.Settings settings = AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED)
                .noCollision().nonOpaque().strength(0.1f).sounds(BlockSoundGroup.SLIME).dropsNothing();
        if (liquid) settings.liquid();
        Block block = Registry.register(Registries.BLOCK, id(name), new OrganicFormationBlock(settings, height, liquid));
        // Creative/test access only. In survival collecting requires future sampling equipment.
        registerItem(name, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, id(name), item);
    }

    public static void init() {
        Registry.register(Registries.ITEM_GROUP, id("chemistry"), FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.basedefense.chemistry"))
                .icon(() -> new ItemStack(JOURNAL)).entries((context, entries) -> {
                    entries.add(JOURNAL);
                    for (Mineral mineral : MINERALS) {
                        entries.add(mineral.raw());
                        entries.add(mineral.ore());
                        if (mineral.deepOre() != null) entries.add(mineral.deepOre());
                    }
                    FORMATIONS.forEach(entries::add);
                }).build());

        for (Mineral mineral : MINERALS) {
            feature(BiomeSelectors.foundInOverworld(), mineral.id());
        }
        feature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_OCEAN)), "rock_salt_ocean");
        feature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.includeByKey(
                BiomeKeys.DESERT, BiomeKeys.SAVANNA, BiomeKeys.SAVANNA_PLATEAU, BiomeKeys.WINDSWEPT_SAVANNA,
                BiomeKeys.JUNGLE, BiomeKeys.BAMBOO_JUNGLE, BiomeKeys.SPARSE_JUNGLE,
                BiomeKeys.BADLANDS, BiomeKeys.WOODED_BADLANDS, BiomeKeys.ERODED_BADLANDS)), "bauxite_warm");

        // AFTER_DEATH fires once for an actual server-side death, not on discard/hatching/retreat.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof BloodKin && entity.getWorld() instanceof ServerWorld world) {
                spawnFormations(world, entity);
            }
        });
        // All players, including late joiners, use one overworld PersistentState.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (player.isSpectator() || player.isCreative()) continue;
                ChemistryJournalState state = ChemistryJournalState.get(server);
                boolean changed = false;
                for (Mineral mineral : MINERALS) {
                    if (state.contains(mineral.id())) continue;
                    for (int slot = 0; slot < player.getInventory().size(); slot++) {
                        ItemStack stack = player.getInventory().getStack(slot);
                        if (stack.isOf(mineral.raw()) || stack.isOf(mineral.ore().asItem())
                                || (mineral.deepOre() != null && stack.isOf(mineral.deepOre().asItem()))) {
                            changed |= state.discover(mineral.id(), player);
                            break;
                        }
                    }
                }
                if (changed) ChemistryJournalState.broadcast(server, state);
            }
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

    public static ItemStack sourceIcon(String source) {
        for (Mineral mineral : MINERALS) if (mineral.id().equals(source)) return new ItemStack(mineral.raw());
        for (Block formation : FORMATIONS) {
            if (Registries.BLOCK.getId(formation).getPath().equals(source)) return new ItemStack(formation);
        }
        return ItemStack.EMPTY;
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
            Block block = FORMATIONS.get(random.nextInt(FORMATIONS.size()));
            if (world.isAir(p) && block.getDefaultState().canPlaceAt(world, p)) {
                world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
    }
}
