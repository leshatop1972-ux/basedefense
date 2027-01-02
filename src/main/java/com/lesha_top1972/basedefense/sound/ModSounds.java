package com.lesha_top1972.basedefense.sound;

import com.lesha_top1972.basedefense.Basedefense;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Свои звуки мода (файлы — assets/basedefense/sounds, список — sounds.json; создаёт tools/curb_sounds.py). */
public final class ModSounds {

    public static final SoundEvent SYRINGE_READY = register("item.syringe.ready");
    public static final SoundEvent SYRINGE_CONTACT = register("item.syringe.contact");
    public static final SoundEvent SYRINGE_PRESS = register("item.syringe.press");
    public static final SoundEvent SYRINGE_RELEASE = register("item.syringe.release");

    /** Реактивная струя из локтя Бордюра разгоняется (≈1.6 с). */
    public static final SoundEvent CURB_JET_CHARGE = register("entity.curb.jet_charge");
    /** Рывок на реактивной тяге: хлопок и свист. */
    public static final SoundEvent CURB_JET_BURST = register("entity.curb.jet_burst");

    // --- Набат (синтез — tools/nabat_sounds.py) ---
    public static final SoundEvent NABAT_TOLL = register("entity.nabat.toll");
    public static final SoundEvent NABAT_GATHER = register("entity.nabat.gather");
    public static final SoundEvent NABAT_CHIME = register("entity.nabat.chime");
    public static final SoundEvent NABAT_SUMMON = register("entity.nabat.summon");
    public static final SoundEvent NABAT_WING = register("entity.nabat.wing");
    public static final SoundEvent NABAT_CRASH = register("entity.nabat.crash");
    public static final SoundEvent NABAT_SLAM = register("entity.nabat.slam");
    public static final SoundEvent NABAT_QUAKE = register("entity.nabat.quake");
    public static final SoundEvent NABAT_REQUIEM = register("entity.nabat.requiem");
    public static final SoundEvent NABAT_REQUIEM_BREAK = register("entity.nabat.requiem_break");
    public static final SoundEvent NABAT_HEAL = register("entity.nabat.heal");
    public static final SoundEvent NABAT_DOME_HIT = register("entity.nabat.dome_hit");
    public static final SoundEvent NABAT_MARK = register("entity.nabat.mark");
    public static final SoundEvent NABAT_BELL_LAND = register("entity.nabat.bell_land");
    public static final SoundEvent NABAT_BELL_HUM = register("entity.nabat.bell_hum");
    public static final SoundEvent NABAT_BELL_BREAK = register("entity.nabat.bell_break");
    public static final SoundEvent NABAT_CAPTIVE = register("entity.nabat.captive");
    public static final SoundEvent NABAT_SOUL = register("entity.nabat.soul");
    public static final SoundEvent NABAT_SOUL_DASH = register("entity.nabat.soul_dash");
    public static final SoundEvent NABAT_SOUL_POP = register("entity.nabat.soul_pop");
    public static final SoundEvent NABAT_RELIQUARY = register("entity.nabat.reliquary");
    public static final SoundEvent NABAT_CHAIN_BREAK = register("entity.nabat.chain_break");
    public static final SoundEvent NABAT_CRACK = register("entity.nabat.crack");
    public static final SoundEvent NABAT_INTRO = register("entity.nabat.intro");
    public static final SoundEvent NABAT_DEATH = register("entity.nabat.death");
    public static final SoundEvent NABAT_AMBIENT = register("entity.nabat.ambient");
    public static final SoundEvent NABAT_HURT = register("entity.nabat.hurt");
    public static final SoundEvent NABAT_SWING = register("entity.nabat.swing");
    public static final SoundEvent BLADE_SWING = register("entity.nabat_blade.swing");
    public static final SoundEvent BLADE_PARRY = register("entity.nabat_blade.parry");
    public static final SoundEvent BLADE_STEP = register("entity.nabat_blade.step");
    public static final SoundEvent BLADE_HURT = register("entity.nabat_blade.hurt");
    public static final SoundEvent BLADE_DEATH = register("entity.nabat_blade.death");
    public static final SoundEvent BLADE_ASSEMBLE = register("entity.nabat_blade.assemble");

