package com.lesha_top1972.basedefense.entity.enemy.bloodthirster;

import net.minecraft.entity.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/** Временная цель для обычного оружия и стрел. Удаляется без смерти моба и химического сырья. */
public final class BloodKnotEntity extends MobEntity {
    private static final TrackedData<Integer> OWNER = DataTracker.registerData(BloodKnotEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> INDEX = DataTracker.registerData(BloodKnotEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private BloodthirsterEntity boss;

    public BloodKnotEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        setAiDisabled(true);
        noClip = true;
    }

    public static DefaultAttributeContainer.Builder attributes() {
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 10)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(OWNER, -1);
        dataTracker.startTracking(INDEX, 0);
    }

    void bind(BloodthirsterEntity boss, int index) {
        this.boss = boss;
        dataTracker.set(OWNER, boss.getId());
        dataTracker.set(INDEX, index);
        if (!heart()) setHealth(1);
    }

    public int ownerId() { return dataTracker.get(OWNER); }
    public int index() { return dataTracker.get(INDEX); }
    public boolean heart() { return index() < 0; }
    @Override public boolean isPushable() { return false; }
    @Override public void travel(net.minecraft.util.math.Vec3d input) { setVelocity(0,0,0); }
    @Override public void tick() {
        super.tick();
        if (!getWorld().isClient && (boss == null || !boss.isAlive() || boss.getWorld()!=getWorld()
                || !boss.ritual.owns(this))) discard();
    }

    @Override public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient || !isAlive() || !(amount > 0) || boss == null || !boss.isAlive()
                || !(source.getAttacker() instanceof PlayerEntity player) || player.isSpectator()
                || !boss.ritual.owns(this)) return false;
        BloodFx.splash(getWorld(),getX(),getBodyY(.5),getZ(),7,.16);
        if (heart() && amount < getHealth()) {
            setHealth(getHealth()-amount);
            getWorld().sendEntityStatus(this,(byte)2);
        } else boss.ritual.breakKnot(this);
        return true;
    }
}
