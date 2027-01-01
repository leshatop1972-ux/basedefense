package com.lesha_top1972.basedefense.client;

import com.lesha_top1972.basedefense.entity.enemy.lancer.FallingLanceEntity;
import com.lesha_top1972.basedefense.entity.enemy.lancer.TatteredLancerEntity;
import com.lesha_top1972.basedefense.entity.enemy.thunder_tiger.ThunderTigerEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Client thread only. Keep the load order for overlapping translucent effects. */
public final class CombatEntities {
    private static ClientWorld world;
    private static final Set<Entity> LANCES = new LinkedHashSet<>();
    private static final Set<ThunderTigerEntity> TIGERS = new LinkedHashSet<>();

    private static final Set<Entity> LANCE_VIEW = Collections.unmodifiableSet(LANCES);
    private static final Set<ThunderTigerEntity> TIGER_VIEW = Collections.unmodifiableSet(TIGERS);

    private CombatEntities() {}

    static void init() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof TatteredLancerEntity || entity instanceof FallingLanceEntity) {
                bind(level);
                LANCES.add(entity);
            } else if (entity instanceof ThunderTigerEntity tiger) {
                bind(level);
                TIGERS.add(tiger);
            }
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (world != level) return;
            if (entity instanceof ThunderTigerEntity) TIGERS.remove(entity);
            else if (entity instanceof TatteredLancerEntity || entity instanceof FallingLanceEntity)
                LANCES.remove(entity);
        });
        ClientTickEvents.END_WORLD_TICK.register(CombatEntities::bind);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> bind(null));
    }

    private static void bind(ClientWorld level) {
        if (world == level) return;
        world = level;
        LANCES.clear();
        TIGERS.clear();
    }

    public static Set<Entity> lances(ClientWorld level) {
        return world == level ? LANCE_VIEW : Set.of();
    }

    public static Set<ThunderTigerEntity> tigers(ClientWorld level) {
        return world == level ? TIGER_VIEW : Set.of();
    }
}
