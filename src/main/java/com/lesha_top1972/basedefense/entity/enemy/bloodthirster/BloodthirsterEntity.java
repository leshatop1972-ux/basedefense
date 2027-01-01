package com.lesha_top1972.basedefense.entity.enemy.bloodthirster;

import com.lesha_top1972.basedefense.entity.ModEntities;
import com.lesha_top1972.basedefense.block.BloodPoolBlock;
import com.lesha_top1972.basedefense.block.ModBlocks;
import com.lesha_top1972.basedefense.combat.ShieldBlocker;
import com.lesha_top1972.basedefense.effect.ModEffects;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import com.lesha_top1972.basedefense.sound.ModSounds;
import static com.lesha_top1972.basedefense.entity.enemy.bloodthirster.CrimsonDance.*;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Босс «Кровожад»: огромное (×1.3 модель, хитбокс 1.6×4.0) алое чудовище, 600 HP, две фазы (вторая — с 300 HP).
 * Боевые приёмы и окна попаданий задаёт CrimsonDance. Отдельные действия — смена фазы,
 * кладка и призыв выводка. Их номера сохранены для статусов сущности.
 * Скорость в бою ≈ бег игрока − 15% (во 2‑й фазе +7%). Раз в 7 с рядом появляется кровавая лужа.
 */
public class BloodthirsterEntity extends HostileEntity implements BloodKin {

    public static final int NONE = -1;
    public static final int TRANSFORM = 4;
    public static final int SUMMON = 7;
    public static final int EGGS = 8;
    public static final byte STATUS_BASE = 70;

    /** Длительности (тики), как у анимаций. */
    public static final int TRANSFORM_TICKS = 60;
    /** На этом тике смены фазы появляются мечи и венец (и меняется облик). */
    public static final int TRANSFORM_SWITCH = 44;
    public static final int SUMMON_TICKS = 66;
    public static final int EGGS_TICKS = 71;
    /** Шанс наложить/усилить «Кровотёк» за попадание. */
    static final float BLEED_CHANCE = 0.35f;
    /** Дополнительное лечение за каждое попадание (отдельно от вампиризма и регенерации). */
    static final float HIT_HEAL = 5f;
    /** Масштаб модели в рендере (и всех расстояний ударов). */
    public static final float MODEL_SCALE = 1.3f;

    /** Скорость: 0.23 × 1.4 ≈ 0.32 → бег игрока − 15% (как у рыцаря 0.23 × 1.49 = 90%). */
    static final double BASE_SPEED = 0.265;
    static final double CHASE = 1.4;
    public static final float PHASE2_HEALTH = 300f;
    /** Во 2‑й фазе скорость +7%. */
    static final double PHASE2_SPEED = 1.07;
    /** Перезарядка «зова выводка» и «кровавой кладки» — по 2 минуты. */
    public static final int SUMMON_CD = 2400;
    public static final int EGGS_CD = 2400;

