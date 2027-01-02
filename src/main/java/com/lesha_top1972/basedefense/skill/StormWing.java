package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.skill.SkillTimeline.STORM;

/** One selected opponent. Only the opening cut travels through them. */
public final class StormWing {
    public static final net.minecraft.util.Identifier FX=new net.minecraft.util.Identifier("basedefense","storm_wing_fx");
    final LivingEntity target;
    private final ServerWorld world;
    private final ItemStack weapon;
    private final int slot;
    private final float damage;
    private final SkillTimeline.Cursor contacts=STORM.start();
    private float heading;
    private int recover=-1;
    boolean striking;

    private StormWing(ServerPlayerEntity p,LivingEntity e){
        target=e;
        world=p.getServerWorld();
        slot=p.getInventory().selectedSlot;
        weapon=p.getMainHandStack();
        damage=damage(Spirit.get(p));
    }

    public static float damage(int spirit){return 10+.5f*Math.max(0,spirit)/STORM.count();}
    public static float pivot(float age){
        float u=Math.max(0,Math.min(1,(age-24)/6));
        return 180*u*u*(3-2*u);
    }
    private static StormWing fail(ServerPlayerEntity p,String why){
        p.sendMessage(Text.translatable("skill.basedefense.storm_wing."+why),true);
        return null;
    }