    // Подкопщик (tools/sapper_sounds.py)
    public static final SoundEvent SAPPER_DIG = register("entity.sapper.dig");
    public static final SoundEvent SAPPER_CRUMBLE = register("entity.sapper.crumble");
    public static final SoundEvent SAPPER_EMERGE = register("entity.sapper.emerge");
    public static final SoundEvent SAPPER_LIGHT = register("entity.sapper.light");
    public static final SoundEvent SAPPER_FUSE = register("entity.sapper.fuse");
    public static final SoundEvent SAPPER_BOMB = register("entity.sapper.bomb");
    public static final SoundEvent SAPPER_BLAST = register("entity.sapper.blast");
    public static final SoundEvent SAPPER_SMOKE = register("entity.sapper.smoke");
    public static final SoundEvent SAPPER_AMBIENT = register("entity.sapper.ambient");
    public static final SoundEvent SAPPER_STEP = register("entity.sapper.step");
    public static final SoundEvent SAPPER_JAB = register("entity.sapper.jab");
    public static final SoundEvent SAPPER_SNUFF = register("entity.sapper.snuff");
    public static final SoundEvent SAPPER_THROW = register("entity.sapper.throw");
    public static final SoundEvent SAPPER_HURT = register("entity.sapper.hurt");
    public static final SoundEvent SAPPER_DEATH = register("entity.sapper.death");

    // Осадный жук, маленький жук, яйцо (tools/beetle_sounds.py)
    public static final SoundEvent BEETLE_STEP = register("entity.siege_beetle.step");
    public static final SoundEvent BEETLE_SCRAPE = register("entity.siege_beetle.scrape");
    public static final SoundEvent BEETLE_AMBIENT = register("entity.siege_beetle.ambient");
    public static final SoundEvent BEETLE_ROAR = register("entity.siege_beetle.roar");
    public static final SoundEvent BEETLE_RAM = register("entity.siege_beetle.ram");
    public static final SoundEvent BEETLE_HORN_SWING = register("entity.siege_beetle.horn_swing");
    public static final SoundEvent BEETLE_HORN_HIT = register("entity.siege_beetle.horn_hit");
    public static final SoundEvent BEETLE_MANDIBLE = register("entity.siege_beetle.mandible");
    public static final SoundEvent BEETLE_LAY = register("entity.siege_beetle.lay");
    public static final SoundEvent BEETLE_HURT = register("entity.siege_beetle.hurt");
    public static final SoundEvent BEETLE_DEATH = register("entity.siege_beetle.death");
    public static final SoundEvent BEETLE_HATCH = register("entity.beetle_egg.hatch");
    public static final SoundEvent MITE_AMBIENT = register("entity.beetle_mite.ambient");
    public static final SoundEvent MITE_STEP = register("entity.beetle_mite.step");
    public static final SoundEvent MITE_BITE = register("entity.beetle_mite.bite");
    public static final SoundEvent MITE_DEATH = register("entity.beetle_mite.death");

