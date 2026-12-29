package com.lesha_top1972.basedefense;

import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;

/** Снимаем только постоянные модификаторы прежних систем из старых сохранений. */
final class LegacyCleanup {
    private static final UUID SPEED = UUID.fromString("6b0f6c1e-3b7a-4f0e-9a51-0d6f3a1c7e01");
    private static final UUID LIFE = UUID.fromString("6b0f6c1e-3b7a-4f0e-9a51-0d6f3a1c7e02");
    private static final UUID DAMAGE = UUID.fromString("6b0f6c1e-3b7a-4f0e-9a51-0d6f3a1c7e04");
    private static final UUID WAVE = UUID.fromString("4b0f0d3c-6a8e-4c1e-9a52-0d1a7c3e5b11");

    static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            remove(handler.player, EntityAttributes.GENERIC_MOVEMENT_SPEED, SPEED);
            remove(handler.player, EntityAttributes.GENERIC_MAX_HEALTH, LIFE);
            remove(handler.player, EntityAttributes.GENERIC_ATTACK_DAMAGE, DAMAGE);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof MobEntity mob && !mob.getCommandTags().isEmpty()) {
                remove(mob, EntityAttributes.GENERIC_MAX_HEALTH, WAVE);
                mob.getCommandTags().remove("basedefense.wave");
                mob.getCommandTags().remove("basedefense.wave_extra");
                mob.getCommandTags().remove("basedefense.wave_boss");
                mob.getCommandTags().remove("basedefense.drawn");
                mob.getCommandTags().remove("basedefense.blood_night");
            }
        });
    }

    private static void remove(LivingEntity entity, EntityAttribute attribute, UUID id) {
        var instance = entity.getAttributeInstance(attribute);
        if (instance == null || instance.getModifier(id) == null) return;
        instance.removeModifier(id);
        if (attribute == EntityAttributes.GENERIC_MAX_HEALTH && entity.getHealth() > entity.getMaxHealth())
            entity.setHealth(entity.getMaxHealth());
    }
}
