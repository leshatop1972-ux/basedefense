package com.lesha_top1972.basedefense.skill;

/** Навыки игрока. Порядковый номер (ordinal) уходит по сети — порядок не менять, новые навыки добавлять в конец. */
public enum Skill {
    /** «Блок» (жёлтый): 4 с стойки со скрещёнными руками, урон −60%, ударившему — 3 Дрожи, игроку +5 СД. */
    BLOCK("block", 300, 80, 0xE8C23A);

    public final String id;
    /** Перезарядка, тики (считается от начала навыка). */
    public final int cooldown;
    /** Сколько длится сам навык, тики. */
    public final int duration;
    /** Цвет навыка (рамка в панели). */
    public final int color;

    Skill(String id, int cooldown, int duration, int color) {
        this.id = id;
        this.cooldown = cooldown;
        this.duration = duration;
        this.color = color;
    }

    public static Skill byId(String id) {
        for (Skill s : values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    public static Skill byOrdinal(int i) {
        Skill[] all = values();
        return i >= 0 && i < all.length ? all[i] : null;
    }
}