    // Точка начала остаётся доступной и тем, кто вошёл в радиус видимости в середине серии.
    private static final TrackedData<Long> FOOTWORK =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.LONG);

    public int footwork() { return (int)(dataTracker.get(FOOTWORK)&255); }
    public float footworkTick(float delta) {
        return Math.max(0,getWorld().getTime()-(dataTracker.get(FOOTWORK)>>>8)+delta);
    }
    public boolean watching() { return dataTracker.get(FACING)!=Float.MAX_VALUE; }

    private static final TrackedData<Long> DANCE =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Float> FACING =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.FLOAT);

    public CrimsonDance dance() {
        if (ritualPose()<0) return CrimsonDance.of((-ritualPose()) & 255);
        return CrimsonDance.of((int)(dataTracker.get(DANCE) & 255L));
    }

    public float danceTick(float delta) {
        if (ritualPose()<0) return (-ritualPose()) >>> 8;
        return Math.max(0, getWorld().getTime() - (dataTracker.get(DANCE) >>> 8) + delta);
    }

    public float danceYaw() { return dataTracker.get(FACING); }

    public float combatYaw(float fallback) {
        float yaw = danceYaw();
        return yaw == Float.MAX_VALUE ? fallback : yaw;
    }

    private static final TrackedData<Boolean> PHASE2 =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final TrackedData<Integer> POSE =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> POSE_START =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Boolean> FRENZY =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> CLASH =
            DataTracker.registerData(BloodthirsterEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    final BloodRitual ritual = new BloodRitual(this);
    private BrawlGoal combat;

    public boolean frenzy() { return dataTracker.get(FRENZY); }
    public boolean clashOpen() { return dataTracker.get(CLASH); }
    public int ritualPose() { return dataTracker.get(POSE); }
    public float ritualAge(float delta) { return Math.max(0,getWorld().getTime()-dataTracker.get(POSE_START)+delta); }
    void ritualPose(int pose) {
        if (ritualPose() == pose) return;
        dataTracker.set(POSE_START,getWorld().getTime());
        dataTracker.set(POSE,pose);
    }

    void enrage() {
        dataTracker.set(FRENZY,true);
        sound(SoundEvents.ENTITY_WARDEN_ROAR,1.25f,1.23f);
        sound(SoundEvents.BLOCK_GLASS_BREAK,1.5f,.6f);
        BloodFx.splash(getWorld(),getX(),getBodyY(.9),getZ(),38,.85);
    }

    /** Только после успешной проверки навыка, его оружия, цели и отката. */
    public void clash(ServerPlayerEntity player) {
        if (getWorld().isClient || !isAlive() || !clashOpen() || player.getWorld()!=getWorld()
                || !player.canSee(this) || !combat.canClash()) return;
        // Отрицательная поза фиксирует кадр и номер клипа на три тика, без остановки мира.
        int contact = (combat.tick << 8) | combat.action;
        combat.finish(0);
        ritual.stun(40);
        ritualPose(-contact);
        Vec3d hit = getPos().add(0,1.9,0).lerp(player.getEyePos(),.35);
        ((ServerWorld)getWorld()).spawnParticles(ParticleTypes.ELECTRIC_SPARK,hit.x,hit.y,hit.z,32,.28,.22,.28,.32);
        sound(ModSounds.CRIMSON_CROSS,1.15f,.83f);
    }

    private final ServerBossBar bossBar = new ServerBossBar(this.getDisplayName(), BossBar.Color.RED,
            BossBar.Style.NOTCHED_10);
    private boolean transforming;
    /** Раз в 7 с в бою рядом появляется кровавая лужа. */
    public static final int POOL_EVERY = 140;
    private int poolTimer = POOL_EVERY;

    /** Только клиент: текущее действие и когда началось. */
    public int clientAction = NONE;
    public int clientActionAge;

    // Поза зависит от пройденного пути этой сущности. Модель рендера общая для всех боссов.
    private float oldPath, path, oldForward, forwardSpeed, oldSide, sideSpeed, oldAlert, alert;
    private float oldFacing=Float.MAX_VALUE, lastFacing=Float.MAX_VALUE;
    public float stride(float delta) { return MathHelper.lerp(delta,oldPath,path); }
    public float gaitForward(float delta) { return MathHelper.lerp(delta,oldForward,forwardSpeed); }
    public float gaitSide(float delta) { return MathHelper.lerp(delta,oldSide,sideSpeed); }
    public float readiness(float delta) { return MathHelper.lerp(delta,oldAlert,alert); }
    public float displayYaw(float yaw,float delta) {
        if (!watching() || oldFacing==Float.MAX_VALUE || dance()!=null) return combatYaw(yaw);
        return MathHelper.lerpAngleDegrees(delta,oldFacing,danceYaw());
    }

    @Override public void tick() {
        super.tick();
        if (!getWorld().isClient) return;
        oldFacing=lastFacing;
        lastFacing=danceYaw();
        oldPath=path;
        oldForward=forwardSpeed;
        oldSide=sideSpeed;
        oldAlert=alert;
        alert=MathHelper.clamp(alert+(watching()?.23f:-.17f),0,1);
        double dx=getX()-prevX, dz=getZ()-prevZ;
        double distance=Math.hypot(dx,dz);
        if (distance>1.5) {
            forwardSpeed=sideSpeed=oldForward=oldSide=0;
            return;
        }
        path+=(float)distance;
        double yaw=Math.toRadians(combatYaw(bodyYaw));
        forwardSpeed=MathHelper.lerp(.48f,oldForward,(float)(dz*Math.cos(yaw)-dx*Math.sin(yaw)));
        sideSpeed=MathHelper.lerp(.48f,oldSide,(float)(dx*Math.cos(yaw)+dz*Math.sin(yaw)));
    }

    public BloodthirsterEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 150;
        this.setPersistent();
        this.setStepHeight(1.1f);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 600.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8.0)
                .add(EntityAttributes.GENERIC_ARMOR, 6.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.85);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(PHASE2, false);
        dataTracker.startTracking(POSE,0);
        dataTracker.startTracking(POSE_START,0L);
        dataTracker.startTracking(FRENZY,false);
        dataTracker.startTracking(CLASH,false);
        dataTracker.startTracking(FOOTWORK, 0L);
        dataTracker.startTracking(DANCE, 0L);
        dataTracker.startTracking(FACING, Float.MAX_VALUE);
    }

    /** Вторая фаза (видно и на клиенте: другая текстура, мечи, венец). */
    public boolean isPhase2() {
        return this.dataTracker.get(PHASE2);
    }

    void setPhase2() {
        this.dataTracker.set(PHASE2, true);
        this.applyPhaseSpeed();
    }

    /** Скорость по фазе: во 2‑й на 7% быстрее (и шаг, и погоня). */
    private void applyPhaseSpeed() {
        var speed = this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(this.isPhase2() ? BASE_SPEED * PHASE2_SPEED : BASE_SPEED);
        }
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        combat = new BrawlGoal(this);
        this.goalSelector.add(2, combat);
        this.goalSelector.add(7, new WanderAroundFarGoal(this, 0.7));
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));
        this.goalSelector.add(8, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
        this.targetSelector.add(3, new ActiveTargetGoal<>(this, MerchantEntity.class, true));
        this.targetSelector.add(3, new ActiveTargetGoal<>(this, IronGolemEntity.class, true));
    }

    // --- полоска босса ---
    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void setCustomName(Text name) {
        super.setCustomName(name);
        this.bossBar.setName(this.getDisplayName());
    }

    @Override
    protected void mobTick() {
        ritual.observe();
        super.mobTick();
        ritual.tickThread();
        if (frenzy() && getTarget()!=null && age%20==0 && !transforming && !ritual.busy()) {
            if (getHealth() <= 1) damage(getDamageSources().genericKill(), Float.MAX_VALUE);
            else setHealth(getHealth()-1);
        }
        bossBar.setName(ritual.title());
        this.bossBar.setPercent(this.getHealth() / this.getMaxHealth());
        com.lesha_top1972.basedefense.effect.BossEffectsSync.tick(this, this.bossBar);
        if (!ritual.busy() && !transforming && getTarget() != null && getTarget().isAlive() && --poolTimer <= 0) {
            this.poolTimer = POOL_EVERY;
            this.spawnBossPool();
        }
    }

    /** Лужа крестом (5 клеток + 0–3 случайных) в 2.5–6 блоках от босса; высыхает сама через 15 с. */
    private void spawnBossPool() {
        World w = this.getWorld();
        double a = this.random.nextDouble() * Math.PI * 2;
        double r = 2.5 + this.random.nextDouble() * 3.5;
        BlockPos center = this.groundSpot(this.getX() + Math.cos(a) * r, this.getZ() + Math.sin(a) * r);
        if (center == null) {
            return;
        }
        List<BlockPos> cells = new ArrayList<>(List.of(center, center.north(), center.south(), center.east(), center.west()));
        for (int k = this.random.nextInt(4); k > 0; k--) {
            cells.add(center.add(this.random.nextInt(3) - 1 + (this.random.nextBoolean() ? 1 : -1), 0,
                    this.random.nextInt(3) - 1));
        }
        BlockState pool = ModBlocks.BLOOD_POOL.getDefaultState();
        for (BlockPos c : cells) {
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos p = c.up(dy);
                if (w.isAir(p) && w.getBlockState(p.down()).isSideSolidFullSquare(w, p.down(), Direction.UP)) {
                    w.setBlockState(p, pool);
                    w.scheduleBlockTick(p, ModBlocks.BLOOD_POOL, BloodPoolBlock.BOSS_POOL_TICKS + this.random.nextInt(20));
                    break;
                }
            }
        }
        ritual.connect(center);
        BloodFx.splash(w, center.getX() + 0.5, center.getY() + 0.3, center.getZ() + 0.5, 16, 0.8);
        this.sound(SoundEvents.ENTITY_SLIME_SQUISH, 1.0f, 0.5f);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        ritual.write(nbt);
        nbt.putBoolean("Frenzy",frenzy());
        nbt.putBoolean("Phase2", this.isPhase2());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        ritual.read(nbt);
        dataTracker.set(FRENZY,nbt.getBoolean("Frenzy"));
        if (ritual.busy()) ritualPose(2);
        this.dataTracker.set(PHASE2, nbt.getBoolean("Phase2"));
        this.applyPhaseSpeed();
        if (this.hasCustomName()) {
            this.bossBar.setName(this.getDisplayName());
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    /** Во время смены облика неуязвим; свой выводок его не ранит. */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (this.transforming || source.getAttacker() instanceof BloodKin) {
            return false;
        }
        boolean hurt = super.damage(source, amount);
        if (hurt && isAlive() && !getWorld().isClient) {
            ritual.observe();
            if (source.getAttacker() instanceof PlayerEntity player) reactTo(player);
        }
        if (hurt && amount >= 2f) {
            BloodFx.splash(this.getWorld(), this.getX(), this.getBodyY(0.6), this.getZ(), 6, 0.4);
        }
        return hurt;
    }

    @Override
    public void onDeath(DamageSource source) {
        ritual.close();
        super.onDeath(source);
        BloodFx.splash(this.getWorld(), this.getX(), this.getBodyY(0.5), this.getZ(), 60, 1.2);
    }

    private static final net.minecraft.particle.DustParticleEffect COCOON_STREAM =
            new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(0.62f, 0.02f, 0.08f), 1.3f);
    private static final net.minecraft.particle.DustParticleEffect COCOON_SHELL =
            new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(0.30f, 0.0f, 0.04f), 2.4f);
    private static final net.minecraft.particle.DustParticleEffect COCOON_GLOW =
            new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1.0f, 0.18f, 0.15f), 1.0f);

    @Override
    public void tickMovement() {
        super.tickMovement();
        if (this.getWorld().isClient && this.clientAction == TRANSFORM) {
            int t = this.age - this.clientActionAge;
            if (t >= 0 && t < TRANSFORM_SWITCH) {
                this.cocoonFx(t);
            }
        }
    }

    /**
     * Кровавый кокон (только клиент, тики 0..43 смены облика): из земли по спирали поднимаются 4 кровавых потока,
     * вокруг тела смыкается оболочка из тёмных «лепестков», с ударами сердца (18, 28, 38) она вздувается
     * и сквозь неё пробивается алое свечение; перед разрывом оболочка сжимается и светится трещинами.
     */
    private void cocoonFx(int t) {
        net.minecraft.world.World w = this.getWorld();
        net.minecraft.util.math.random.Random r = this.random;
        double cx = this.getX();
        double cy = this.getY();
        double cz = this.getZ();
        float close = MathHelper.clamp(t / 22f, 0f, 1f);                  // насколько кокон сомкнулся
        float tense = MathHelper.clamp((t - 36) / 8f, 0f, 1f);             // сжатие перед разрывом
        int ph = t >= 18 ? (t - 18) % 10 : 99;
        float beat = ph == 0 ? 1f : ph == 1 ? 0.6f : ph == 3 ? 0.7f : 0f;  // двойной удар
        double rad = 1.35 - 0.25 * close - 0.25 * tense + 0.15 * beat;
        double height = 2.6 - 0.3 * tense;
        // потоки по спирали снизу вверх
        for (int k = 0; k < 4; k++) {
            for (int j = 0; j < 3; j++) {
                double h = ((t * 0.18 + j * 0.33 + k * 0.25) % 1.0);
                double ang = k * Math.PI / 2 + t * 0.22 + h * 3.0;
                double rr = rad * (0.6 + 0.4 * Math.sin(Math.PI * h));
                w.addParticle(COCOON_STREAM, cx + Math.cos(ang) * rr, cy + h * height, cz + Math.sin(ang) * rr,
                        0, 0.02, 0);
            }
        }
        // оболочка из «лепестков»: чем дальше, тем гуще
        int petals = 2 + (int) (close * 8);
        for (int i = 0; i < petals; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double v = r.nextDouble() * 2 - 1;                                // −1..1 по высоте
            double rr = rad * Math.sqrt(1 - v * v * 0.85);
            w.addParticle(COCOON_SHELL, cx + Math.cos(ang) * rr, cy + height * 0.5 + v * height * 0.5,
                    cz + Math.sin(ang) * rr, 0, 0.01, 0);
        }
        if (t < 24 && t % 2 == 0) {                                           // поднимающиеся лепестки
            double ang = r.nextDouble() * Math.PI * 2;
            w.addParticle(ParticleTypes.CRIMSON_SPORE, cx + Math.cos(ang) * 1.6, cy + 0.2, cz + Math.sin(ang) * 1.6,
                    0, 0.06, 0);
        }
        if (beat >= 1f || (tense > 0 && t % 2 == 0)) {                        // свет сквозь кокон
            int n = beat >= 1f ? 10 : 3;
            for (int i = 0; i < n; i++) {
                double ang = r.nextDouble() * Math.PI * 2;
                double hh = 0.4 + r.nextDouble() * (height - 0.6);
                w.addParticle(COCOON_GLOW, cx + Math.cos(ang) * rad * 0.95, cy + hh, cz + Math.sin(ang) * rad * 0.95,
                        Math.cos(ang) * 0.05, 0, Math.sin(ang) * 0.05);
            }
        }
        if (t % 5 == 0) {                                                     // капли стекают с кокона
            double ang = r.nextDouble() * Math.PI * 2;
            w.addParticle(ParticleTypes.DRIPPING_DRIPSTONE_LAVA, cx + Math.cos(ang) * rad, cy + height * 0.4,
                    cz + Math.sin(ang) * rad, 0, 0, 0);
        }
    }

    @Override
    public void handleStatus(byte status) {
        int a = status - STATUS_BASE;
        if (a == TRANSFORM || a == SUMMON || a == EGGS) {
            this.clientAction = a;
            this.clientActionAge = this.age;
        } else {
            super.handleStatus(status);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_HOGLIN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_RAVAGER_DEATH;
    }

    @Override
    public float getSoundPitch() {
        return 0.65f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ENTITY_RAVAGER_STEP, 0.35f, 1.3f);
    }

    // --- помощники боя (сервер) ---
    Vec3d forward() {
        float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    void reactTo(PlayerEntity player) {
        if (combat != null && !player.isCreative() && !player.isSpectator()) {
            combat.threat = player;
            combat.threatAge = 45;
        }
    }

    void faceTarget(LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float yaw = (float) (MathHelper.atan2(dz, dx) * MathHelper.DEGREES_PER_RADIAN) - 90.0f;
        this.setYaw(yaw);
        this.setBodyYaw(yaw);
        this.setHeadYaw(yaw);
    }

    void sendAction(int action) {
        if (CrimsonDance.of(action) != null) {
            dataTracker.set(FACING, getYaw());
            dataTracker.set(DANCE, (getWorld().getTime() << 8) | action);
        } else {
            dataTracker.set(FACING, Float.MAX_VALUE);
            this.getWorld().sendEntityStatus(this, (byte) (STATUS_BASE + action));
        }
    }

    List<LivingEntity> victims(double radius) {
        Box box = this.getBoundingBox().expand(radius, 1.0, radius);
        return this.getWorld().getEntitiesByClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !(e instanceof BloodKnotEntity) && !(e instanceof BloodKin) && !(e instanceof ArmorStandEntity)
                        && !(e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())));
    }

    /** Попадание: урон, отброс (кроме заблокированного щитом), брызги крови. */
    void strike(LivingEntity e, float damage, double knock, double up, boolean multiHit) {
        if (multiHit) {
            e.timeUntilRegen = 0;
        }
        float before = e.getHealth() + e.getAbsorptionAmount();
        if (e.damage(this.getDamageSources().mobAttack(this), damage)) {
            // вампиризм: лечится ровно на столько, сколько здоровья потеряла цель (после брони и щита)
            float dealt = before - (e.getHealth() + e.getAbsorptionAmount());
            if (dealt > 0) {
                this.heal(dealt + HIT_HEAL);                // вампиризм + 5 HP за каждое попадание
                if (this.getWorld() instanceof ServerWorld s) {
                    s.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, this.getX(), this.getBodyY(0.7), this.getZ(),
                            Math.max(1, (int) dealt), 0.5, 0.6, 0.5, 0.05);
                }
                // кровотёк: 35% за попадание, повторное — +1 уровень (до IV) и снова 10 с
                if (this.random.nextFloat() < BLEED_CHANCE) {
                    ModEffects.addBleed(e, this);
                }
            }
            boolean shielded = e instanceof ShieldBlocker sb && sb.basedefense$blockedThisTick();
            if (!shielded) {
                if (knock > 0) {
                    e.takeKnockback(knock, this.getX() - e.getX(), this.getZ() - e.getZ());
                }
                if (up > 0) {
                    e.addVelocity(0, up, 0);
                }
                e.velocityModified = true;
                BloodFx.splash(this.getWorld(), e.getX(), e.getBodyY(0.6), e.getZ(), 10, 0.3);
            }
        }
    }

    /**
     * Где цель относительно босса: [угол от направления взгляда (градусы, + — влево),
     * расстояние до края её хитбокса, угловая полуширина цели]. Так удары попадают «по телу», а не по центру.
     */
    double[] rel(LivingEntity e) {
        double dx = e.getX() - this.getX();
        double dz = e.getZ() - this.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        double fx = -MathHelper.sin(yaw);
        double fz = MathHelper.cos(yaw);
        double along = dx * fx + dz * fz;
        double left = dx * fz - dz * fx;
        double half = e.getWidth() * 0.6;
        double ang = Math.toDegrees(Math.atan2(left, along));
        double pad = dist > half ? Math.toDegrees(Math.asin(Math.min(1.0, half / dist))) : 90.0;
        return new double[]{ang, Math.max(0.0, dist - half), pad};
    }

    /** Цель по высоте в зоне удара (от земли под боссом до up блоков вверх). */
    boolean heightOk(LivingEntity e, double up) {
        return e.getY() < this.getY() + up && e.getY() + e.getHeight() > this.getY() - 1.0;
    }

    void push(double radius, double knock, double up) {
        for (LivingEntity e : this.victims(radius)) {
            e.takeKnockback(knock, this.getX() - e.getX(), this.getZ() - e.getZ());
            e.addVelocity(0, up, 0);
            e.velocityModified = true;
        }
    }

    void sound(SoundEvent s, float vol, float pitch) {
        this.getWorld().playSound(null, this.getX(), this.getY(), this.getZ(), s, SoundCategory.HOSTILE, vol, pitch);
    }

    void groundDust(double d, double radius, int count) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        Vec3d p = this.getPos().add(this.forward().multiply(d));
        BlockState ground = this.getWorld().getBlockState(BlockPos.ofFloored(p.x, this.getY() - 0.5, p.z));
        if (!ground.isAir()) {
            s.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), p.x, this.getY() + 0.1, p.z,
                    count, radius, 0.1, radius, 0.2);
        }
    }

    int countNearby(Class<? extends LivingEntity> type, double radius) {
        return this.getWorld().getEntitiesByClass(type, this.getBoundingBox().expand(radius), LivingEntity::isAlive).size();
    }

    /** Свободная точка на земле около (x, z) не дальше 4 блоков по высоте от улана, или null. */
    BlockPos groundSpot(double x, double z) {
        BlockPos base = BlockPos.ofFloored(x, this.getY(), z);
        for (int dy = 3; dy >= -4; dy--) {
            BlockPos p = base.up(dy);
            World w = this.getWorld();
            if (w.isAir(p) && w.isAir(p.up()) && w.getBlockState(p.down()).isSideSolidFullSquare(w, p.down(), Direction.UP)) {
                return p;
            }
        }
        return null;
    }

    /** Точка для мелкого кровожада (по одному за призыв): впереди, случайно слева или справа. */
    List<BlockPos> bloodlingSpots() {
        Vec3d f = this.forward();
        Vec3d side = new Vec3d(-f.z, 0, f.x);
        int k = this.random.nextBoolean() ? 1 : -1;
        List<BlockPos> out = new ArrayList<>();
        for (int side2 : new int[]{k, -k}) {                // два мелких — по обе стороны
            Vec3d p = this.getPos().add(f.multiply(2.4)).add(side.multiply(2.8 * side2));
            BlockPos spot = this.groundSpot(p.x, p.z);
            out.add(spot != null ? spot : this.getBlockPos());
        }
        return out;
    }

    /** Точки для яиц: три стороны, 5–8 блоков. */
    List<BlockPos> eggSpots() {
        List<BlockPos> out = new ArrayList<>();
        double start = this.random.nextDouble() * Math.PI * 2;
        for (int k = 0; k < 3; k++) {
            double a = start + k * (Math.PI * 2 / 3) + (this.random.nextDouble() - 0.5) * 0.6;
            double r = 5.0 + this.random.nextDouble() * 3.0;
            BlockPos spot = this.groundSpot(this.getX() + Math.cos(a) * r, this.getZ() + Math.sin(a) * r);
            if (spot != null) {
                out.add(spot);
            }
        }
        return out;
    }

    /** Фонтан крови из земли: столб брызг высотой h (растёт с силой k 0..1). */
    void geyser(BlockPos p, double h, int count) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        double x = p.getX() + 0.5;
        double z = p.getZ() + 0.5;
        for (double y = 0.1; y < h; y += 0.5) {
            BloodFx.splash(s, x, p.getY() + y, z, count, 0.15 + y * 0.05);
        }
        s.spawnParticles(ParticleTypes.CRIMSON_SPORE, x, p.getY() + 0.3, z, 8, 0.4, 0.2, 0.4, 0.02);
    }

    void spawnBloodlings(List<BlockPos> spots, LivingEntity target) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        for (BlockPos spot : spots) {
            BloodlingEntity b = ModEntities.BLOODLING.create(s);
            if (b == null) {
                continue;
            }
            b.refreshPositionAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, this.getYaw(), 0f);
            b.initialize(s, s.getLocalDifficulty(spot), SpawnReason.MOB_SUMMONED, null, null);
            if (target != null) {
                b.setTarget(target);
            }
            s.spawnEntity(b);
            this.geyser(spot, 3.0, 10);
            BloodFx.splash(s, b.getX(), b.getY() + 0.6, b.getZ(), 40, 0.7);
            this.placePool(spot, 2);
        }
    }

    void spawnEggs(List<BlockPos> spots) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        for (BlockPos spot : spots) {
            BloodEggEntity egg = ModEntities.BLOOD_EGG.create(s);
            if (egg == null) {
                continue;
            }
            egg.refreshPositionAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5,
                    this.random.nextFloat() * 360f, 0f);
            s.spawnEntity(egg);
            this.geyser(spot, 4.0, 12);
            BloodFx.splash(s, egg.getX(), egg.getY() + 0.8, egg.getZ(), 50, 0.9);
        }
    }

    /** Временная кровавая лужа радиусом r вокруг точки (высыхает сама, как лужи раз в 7 с). */
    void placePool(BlockPos center, int r) {
        World w = this.getWorld();
        BlockState pool = ModBlocks.BLOOD_POOL.getDefaultState();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1 || this.random.nextFloat() < 0.25f) {
                    continue;
                }
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos p = center.add(dx, dy, dz);
                    if (w.isAir(p) && w.getBlockState(p.down()).isSideSolidFullSquare(w, p.down(), Direction.UP)) {
                        w.setBlockState(p, pool);
                        w.scheduleBlockTick(p, ModBlocks.BLOOD_POOL, BloodPoolBlock.BOSS_POOL_TICKS + this.random.nextInt(40));
                        break;
                    }
                }
            }
        }
    }

    /** Трещина по земле вперёд от точки d на длину len (пыль блоков + кровь). */
    void crackLine(double d, double len) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        Vec3d f = this.forward();
        Vec3d a = this.getPos().add(f.multiply(d)).add(0, 0.2, 0);
        Vec3d b = this.getPos().add(f.multiply(d + len)).add(0, 0.2, 0);
        com.lesha_top1972.basedefense.fx.Fx.line(s, a, b, (int) (len / 0.6) + 1, 0,
                com.lesha_top1972.basedefense.fx.Fx.groundId(s, this.getPos()),
                com.lesha_top1972.basedefense.fx.Fx.F_BLOCK | com.lesha_top1972.basedefense.fx.Fx.F_BLOOD);
    }

    /** Кольцо кровавых гейзеров вокруг себя (радиусы 1.5..r). */
    void geyserRing(double r) {
        if (!(this.getWorld() instanceof ServerWorld s)) {
            return;
        }
        com.lesha_top1972.basedefense.fx.Fx.geyserRing(s, this.getPos(), r);
        s.spawnParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(), 2, 0.6, 0.1, 0.6, 0);
    }

    @Override
    public Box getVisibilityBoundingBox() {
        if (dance() != null) return getBoundingBox().expand(17, 5, 17);
        return this.getBoundingBox().expand(3.0, 1.5, 3.0);      // плащ и мечи выходят за хитбокс
    }

    static class BrawlGoal extends Goal {
        private final BloodthirsterEntity boss;
        private int action = NONE;
        private int tick;
        private int cooldown = 40;
        private int lastAction = NONE;
        private final BloodTactics tactics = new BloodTactics();
        private int pause, stepCd, stepAge, moveAge, focusCd, threatAge;
        private PlayerEntity threat;
        private boolean hit, tryStep;
        private LivingEntity committed;
        private int pathDelay;
        private int side = 1;
        private int revelCd;
        private int flourishCd;
        private int chain;
        private boolean canClash() {
            CrimsonDance move = CrimsonDance.of(action);
            return move != null && move.clashAt(tick);
        }
        private int summonCd = 160;
        private int eggsCd = 260;
        private List<BlockPos> spots = new ArrayList<>();
        private final Set<Integer> hitIds = new HashSet<>();


        BrawlGoal(BloodthirsterEntity boss) {
            this.boss = boss;
            this.setControls(EnumSet.of(Control.MOVE, Control.LOOK, Control.JUMP));
        }

        private static boolean valid(LivingEntity t) {
            return t != null && t.isAlive() && !(t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()));
        }

        @Override
        public boolean canStart() {
            return valid(this.boss.getTarget());
        }

        @Override
        public boolean shouldContinue() {
            return boss.ritual.busy() || this.action != NONE || valid(this.boss.getTarget());
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.boss.setAttacking(true);
            side = boss.random.nextBoolean() ? 1 : -1;
            tryStep = true;
            moveAge = 0;
        }

        @Override
        public void stop() {
            boss.ritual.close();
            committed = null;
            threat = null;
            pause = chain = threatAge = stepCd = 0;
            boss.dataTracker.set(FOOTWORK,0L);
            boss.ritualPose(0);
            boss.dataTracker.set(CLASH,false);
            this.boss.setAttacking(false);
            this.boss.getNavigation().stop();
            if (this.action == TRANSFORM && !this.boss.isPhase2()) {
                this.boss.setPhase2();
            }
            this.boss.transforming = false;
            this.action = NONE;
            this.boss.dataTracker.set(DANCE, 0L);
            this.boss.dataTracker.set(FACING, Float.MAX_VALUE);
        }

        private void begin(int a) {
            this.action = a;
            committed = boss.getTarget();
            hit = false;
            boss.dataTracker.set(FOOTWORK,0L);
            this.tick = 0;
            this.hitIds.clear();
            this.boss.getNavigation().stop();
            this.boss.sendAction(a);
        }

        private void finish(int cooldownTicks) {
            boss.dataTracker.set(CLASH,false);
            this.boss.dataTracker.set(DANCE, 0L);
            if (action == TRANSFORM || action == EGGS || action == SUMMON) boss.dataTracker.set(FACING, Float.MAX_VALUE);
            CrimsonDance move = CrimsonDance.of(action);
            if (move != null) tactics.remember(move,hit);
            if (boss.random.nextInt(3)!=0) side = -side;
            committed = null;
            pause = 0;
            moveAge = 0;
            tryStep = cooldownTicks > 0;
            if (cooldownTicks == 0) chain = 0;
            this.lastAction = this.action;
            this.action = NONE;
            this.cooldown = cooldownTicks;
            if (boss.frenzy() && cooldownTicks > 0 && move!=null) {
                if (chain == 0) chain = 2 + boss.random.nextInt(2);
                --chain;
                cooldown = chain == 0 ? 14 : 3;
            } else if (move != null && cooldownTicks > 0) {
                // На промахе есть честное окно для ответа. Успешный контакт ведёт в новую позицию.
                if (!hit) {
                    pause = move==CLEAVE || move==REVEL || move==SCISSORS ? 10 : 5;
                    if (pause==10) cooldown += 4;
                } else cooldown = Math.max(15,cooldownTicks-5);
                cooldown += boss.random.nextInt(5)-2;
            }
        }

        private int pick(double dist) {
            List<int[]> options = new ArrayList<>();
            BloodthirsterEntity b = this.boss;
            if (!b.frenzy() && eggsCd <= 0 && dist < 22 && b.countNearby(BloodEggEntity.class, 32) < 6) {
                options.add(new int[]{EGGS, b.isPhase2() ? 25 : 20});
            }
            if (!b.frenzy() && b.isPhase2() && summonCd <= 0 && dist < 22 && b.countNearby(BloodlingEntity.class, 32) < 4) {
                options.add(new int[]{SUMMON, 25});
            }
            boolean group = b.getWorld().getPlayers().stream()
                    .filter(p -> valid(p) && p.squaredDistanceTo(b)<81 && b.canSee(p)).limit(2).count() > 1;
            int attacks = 0;
            for (CrimsonDance move : CrimsonDance.values()) {
                if ((move == FLOURISH && flourishCd>0) || (move == REVEL && revelCd>0)) continue;
                int weight = tactics.weight(move,dist,b.isPhase2(),group);
                if (weight>0) {
                    options.add(new int[]{move.id(),weight});
                    attacks++;
                }
            }
            if (attacks>1) options.removeIf(o -> o[0]==lastAction);
            int total = 0;
            for (int[] o : options) {
                if (o[0] == this.lastAction) {
                    o[1] /= 3;
                }
                total += o[1];
            }
            if (total <= 0) {
                return NONE;
            }
            int r = b.random.nextInt(total);
            for (int[] o : options) {
                r -= o[1];
                if (r < 0) {
                    return o[0];
                }
            }
            return NONE;
        }

        @Override
        public void tick() {
            if (this.summonCd > 0) {
                this.summonCd--;
            }
            if (this.eggsCd > 0) {
                this.eggsCd--;
            }
            if (flourishCd > 0) flourishCd--;
            if (revelCd > 0) revelCd--;
            BloodthirsterEntity b = this.boss;
            LivingEntity target = b.getTarget();
            boolean hasTarget = valid(target);
            if (stepCd>0) stepCd--;
            if (focusCd>0) focusCd--;
            if (threatAge>0 && --threatAge==0) threat=null;
            if (hasTarget) tactics.observe(target.getId(),target.getX(),target.getZ(),
                    target.getX()-b.getX(),target.getZ()-b.getZ());
            if (b.ritual.busy()) {
                b.ritual.tick();
                return;
            }
            if (b.frenzy() && (action == SUMMON || action == EGGS)) finish(0);
            if (this.action != NONE) {
                this.tick++;
                LivingEntity fixed = CrimsonDance.of(action)!=null ? committed : target;
                this.runAction(valid(fixed) && fixed.getWorld()==b.getWorld() ? fixed : null);
                return;
            }
            if (!hasTarget) {
                return;
            }
            // Меняем фокус только между приёмами. В кооперативе можно отвлечь босса ударом с фланга.
            if (b.footwork()==0 && focusCd==0 && threat!=null && threat!=target && valid(threat)
                    && threat.getWorld()==b.getWorld() && threat.squaredDistanceTo(b)<100 && b.canSee(threat)
                    && (b.squaredDistanceTo(target)>49 || Math.abs(b.rel(threat)[0])>58)) {
                target = threat;
                b.setTarget(target);
                focusCd = 75;
                cooldown = Math.max(cooldown,12);
                side = b.rel(target)[0] > 0 ? 1 : -1;
                chain = 0;
            }
            double dist = b.distanceTo(target);
            b.getLookControl().lookAt(target, 30.0f, 30.0f);

            if (!b.isPhase2() && b.getHealth() <= PHASE2_HEALTH) {
                b.faceTarget(target);
                b.transforming = true;
                this.begin(TRANSFORM);
                return;
            }
            if (pause>0) {
                pause--;
                cooldown = Math.max(0,cooldown-1);
                brake();
                return;
            }
            if (b.footwork()!=0) {
                maneuver(target,dist);
                cooldown = Math.max(0,cooldown-1);
                return;
            }
            if (this.cooldown > 0) {
                this.cooldown--;
                this.chase(target, dist);
                return;
            }
            if (!b.getVisibilityCache().canSee(target) || dist > 26) {
                this.chase(target, dist);
                return;
            }
            if (Math.abs(b.rel(target)[0])>16) {
                b.getNavigation().stop();
                turn(target,17);
                brake();
                return;
            }
            int a = this.pick(dist);
            if (a == NONE) {
                this.chase(target, dist);
                return;
            }
            b.faceTarget(target);
            this.begin(a);
        }

        private void turn(LivingEntity target, float limit) {
            if (boss.watching()) boss.setYaw(boss.danceYaw());
            float angle = (float)boss.rel(target)[0];
            float yaw = boss.getYaw()-MathHelper.clamp(angle,-limit,limit);
            boss.setYaw(yaw);
            boss.setBodyYaw(yaw);
            boss.setHeadYaw(yaw);
            boss.dataTracker.set(FACING,yaw);
        }

        private void maneuver(LivingEntity target,double dist) {
            int kind = boss.footwork();
            int age = ++stepAge;
            if (age >= 14) {
                boss.dataTracker.set(FOOTWORK,0L);
                brake();
                return;
            }
            if (age<4 || age>9) turn(target,12);
            else {
                boss.setYaw(boss.danceYaw());
                boss.setBodyYaw(boss.danceYaw());
            }
            double speed = BloodTactics.speed(age);
            double forward = switch(kind) {
                case BloodTactics.BACK -> -.83*speed;
                case BloodTactics.PRESS -> dist>3.7 ? speed : 0;
                default -> (dist<4 ? -.29 : .25)*speed;
            };
            double left = kind==BloodTactics.RIGHT ? -speed : kind==BloodTactics.LEFT ? speed : 0;
            if (speed==0 || !step(forward,left)) brake();
            else if (age==5) {
                boss.groundDust(-.2,.36,9);
                boss.sound(kind==BloodTactics.PRESS ? ModSounds.CRIMSON_PRESS : ModSounds.CRIMSON_SLIP,.88f,1f);
            }
        }

        private void chase(LivingEntity target, double dist) {
            BloodthirsterEntity b = boss;
            boolean visible = b.getVisibilityCache().canSee(target);
            if (!visible || dist>11 || Math.abs(target.getY()-b.getY())>1.6 || !b.isOnGround()) {
                b.dataTracker.set(FACING,Float.MAX_VALUE);
                if (--pathDelay<=0) {
                    pathDelay = 7;
                    b.getNavigation().startMovingTo(target, CHASE);
                }
                return;
            }
            pathDelay=0;
            b.getNavigation().stop();
            turn(target,14);
            if (Math.abs(b.rel(target)[0])>45) { brake(); return; }
            if (tryStep && stepCd==0 && cooldown>=13) {
                tryStep=false;
                side=tactics.side(side);
                int kind=tactics.reposition(dist,threatAge>12,b.frenzy(),side,b.random.nextInt(100));
                if (kind!=0) {
                    stepAge=0;
                    stepCd=b.frenzy()?30:46;
                    b.dataTracker.set(FOOTWORK,(b.getWorld().getTime()<<8)|kind);
                    brake();
                    return;
                }
            }
            moveAge++;
            // Сначала набирает скорость, в конце дуги притормаживает и ставит опорную ногу.
            double pace = Math.min(1,moveAge/5.0)*Math.min(1,(cooldown+2)/5.0);
            double forward = dist<3.25 ? -.18 : dist>6.1 ? .23 : dist>5 ? .08 : 0;
            if (tactics.closing() && dist<5) forward=-.17;
            if (tactics.escaping() && dist>4) forward=.25;
            double across=(tactics.circling()?.24:dist>7?.08:.16)*side;
            if (!step(forward*pace,across*pace)) {
                if (step(forward*pace,-across*pace)) side=-side;
                else if (dist>5) b.getNavigation().startMovingTo(target,CHASE);
                else brake();
            }
        }

        private void brake() {
            Vec3d v = this.boss.getVelocity();
            this.boss.setVelocity(v.x * 0.5, v.y, v.z * 0.5);
        }

        // Проверяем пространство всей фигуры и опору под следующим шагом с запасом на инерцию.
        private boolean step(double forward, double left) {
            BloodthirsterEntity b = boss;
            if (!b.isOnGround()) return false;
            double yaw = Math.toRadians(b.getYaw());
            double x = -Math.sin(yaw) * forward + Math.cos(yaw) * left;
            double z = Math.cos(yaw) * forward + Math.sin(yaw) * left;
            Box next = b.getBoundingBox().offset(x * 1.6, 0, z * 1.6);
            BlockPos foot = BlockPos.ofFloored(b.getX()+x*1.6,b.getY()-.15,b.getZ()+z*1.6);
            if (!b.getWorld().isChunkLoaded(foot) || !b.getWorld().isSpaceEmpty(b, b.getBoundingBox().stretch(x*1.6,0,z*1.6)) ||
                    !b.getWorld().getBlockCollisions(b,next.contract(.55,0,.55).offset(0,-.65,0)).iterator().hasNext() ||
                    b.getWorld().getBlockState(foot).isOf(net.minecraft.block.Blocks.MAGMA_BLOCK) ||
                    b.getWorld().getBlockState(foot.up()).isIn(net.minecraft.registry.tag.BlockTags.FIRE) ||
                    b.getWorld().containsFluid(next.offset(0, -.1, 0))) return false;
            b.setVelocity(x, b.getVelocity().y, z);
            b.velocityModified = true;
            return true;
        }

        private void dance(CrimsonDance move, LivingEntity target, int t) {
            BloodthirsterEntity b = boss;
            b.dataTracker.set(CLASH, canClash());
            // Если ИИ удерживали навыком, возвращаем часы анимации к фактическому тику удара.
            if (Math.abs(b.danceTick(0) - t) > 1) {
                b.dataTracker.set(DANCE, ((b.getWorld().getTime() - t) << 8) | action);
            }
            if (target != null && (t <= move.lock || move == REVEL && t >= 62 && t <= 68)) {
                if (b.canSee(target)) turn(target,move==FLANK ? 14 : 9);
            }
            float yaw = b.danceYaw();
            b.setYaw(yaw);
            b.setBodyYaw(yaw);
            b.setHeadYaw(yaw);
            if (move == FLANK && t >= 4 && t <= 10) {
                if (!step(.07, -(.18+.24*Math.sin((t-4)*Math.PI/6)))) brake();
            } else if (move == FLANK && t >= 15 && t <= 18) {
                if (!step(t==15 ? .35 : t==18 ? .4 : .82, 0)) brake();
            } else if (move == NEEDLE && t>=4 && t<=10 && target!=null && b.squaredDistanceTo(target)<30) {
                if (!step(-.14,.085*side)) brake();
            } else if (move == LASH && t>=5 && t<=11) {
                if (!step(.045,.13*side)) brake();
            } else if (move == SCISSORS && t>=20 && t<=23 && target!=null && b.squaredDistanceTo(target)>10) {
                if (!step(.22,0)) brake();
            } else if (move == RETURN && t <= 5) {
                if (!step(-.13, 0)) brake();
            } else if (move == CLEAVE && t >= 40 && t <= 42) {
                if (!step(.32, 0)) brake();
            } else brake();

            if (move == SCISSORS && t == 26) b.sound(ModSounds.CRIMSON_CROSS,.9f,1f);
            if (t == 3) b.sound(ModSounds.CRIMSON_DRAW, 1.15f, move == REVEL ? .66f : 1f);
            // Оба клинка «Ножниц» сходятся одновременно. Один звук и одно попадание на цель.
            int previousStart = -1;
            for (CrimsonDance.Cut cut : move.cuts) {
                boolean newSwing = cut.start() != previousStart;
                previousStart = cut.start();
                if (newSwing && t == cut.start() - 2) {
                    b.sound(move==CLEAVE || move==SCISSORS ? ModSounds.CRIMSON_STEEL
                            : cut.line() ? ModSounds.CRIMSON_PIERCE : ModSounds.CRIMSON_WHIP,
                            1.25f, move == CLEAVE ? .74f : 1f + (t % 5) * .045f);
                }
                if (t < cut.start() || t > cut.end()) continue;
                if (newSwing && t == cut.start()) hitIds.clear();
                for (LivingEntity e : b.victims(cut.reach() + 1)) {
                    if (hitIds.contains(e.getId()) || !b.heightOk(e, move == RETURN ? 1.05 : 3.6)) continue;
                    double[] r = b.rel(e);
                    if (!cut.touches(t, r[0], r[1], r[2]) || !b.canSee(e)) continue;
                    hitIds.add(e.getId());
                    float before = e.getHealth() + e.getAbsorptionAmount();
                    b.strike(e, cut.damage(), cut.knock(), move == RETURN ? .44 : .12, true);
                    if (e.getHealth() + e.getAbsorptionAmount() < before) {
                        if (e == committed || e instanceof PlayerEntity) hit=true;
                        b.getWorld().playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.CRIMSON_HIT,
                                SoundCategory.HOSTILE, .85f, cut.damage() >= 12 ? .8f : 1.12f);
                    }
                }
            }
            if (t >= move.length) {
                if (move == FLOURISH) flourishCd = 105;
                if (move == REVEL) revelCd = 320;
                finish(move.recovery);
            }
        }

        private void runAction(LivingEntity target) {
            BloodthirsterEntity b = this.boss;
            int t = this.tick;
            CrimsonDance move = CrimsonDance.of(action);
            if (move != null) {
                dance(move, target, t);
                return;
            }
            switch (this.action) {
                case TRANSFORM -> {
                    b.getNavigation().stop();
                    if (t == 1) {
                        b.sound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.5f, 0.55f);
                        BloodFx.splash(b.getWorld(), b.getX(), b.getBodyY(0.6), b.getZ(), 40, 1.0);
                    }
                    // кокон (частицы рисует клиент): сердце бьётся на тиках 18, 28, 38 — как в анимации
                    if (t >= 18 && t < TRANSFORM_SWITCH && (t - 18) % 10 == 0) {
                        b.sound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 2.0f, 0.6f);
                    }
                    if (t == 10) {
                        b.sound(SoundEvents.BLOCK_HONEY_BLOCK_SLIDE, 1.4f, 0.5f);
                    }
                    if (t == TRANSFORM_SWITCH - 4) {
                        b.sound(SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.0f, 0.6f);
                    }
                    if (t == TRANSFORM_SWITCH) {
                        b.setPhase2();
                        b.sound(SoundEvents.ENTITY_WARDEN_ROAR, 1.4f, 1.2f);
                        b.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f);
                        if (b.getWorld() instanceof net.minecraft.server.world.ServerWorld sw) {
                            com.lesha_top1972.basedefense.fx.Fx.cocoonBurst(sw, b.getPos(), 6.0);
                        }
                        BloodFx.splash(b.getWorld(), b.getX(), b.getBodyY(0.5), b.getZ(), 40, 1.4);
                        b.push(5.0, 1.6, 0.35);     // ударная волна без урона
                    }
                    if (t >= TRANSFORM_TICKS) {
                        b.transforming = false;
                        this.summonCd = 160;
                        this.eggsCd = 300;
                        this.finish(30);
                    }
                }
                case SUMMON -> {
                    // мечи скрещены над головой, вопль; фонтан крови в точке 12–37; удар мечами в землю на 37
                    if (target != null && t < 24) {
                        b.faceTarget(target);
                    }
                    if (t == 12) {
                        this.spots = b.bloodlingSpots();
                        b.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1.2f, 0.5f);
                        b.sound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.0f, 1.1f);
                    }
                    if (t > 12 && t < 37 && t % 3 == 0) {
                        for (BlockPos p : this.spots) {
                            b.geyser(p, 0.6 + (t - 12) * 0.1, 3);
                        }
                    }
                    if (t == 37) {
                        b.spawnBloodlings(this.spots, target);
                        b.groundDust(2.0, 1.4, 30);
                        b.crackLine(1.0, 3.0);
                        b.sound(SoundEvents.ENTITY_SLIME_SQUISH, 1.6f, 0.4f);
                        b.sound(SoundEvents.ENTITY_ZOMBIE_INFECT, 1.2f, 0.5f);
                        b.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.4f, 0.7f);
                    }
                    if (t >= SUMMON_TICKS) {
                        this.summonCd = SUMMON_CD;
                        this.finish(24);
                    }
                }
                case EGGS -> {
                    // руки с мечами раскинуты (вопль), мечи в землю на 25, земля кипит, яйца на 31
                    if (t == 7) {
                        this.spots = b.eggSpots();
                        b.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1.2f, 0.4f);
                    }
                    if (t == 14) {
                        b.sound(SoundEvents.ENTITY_WARDEN_ROAR, 0.9f, 1.4f);
                    }
                    if (t > 7 && t < 31 && t % 2 == 0) {
                        for (BlockPos p : this.spots) {
                            b.geyser(p, 0.4 + (t - 7) * 0.085, 2);
                        }
                    }
                    if (t == 25) {
                        b.groundDust(1.6, 1.6, 36);
                        b.geyserRing(4.5);
                        b.sound(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.4f, 0.4f);
                    }
                    if (t == 31) {
                        b.spawnEggs(this.spots);
                        b.sound(SoundEvents.ENTITY_SLIME_SQUISH, 1.6f, 0.35f);
                        b.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.4f, 0.6f);
                    }
                    if (t >= EGGS_TICKS) {
                        this.eggsCd = EGGS_CD;
                        this.finish(27);
                    }
                }
                default -> this.finish(20);
            }
        }
    }
}
