package com.lesha_top1972.basedefense.entity.enemy.bloodthirster;

import com.lesha_top1972.basedefense.block.ModBlocks;
import com.lesha_top1972.basedefense.entity.ModEntities;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/** Состояние принадлежит конкретному боссу. Цели привязаны к нему, поиск по радиусу не требуется. */
final class BloodRitual {
    private final BloodthirsterEntity b;
    private final List<BloodKnotEntity> hearts = new ArrayList<>(), links = new ArrayList<>();
    private int reached, completed, time, drain, stagger;
    private int resumeTicks;
    private final float[] resumeHealth = new float[3];
    private BlockPos source;
    private double lift;
    private static final String KEY = "entity.basedefense.blood_knot.";

    BloodRitual(BloodthirsterEntity boss) { b = boss; }

    static int threshold(float hp) { return hp <= 200 ? 2 : hp <= 400 ? 1 : 0; }

    void recordHealth(float hp) {
        reached = Math.max(reached, threshold(hp));
    }

    void observe() {
        recordHealth(b.getHealth());
        if (b.getHealth() <= 100 && !b.frenzy()) {
            b.enrage();
            cut();
        }
    }

    void write(NbtCompound tag) {
        tag.putInt("FeastThreshold", reached);
        tag.putInt("FeastsCompleted", completed);
        if (time>0 || resumeTicks>0) {
            tag.putInt("FeastTicks",Math.max(time,resumeTicks));
            if (time>0) {
                for (BloodKnotEntity heart : hearts) tag.putFloat("FeastHeart"+(-heart.index()-1),heart.getHealth());
            } else {
                for (int i=0;i<3;i++) tag.putFloat("FeastHeart"+i,resumeHealth[i]);
            }
        }
        tag.putInt("BloodStagger", stagger);
    }

    void read(NbtCompound tag) {
        reached = MathHelper.clamp(tag.getInt("FeastThreshold"),0,2);
        completed = MathHelper.clamp(tag.getInt("FeastsCompleted"),0,reached);
        resumeTicks = MathHelper.clamp(tag.getInt("FeastTicks"),0,200);
        for (int i=0;i<3;i++) resumeHealth[i]=MathHelper.clamp(tag.getFloat("FeastHeart"+i),0,10);
        stagger = MathHelper.clamp(tag.getInt("BloodStagger"),0,120);
    }

    boolean owns(BloodKnotEntity node) { return hearts.contains(node) || links.contains(node); }
    boolean charging() { return time > 0; }
    boolean busy() { return charging() || stagger > 0; }
    boolean firstDone() { return completed > 0; }
    boolean pending() { return completed < reached; }

    private boolean clear(Vec3d p) {
        return b.getWorld().isChunkLoaded(BlockPos.ofFloored(p)) &&
                b.getWorld().raycast(new RaycastContext(b.getPos().add(0,2.45,0),p,
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE,b)).getType()==HitResult.Type.MISS;
    }

    private boolean add(Vec3d p, int index) {
        BloodKnotEntity node = ModEntities.BLOOD_KNOT.create(b.getWorld());
        if (node == null) return false;
        node.bind(b,index);
        node.setPosition(p.x,p.y-.475,p.z);
        if (!b.getWorld().spawnEntity(node)) return false;
        (index < 0 ? hearts : links).add(node);
        return true;
    }

    void connect(BlockPos pool) {
        if (busy() || pending() || b.frenzy() || !links.isEmpty() || !b.getWorld().getBlockState(pool).isOf(ModBlocks.BLOOD_POOL)) return;
        Vec3d from = Vec3d.ofBottomCenter(pool).add(0,.52,0), to = b.getPos().add(0,2.45,0);
        if (!clear(from)) return;
        source = pool;
        int count = (int)Math.ceil(from.distanceTo(to)/.72);
        for (int i=0;i<count;i++) {
            if (!add(from.lerp(to,i/(double)count),i)) { cut(); return; }
        }
        drain = 80;
    }

    void tickThread() {
        if (links.isEmpty()) return;
        Vec3d from = Vec3d.ofBottomCenter(source).add(0,.52,0), to = b.getPos().add(0,2.45,0);
        if (b.getTarget()==null || !clear(from) || !b.getWorld().getBlockState(source).isOf(ModBlocks.BLOOD_POOL)
                || from.distanceTo(to)>11 || links.stream().anyMatch(n -> !n.isAlive())) { cut(); return; }
        int count = (int)Math.ceil(from.distanceTo(to)/.72);
        while (links.size()>count) links.remove(links.size()-1).discard();
        while (links.size()<count) if (!add(from.lerp(to,links.size()/(double)count),links.size())) { cut(); return; }
        for (int i=0;i<count;i++) links.get(i).setPosition(from.lerp(to,i/(double)count).add(0,-.475,0));
        if (--drain<=0) {
            b.heal(12);
            b.sound(SoundEvents.ENTITY_WARDEN_HEARTBEAT,1.2f,.72f);
            cut();
        }
    }