    static StormWing start(ServerPlayerEntity p){
        if(!SpearCombat.holding(p))return fail(p,"weapon");
        if(!StrengthTest.mobile(p) || p.isUsingItem() || !p.isOnGround() || p.isTouchingWater())return fail(p,"stance");
        Vec3d eye=p.getEyePos(),look=p.getRotationVector();
        LivingEntity foe=null;
        double best=Double.MAX_VALUE;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(6,2,6),
                v->StrengthTest.eligible(p,v))){
            if(p.squaredDistanceTo(e)>36 || Math.abs(e.getY()-p.getY())>1.25)continue;
            var box=e.getBoundingBox();
            Vec3d delta=box.getCenter().subtract(eye);
            double dot=delta.normalize().dotProduct(look);
            boolean direct=box.expand(.15).raycast(eye,eye.add(look.multiply(7))).isPresent();
            if(!direct && dot<.94)continue;
            double score=delta.length()+(direct?0:9+32*(1-dot));
            if(score<best){best=score;foe=e;}
        }
        if(foe==null)return fail(p,"target");
        var cast=new StormWing(p,foe);
        if(cast.pass(p)==null)return fail(p,"path");
        StrengthTest.plant(p,"basedefense:storm_wing");
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified=true;
        cast.sound(p.getPos(),ModSounds.STORM_DRAW);
        return cast;
    }

    // Signed steps in blocks. The camera and offline rig follow this same acceleration.
    public static double stride(int t,double gap){
        double cap=switch(t){
            case 15,58,92 -> .16;
            case 16 -> .61;
            case 17 -> 1.36;
            case 59 -> .47;
            case 60 -> 1.21;
            case 93 -> .39;
            case 94 -> 1.56;
            case 73,74,75,76 -> -.19;
            case 77,78 -> -.46;
            default -> 0;
        };
        if(cap<0)return Math.max(cap,Math.min(0,gap-3.36));
        return Math.min(cap,Math.max(0,gap-(t<18?1.15:t<=60?1.61:1.76)));
    }
    public static final double COAST=.96;

    private SeveranceSequence.Pass pass(ServerPlayerEntity p){
        Vec3d from=p.getPos();
        if(!CounterStep.supported(world,p,from))return null;
        var route=SeveranceSequence.plan(from,target.getPos(),target.getWidth(),Vec3d.fromPolar(0,p.getYaw()));
        if(route==null)return null;
        Vec3d end=CounterStep.sweep(world,p,from,route.step(),target);
        if(end.squaredDistanceTo(from.add(route.step()))>=1e-6)return null;
        // Keep the original landing available in tight rooms. Test from the real
        // bounding box, so the optional extension never skips a ledge or wall.
        if(route.step().length()+COAST>SeveranceSequence.MAX_PASS)return route;
        var longer=route.step().add(route.axis().multiply(COAST));
        Vec3d landing=CounterStep.sweep(world,p,from,longer,target);
        return landing.squaredDistanceTo(from.add(longer))<1e-6
                ?new SeveranceSequence.Pass(route.axis(),longer):route;
    }

    private void move(ServerPlayerEntity p,Vec3d to){
        p.setPosition(to);
        p.setVelocity(Vec3d.ZERO);
        p.setOnGround(true);
        StrengthTest.syncStride(p);
    }

    boolean tick(ServerPlayerEntity p,int t){
        if(p.getServerWorld()!=world || !StrengthTest.mobile(p) || p.isTouchingWater() || p.isUsingItem()
                || p.getInventory().selectedSlot!=slot || p.getMainHandStack()!=weapon || !SpearCombat.holding(p))return false;
        if(recover>=0)return t<recover;
        if(t>STORM.hit(2))return true;
        if(target.getWorld()!=world || target.isRemoved() || !StrengthTest.eligible(p,target)
                || p.squaredDistanceTo(target)>64 || Math.abs(p.getY()-target.getY())>1.6)return false;
        if(t>STORM.hit(0) && t<34){
            p.setYaw(heading+pivot(t));p.setHeadYaw(p.getYaw());
        }else StrengthTest.face(p,target);
        if(t==29)sound(p.getPos(),ModSounds.STORM_SPIRAL);
        if(t==77)sound(p.getPos(),ModSounds.STORM_FOCUS);
        Vec3d from=p.getPos();
        if(t==STORM.hit(0)){
            var route=pass(p);
            if(route==null){fail(p,"path");return false;}
            heading=p.getYaw();
            move(p,from.add(route.step()));
            mark(p,from,p.getPos(),-1);
        }else if((t>=15 && t<18) || t>=58){
            Vec3d d=target.getPos().subtract(from).multiply(1,0,1);
            double gap=d.length()-target.getWidth()*.5;
            double travel=stride(t,gap);
            if(Math.abs(travel)>.01 && CounterStep.supported(world,p,from)){
                Vec3d to=CounterStep.sweep(world,p,from,d.normalize().multiply(travel));
                if(from.squaredDistanceTo(to)>.0001)move(p,to);
            }
        }
        int i=contacts.poll(t);
        if(i<0)return true;
        Vec3d at=target.getBoundingBox().getCenter();
        if(i>0 && p.getEyePos().distanceTo(target.getBoundingBox().raycast(p.getEyePos(),at).orElse(at))>3.12)return true;
        var ray=new net.minecraft.world.RaycastContext(p.getEyePos(),at,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,p);
        if(!p.canSee(target) || world.raycast(ray).getType()!=net.minecraft.util.hit.HitResult.Type.MISS)return true;
        striking=true;
        try{
            if(!target.damage(p.getDamageSources().playerAttack(p),damage))return true;
            if(i==0)com.lesha_top1972.basedefense.effect.ModEffects.addBleed(target,p,2);
            if(i==2)com.lesha_top1972.basedefense.effect.ModEffects.raiseBleed(target,p);
        }finally{striking=false;}
        if(!target.isAlive() && i<2)recover=t+10;
        mark(p,Vec3d.fromPolar(0,p.getYaw()),at,i);
        sound(at,switch(i){case 0->ModSounds.STORM_SLICE;case 1->ModSounds.STORM_WHEEL;default->ModSounds.STORM_PIERCE;});
        return true;
    }
    private void sound(Vec3d point,SoundEvent event){
        world.playSound(null,point.x,point.y,point.z,event,SoundCategory.PLAYERS,.68f,1);
    }
    private void mark(ServerPlayerEntity p,Vec3d a,Vec3d b,int stage){
        var viewers=new java.util.ArrayList<>(PlayerLookup.tracking(p));
        viewers.add(p);
        for(var viewer:viewers){
            var buf=PacketByteBufs.create();
            buf.writeByte(stage);
            buf.writeDouble(a.x).writeDouble(a.y).writeDouble(a.z);
            buf.writeDouble(b.x).writeDouble(b.y).writeDouble(b.z);
            ServerPlayNetworking.send(viewer,FX,buf);
        }
    }
}