    // Железный зомби, железный рыцарь (урон), Бордюр и прислужник (tools/iron_sounds.py)
    public static final SoundEvent IRON_ZOMBIE_STEP = register("entity.iron_zombie.step");
    public static final SoundEvent IRON_ZOMBIE_AMBIENT = register("entity.iron_zombie.ambient");
    public static final SoundEvent IRON_ZOMBIE_SCRAPE = register("entity.iron_zombie.scrape");
    public static final SoundEvent IRON_ZOMBIE_ATTACK = register("entity.iron_zombie.attack");
    public static final SoundEvent IRON_ZOMBIE_HURT = register("entity.iron_zombie.hurt");
    public static final SoundEvent IRON_ZOMBIE_DEATH = register("entity.iron_zombie.death");
    public static final SoundEvent IRON_ZOMBIE_GRAB = register("entity.iron_zombie.grab");
    public static final SoundEvent IRON_ZOMBIE_LUNGE = register("entity.iron_zombie.lunge");
    public static final SoundEvent IRON_KNIGHT_HURT = register("entity.iron_knight.hurt");
    public static final SoundEvent CURB_STEP = register("entity.curb.step");
    public static final SoundEvent CURB_PUNCH = register("entity.curb.punch");
    public static final SoundEvent CURB_SERVO = register("entity.curb.servo");
    public static final SoundEvent CURB_HURT = register("entity.curb.hurt");
    public static final SoundEvent CURB_DEATH = register("entity.curb.death");
    public static final SoundEvent CURB_MINION_STEP = register("entity.curb_minion.step");
    public static final SoundEvent CURB_MINION_HURT = register("entity.curb_minion.hurt");
    public static final SoundEvent CURB_MINION_DEATH = register("entity.curb_minion.death");

    // Туманная и кровавая сущности (tools/entity_sounds.py)
    public static final SoundEvent MIST_SCREECH = register("entity.mist_entity.screech");
    public static final SoundEvent MIST_GLITCH = register("entity.mist_entity.glitch");
    public static final SoundEvent MIST_WHISPER = register("entity.mist_entity.whisper");
    public static final SoundEvent MIST_STING = register("entity.mist_entity.sting");
    public static final SoundEvent MIST_HURT = register("entity.mist_entity.hurt");
    public static final SoundEvent MIST_DEATH = register("entity.mist_entity.death");
    public static final SoundEvent CRIMSON_SLIP = register("entity.bloodthirster.slip");
    public static final SoundEvent CRIMSON_PRESS = register("entity.bloodthirster.press");
    public static final SoundEvent CRIMSON_STEEL = register("entity.bloodthirster.steel");
    public static final SoundEvent CRIMSON_CROSS = register("entity.bloodthirster.cross");
    public static final SoundEvent CRIMSON_DRAW = register("entity.bloodthirster.draw");
    public static final SoundEvent CRIMSON_WHIP = register("entity.bloodthirster.whip");
    public static final SoundEvent CRIMSON_PIERCE = register("entity.bloodthirster.pierce");
    public static final SoundEvent CRIMSON_HIT = register("entity.bloodthirster.hit");
    public static final SoundEvent BLOOD_GROWL = register("entity.blood_entity.growl");
    public static final SoundEvent BLOOD_ATTACK = register("entity.blood_entity.attack");
    public static final SoundEvent BLOOD_HISS = register("entity.blood_entity.hiss");
    public static final SoundEvent BLOOD_HURT = register("entity.blood_entity.hurt");
    public static final SoundEvent BLOOD_DEATH = register("entity.blood_entity.death");
    public static final SoundEvent BLOOD_STEP = register("entity.blood_entity.step");

    // «Кровопускатель» (tools/bloodletter_sounds.py)
    public static final SoundEvent BLOODLETTER_AMBIENT = register("entity.bloodletter.ambient");
    public static final SoundEvent BLOODLETTER_SUMMON = register("entity.bloodletter.summon");
    public static final SoundEvent BLOODLETTER_SPEAR_FORM = register("entity.bloodletter.spear_form");
    public static final SoundEvent BLOODLETTER_SPEAR_LAUNCH = register("entity.bloodletter.spear_launch");
    public static final SoundEvent BLOODLETTER_SPEAR_HIT = register("entity.bloodletter.spear_hit");
    public static final SoundEvent BLOODLETTER_WHIRL = register("entity.bloodletter.whirl");
    public static final SoundEvent BLOODLETTER_WHIRL_HIT = register("entity.bloodletter.whirl_hit");
    public static final SoundEvent BLOODLETTER_HURT = register("entity.bloodletter.hurt");
    public static final SoundEvent BLOODLETTER_DEATH = register("entity.bloodletter.death");
    public static final SoundEvent BLOODLETTER_STEP = register("entity.bloodletter.step");