    void breakKnot(BloodKnotEntity node) {
        if (node.heart()) {
            hearts.remove(node);
            node.discard();
            b.sound(SoundEvents.BLOCK_GLASS_BREAK,1,.66f);
            if (hearts.isEmpty()) {
                completed++;
                time = 0;
                stun(120);
            }
        } else {
            cut();
            b.sound(SoundEvents.ENTITY_LEASH_KNOT_BREAK,1.2f,.8f);
        }
    }

    private void cut() {
        links.forEach(BloodKnotEntity::discard);
        links.clear();
        source = null;
        drain = 0;
    }

    void close() {
        cut();
        hearts.forEach(BloodKnotEntity::discard);
        hearts.clear();
        time = 0;
    }

    void stun(int ticks) {
        cut();
        stagger = ticks;
        b.getNavigation().stop();
        b.setVelocity(0,Math.min(0,b.getVelocity().y),0);
        b.sound(SoundEvents.BLOCK_ANVIL_LAND,.6f,.72f);
        BloodFx.splash(b.getWorld(),b.getX(),b.getBodyY(.65),b.getZ(),26,.65);
        b.ritualPose(2);
    }

    void start() {
        cut();
        b.getNavigation().stop();
        // Ищем свободные места по трём секторам, с запасными радиусами для помещений.
        int duration = resumeTicks == 0 ? 200 : resumeTicks;
        boolean resume = resumeTicks > 0;
        resumeTicks = 0;
        for (int i=0;i<3;i++) {
            if (resume && resumeHealth[i]<=0) continue;
            for (int k=0;k<24;k++) {
                double a = Math.toRadians(b.getYaw()+120*i+(k%8-3.5)*12);
                double radius = 4.2-1.15*(k/8);
                double x=b.getX()-Math.sin(a)*radius, z=b.getZ()+Math.cos(a)*radius;
                if (!b.getWorld().isChunkLoaded(BlockPos.ofFloored(x,b.getY(),z))) continue;
                BlockPos spot=b.groundSpot(x,z);
                Vec3d p = new Vec3d(x,spot==null ? b.getY()+1.15 : spot.getY()+1.05,z);
                if (Math.abs(p.y-b.getY()-1)>1.6 || !clear(p)
                        || !b.getWorld().isSpaceEmpty(b,Box.of(p,.9,1,.9))
                        || hearts.stream().anyMatch(h->h.squaredDistanceTo(p)<2.25)) continue;
                if (add(p,-i-1)) {
                    if (resume) hearts.get(hearts.size()-1).setHealth(resumeHealth[i]);
                    break;
                }
            }
        }
        if (hearts.isEmpty()) { completed++; stun(120); return; }
        lift = resume ? b.getY()-.88 : b.getY();
        time = duration;
        b.ritualPose(1);
        b.sound(SoundEvents.ENTITY_WARDEN_ROAR,1.35f,.68f);
    }

    // -1 — продолжается пауза, 1..3 — сила ответной серии.
    int tick() {
        b.getNavigation().stop();
        if (stagger>0) {
            b.setVelocity(0,b.getVelocity().y,0);
            if (--stagger==0) b.ritualPose(0);
            else if (b.ritualPose()<0 && stagger<=37) b.ritualPose(2);
            return -1;
        }
        hearts.removeIf(n -> !n.isAlive());
        if (hearts.isEmpty()) { completed++; time=0; stun(120); return -1; }
        double rise = MathHelper.clamp((lift+.88-b.getY())*.24,-.12,.075);
        b.setVelocity(0,rise,0);
        b.velocityModified=true;
        if (time % (time<=60?10:20)==0) b.sound(SoundEvents.ENTITY_WARDEN_HEARTBEAT,1.6f,1.3f-time*.003f);
        if (--time>0) return -1;
        int strength = hearts.size();
        completed++;
        close();
        b.ritualPose(0);
        return strength;
    }

    Text title() {
        if (time>0) return Text.translatable(KEY+"feast",(time+19)/20,hearts.size());
        if (stagger>0) return Text.translatable(KEY+"stun",(stagger+19)/20);
        if (b.clashOpen()) return Text.translatable(KEY+"clash");
        if (drain>0) return Text.translatable(KEY+"thread",(drain+19)/20);
        if (b.frenzy()) return b.getDisplayName().copy().append(" · ").append(Text.translatable(KEY+"frenzy"));
        return b.getDisplayName();
    }
}
