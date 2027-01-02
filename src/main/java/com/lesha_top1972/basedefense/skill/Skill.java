package com.lesha_top1972.basedefense.skill;

/** Навыки игрока. Порядковый номер (ordinal) уходит по сети — порядок не менять, новые навыки добавлять в конец. */
public enum Skill {
    /** «Блок» (жёлтый): 4 с стойки со скрещёнными руками, урон −60%, ударившему — 3 Дрожи, игроку +5 СД. */
    BLOCK("block", 300, 80, 0xE8C23A, 0),
    /**
     * «Блок‑Тремор» (красный): 4 с стойка кулаками у лица, урон НЕ снижает. Принятый удар вызывает контратаку кулаком
     * (1.8 с): 10 урона, 6 Тремора, «Провокация тремора». −5 СД при использовании, КД 25 с.
     */
    BLOCK_TREMOR("block_tremor", 500, 80, 0xD03A3A, -5),
    STRENGTH_TEST("strength_test", 500, TestSequence.LENGTH, 0xEA263E, -40),
    SEVERANCE("severance", 500, SeveranceSequence.LENGTH, 0xC65A1D, 5),
    SPACE_RIFT("space_rift", 500, SeveranceSequence.RIFT_LENGTH, 0x3979ED, 15),
    METAL_RING("metal_ring", 500, SkillTimeline.RING.duration(), 0x3979ED, 0),
    STORM_WING("storm_wing", 500, SkillTimeline.STORM.duration(), 0x3979ED, 0),
    FAULT_BEAT("fault_beat",300,0xEA263E,HandCombo.BREAK),
    FOURTH_ECHO("fourth_echo",500,0x3979ED,HandCombo.ECHO),
    UNDERTOW("undertow",400,0xA352EB,HandCombo.TIDE),
    BLOOD_SQUALL("blood_squall",500,CrimsonScore.RECOVERY,0xDF193C,-15),
    BLOOD_FEAST("blood_feast",500,CrimsonScore.FEAST.duration(),0xB91436,-10);

    public boolean crimson(){return this==BLOOD_SQUALL || this==BLOOD_FEAST;}
    public static boolean aimed(int id){
        Skill skill=byOrdinal(id);
        return skill!=null && switch(skill){
            case BLOCK,BLOCK_TREMOR -> false;
            default -> true;
        };
    }

    public final HandCombo hands;
    Skill(String id,int cooldown,int color,HandCombo hands){
        this.id=id;
        this.cooldown=cooldown;
        this.duration=hands.clock.duration();
        this.color=color;
        this.spiritOnUse=0;
        this.hands=hands;
    }

    public final String id;
    /** Перезарядка, тики (считается от начала навыка). */
    public final int cooldown;
    /** Сколько длится сам навык, тики. */
    public final int duration;
    /** Цвет навыка (рамка в панели). */
    public final int color;
    /** Сколько СД меняется при использовании (отрицательное — тратится). */
    public final int spiritOnUse;

    Skill(String id, int cooldown, int duration, int color, int spiritOnUse) {
        this.hands = null;
        this.spiritOnUse = spiritOnUse;
        this.id = id;
        this.cooldown = cooldown;
        this.duration = duration;
        this.color = color;
    }

    /** Уже начатая серия сохраняет опору и продолжается при получении удара. */
    public boolean holdsStance() {
        return crimson() || hands != null || this == STRENGTH_TEST || this == SEVERANCE || this == SPACE_RIFT || this == METAL_RING || this == STORM_WING;
    }

    public boolean passive() { return false; }

    public int cooldownTicks(boolean fast) {
        return fast ? 20 : cooldown;
    }

    public static Skill byId(String id) {
        for (Skill s : values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    private static final Skill[] WIRE = values();
    public static Skill byOrdinal(int i) {
        return i >= 0 && i < WIRE.length ? WIRE[i] : null;
    }

    public static boolean handAction(int i) {
        Skill s=byOrdinal(i);
        return s!=null && s.hands!=null;
    }
}