    // Меч кровожада (tools/bt_sword_sounds.py): замах, заряжен, удар
    public static final SoundEvent SWORD_CHARGE = register("item.bloodthirster_sword.charge");
    public static final SoundEvent SWORD_READY = register("item.bloodthirster_sword.ready");
    public static final SoundEvent SWORD_CLEAVE = register("item.bloodthirster_sword.cleave");

    private ModSounds() {
    }

    // Громовой тигр (tools/thunder_tiger_sounds.py)
    public static final SoundEvent TEST_HIT = register("skill.strength_test.hit");
    public static final SoundEvent HAMMER_DRIVE = register("item.hammer.drive");
    public static final SoundEvent HAMMER_HOOK = register("item.hammer.hook");
    public static final SoundEvent HAMMER_WHEEL = register("item.hammer.wheel");
    public static final SoundEvent HAMMER_ANVIL = register("item.hammer.anvil");
    public static final SoundEvent HAMMER_GRIP = register("item.hammer.grip");
    public static final SoundEvent HAMMER_THUMP = register("item.hammer.thump");
    public static final SoundEvent HAMMER_KNOCK = register("item.hammer.knock");
    public static final SoundEvent HAMMER_HEAVE = register("item.hammer.heave");
    public static final SoundEvent HAMMER_IRON = register("item.hammer.iron");
    public static final SoundEvent HAMMER_CRUSH = register("item.hammer.crush");
    public static final SoundEvent HAMMER_STONE = register("item.hammer.stone");

