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
    private final SkillTimeline.Cursor hits;
    private final boolean rift;
    private Vec3d direction;
    private boolean crossed;
    boolean striking;
    private static final float[] PITCH={.86f,1.12f,.98f,1.23f,.79f,1.01f,.89f,1.18f,1.32f,.96f};

    private Severance(ServerPlayerEntity p,LivingEntity e,boolean rift) {
        this.rift=rift;
        hits=(rift?RIFT:TIMELINE).start();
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

    static Severance start(ServerPlayerEntity p,boolean rift) {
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
        Severance cast=new Severance(p,choice,rift);
        if (cast.route(p,false)==null) return fail(p,"path");
        StrengthTest.plant(p,"basedefense:severance");
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified=true;
        cast.sound(p.getPos(),rift?ModSounds.RIFT_DRAW:ModSounds.DRAW,.88f,1);
        return cast;
    }

    private Vec3d axis(ServerPlayerEntity p) {
        Vec3d d=target.getPos().subtract(p.getPos());
        return new Vec3d(d.x,0,d.z).normalize();
    }

    // Vanilla may clear onGround for a tick after movement. Check the actual
    // floor at launch and along the full swept path, including the landing.
    private Pass route(ServerPlayerEntity p,boolean returning) {
        Vec3d pos=p.getPos();
        if (p.isTouchingWater() || !CounterStep.supported(world,p,pos)) return null;
        Pass pass=plan(pos,target.getPos(),target.getWidth(),returning ? direction.negate() : direction);
        if (pass==null) return null;
        Vec3d safe=CounterStep.sweep(world,p,pos,pass.step(),target);
        return safe.squaredDistanceTo(pos.add(pass.step()))<1e-6?pass:null;
    }

    private boolean cancel(ServerPlayerEntity p,int age,String reason) {
        p.sendMessage(Text.translatable("skill.basedefense."+(rift?"space_rift":"severance")+".stop."+reason,age),true);
        return false;
    }

    boolean tick(ServerPlayerEntity p,int age) {
        if (p.getServerWorld()!=world || !StrengthTest.mobile(p)) return cancel(p,age,"stance");
        if (p.getMainHandStack()!=blade || p.getInventory().selectedSlot!=slot
                || !KatanaCombat.holding(p) || p.isUsingItem()) return cancel(p,age,"weapon");
        if (age>(rift?RIFT_HIT:TIMELINE.hit(2*COUNT-1))) return true;
        if (!target.isAlive()) return false;
        if (target.getWorld()!=world || !StrengthTest.eligible(p,target) || p.squaredDistanceTo(target)>64
                || Math.abs(p.getY()-target.getY())>1.6) return cancel(p,age,"target");
        int launchTick=rift?RIFT_PASS-1:FIRST;
        if (age<launchTick && target.getPos().subtract(p.getPos()).horizontalLengthSquared()>=.0064)
            direction=axis(p);
        if (rift && age==RIFT_SEAT) sound(p.getPos(),ModSounds.RIFT_SEAT,.98f,1);
        if (age==launchTick || (!rift && age==RETURN))
            sound(p.getPos(),rift?ModSounds.RIFT_PASS:age==FIRST?ModSounds.PASS:ModSounds.CUT_REVERSE,1.35f,rift?1:age==FIRST?1.05f:.87f);
        if (rift ? age==RIFT_PASS : crosses(age)) {
            // Commit the swept displacement atomically. Rift damage is
            // dispatched later by its own cursor, only after a valid pass.
            Vec3d launch=p.getPos();
            Pass pass=route(p,age>=RETURN);
            if (pass==null) return cancel(p,age,"path");
            direction=pass.axis();
            Vec3d end=launch.add(pass.step());
            p.setPosition(end);
            p.setVelocity(Vec3d.ZERO);
            p.setOnGround(true);
            face(p);
            StrengthTest.syncStride(p);
            crossed=true;
            mark(p,launch,end,rift?-3:age<RETURN?-1:-2);
        } else face(p);
        if (rift && age>=RIFT_HIT && !crossed) return cancel(p,age,"path");
        int i=hits.poll(age);
        if (i>=0) {
            Vec3d center=target.getBoundingBox().getCenter();
            int before=target.timeUntilRegen;
            target.timeUntilRegen=0;
            Vec3d previous=target.getVelocity();
            boolean landed;
            striking=true;
            try {
                landed=target.damage(world.getDamageSources().playerAttack(p),rift?RIFT_DAMAGE:DAMAGE);
            } finally {
                striking=false;
            }
            if (landed) {
                if (rift) {
                    if (target.isAlive()) SkillEffects.add(target,SkillEffects.BINDING,1);
                    mark(p,direction,center,10);
                    sound(center,ModSounds.RIFT_BREAK,1.45f,1);
                    return true;
                }
                boolean last=i==2*COUNT-1;
                if (!last && target.isAlive()) target.setVelocity(previous.lerp(target.getVelocity(),.14));
                if (last && target.isAlive()) SkillEffects.add(target,SkillEffects.VULNERABLE,1);
                mark(p,direction,center,i);
                SoundEvent accent=switch(i){
                    case 1,5 -> ModSounds.CUT_RISE;
                    case 2,7 -> ModSounds.CUT_FLICK;
                    case 4,8 -> ModSounds.CUT_CROSS;
                    case 9 -> ModSounds.SPLIT;
                    default -> ModSounds.SLICE;
                };
                sound(center,accent,last?1.45f:.87f,PITCH[i]);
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
