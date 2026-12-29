package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.skill.SeveranceSequence.*;

public final class Severance {
    public static final Identifier FX=new Identifier("basedefense","severance_fx");
    final LivingEntity target;
    private final ServerWorld world;
    private final ItemStack blade;
    private final int slot;
    private final SkillTimeline.Cursor hits=TIMELINE.start();
    private Vec3d direction,launch;
    boolean striking;
    private static final float[] PITCH={.86f,1.12f,.98f,1.23f,.79f,1.01f,.89f,1.18f,1.32f,.96f};

    private Severance(ServerPlayerEntity p,LivingEntity e) {
        target=e;
        world=p.getServerWorld();
        blade=p.getMainHandStack();
        slot=p.getInventory().selectedSlot;
        direction=axis(p);
    }

    private static Severance fail(ServerPlayerEntity p,String key) {
        p.sendMessage(Text.translatable("skill.basedefense.severance."+key),true);
        return null;
    }

    static Severance start(ServerPlayerEntity p) {
        if (!KatanaCombat.holding(p)) return fail(p,"weapon");
        if (!KatanaCombat.canDraw(p) || !StrengthTest.mobile(p) || !p.isOnGround() || p.isTouchingWater())
            return fail(p,"stance");
        Vec3d eye=p.getEyePos(), look=p.getRotationVector();
        LivingEntity choice=null;
        double best=Double.MAX_VALUE;
        for (LivingEntity e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,
                p.getBoundingBox().expand(6,2,6),v->StrengthTest.eligible(p,v))) {
            if (p.squaredDistanceTo(e)>36 || Math.abs(e.getY()-p.getY())>1.25) continue;
            Vec3d offset=e.getBoundingBox().getCenter().subtract(eye);
            boolean direct=e.getBoundingBox().expand(.15).raycast(eye,eye.add(look.multiply(7))).isPresent();
            double dot=offset.normalize().dotProduct(look);
            if (!direct && dot<.91) continue;
            double score=offset.length()+(direct?0:9+(1-dot)*26);
            if (score<best) {best=score;choice=e;}
        }
        if (choice==null) return fail(p,"target");
        Severance cast=new Severance(p,choice);
        if (cast.route(p)==null) return fail(p,"path");
        StrengthTest.plant(p,"basedefense:severance");
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified=true;
        cast.sound(p.getPos(),ModSounds.DRAW,.88f,1);
        return cast;
    }

    private Vec3d axis(ServerPlayerEntity p) {
        Vec3d d=target.getPos().subtract(p.getPos());
        return new Vec3d(d.x,0,d.z).normalize();
    }

    // Sweep to the far side before committing. Only the selected victim is permeable.
    private Vec3d route(ServerPlayerEntity p) {
        Vec3d pos=p.getPos(), d=target.getPos().subtract(pos);
        double distance=d.horizontalLength();
        if (distance<.08 || distance>7 || !p.isOnGround() || p.isTouchingWater()) return null;
        Vec3d step=axis(p).multiply(distance+1.65+target.getWidth()*.72);
        if (step.length()>9.5) return null;
        Vec3d safe=CounterStep.sweep(world,p,pos,step,target);
        return safe.squaredDistanceTo(pos.add(step))<1e-6?safe:null;
    }

    boolean tick(ServerPlayerEntity p,int age) {
        if (p.getServerWorld()!=world || !StrengthTest.mobile(p) || p.getMainHandStack()!=blade
                || p.getInventory().selectedSlot!=slot || !KatanaCombat.holding(p) || p.isUsingItem()) return false;
        if (age>TIMELINE.hit(2*COUNT-1)) return true;
        if (target.getWorld()!=world || !StrengthTest.eligible(p,target) || p.squaredDistanceTo(target)>64
                || Math.abs(p.getY()-target.getY())>1.6) return false;
        int phase=age-(age>=RETURN?RETURN:FIRST);
        if (age<FIRST) direction=axis(p);
        if (phase==0 || phase==1) {
            Vec3d end=route(p);
            if (end==null) return false;
            Vec3d dir=axis(p);
            if (phase==0) {
                launch=p.getPos();
                double gap=target.getPos().subtract(launch).horizontalLength()-.55-target.getWidth()*.72;
                end=launch.add(dir.multiply(Math.max(0,gap*.54)));
                sound(launch,ModSounds.PASS,1.35f,age==FIRST?1.05f:.87f);
            } else if (dir.dotProduct(direction)<.35 || p.squaredDistanceTo(end)>63) return false;
            direction=dir;
            // The checked segment is straight even on a diagonal. Vanilla move resolves axes separately.
            p.setPosition(end);
            p.setVelocity(Vec3d.ZERO);
            p.setOnGround(true);
            face(p);
            StrengthTest.syncStride(p);
            if (phase==1) mark(p,launch,end,age<RETURN?-1:-2);
        } else face(p);
        int i=hits.poll(age);
        if (i>=0) {
            Vec3d center=target.getBoundingBox().getCenter();
            int before=target.timeUntilRegen;
            target.timeUntilRegen=0;
            Vec3d previous=target.getVelocity();
            boolean landed;
            striking=true;
            try {
                landed=target.damage(world.getDamageSources().playerAttack(p),DAMAGE);
            } finally {
                striking=false;
            }
            if (landed) {
                boolean last=i==2*COUNT-1;
                if (!last && target.isAlive()) target.setVelocity(previous.lerp(target.getVelocity(),.14));
                if (last && target.isAlive()) SkillEffects.add(target,SkillEffects.VULNERABLE,1);
                mark(p,direction,center,i);
                sound(center,last?ModSounds.SPLIT:ModSounds.SLICE,last?1.45f:.87f,PITCH[i]);
            } else target.timeUntilRegen=before;
        }
        return true;
    }

    private void face(ServerPlayerEntity p) {
        if (direction.lengthSquared()<.5) return;
        p.setYaw((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)));
        p.setHeadYaw(p.getYaw());
    }

    private void sound(Vec3d at,SoundEvent event,float volume,float pitch) {
        world.playSound(null,at.x,at.y,at.z,event,SoundCategory.PLAYERS,volume,pitch);
    }

    private void mark(ServerPlayerEntity p,Vec3d a,Vec3d b,int stage) {
        var viewers=new java.util.ArrayList<>(PlayerLookup.tracking(p));
        viewers.add(p);
        for (var viewer:viewers) {
            var buf=PacketByteBufs.create();
            buf.writeInt(p.getId()).writeByte(stage).writeFloat(target.getHeight());
            buf.writeDouble(a.x).writeDouble(a.y).writeDouble(a.z);
            buf.writeDouble(b.x).writeDouble(b.y).writeDouble(b.z);
            ServerPlayNetworking.send(viewer,FX,buf);
        }
    }
}