    public static final SoundEvent BLADES_RISE = register("item.blood_blades.rise");
    public static final SoundEvent BLADES_FALL = register("item.blood_blades.fall");
    public static final SoundEvent BLADES_TURN = register("item.blood_blades.turn");
    public static final SoundEvent BLADES_DRAW = register("item.blood_blades.draw");
    public static final SoundEvent BLADES_CROSS = register("item.blood_blades.cross");
    public static final SoundEvent BLADES_HIT = register("item.blood_blades.hit");
    public static final SoundEvent SPEAR_GRIP = register("item.spear.grip");
    public static final SoundEvent SPEAR_THRUST = register("item.spear.thrust");
    public static final SoundEvent SPEAR_SWEEP = register("item.spear.sweep");
    public static final SoundEvent SPEAR_DRIVE = register("item.spear.drive");
    public static final SoundEvent SPEAR_RISE = register("item.spear.rise");
    public static final SoundEvent SPEAR_COIL = register("item.spear.coil");
    public static final SoundEvent SPEAR_RETURN = register("item.spear.return");
    public static final SoundEvent SPEAR_VAULT = register("item.spear.vault");
    public static final SoundEvent SPEAR_CHIME = register("item.spear.chime");
    public static final SoundEvent SPEAR_PUNCH = register("item.spear.punch");
    public static final SoundEvent SPEAR_HIT = register("item.spear.hit");
    public static final SoundEvent RING_SWING = register("skill.metal_ring.swing");
    public static final SoundEvent RING_ONE = register("skill.metal_ring.one");
    public static final SoundEvent RING_TWO = register("skill.metal_ring.two");
    public static final SoundEvent RING_THREE = register("skill.metal_ring.three");
    public static final SoundEvent STORM_DRAW = register("skill.storm_wing.draw");
    public static final SoundEvent STORM_SLICE = register("skill.storm_wing.slice");
    public static final SoundEvent STORM_SPIRAL = register("skill.storm_wing.spiral");
    public static final SoundEvent STORM_WHEEL = register("skill.storm_wing.wheel");
    public static final SoundEvent STORM_FOCUS = register("skill.storm_wing.focus");
    public static final SoundEvent STORM_PIERCE = register("skill.storm_wing.pierce");
    public static final SoundEvent RIFT_SEAT = register("skill.space_rift.seat");
    public static final SoundEvent RIFT_DRAW = register("skill.space_rift.draw");
    public static final SoundEvent RIFT_PASS = register("skill.space_rift.pass");
    public static final SoundEvent RIFT_BREAK = register("skill.space_rift.break");
    public static final SoundEvent DRAW = register("skill.severance.draw");
    public static final SoundEvent PASS = register("skill.severance.pass");
    public static final SoundEvent SLICE = register("skill.severance.slice");
    public static final SoundEvent CUT_REVERSE = register("skill.severance.reverse");
    public static final SoundEvent CUT_RISE = register("skill.severance.rise");
    public static final SoundEvent CUT_FLICK = register("skill.severance.flick");
    public static final SoundEvent CUT_CROSS = register("skill.severance.cross");
    public static final SoundEvent SPLIT = register("skill.severance.split");
    public static final SoundEvent TEST_LOAD = register("skill.strength_test.load");
    public static final SoundEvent TEST_CUT = register("skill.strength_test.cut");
    public static final SoundEvent TEST_DRIVE = register("skill.strength_test.drive");
    public static final SoundEvent TEST_BREAK = register("skill.strength_test.break");
    public static final SoundEvent CLEAVER_BURST = register("item.cleaver.burst");
    public static final SoundEvent CLEAVER_DASH = register("item.cleaver.dash");
    public static final SoundEvent CLEAVER_DRUM_CLOSE = register("item.cleaver.drum_close");
    public static final SoundEvent CLEAVER_DRUM_LOAD = register("item.cleaver.drum_load");
    public static final SoundEvent CLEAVER_DRUM_OPEN = register("item.cleaver.drum_open");
    public static final SoundEvent CLEAVER_DRY = register("item.cleaver.dry");
    public static final SoundEvent CLEAVER_FLICK = register("item.cleaver.flick");
    public static final SoundEvent CLEAVER_HIT = register("item.cleaver.hit");
    public static final SoundEvent CLEAVER_IGNITE = register("item.cleaver.ignite");
    public static final SoundEvent CLEAVER_PLANT = register("item.cleaver.plant");
    public static final SoundEvent CLEAVER_READY = register("item.cleaver.ready");
    public static final SoundEvent CLEAVER_SHELL = register("item.cleaver.shell");
    public static final SoundEvent CLEAVER_SHOT = register("item.cleaver.shot");
    public static final SoundEvent CLEAVER_SMASH = register("item.cleaver.smash");
    public static final SoundEvent CLEAVER_SPIN = register("item.cleaver.spin");
    public static final SoundEvent CLEAVER_SWING = register("item.cleaver.swing");
    public static final SoundEvent CLEAVER_SWING_HEAVY = register("item.cleaver.swing_heavy");
    public static final SoundEvent CLEAVER_WAVE = register("item.cleaver.wave");

