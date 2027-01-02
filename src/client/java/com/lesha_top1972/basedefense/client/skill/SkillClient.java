package com.lesha_top1972.basedefense.client.skill;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.COUNTER;
import com.lesha_top1972.basedefense.client.weapon.HammerClient;
import com.lesha_top1972.basedefense.client.weapon.KatanaClient;
import com.lesha_top1972.basedefense.client.weapon.CleaverClient;
import com.lesha_top1972.basedefense.client.weapon.SpearClient;
import com.lesha_top1972.basedefense.skill.WeaponTempo;
import net.minecraft.client.network.AbstractClientPlayerEntity;

import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.StrengthTest;
import com.lesha_top1972.basedefense.skill.SkillEffects;
import com.lesha_top1972.basedefense.skill.Skills;
import com.lesha_top1972.basedefense.skill.Spirit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Навыки на клиенте: клавиши ячеек (по умолчанию Z X C B), приём данных сервера (СД, ячейки, поза, перезарядка),
 * состояние анимации каждого игрока (вес позы 0..1 и толчок при ударе) и блокировка атаки/прыжка
 * для самого игрока, пока он в стойке или оглушён.
 */
public final class SkillClient {

    /** Текущая СД и id навыков в ячейках (приходят с сервера). */
    public static int spirit,memories;
    public static final String[] SLOTS = {"", "", "", "", ""};
    static final int[] levels = new int[Skill.values().length];
    static long lockedUntil;
    static int lockSeconds() { return (int)Math.max(0, (lockedUntil - ticks + 19) / 20); }

