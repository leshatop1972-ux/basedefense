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
    private final List<BloodKnotEntity> links = new ArrayList<>();
    private int drain, stagger;
    private BlockPos source;
    private static final String KEY = "entity.basedefense.blood_knot.";

    BloodRitual(BloodthirsterEntity boss) { b = boss; }

    void observe() {
        if (b.getHealth() <= 100 && !b.frenzy()) {
            b.enrage();
            cut();
        }
    }

    void write(NbtCompound tag) {
        tag.putInt("BloodStagger", stagger);
    }

    void read(NbtCompound tag) {
        stagger = MathHelper.clamp(tag.getInt("BloodStagger"),0,40);
    }

    boolean owns(BloodKnotEntity node) { return links.contains(node); }
    boolean busy() { return stagger > 0; }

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
        links.add(node);
        return true;
    }

    void connect(BlockPos pool) {
        if (busy() || b.frenzy() || !links.isEmpty() || !b.getWorld().getBlockState(pool).isOf(ModBlocks.BLOOD_POOL)) return;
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

    void breakKnot() {
        for (int i=0;i<links.size();i+=2) {
            var n = links.get(i);
            BloodFx.splash(b.getWorld(),n.getX(),n.getBodyY(.5),n.getZ(),3,.1);
        }
        cut();
        b.sound(SoundEvents.ENTITY_LEASH_KNOT_BREAK,1.2f,.8f);
    }

    private void cut() {
        links.forEach(BloodKnotEntity::discard);
        links.clear();
        source = null;
        drain = 0;
    }

    void close() { cut(); }

    void stun(int ticks) {
        cut();
        stagger = ticks;
        b.getNavigation().stop();
        b.setVelocity(0,Math.min(0,b.getVelocity().y),0);
        b.sound(SoundEvents.BLOCK_ANVIL_LAND,.6f,.72f);
        BloodFx.splash(b.getWorld(),b.getX(),b.getBodyY(.65),b.getZ(),26,.65);
        b.ritualPose(2);
    }

    void tick() {
        if (stagger>0) {
            b.setVelocity(0,b.getVelocity().y,0);
            if (--stagger==0) b.ritualPose(0);
            else if (b.ritualPose()<0 && stagger<=37) b.ritualPose(2);
        }
    }

    Text title() {
        if (stagger>0) return Text.translatable(KEY+"stun",(stagger+19)/20);
        if (b.clashOpen()) return Text.translatable(KEY+"clash");
        if (drain>0) return Text.translatable(KEY+"thread",(drain+19)/20);
        if (b.frenzy()) return b.getDisplayName().copy().append(" · ").append(Text.translatable(KEY+"frenzy"));
        return b.getDisplayName();
    }
}
