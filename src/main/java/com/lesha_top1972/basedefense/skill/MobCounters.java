package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.*;

/** Server thread only. Duration changes don't require another packet. */
public final class MobCounters {
    public static final Identifier PACKET = new Identifier(Basedefense.MOD_ID, "mob_counters");
    private static final Map<LivingEntity, Watch> WATCHED = new IdentityHashMap<>();

    private static final class Watch {
        final Set<ServerPlayerEntity> players = new HashSet<>();
        Map<Identifier, Integer> last = Map.of();
    }

    static void init() {
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (!(entity instanceof LivingEntity mob) || mob instanceof PlayerEntity) return;
            Watch watch = WATCHED.computeIfAbsent(mob, key -> new Watch());
            if (watch.players.add(player)) {
                Map<Identifier, Integer> current = snapshot(mob);
                if (!current.equals(watch.last)) {
                    watch.last = current;
                    for (ServerPlayerEntity viewer : watch.players) send(viewer, mob, current);
                } else if (!current.isEmpty()) send(player, mob, current);
            }
        });
        EntityTrackingEvents.STOP_TRACKING.register((entity, player) -> {
            Watch watch = WATCHED.get(entity);
            if (watch != null && watch.players.remove(player) && watch.players.isEmpty()) WATCHED.remove(entity);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WATCHED.clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            WATCHED.keySet().removeIf(mob -> {
                if (mob.isRemoved()) return true;
                if ((server.getTicks() + mob.getId()) % 3 != 0) return false;
                Watch watch = WATCHED.get(mob);
                if (!matches(mob, watch.last)) {
                    Map<Identifier, Integer> next = snapshot(mob);
                    watch.last = next;
                    for (ServerPlayerEntity player : watch.players) send(player, mob, next);
                }
                return false;
            });
        });
    }

    // Durations tick down continuously. Only a changed ID or stack count needs a new map.
    private static int value(net.minecraft.entity.effect.StatusEffectInstance effect){
        if(effect.getEffectType()==com.lesha_top1972.basedefense.effect.ModEffects.BLEED)
            return com.lesha_top1972.basedefense.effect.BleedClock.badge(effect.getDuration(),effect.getAmplifier());
        return effect.getAmplifier()+1;
    }

    private static boolean matches(LivingEntity mob, Map<Identifier, Integer> previous) {
        if (mob.getActiveStatusEffects().isEmpty()) return previous.isEmpty();
        int seen = 0;
        for (var effect : mob.getStatusEffects()) {
            Identifier id = Registries.STATUS_EFFECT.getId(effect.getEffectType());
            if (id == null || !Basedefense.MOD_ID.equals(id.getNamespace())) continue;
            Integer count = previous.get(id);
            if (count == null || count != value(effect)) return false;
            seen++;
        }
        return seen == previous.size();
    }

    private static Map<Identifier, Integer> snapshot(LivingEntity mob) {
        if (mob.getActiveStatusEffects().isEmpty()) return Map.of();
        Map<Identifier, Integer> counts = new HashMap<>();
        for (var effect : mob.getStatusEffects()) {
            Identifier id = Registries.STATUS_EFFECT.getId(effect.getEffectType());
            if (id != null && Basedefense.MOD_ID.equals(id.getNamespace()))
                counts.put(id, value(effect));
        }
        return counts;
    }

    private static void send(ServerPlayerEntity player, LivingEntity mob, Map<Identifier, Integer> counts) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(mob.getId());
        buf.writeUuid(mob.getUuid());
        buf.writeVarInt(counts.size());
        counts.forEach((id, count) -> {
            buf.writeIdentifier(id);
            buf.writeVarInt(count);
        });
        ServerPlayNetworking.send(player, PACKET, buf);
    }
}
