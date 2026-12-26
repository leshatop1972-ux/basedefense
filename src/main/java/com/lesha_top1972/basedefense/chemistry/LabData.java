package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import java.util.*;

/** Gameplay batches, not analytical concentrations or laboratory instructions. */
public final class LabData {
    public record Substance(String id, String formula, String phase, Item item) {}
    public record Source(String id, LabEquipment.Kind separator, List<String> components) {}
    public record Experiment(String id, String a, String b, String output) {}
    private static final Map<String, Substance> SUBSTANCES = new LinkedHashMap<>();
    private static final Map<String, Source> SOURCES = new LinkedHashMap<>();
    private static final Map<Item, String> VANILLA = new LinkedHashMap<>();
    private static final List<Experiment> EXPERIMENTS = new ArrayList<>();
    public static final Item POWDER = register("lab_ground_sample", new Item(new Item.Settings()) {
        @Override public Text getName(ItemStack stack) {
            String id = powderSource(stack);
            return id == null ? super.getName(stack) : Text.translatable("item.basedefense.lab_ground_named",
                    Text.translatable("screen.basedefense.chemistry.source." + id));
        }
    });
    static {
        substance("sulfur", "S₈", "solid");
        substance("silica", "SiO₂", "solid");
        substance("calcium_carbonate", "CaCO₃", "solid");
        substance("sodium_chloride", "NaCl", "solid");
        substance("potassium_chloride", "KCl", "solid");
        substance("magnesium_chloride", "MgCl₂", "solid");
        substance("calcium_sulfate", "CaSO₄", "solid");
        substance("aluminum_hydroxide", "Al(OH)₃", "solid");
        substance("aluminum_oxyhydroxide", "AlO(OH)", "solid");
        substance("iron_oxide", "Fe₂O₃", "solid");
        substance("titanium_dioxide", "TiO₂", "solid");
        substance("fluorapatite", "Ca₅(PO₄)₃F", "solid");
        substance("hydroxyapatite", "Ca₅(PO₄)₃OH", "solid");
        substance("zinc_sulfide", "ZnS", "solid");
        substance("pyrite", "FeS₂", "solid");
        substance("tin_dioxide", "SnO₂", "solid");
        substance("magnesium_carbonate", "MgCO₃", "solid");
        substance("dolomite", "CaMg(CO₃)₂", "solid");
        substance("manganese_dioxide", "MnO₂", "solid");
        substance("water", "H₂O", "liquid");
        substance("mineral_salts", "", "solid");
        substance("humic_fraction", "", "solid");
        substance("fulvic_fraction", "", "liquid");
        substance("protein", "", "solid");
        substance("lipids", "", "liquid");
        substance("glucose", "C₆H₁₂O₆", "solid");
        substance("hematic_pigment", "", "liquid");
        substance("unknown_hematic", "", "liquid");
        substance("polysaccharides", "", "solid");
        substance("organic_acids", "", "liquid");
        substance("dna_fraction", "", "solid");
        substance("chitin", "(C₈H₁₃NO₅)ₙ", "solid");
        substance("glucans", "", "solid");
        substance("ergosterol", "C₂₈H₄₄O", "solid");
        substance("trehalose", "C₁₂H₂₂O₁₁", "solid");
        substance("nitrogen", "N₂", "gas");
        substance("oxygen", "O₂", "gas");
        substance("argon", "Ar", "gas");
        substance("carbon_dioxide", "CO₂", "gas");
        substance("methane", "CH₄", "gas");
        substance("ethane", "C₂H₆", "gas");
        substance("propane", "C₃H₈", "gas");
        substance("butane", "C₄H₁₀", "gas");
        substance("pentane", "C₅H₁₂", "liquid");
        substance("geothermal_fraction", "", "gas");
        substance("light_hydrocarbons", "", "liquid");
        substance("middle_hydrocarbons", "", "liquid");
        substance("cyclic_hydrocarbons", "", "liquid");
        substance("aromatic_hydrocarbons", "", "liquid");
        substance("heavy_hydrocarbons", "", "liquid");
        substance("petroleum_resins", "", "solid");
        substance("asphaltenes", "", "solid");
        substance("sulfur_organics", "", "liquid");
        substance("sucrose", "C₁₂H₂₂O₁₁", "solid");
        substance("cellulose", "(C₆H₁₀O₅)ₙ", "solid");
        substance("starch", "(C₆H₁₀O₅)ₙ", "solid");
        substance("fructose", "C₆H₁₂O₆", "solid");
        substance("malic_acid", "C₄H₆O₅", "solid");
        substance("pectin", "", "solid");
        substance("lignin", "", "solid");
        substance("hemicellulose", "", "solid");
        substance("wax", "", "solid");
        substance("fatty_acids", "", "liquid");
        substance("lactose", "C₁₂H₂₂O₁₁", "solid");
        substance("casein", "", "solid");
        substance("lecithin", "", "liquid");
        substance("plant_oil", "", "liquid");
        substance("chlorophyll", "", "solid");
        substance("salt_solution", "", "liquid");
        substance("sugar_solution", "", "liquid");
        substance("starch_suspension", "", "liquid");
        substance("mixed_residue", "", "solid");
        source("sulfur", LabEquipment.Kind.FILTER, "sulfur", "silica", "calcium_carbonate");
        source("rock_salt", LabEquipment.Kind.FILTER, "sodium_chloride", "potassium_chloride", "magnesium_chloride", "calcium_sulfate");
        source("bauxite", LabEquipment.Kind.FILTER, "aluminum_hydroxide", "aluminum_oxyhydroxide", "iron_oxide", "silica", "titanium_dioxide");
        source("apatite", LabEquipment.Kind.FILTER, "fluorapatite", "hydroxyapatite", "calcium_carbonate");
        source("sphalerite", LabEquipment.Kind.FILTER, "zinc_sulfide", "pyrite", "iron_oxide");
        source("cassiterite", LabEquipment.Kind.FILTER, "tin_dioxide", "silica", "iron_oxide");
        source("magnesite", LabEquipment.Kind.FILTER, "magnesium_carbonate", "calcium_carbonate", "dolomite");
        source("pyrolusite", LabEquipment.Kind.FILTER, "manganese_dioxide", "iron_oxide", "silica");
        source("mineral_growth", LabEquipment.Kind.FILTER, "calcium_carbonate", "silica", "calcium_sulfate", "magnesium_carbonate");
        source("freshwater", LabEquipment.Kind.FILTER, "water", "mineral_salts");
        source("seawater", LabEquipment.Kind.FILTER, "water", "sodium_chloride", "magnesium_chloride", "potassium_chloride", "mineral_salts");
        source("swamp_water", LabEquipment.Kind.FILTER, "water", "humic_fraction", "fulvic_fraction", "iron_oxide");
        source("mineral_water", LabEquipment.Kind.FILTER, "water", "mineral_salts", "calcium_carbonate", "magnesium_carbonate");
        source("brine", LabEquipment.Kind.FILTER, "water", "sodium_chloride", "potassium_chloride", "magnesium_chloride", "calcium_sulfate");
        source("organic_film", LabEquipment.Kind.CENTRIFUGE, "polysaccharides", "protein", "lipids", "organic_acids", "dna_fraction", "water");
        source("fungal_growth", LabEquipment.Kind.CENTRIFUGE, "chitin", "glucans", "ergosterol", "trehalose", "protein", "lipids", "water");
        source("hematic_fluid", LabEquipment.Kind.CENTRIFUGE, "water", "protein", "lipids", "glucose", "hematic_pigment", "mineral_salts", "unknown_hematic");
        source("blood_coagulate", LabEquipment.Kind.CENTRIFUGE, "protein", "hematic_pigment", "lipids", "water");
        source("crude_oil", LabEquipment.Kind.FRACTIONATOR, "light_hydrocarbons", "middle_hydrocarbons", "cyclic_hydrocarbons", "aromatic_hydrocarbons", "heavy_hydrocarbons", "petroleum_resins", "asphaltenes", "sulfur_organics");
        source("atmospheric_air", LabEquipment.Kind.FRACTIONATOR, "nitrogen", "oxygen", "argon", "carbon_dioxide", "water");
        source("natural_gas_vent", LabEquipment.Kind.FRACTIONATOR, "methane", "ethane", "propane", "butane", "pentane", "nitrogen", "carbon_dioxide");
        source("carbon_dioxide_vent", LabEquipment.Kind.FRACTIONATOR, "carbon_dioxide", "nitrogen", "water");
        source("geothermal_vent", LabEquipment.Kind.FRACTIONATOR, "water", "carbon_dioxide", "nitrogen", "geothermal_fraction");
        source("sugar_cane", LabEquipment.Kind.CENTRIFUGE, "sucrose", "cellulose", "water");
        source("potato", LabEquipment.Kind.CENTRIFUGE, "starch", "protein", "water");
        source("wheat", LabEquipment.Kind.CENTRIFUGE, "starch", "protein");
        source("apple", LabEquipment.Kind.CENTRIFUGE, "fructose", "glucose", "malic_acid", "pectin", "water");
        source("wood", LabEquipment.Kind.CENTRIFUGE, "cellulose", "lignin", "hemicellulose");
        source("honey", LabEquipment.Kind.CENTRIFUGE, "fructose", "glucose", "water");
        source("honeycomb", LabEquipment.Kind.CENTRIFUGE, "wax", "fatty_acids");
        source("milk", LabEquipment.Kind.CENTRIFUGE, "lactose", "casein", "lipids", "water");
        source("egg", LabEquipment.Kind.CENTRIFUGE, "protein", "lipids", "lecithin", "water");
        source("seeds", LabEquipment.Kind.CENTRIFUGE, "plant_oil", "protein");
        source("leaves", LabEquipment.Kind.CENTRIFUGE, "chlorophyll", "cellulose", "water");
        vanilla(Items.SUGAR_CANE, "sugar_cane");
        vanilla(Items.POTATO, "potato");
        vanilla(Items.WHEAT, "wheat");
        vanilla(Items.APPLE, "apple");
        vanilla(Items.HONEY_BOTTLE, "honey");
        vanilla(Items.HONEYCOMB, "honeycomb");
        vanilla(Items.MILK_BUCKET, "milk");
        vanilla(Items.EGG, "egg");
        vanilla(Items.WHEAT_SEEDS, "seeds");
        EXPERIMENTS.add(new Experiment("salt_solution", "sodium_chloride", "water", "salt_solution"));
        EXPERIMENTS.add(new Experiment("sugar_solution", "sucrose", "water", "sugar_solution"));
        EXPERIMENTS.add(new Experiment("starch_suspension", "starch", "water", "starch_suspension"));
    }
    private LabData() {}
    static void init() {}
    private static Item register(String id, Item item) { return Registry.register(Registries.ITEM, Chemistry.id(id), item); }
    private static void substance(String id, String formula, String phase) {
        Item item = register("lab_" + id, new Item(new Item.Settings()) {
            @Override public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
                if (!formula.isEmpty()) tooltip.add(Text.literal(formula).formatted(Formatting.AQUA));
                tooltip.add(Text.translatable("screen.basedefense.chemistry.phase." + phase).formatted(Formatting.GRAY));
            }
        });
        SUBSTANCES.put(id, new Substance(id, formula, phase, item));
    }
    private static void source(String id, LabEquipment.Kind kind, String... components) {
        SOURCES.put(id, new Source(id, kind, List.of(components)));
    }
    private static void vanilla(Item item, String source) { VANILLA.put(item, source); }
    public static Collection<Substance> substances() { return Collections.unmodifiableCollection(SUBSTANCES.values()); }
    public static Collection<Source> sources() { return Collections.unmodifiableCollection(SOURCES.values()); }
    public static List<Experiment> experiments() { return List.copyOf(EXPERIMENTS); }
    public static Source source(String id) { return SOURCES.get(id); }
    public static Substance substance(String id) { return SUBSTANCES.get(id); }
    public static Experiment experiment(String id) { return EXPERIMENTS.stream().filter(e -> e.id().equals(id)).findFirst().orElse(null); }
    public static String substanceId(ItemStack stack) {
        for (Substance s : SUBSTANCES.values()) if (stack.isOf(s.item())) return s.id();
        return null;
    }
    public static Experiment experiment(ItemStack a, ItemStack b) {
        String x = substanceId(a), y = substanceId(b);
        if (x == null || y == null) return null;
        return EXPERIMENTS.stream().filter(e -> (e.a().equals(x) && e.b().equals(y)) || (e.a().equals(y) && e.b().equals(x))).findFirst().orElse(null);
    }
    public static ItemStack product(String id) { return new ItemStack(SUBSTANCES.get(id).item()); }
    public static boolean mineral(String id) { return id != null && Chemistry.MINERALS.stream().anyMatch(m -> m.id().equals(id)); }
    public static String powderSource(ItemStack stack) {
        if (!stack.isOf(POWDER) || !stack.hasNbt()) return null;
        String id = stack.getNbt().getString("Source");
        return mineral(id) ? id : null;
    }
    public static ItemStack powder(String id) {
        ItemStack stack = new ItemStack(POWDER);
        stack.getOrCreateNbt().putString("Source", id);
        return stack;
    }
    public static String sourceId(ItemStack stack) {
        if (stack.getItem() instanceof ChemistrySamples.SampleItem sample) return sample.source();
        if (stack.isOf(POWDER)) return powderSource(stack);
        for (Chemistry.Mineral m : Chemistry.MINERALS) if (stack.isOf(m.raw())) return m.id();
        if (stack.isIn(ItemTags.LOGS)) return "wood";
        if (stack.isIn(ItemTags.LEAVES)) return "leaves";
        return VANILLA.get(stack.getItem());
    }
    public static ItemStack vanillaIcon(String id) {
        if ("wood".equals(id)) return new ItemStack(Items.OAK_LOG);
        if ("leaves".equals(id)) return new ItemStack(Items.OAK_LEAVES);
        for (var e : VANILLA.entrySet()) if (e.getValue().equals(id)) return new ItemStack(e.getKey());
        return ItemStack.EMPTY;
    }
    public static ItemStack returnedContainer(ItemStack input) {
        if (input.getItem() instanceof ChemistrySamples.SampleItem sample) {
            return new ItemStack(switch (sample.phase()) {
                case SOLID -> ChemistrySamples.JAR; case LIQUID -> ChemistrySamples.BOTTLE; case GAS -> ChemistrySamples.CYLINDER;
            });
        }
        if (input.isOf(Items.MILK_BUCKET)) return new ItemStack(Items.BUCKET);
        if (input.isOf(Items.HONEY_BOTTLE)) return new ItemStack(Items.GLASS_BOTTLE);
        return ItemStack.EMPTY;
    }
}