    public static final SoundEvent TIGER_SHOT = register("entity.thunder_tiger.shot");
    public static final SoundEvent TIGER_SHOT_SAVAGE = register("entity.thunder_tiger.shot_savage");
    public static final SoundEvent TIGER_SHELL = register("entity.thunder_tiger.shell");
    public static final SoundEvent TIGER_DRUM_OPEN = register("entity.thunder_tiger.drum_open");
    public static final SoundEvent TIGER_DRUM_LOAD = register("entity.thunder_tiger.drum_load");
    public static final SoundEvent TIGER_DRUM_CLOSE = register("entity.thunder_tiger.drum_close");
    public static final SoundEvent TIGER_SWING = register("entity.thunder_tiger.swing");
    public static final SoundEvent TIGER_SWING_HEAVY = register("entity.thunder_tiger.swing_heavy");
    public static final SoundEvent TIGER_HIT = register("entity.thunder_tiger.hit");
    public static final SoundEvent TIGER_CLANG = register("entity.thunder_tiger.clang");
    public static final SoundEvent TIGER_DASH = register("entity.thunder_tiger.dash");
    public static final SoundEvent TIGER_STEP = register("entity.thunder_tiger.step");
    public static final SoundEvent TIGER_PUFF = register("entity.thunder_tiger.puff");
    public static final SoundEvent TIGER_IGNITE = register("entity.thunder_tiger.ignite");
    public static final SoundEvent TIGER_WAVE = register("entity.thunder_tiger.wave");
    public static final SoundEvent TIGER_SMASH = register("entity.thunder_tiger.smash");
    public static final SoundEvent TIGER_BREAK = register("entity.thunder_tiger.break");
    public static final SoundEvent TIGER_PHASE = register("entity.thunder_tiger.phase");
    public static final SoundEvent TIGER_FLURRY = register("entity.thunder_tiger.flurry");
    public static final SoundEvent TIGER_FINAL = register("entity.thunder_tiger.final");
    public static final SoundEvent TIGER_DEATH = register("entity.thunder_tiger.death");
    public static final SoundEvent TIGER_HURT = register("entity.thunder_tiger.hurt");
    public static final SoundEvent TIGER_CHUCKLE = register("entity.thunder_tiger.chuckle");
    public static final SoundEvent TIGER_KICK = register("entity.thunder_tiger.kick");
    public static final SoundEvent TIGER_PLANT = register("entity.thunder_tiger.plant");
    public static final SoundEvent TIGER_BURST = register("entity.thunder_tiger.burst");
    public static final SoundEvent TIGER_SPIN = register("entity.thunder_tiger.spin");
    public static final SoundEvent TIGER_FLICK = register("entity.thunder_tiger.flick");
    /** Музыка боя с Громовым тигром (клиент — TigerMusic). */
    public static final SoundEvent TIGER_MUSIC = register("music.thunder_tiger");

    // --- Катана (синтез — tools/katana_sounds.py) ---
    public static final SoundEvent KATANA_CUT = register("item.katana.cut");
    public static final SoundEvent KATANA_DOWN = register("item.katana.down");
    public static final SoundEvent KATANA_CROSS = register("item.katana.cross");
    public static final SoundEvent KATANA_ARMOR = register("item.katana.armor");
    public static final SoundEvent KATANA_FINISH = register("item.katana.finish");
    public static final SoundEvent KATANA_SWING = register("item.katana.swing");
    public static final SoundEvent KATANA_SWING_HEAVY = register("item.katana.swing_heavy");
    public static final SoundEvent KATANA_HIT = register("item.katana.hit");
    public static final SoundEvent KATANA_DRAW = register("item.katana.draw");
    public static final SoundEvent KATANA_SHEATHE = register("item.katana.sheathe");
    public static final SoundEvent KATANA_CHARGE = register("item.katana.charge");
    public static final SoundEvent KATANA_READY = register("item.katana.ready");
    public static final SoundEvent KATANA_SPECIAL = register("item.katana.special");
    public static final SoundEvent KATANA_FLICK = register("item.katana.flick");
    public static final SoundEvent KATANA_BURST = register("item.katana.burst");
    public static final SoundEvent KATANA_BLOCK = register("item.katana.block");
    public static final SoundEvent KATANA_RIFT = register("item.katana.rift");

    public static final SoundEvent HAND_JAB = register("skill.hands.jab");
    public static final SoundEvent HAND_HOOK = register("skill.hands.hook");
    public static final SoundEvent HAND_RISE = register("skill.hands.rise");
    public static final SoundEvent HAND_ECHO = register("skill.hands.echo");
    public static final SoundEvent HAND_DRAW = register("skill.hands.draw");
    public static final SoundEvent HAND_SWEEP = register("skill.hands.sweep");

    public static final SoundEvent CRIMSON_CROWN = register("skill.crimson.crown");
    public static final SoundEvent CRIMSON_VOLLEY = register("skill.crimson.volley");
    public static final SoundEvent CRIMSON_IMPALE = register("skill.crimson.impale");

    private static SoundEvent register(String name) {
        Identifier id = new Identifier(Basedefense.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {
        // загрузка класса регистрирует звуки
    }
}