    private static final KeyBinding[] KEYS = new KeyBinding[3];
    private static final int[] DEFAULT_KEYS = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C};

    private static long ticks;

    /** Поза навыка одного игрока. */
    private static final class Anim {
        final int skill;
        final Skill type;
        final float start;
        float end;
        float confirmedAt = -1;
        boolean queued;
        float released = -1f;
        float hit = -100f;
        /** Начало контратаки «Блок‑Тремора» (тик клиента), −100 — нет. */
        float counter = -100f;

        Anim(int skill, float start, float end) {
            this.skill = skill;
            this.type = Skill.byOrdinal(skill);
            this.start = start;
            this.end = end;
        }
    }

    private static final Map<Integer, Anim> ANIMS = new HashMap<>();
    /** Перезарядка: навык → {начало, конец} в клиентских тиках. */
    private static final Map<Skill, float[]> COOLDOWNS = new EnumMap<>(Skill.class);

    private SkillClient() {
    }

    public static void init() {
        StrengthTest.setLocalBrace(player -> {
            if (player != MinecraftClient.getInstance().player) return false;
            Anim a = ANIMS.get(player.getId());
            if (a == null || a.released >= 0 || ticks >= a.end) return false;
            Skill skill = a.type;
            return skill != null && skill.holdsStance();
        });
        CombatScreen.initNetwork();
        SkillRig.init();
        MotionStudio.init();
        ProvokeFx.init();
        CounterFx.init();
        HandFx.init();
        CrimsonFx.init();
        StrengthFx.init();
        EffectBillboard.init();
        for (int i = 0; i < KEYS.length; i++) {
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.basedefense.skill_" + (i + 1),
                    InputUtil.Type.KEYSYM, DEFAULT_KEYS[i], "category.basedefense"));
        }
        ClientPlayNetworking.registerGlobalReceiver(Spirit.SYNC, (client, handler, buf, sender) -> {
            int v = buf.readInt();
            String[] s = new String[SLOTS.length];
            for (int i = 0; i < s.length; i++) {
                s[i] = buf.readString();
            }
            int[] ranks = new int[levels.length];
            for (int i = 0; i < ranks.length; i++) ranks[i] = buf.readUnsignedByte();
            int remaining = buf.readVarInt();
            int stacks=buf.readVarInt();
            client.execute(() -> {
                System.arraycopy(ranks, 0, levels, 0, ranks.length);
                lockedUntil = ticks + remaining;
                spirit = v;
                memories=stacks;
                System.arraycopy(s, 0, SLOTS, 0, s.length);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_ANIM, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            int skill = buf.readVarInt();
            int duration = buf.readVarInt();
            boolean aimed=Skill.aimed(skill);
            int foe=aimed?buf.readVarInt():-1;
            var aim=foe<0?null:new net.minecraft.util.math.Vec3d(buf.readDouble(),buf.readDouble(),buf.readDouble());
            client.execute(() -> {
                if (skill < 0) {
                    Anim a = ANIMS.get(id);
                    if (a != null && a.released < 0f) {
                        if(a.skill==Skill.METAL_RING.ordinal() && client.world!=null
                                && client.world.getEntityById(id) instanceof AbstractClientPlayerEntity actor)
                            HammerClient.finishRing(actor,ringAge(id));
                        float exit=age(id);
                        a.released = ticks;
                        boolean local=client.player!=null && id==client.player.getId();
                        if (local) SkillView.end(client);
                        if (skill==Skills.FOLLOW_ANIM && client.world!=null
                                && client.world.getEntityById(id) instanceof AbstractClientPlayerEntity actor) {
                            switch(a.type){
                                case SEVERANCE,SPACE_RIFT -> KatanaClient.finishCut(actor,exit,a.skill==Skill.SPACE_RIFT.ordinal(),local);
                                case STRENGTH_TEST -> CleaverClient.finishTest(actor,exit,local);
                                case STORM_WING -> SpearClient.finishStorm(actor,exit);
                                default -> {}
                            }
                        }
                    }
                } else {
                    if (client.player != null && client.player.getId()==id) MotionStudio.stop();
                    int elapsed=aimed?Math.max(0,WeaponTempo.duration(Skill.byOrdinal(skill))-duration):0;
                    if(skill==Skill.METAL_RING.ordinal() && client.world!=null
                            && client.world.getEntityById(id) instanceof AbstractClientPlayerEntity actor)
                        HammerClient.beginRing(actor,elapsed);
                    if(aimed && client.world!=null && client.world.getEntityById(id) instanceof AbstractClientPlayerEntity actor){
                        switch(Skill.byOrdinal(skill)){
                            case SEVERANCE,SPACE_RIFT -> KatanaClient.beginCut(actor,elapsed);
                            case STRENGTH_TEST -> CleaverClient.beginTest(actor,elapsed);
                            case STORM_WING -> SpearClient.beginStorm(actor,elapsed);
                            default -> {}
                        }
                    }
                    ANIMS.put(id, new Anim(skill, ticks-elapsed, ticks + duration));
                    if (client.player!=null && id==client.player.getId()) SkillView.begin(client,foe,aim);
                    if (aimed && client.player != null && client.player.getId() == id) {
                        client.player.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
                    }
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_HIT, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            client.execute(() -> {
                Anim a = ANIMS.get(id);
                if (a != null) {
                    a.hit = ticks;
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_PHASE, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            int phase = buf.readVarInt();
            client.execute(() -> {
                Anim a = ANIMS.get(id);
                if (a != null && phase == 1) {
                    a.counter = ticks;
                    a.end = ticks + COUNTER.duration();
                    a.confirmedAt = -1;
                } else if (a != null && phase == 2) {
                    a.confirmedAt = now()-a.counter;
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_CD, (client, handler, buf, sender) -> {
            int skill = buf.readVarInt();
            int t = buf.readVarInt();
            client.execute(() -> {
                Skill s = Skill.byOrdinal(skill);
                if (s != null) {
                    COOLDOWNS.put(s, new float[]{ticks, ticks + t});
                }
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ANIMS.clear();
            SkillView.end(client);
            MotionStudio.stop();
            SkillRig.clear();
            COOLDOWNS.clear();
            java.util.Arrays.fill(SLOTS, "");
            java.util.Arrays.fill(levels, 0);
            lockedUntil = 0;
            spirit = memories = 0;
        });
        ClientTickEvents.START_CLIENT_TICK.register(SkillClient::lockInput);
        ClientTickEvents.END_CLIENT_TICK.register(SkillClient::tick);
        SpiritHud.init();
        SkillOverlay.init();
    }

    // ------------------------------------------------------------------ ввод

    private static void tick(MinecraftClient client) {
        ticks++;
        SkillView.tick(client);
        ANIMS.entrySet().removeIf(e -> e.getValue().released >= 0f ? ticks - e.getValue().released > 8
                : ticks > e.getValue().end + 40);
        if (client.player == null || client.world == null) {
            ANIMS.clear();
            SkillView.end(client);
            MotionStudio.stop();
            SkillRig.clear();
            return;
        }
        for (int i = 0; i < KEYS.length; i++) {
            while (KEYS[i].wasPressed()) {
                tryUse(client.player, i);
            }
        }
    }

    private static void tryUse(ClientPlayerEntity p, int slot) {
        Skill s = Skill.byId(SLOTS[slot]);
        if (s == null || p.isSpectator() || casting(p.getId()) || p.hasStatusEffect(SkillEffects.DAZE) || cooldownLeft(s) > 0f) {
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(slot);
        ClientPlayNetworking.send(Skills.C2S_USE, buf);
    }

    /** В стойке или оглушён: удар, использование и (при оглушении) прыжок отключены — как на сервере. */
    static float elapsed(int id) {
        Anim a=ANIMS.get(id);
        return a==null?MotionStudio.time():Math.max(0,now()-a.start);
    }

    public static boolean queueFollow() {
        var c=MinecraftClient.getInstance();
        if(c.player==null || c.currentScreen!=null || c.player.hasStatusEffect(SkillEffects.DAZE))return false;
        Anim a=ANIMS.get(c.player.getId());
        if(a==null || a.released>=0 || !WeaponTempo.accepts(a.type,(int)(now()-a.start)))return false;
        if(!a.queued){
            a.queued=true;
            var buf=PacketByteBufs.create();
            buf.writeVarInt(Skills.FOLLOW_INPUT);
            ClientPlayNetworking.send(Skills.C2S_USE,buf);
        }
        return true;
    }

    private static void lockInput(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null) {
            return;
        }
        boolean daze = p.hasStatusEffect(SkillEffects.DAZE);
        if (!daze && !casting(p.getId())) {
            return;
        }
        client.options.attackKey.setPressed(false);
        client.options.useKey.setPressed(false);
        boolean follow=!daze && com.lesha_top1972.basedefense.skill.SkillTimeline.ringFollow((int)ringAge(p.getId()));
        while (client.options.attackKey.wasPressed()) {
            if(follow && client.currentScreen==null)HammerClient.onAttack();
            else if(!daze)queueFollow();
            follow=false;
        }
        while (client.options.useKey.wasPressed()) {
            // съедаем нажатия
        }
        if (daze || cinematicAge(p.getId()) >= 0) {
            client.options.jumpKey.setPressed(false);
            while (client.options.jumpKey.wasPressed()) {
                // съедаем нажатия
            }
        }
    }

    // ------------------------------------------------------------------ состояние

    static float now() {
        return ticks + MinecraftClient.getInstance().getTickDelta();
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** Навык игрока идёт (стойка держится, ещё не отпущена). */
    static float age(int id) {
        Anim a=ANIMS.get(id);
        return a==null?MotionStudio.time():WeaponTempo.score(a.type,Math.max(0,now()-a.start));
    }

    public static boolean rift(int id) {
        Anim a=ANIMS.get(id);
        return a!=null && a.skill==Skill.SPACE_RIFT.ordinal() && a.released<0 && now()<a.end;
    }

    public static float stormAge(int id) {
        Anim a=ANIMS.get(id);
        return a!=null && a.skill==Skill.STORM_WING.ordinal() && a.released<0 && now()<a.end ? age(id) : -1;
    }

    public static float sliceAge(int id) {
        Anim a=ANIMS.get(id);
        return rift(id) || a!=null && a.skill==Skill.SEVERANCE.ordinal() && a.released<0 && now()<a.end ? age(id) : -1;
    }

    public static float handAge(int id) {
        Anim a=ANIMS.get(id);
        return a!=null && a.type.hands!=null && a.released<0 && now()<a.end ? age(id) : -1;
    }

    public static float bloodAge(int id){
        Anim a=ANIMS.get(id);
        return a!=null && a.type.crimson() && a.released<0 && now()<a.end?age(id):-1;
    }

    public static float cinematicAge(int id) {
        float blood=bloodAge(id);
        if(blood>=0)return blood;
        float hand=handAge(id);
        if(hand>=0)return hand;
        return Math.max(Math.max(stormAge(id),ringAge(id)),Math.max(sliceAge(id),testAge(id)));
    }

    public static float ringAge(int id) {
        Anim a=ANIMS.get(id);
        return a!=null && a.skill==Skill.METAL_RING.ordinal() && a.released<0 && now()<a.end ? age(id) : -1;
    }

    public static float testAge(int entityId) {
        Anim a=ANIMS.get(entityId);
        if (a==null || a.skill!=Skill.STRENGTH_TEST.ordinal() || a.released>=0 || now()>=a.end) return -1;
        return age(entityId);
    }

    public static boolean casting(int entityId) {
        Anim a = ANIMS.get(entityId);
        return a != null && a.released < 0f && ticks <= a.end + 4;
    }

    /** Номер навыка, который сейчас играет у сущности (или −1). */
    public static int skillOf(int entityId) {
        Anim a = ANIMS.get(entityId);
        return a == null ? MotionStudio.skill(entityId) : a.skill;
    }

    /** Вес позы 0..1: входит за 10 тиков, отпускается за 6. */
    public static float weight(int entityId) {
        if (!ANIMS.containsKey(entityId) && MotionStudio.skill(entityId)>=0) return 1;
        Anim a = ANIMS.get(entityId);
        if (a == null) {
            return 0f;
        }
        float now = now();
        if(a.type.hands!=null || a.type.crimson()) return a.released>=0 ? 0 : smooth((now-a.start)/3f)*smooth((a.end-now)/6f);
        float in = smooth((now - a.start) / 10f);
        float rel = a.released >= 0f ? a.released : (now > a.end + 4f ? a.end : -1f);
        float out = rel >= 0f ? smooth((now - rel) / 6f) : 0f;
        return in * (1f - out);
    }

    /** Толчок рук при приёме удара: 0 → 1 → 0 за 6 тиков. */
    public static float pulse(int entityId) {
        Anim a = ANIMS.get(entityId);
        if (a == null) {
            return 0f;
        }
        float age = now() - a.hit;
        return age < 0f || age > 6f ? 0f : (float) Math.sin(age / 6f * Math.PI);
    }

    static float contactAge(int entityId) {
        Anim a = ANIMS.get(entityId);
        if (a != null) return Motion.contactAge(now()-a.counter,a.confirmedAt);
        return MotionStudio.skill(entityId) == Skill.BLOCK_TREMOR.ordinal()
                ? Motion.contactAge(MotionStudio.time(),COUNTER.hit(0)) : -1;
    }

    static float impact(int entityId) {
        return Motion.IMPACT.at(contactAge(entityId));
    }

    public static float counterTime(int entityId) {
        if (!ANIMS.containsKey(entityId) && MotionStudio.skill(entityId)>=0) return MotionStudio.time();
        Anim a = ANIMS.get(entityId);
        if (a == null) {
            return -1f;
        }
        float t = now() - a.counter;
        return t < 0f || t > COUNTER.duration() ? -1f : Motion.contactTime(t,a.confirmedAt);
    }

    /** Сколько тиков осталось до конца перезарядки (0 — готов). */
    public static float cooldownLeft(Skill s) {
        float[] c = COOLDOWNS.get(s);
        return c == null ? 0f : Math.max(0f, c[1] - now());
    }

    /** Доля перезарядки, что ещё осталась: 1 — только что, 0 — готов. */
    public static float cooldownFraction(Skill s) {
        float[] c = COOLDOWNS.get(s);
        return c == null || c[1] <= c[0] ? 0f : Math.max(0f, Math.min(1f, (c[1] - now()) / (c[1] - c[0])));
    }

    public static KeyBinding key(int slot) {
        return KEYS[slot];
    }
}
