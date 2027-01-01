package com.lesha_top1972.basedefense.item;

import com.lesha_top1972.basedefense.weapon.BloodthirsterSwordItem;
import com.lesha_top1972.basedefense.weapon.KatanaItem;
import com.lesha_top1972.basedefense.weapon.KatanaVariant;
import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.entity.ModEntities;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

/** Все предметы мода (кроме предметов-блоков, они в ModBlocks). */
public final class ModItems {

    /** Меч кровожада: урон 8, скорость 1.4; держать ЛКМ — замах двумя руками и удар сверху. */
    public static final Item BLOODTHIRSTER_SWORD = register("bloodthirster_sword",
            new BloodthirsterSwordItem(new Item.Settings().rarity(Rarity.EPIC)));

    /** Катана: серия из трёх ударов с рывком (урон 5 каждый), в покое — в ножнах у бедра. */
    public static final Item KATANA = register("katana", new KatanaItem(KatanaVariant.BASE, new Item.Settings()));
    public static final Item REFINED_KATANA = register("refined_katana",
            new KatanaItem(KatanaVariant.REFINED, new Item.Settings().rarity(Rarity.UNCOMMON)));
    public static final Item ANCIENT_KATANA = register("ancient_katana",
            new KatanaItem(KatanaVariant.ANCIENT, new Item.Settings().rarity(Rarity.EPIC)));

    /** Тесак Громового тигра: барабан на 6 патронов, взрывные удары (weapon/CleaverCombat). Выпадает с тигра. */
    public static final Item TIGER_CLEAVER = register("tiger_cleaver",
            new com.lesha_top1972.basedefense.weapon.CleaverItem(new Item.Settings().rarity(Rarity.EPIC).fireproof()));
    public static final Item SPEAR = register("spear", new com.lesha_top1972.basedefense.weapon.SpearItem());
    public static final Item BLOOD_BLADES = register("blood_blades", new com.lesha_top1972.basedefense.weapon.BloodBladesItem());
    public static final Item HAMMER = register("hammer", new com.lesha_top1972.basedefense.weapon.HammerItem());
    public static final Item TIGER_CARTRIDGE = register("tiger_cartridge", new Item(new Item.Settings()));

    public static final Item ADRENALINE_SYRINGE = register("adrenaline_syringe", new SyringeItem(SyringeItem.Formula.ADRENALINE));
    public static final Item NEUROSTIM_SYRINGE = register("neurostim_syringe", new SyringeItem(SyringeItem.Formula.NEUROSTIM));
    public static final Item OVERDRIVE_SYRINGE = register("overdrive_syringe", new SyringeItem(SyringeItem.Formula.OVERDRIVE));

    /** Яйца призыва врагов. */
    public static final Item IRON_ZOMBIE_SPAWN_EGG = register("iron_zombie_spawn_egg",
            new SpawnEggItem(ModEntities.IRON_ZOMBIE, 0x6B6F78, 0x8A1E1E, new Item.Settings()));

    public static final Item IRON_KNIGHT_SPAWN_EGG = register("iron_knight_spawn_egg",
            new SpawnEggItem(ModEntities.IRON_KNIGHT, 0xA4AAB2, 0xB01E23, new Item.Settings()));

    public static final Item FROST_ARCHER_SPAWN_EGG = register("frost_archer_spawn_egg",
            new SpawnEggItem(ModEntities.FROST_ARCHER, 0xEAF4FB, 0x3A92D6, new Item.Settings()));

    public static final Item TATTERED_LANCER_SPAWN_EGG = register("tattered_lancer_spawn_egg",
            new SpawnEggItem(ModEntities.TATTERED_LANCER, 0x22565A, 0xD6AC4A, new Item.Settings()));

    public static final Item BLOODTHIRSTER_SPAWN_EGG = register("bloodthirster_spawn_egg",
            new SpawnEggItem(ModEntities.BLOODTHIRSTER, 0x6E0614, 0x1A0A0E, new Item.Settings()));

    public static final Item BLOODLING_SPAWN_EGG = register("bloodling_spawn_egg",
            new SpawnEggItem(ModEntities.BLOODLING, 0x96101C, 0xE04A42, new Item.Settings()));

    public static final Item BLOOD_EGG_SPAWN_EGG = register("blood_egg_spawn_egg",
            new SpawnEggItem(ModEntities.BLOOD_EGG, 0x4C0614, 0xFF4838, new Item.Settings()));

    public static final Item CURB_SPAWN_EGG = register("curb_spawn_egg",
            new SpawnEggItem(ModEntities.CURB, 0x222228, 0xE88CDE, new Item.Settings()));

    public static final Item CURB_MINION_SPAWN_EGG = register("curb_minion_spawn_egg",
            new SpawnEggItem(ModEntities.CURB_MINION, 0x606466, 0x408CFF, new Item.Settings()));

