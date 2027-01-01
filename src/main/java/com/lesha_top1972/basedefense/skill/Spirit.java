package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Сила духа (СД): число от −100 до 100.
 * <ul>
 *   <li>0…50 — без эффекта; 50…100 — «Повышение урона» (1 стак);</li>
 *   <li>ниже 0 — «Сдавливание» (1 стак); ниже −95 — мгновенное «Оглушение» на 5 с, после него СД сбрасывается в 0.</li>
 * </ul>
 * Значение и ячейки навыков хранятся в {@link SpiritState}, клиенту уходит пакет {@link #SYNC}.
 */
public final class Spirit {

    public static final int MIN = -100;
    public static final int MAX = 100;
    public static final int BONUS_FROM = 50;
    public static final int DAZE_BELOW = -95;
    public static final int DAZE_TICKS = 100;

    /** S2C: int СД + 5 строк и уровни (id навыков в ячейках, "" — пусто). */
    public static final Identifier SYNC = new Identifier(Basedefense.MOD_ID, "spirit_sync");

    /** Игрок → тик, когда оглушение от СД закончится и СД сбросится в 0. */
    private static final Map<UUID, Integer> DAZE_UNTIL = new HashMap<>();

    private Spirit() {
    }

    public static void init() {
        SkillBook.init();
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{
            if (entity instanceof ServerPlayerEntity p) {
                var state=SpiritState.get(p.getServer());
                if (state.memories.remove(p.getUuid())!=null) {
                    state.markDirty();
                    p.removeStatusEffect(SkillEffects.MEMORIES);
                    sync(p);
                }
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> set(handler.player,get(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            DAZE_UNTIL.remove(handler.player.getUuid());
            SpiritState.get(server).creativeView.remove(handler.player.getUuid());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            DAZE_UNTIL.remove(newPlayer.getUuid());
            set(newPlayer, 0);                                  // после смерти СД с нуля
        });
        ServerTickEvents.END_SERVER_TICK.register(Spirit::tick);
    }

    public static int get(ServerPlayerEntity p) {
        return SpiritState.get(p.getServer()).value.getOrDefault(p.getUuid(), 0);
    }

    public static void add(ServerPlayerEntity p, int n) {
        set(p, get(p) + n);
    }

    public static void set(ServerPlayerEntity p, int v) {
        SpiritState st = SpiritState.get(p.getServer());
        int clamped = MathHelper.clamp(v, MIN, MAX);
        if (st.value.getOrDefault(p.getUuid(), 0) != clamped) {
            st.value.put(p.getUuid(), clamped);
            st.markDirty();
        }
        Skills.Active cast=Skills.active(p);
        if (clamped < DAZE_BELOW && (cast==null || !cast.pendingDaze)) daze(p);
        sync(p);
    }

    static void daze(ServerPlayerEntity p) {
        if (!DAZE_UNTIL.containsKey(p.getUuid())) {
            p.addStatusEffect(new StatusEffectInstance(SkillEffects.DAZE, DAZE_TICKS, 0, false, false, true));
            DAZE_UNTIL.put(p.getUuid(), p.getServer().getTicks() + DAZE_TICKS);
        }
    }

    public static String[] loadout(ServerPlayerEntity p) {
        return SpiritState.get(p.getServer()).slots(p.getUuid(), p.isCreative());
    }

    static void setSlot(ServerPlayerEntity p, int slot, String skillId) {
        SpiritState st = SpiritState.get(p.getServer());
        st.assign(p.getUuid(), p.isCreative(), slot, skillId);
        sync(p);
    }

    static void remember(ServerPlayerEntity p) {
        var state=SpiritState.get(p.getServer());
        state.memories.merge(p.getUuid(),10,(old,n)->(int)Math.min(Integer.MAX_VALUE,(long)old+n));
        state.markDirty();
        restoreMarker(p,state);
    }

    private static void restoreMarker(ServerPlayerEntity p,SpiritState state) {
        if (p.isAlive() && state.memories.containsKey(p.getUuid()) && !p.hasStatusEffect(SkillEffects.MEMORIES))
            p.addStatusEffect(new StatusEffectInstance(SkillEffects.MEMORIES,-1,0,false,false,true));
    }

    public static void sync(ServerPlayerEntity p) {
        PacketByteBuf buf = PacketByteBufs.create();
        var state = SpiritState.get(p.getServer());
        if (p.isCreative()) state.creativeView.add(p.getUuid());
        else state.creativeView.remove(p.getUuid());
        buf.writeInt(state.value.getOrDefault(p.getUuid(), 0));
        for (String s : state.slots(p.getUuid(), p.isCreative())) buf.writeString(s);
        // Books always show real learned ranks, including in creative mode.
        for (Skill skill : Skill.values()) buf.writeByte(state.level(p.getUuid(), skill));
        buf.writeVarInt(SkillBook.remaining(p));
        buf.writeVarInt(state.memories.getOrDefault(p.getUuid(),0));
        restoreMarker(p,state);
        ServerPlayNetworking.send(p, SYNC, buf);
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();
        var saved=SpiritState.get(server);
        for (var player : server.getPlayerManager().getPlayerList()) {
            if (saved.creativeView.contains(player.getUuid()) != player.isCreative()) sync(player);
        }
        if (now%20==0) {
            if (!saved.memories.isEmpty())
                for (var player:server.getPlayerManager().getPlayerList()) restoreMarker(player,saved);
        }
        if (!DAZE_UNTIL.isEmpty()) {
            Iterator<Map.Entry<UUID, Integer>> it = DAZE_UNTIL.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> e = it.next();
                if (now >= e.getValue()) {
                    it.remove();
                    ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
                    if (p != null) {
                        set(p, 0);
                    }
                }
            }
        }
        if (now % 10 != 0) {
            return;
        }
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.isAlive() || p.isSpectator()) {
                continue;
            }
            int v = get(p);
            if (v >= BONUS_FROM) {
                SkillEffects.hold(p, SkillEffects.DAMAGE_UP);
            } else if (v < 0) {
                SkillEffects.hold(p, SkillEffects.OPPRESSION);
            }
        }
    }
}
