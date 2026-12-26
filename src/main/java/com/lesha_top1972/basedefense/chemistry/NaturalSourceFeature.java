package com.lesha_top1972.basedefense.chemistry;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finite deposits in ordinary terrain. Features only place in air or replace ordinary base stone; ores and flora are preserved. */
final class NaturalSourceFeature extends Feature<DefaultFeatureConfig> {
    enum Kind {
        FILM("organic_film", 0, 320),
        FUNGUS("fungal_growth", -32, 48),
        MINERAL("mineral_growth", -56, 40),
        SPRING("mineral_water", -40, 40),
        BRINE("brine", -24, 48),
        OIL("crude_oil", -56, 16),
        GEOTHERMAL("geothermal_vent", -60, -8),
        CO2("carbon_dioxide_vent", -48, 32),
        GAS("natural_gas_vent", -56, 16);

        final String id;
        final int minY;
        final int maxY;
        Kind(String id, int minY, int maxY) { this.id = id; this.minY = minY; this.maxY = maxY; }

        Block block() {
            return switch (this) {
                case FILM -> Chemistry.ORGANIC_FILM;
                case FUNGUS -> Chemistry.FUNGAL_GROWTH;
                case MINERAL -> Chemistry.MINERAL_GROWTH;
                case SPRING -> Chemistry.MINERAL_WATER;
                case BRINE -> Chemistry.BRINE;
                case OIL -> Chemistry.CRUDE_OIL;
                case GEOTHERMAL -> Chemistry.GEOTHERMAL_VENT;
                case CO2 -> Chemistry.CARBON_DIOXIDE_VENT;
                case GAS -> Chemistry.NATURAL_GAS_VENT;
            };
        }
    }

    private final Kind kind;
    private NaturalSourceFeature(Kind kind) {
        super(DefaultFeatureConfig.CODEC);
        this.kind = kind;
    }

