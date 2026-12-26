package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The collection phase uses stable item ids and fixed amounts, ready for future processing recipes. */
public final class ChemistrySamples {
    public enum Phase {
        SOLID("mass"), LIQUID("volume"), GAS("volume");
        final String unit;
        Phase(String unit) { this.unit = unit; }
    }
    private static final Map<String, SampleItem> SAMPLES = new LinkedHashMap<>();
    public static final Item SPATULA = register("sampling_spatula", new SamplingSpatulaItem(new Item.Settings().maxDamage(128)));
    public static final Item JAR = register("specimen_jar", new ContainerItem(new Item.Settings().maxCount(16), "jar"));
    public static final Item BOTTLE = register("sample_bottle", new SampleBottleItem(new Item.Settings().maxCount(16)));
    public static final Item GAS_SAMPLER = register("gas_sampler", new GasSamplerItem(new Item.Settings().maxDamage(128)));
    public static final Item CYLINDER = register("gas_cylinder", new ContainerItem(new Item.Settings().maxCount(8), "cylinder"));

    private static final SoundEvent SOLID_SOUND = sound("sample_solid");
    private static final SoundEvent LIQUID_SOUND = sound("sample_liquid");
    private static final SoundEvent GAS_SOUND = sound("sample_gas");

    static {
        sample("organic_film", Phase.SOLID, 25);
        sample("fungal_growth", Phase.SOLID, 50);
        sample("mineral_growth", Phase.SOLID, 50);
        sample("blood_coagulate", Phase.SOLID, 50);
        for (String source : List.of("hematic_fluid", "mineral_water", "brine", "crude_oil",
                "freshwater", "seawater", "swamp_water")) sample(source, Phase.LIQUID, 250);
        for (String source : List.of("geothermal_vent", "carbon_dioxide_vent", "natural_gas_vent",
                "atmospheric_air")) sample(source, Phase.GAS, 1000);
    }

    private ChemistrySamples() {}
    static void init() {}
    public static List<Item> tools() { return List.of(SPATULA, JAR, BOTTLE, GAS_SAMPLER, CYLINDER); }
    public static List<Item> samples() { return new ArrayList<>(SAMPLES.values()); }
    public static SampleItem get(String source) { return SAMPLES.get(source); }

    public static String category(String source) {
        if (source.equals("mineral_growth") || Chemistry.MINERALS.stream().anyMatch(m -> m.id().equals(source))) return "minerals";
        SampleItem item = get(source);
        if (item == null) return "organic";
        return switch (item.phase()) {
            case SOLID -> "organic";
            case LIQUID -> "liquids";
            case GAS -> "gases";
        };
    }

    private static Item register(String name, Item item) { return Registry.register(Registries.ITEM, Chemistry.id(name), item); }
    private static SoundEvent sound(String name) {
        var id = Chemistry.id("chemistry." + name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }
    private static void sample(String source, Phase phase, int amount) {
        SampleItem item = new SampleItem(new Item.Settings().maxCount(phase == Phase.GAS ? 8 : 16), source, phase, amount);
        register("sample_" + source, item);
        SAMPLES.put(source, item);
    }

    public static final class SampleItem extends Item {
        private final String source;
        private final Phase phase;
        private final int amount;
        SampleItem(Settings settings, String source, Phase phase, int amount) {
            super(settings); this.source = source; this.phase = phase; this.amount = amount;
        }
        public String source() { return source; }
        public Phase phase() { return phase; }
        public int amount() { return amount; }
        public Text measure() { return Text.translatable("tooltip.basedefense.chemistry." + phase.unit, amount); }
        @Override
        public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
            tooltip.add(measure().copy().formatted(Formatting.AQUA));
            tooltip.add(Text.translatable("tooltip.basedefense.chemistry.sample_catalog").formatted(Formatting.GRAY));
        }
    }

    private static final class ContainerItem extends Item {
        private final String kind;
        ContainerItem(Settings settings, String kind) { super(settings); this.kind = kind; }
        @Override public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
            tooltip.add(Text.translatable("tooltip.basedefense.chemistry." + kind).formatted(Formatting.GRAY));
        }
    }

    static ItemStack findContainer(ServerPlayerEntity player, Item type) {
        if (player.getOffHandStack().isOf(type)) return player.getOffHandStack();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isOf(type)) return stack;
        }
        return ItemStack.EMPTY;
    }

    static void notifyMissing(ServerPlayerEntity player, Item container) {
        player.sendMessage(Text.translatable("message.basedefense.chemistry.need_container", container.getName()), true);
    }

    static void award(ServerPlayerEntity player, SampleItem sample, Vec3d point) {
        ChemistryJournalState state = ChemistryJournalState.get(player.getServer());
        if (state.acquire(sample.source(), player)) ChemistryJournalState.broadcast(player.getServer(), state);
        player.sendMessage(Text.translatable("message.basedefense.chemistry.collected", sample.getName(), sample.measure()), true);
        ServerWorld world = player.getServerWorld();
        SoundEvent sound = switch (sample.phase()) {
            case SOLID -> SOLID_SOUND; case LIQUID -> LIQUID_SOUND; case GAS -> GAS_SOUND;
        };
        world.playSound(null, point.x, point.y, point.z, sound, SoundCategory.PLAYERS, .65f, .94f + world.getRandom().nextFloat() * .12f);
        switch (sample.phase()) {
            case SOLID -> world.spawnParticles(ParticleTypes.POOF, point.x, point.y, point.z, 3, .1, .04, .1, .01);
            case LIQUID -> world.spawnParticles(ParticleTypes.SPLASH, point.x, point.y, point.z, 4, .05, .04, .05, .02);
            case GAS -> world.spawnParticles(ParticleTypes.CLOUD, point.x, point.y, point.z, 3, .08, .08, .08, .012);
        }
    }

    static boolean canModify(ServerPlayerEntity player, BlockPos pos) {
        return player.canModifyBlocks() && player.getWorld().canPlayerModifyAt(player, pos);
    }

    public static ItemStack displayStack(String source) {
        SampleItem sample = get(source);
        return sample != null ? new ItemStack(sample) : Chemistry.sourceIcon(source);
    }
}