    public static final Item NABAT_SPAWN_EGG = register("nabat_spawn_egg",
            new SpawnEggItem(ModEntities.NABAT, 0x624628, 0xFFB848, new Item.Settings()));

    public static final Item NABAT_BLADE_SPAWN_EGG = register("nabat_blade_spawn_egg",
            new SpawnEggItem(ModEntities.NABAT_BLADE, 0x7A5834, 0xE8C25A, new Item.Settings()));
    public static final Item SAPPER_SPAWN_EGG = register("sapper_spawn_egg",
            new SpawnEggItem(ModEntities.SAPPER, 0x2A2522, 0xC07038, new Item.Settings()));
    public static final Item THUNDER_TIGER_SPAWN_EGG = register("thunder_tiger_spawn_egg",
            new SpawnEggItem(ModEntities.THUNDER_TIGER, 0x7A1A1C, 0xE0B040, new Item.Settings()));
    public static final Item SIEGE_BEETLE_SPAWN_EGG = register("siege_beetle_spawn_egg",
            new SpawnEggItem(ModEntities.SIEGE_BEETLE, 0x281E1B, 0x8C5A34, new Item.Settings()));
    public static final Item BEETLE_MITE_SPAWN_EGG = register("beetle_mite_spawn_egg",
            new SpawnEggItem(ModEntities.BEETLE_MITE, 0x3A2A24, 0xC4562A, new Item.Settings()));
    public static final Item MIST_ENTITY_SPAWN_EGG = register("mist_entity_spawn_egg",
            new SpawnEggItem(ModEntities.MIST_ENTITY, 0xE6E6EA, 0x8E9098, new Item.Settings()));
    public static final Item BLOOD_ENTITY_SPAWN_EGG = register("blood_entity_spawn_egg",
            new SpawnEggItem(ModEntities.BLOOD_ENTITY, 0x160C0E, 0xC41620, new Item.Settings()));

    public static final Item BLOODLETTER_SPAWN_EGG = register("bloodletter_spawn_egg",
            new SpawnEggItem(ModEntities.BLOODLETTER, 0x1A0A0E, 0xB01226, new Item.Settings()));

    private ModItems() {
    }

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, new Identifier(Basedefense.MOD_ID, name), item);
    }

    public static final Item BRONZE_BOOK = register("bronze_skill_book", new com.lesha_top1972.basedefense.skill.SkillBook(50, 40, 10));
    public static final Item GOLD_BOOK = register("gold_skill_book", new com.lesha_top1972.basedefense.skill.SkillBook(35, 35, 30));
    public static final Item RUBY_BOOK = register("ruby_skill_book", new com.lesha_top1972.basedefense.skill.SkillBook(15, 25, 60));

    public static void init() {
        SyringeCooldowns.init();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(BRONZE_BOOK);
            entries.add(GOLD_BOOK);
            entries.add(RUBY_BOOK);
            entries.add(BLOODTHIRSTER_SWORD);
            entries.add(KATANA);
            entries.add(REFINED_KATANA);
            entries.add(ANCIENT_KATANA);
            entries.add(TIGER_CLEAVER);
            entries.add(SPEAR);
            entries.add(BLOOD_BLADES);
            entries.add(HAMMER);
            entries.add(TIGER_CARTRIDGE);
            entries.add(ADRENALINE_SYRINGE);
            entries.add(NEUROSTIM_SYRINGE);
            entries.add(OVERDRIVE_SYRINGE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> {
            entries.add(IRON_ZOMBIE_SPAWN_EGG);
            entries.add(IRON_KNIGHT_SPAWN_EGG);
            entries.add(FROST_ARCHER_SPAWN_EGG);
            entries.add(TATTERED_LANCER_SPAWN_EGG);
            entries.add(BLOODTHIRSTER_SPAWN_EGG);
            entries.add(BLOODLING_SPAWN_EGG);
            entries.add(BLOOD_EGG_SPAWN_EGG);
            entries.add(CURB_SPAWN_EGG);
            entries.add(CURB_MINION_SPAWN_EGG);
            entries.add(NABAT_SPAWN_EGG);
            entries.add(NABAT_BLADE_SPAWN_EGG);
            entries.add(SAPPER_SPAWN_EGG);
            entries.add(THUNDER_TIGER_SPAWN_EGG);
            entries.add(SIEGE_BEETLE_SPAWN_EGG);
            entries.add(BEETLE_MITE_SPAWN_EGG);
            entries.add(MIST_ENTITY_SPAWN_EGG);
            entries.add(BLOOD_ENTITY_SPAWN_EGG);
            entries.add(BLOODLETTER_SPAWN_EGG);
        });
    }
}