    static void registerAll() {
        for (Kind kind : Kind.values()) {
            Registry.register(Registries.FEATURE, Chemistry.id("source_" + kind.id), new NaturalSourceFeature(kind));
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),
                    kind == Kind.FILM ? GenerationStep.Feature.VEGETAL_DECORATION : GenerationStep.Feature.UNDERGROUND_DECORATION,
                    RegistryKey.of(RegistryKeys.PLACED_FEATURE, Chemistry.id("source_" + kind.id)));
        }
        // Independently placed extra attempts in appropriate wet biomes. General placement still checks actual water.
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(
                        BiomeSelectors.includeByKey(BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP)
                                .or(BiomeSelectors.tag(BiomeTags.IS_RIVER)).or(BiomeSelectors.tag(BiomeTags.IS_BEACH))),
                GenerationStep.Feature.VEGETAL_DECORATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Chemistry.id("source_organic_film_wet")));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_OCEAN)),
                GenerationStep.Feature.UNDERGROUND_DECORATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Chemistry.id("source_brine_ocean")));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld().and(BiomeSelectors.includeByKey(BiomeKeys.LUSH_CAVES)),
                GenerationStep.Feature.UNDERGROUND_DECORATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, Chemistry.id("source_fungal_growth_lush")));
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        BlockPos origin = context.getOrigin();
        Random random = context.getRandom();
        if (kind == Kind.FILM) return shoreline(world, origin, random);

        // Choose several local columns. Scan a bounded vertical range for an actual exposed cave surface.
        for (int attempt = 0; attempt < 10; attempt++) {
            int dx = attempt == 0 ? 0 : random.nextInt(7) - 3;
            int dz = attempt == 0 ? 0 : random.nextInt(7) - 3;
            for (int offset = 0; offset <= 12; offset++) {
                if (tryCave(world, origin.add(dx, offset, dz), random)) return true;
                if (offset != 0 && tryCave(world, origin.add(dx, -offset, dz), random)) return true;
            }
        }
        return false;
    }

    private boolean tryCave(StructureWorldAccess world, BlockPos pos, Random random) {
        if (!inside(world, pos) || pos.getY() < kind.minY || pos.getY() > kind.maxY || !world.isAir(pos)) return false;
        // Surface and tree canopy are excluded. Only generate under at least six blocks of terrain.
        if (world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) - pos.getY() < 6) return false;

        if (kind == Kind.MINERAL) {
            List<Direction> directions = new ArrayList<>();
            for (Direction face : Direction.Type.HORIZONTAL) {
                BlockPos support = pos.offset(face.getOpposite());
                if (world.getBlockState(support).isIn(BlockTags.BASE_STONE_OVERWORLD)
                        && world.getBlockState(support).isSideSolidFullSquare(world, support, face)) directions.add(face);
            }
            if (directions.isEmpty()) return false;
            Direction face = directions.get(random.nextInt(directions.size()));
            BlockState state = kind.block().getDefaultState().with(MineralGrowthBlock.FACING, face);
            if (!world.setBlockState(pos, state, Block.NOTIFY_LISTENERS)) return false;
            // Occasionally add a neighboring cluster on the same wall.
            if (random.nextBoolean()) {
                BlockPos neighbor = pos.offset(face.rotateYClockwise());
                BlockPos support = neighbor.offset(face.getOpposite());
                if (inside(world, neighbor) && world.isAir(neighbor)
                        && world.getBlockState(support).isIn(BlockTags.BASE_STONE_OVERWORLD)
                        && state.canPlaceAt(world, neighbor)) {
                    world.setBlockState(neighbor, state, Block.NOTIFY_LISTENERS);
                }
            }
            return true;
        }

        BlockPos floor = pos.down();
        BlockState ground = world.getBlockState(floor);
        if (!ground.isSideSolidFullSquare(world, floor, Direction.UP)) return false;
        if (kind == Kind.FUNGUS) {
            boolean suitable = ground.isIn(BlockTags.BASE_STONE_OVERWORLD) || ground.isIn(BlockTags.DIRT)
                    || ground.isOf(Blocks.MOSS_BLOCK) || ground.isOf(Blocks.CLAY) || ground.isOf(Blocks.MUD);
            if (!suitable) return false;
            boolean damp = world.getBiome(pos).matchesKey(BiomeKeys.LUSH_CAVES)
                    || ground.isOf(Blocks.MOSS_BLOCK) || ground.isOf(Blocks.CLAY) || ground.isOf(Blocks.MUD)
                    || nearWater(world, pos, 3);
            return damp && patches(world, pos, random, kind.block(), 1 + random.nextInt(3), false);
        }

        if (!ground.isIn(BlockTags.BASE_STONE_OVERWORLD)) return false;
        if (kind == Kind.SPRING || kind == Kind.BRINE || kind == Kind.OIL) return pool(world, floor, random);
        // Vents replace only ordinary rock at the exposed cave floor.
        return world.setBlockState(floor, kind.block().getDefaultState(), Block.NOTIFY_LISTENERS);
    }

    private static boolean shoreline(StructureWorldAccess world, BlockPos origin, Random random) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = origin.getX() + random.nextInt(7) - 3;
            int z = origin.getZ() + random.nextInt(7) - 3;
            int surface = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z);
            for (int dy = 0; dy >= -2; dy--) {
                BlockPos pos = new BlockPos(x, surface + dy, z);
                if (shoreCell(world, pos)) {
                    if (patches(world, pos, random, Chemistry.ORGANIC_FILM, 1 + random.nextInt(4), true)) return true;
                }
            }
        }
        return false;
    }

    private static boolean shoreCell(StructureWorldAccess world, BlockPos pos) {
        if (!inside(world, pos) || !world.isAir(pos)) return false;
        BlockState ground = world.getBlockState(pos.down());
        if (!(ground.isIn(BlockTags.DIRT) || ground.isIn(BlockTags.BASE_STONE_OVERWORLD)
                || ground.isOf(Blocks.SAND) || ground.isOf(Blocks.RED_SAND) || ground.isOf(Blocks.GRAVEL)
                || ground.isOf(Blocks.MUD) || ground.isOf(Blocks.CLAY))) return false;
        return ground.isSideSolidFullSquare(world, pos.down(), Direction.UP) && nearWater(world, pos, 3);
    }

    private static boolean patches(StructureWorldAccess world, BlockPos pos, Random random, Block block, int target, boolean shore) {
        BlockState state = block.getDefaultState();
        if (!world.isAir(pos) || !state.canPlaceAt(world, pos)) return false;
        if (!world.setBlockState(pos, state, Block.NOTIFY_LISTENERS)) return false;
        int placed = 1;
        for (int i = 0; i < 14 && placed < target; i++) {
            BlockPos next = pos.add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            if (!inside(world, next) || !world.isAir(next) || !state.canPlaceAt(world, next)) continue;
            if (shore && !shoreCell(world, next)) continue;
            if (!shore) {
                BlockState ground = world.getBlockState(next.down());
                if (!(ground.isIn(BlockTags.BASE_STONE_OVERWORLD) || ground.isIn(BlockTags.DIRT)
                        || ground.isOf(Blocks.MOSS_BLOCK) || ground.isOf(Blocks.CLAY) || ground.isOf(Blocks.MUD))) continue;
            }
            if (world.setBlockState(next, state, Block.NOTIFY_LISTENERS)) placed++;
        }
        return true;
    }

    /** A shallow, contiguous basin carved only out of natural stone, with a solid floor below each cell. */
    private boolean pool(StructureWorldAccess world, BlockPos origin, Random random) {
        if (!poolCell(world, origin)) return false;
        int target = 3 + random.nextInt(4);
        List<BlockPos> cells = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> frontier = new ArrayList<>();
        cells.add(origin.toImmutable());
        seen.add(origin.toImmutable());
        addPoolNeighbors(world, origin, origin, seen, frontier);
        while (cells.size() < target && !frontier.isEmpty()) {
            BlockPos next = frontier.remove(random.nextInt(frontier.size()));
            cells.add(next);
            addPoolNeighbors(world, origin, next, seen, frontier);
        }
        if (cells.size() < 2) return false;
        BlockState fluid = kind.block().getDefaultState();
        for (BlockPos cell : cells) world.setBlockState(cell, fluid, Block.NOTIFY_LISTENERS);

        if (kind == Kind.BRINE) {
            // Rock salt on the visible rim makes the brine's mineral origin clear.
            Chemistry.Mineral salt = Chemistry.MINERALS.get(1);
            int added = 0;
            for (BlockPos cell : cells) {
                for (Direction d : Direction.Type.HORIZONTAL) {
                    if (added >= 3) break;
                    BlockPos rim = cell.offset(d);
                    BlockState old = world.getBlockState(rim);
                    if (!inside(world, rim) || !old.isIn(BlockTags.BASE_STONE_OVERWORLD) || !world.isAir(rim.up())) continue;
                    Block ore = old.isOf(Blocks.DEEPSLATE) || old.isOf(Blocks.TUFF) ? salt.deepOre() : salt.ore();
                    if (world.setBlockState(rim, ore.getDefaultState(), Block.NOTIFY_LISTENERS)) added++;
                }
            }
        }
        return true;
    }

    private static void addPoolNeighbors(StructureWorldAccess world, BlockPos origin, BlockPos cell,
                                         Set<BlockPos> seen, List<BlockPos> frontier) {
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockPos next = cell.offset(d);
            if (Math.abs(next.getX() - origin.getX()) > 2 || Math.abs(next.getZ() - origin.getZ()) > 2) continue;
            if (seen.add(next) && poolCell(world, next)) frontier.add(next);
        }
    }

    private static boolean poolCell(StructureWorldAccess world, BlockPos cell) {
        if (!inside(world, cell) || !world.isAir(cell.up()) || !world.getBlockState(cell).isIn(BlockTags.BASE_STONE_OVERWORLD)) return false;
        BlockPos ground = cell.down();
        return world.getBlockState(ground).isSideSolidFullSquare(world, ground, Direction.UP);
    }

    private static boolean nearWater(StructureWorldAccess world, BlockPos pos, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos sample = pos.add(dx, dy, dz);
                    if (inside(world, sample) && world.getFluidState(sample).isIn(FluidTags.WATER)) return true;
                }
            }
        }
        return false;
    }

    private static boolean inside(StructureWorldAccess world, BlockPos pos) {
        return pos.getY() > world.getBottomY() && pos.getY() < world.getTopY() - 1;
    }
}
