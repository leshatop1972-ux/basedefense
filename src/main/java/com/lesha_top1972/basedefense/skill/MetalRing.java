package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.skill.SkillTimeline.RING;

/** One target, free to evade. Only the last few ticks of each windup carry the player. */
public final class MetalRing {
    public static final Identifier FX=new Identifier("basedefense","metal_ring_fx");
    public static int damage(int i){return 9+3*i;}
    final LivingEntity target;
    private final ServerWorld world;
    private final ItemStack weapon;
    private final int slot;
    private final SkillTimeline.Cursor contacts=RING.start();
    boolean striking,follow;
    private int recover=-1;
    private MetalRing(ServerPlayerEntity p,LivingEntity e){
        target=e;world=p.getServerWorld();weapon=p.getMainHandStack();slot=p.getInventory().selectedSlot;
    }
    private static MetalRing fail(ServerPlayerEntity p,String key){
        p.sendMessage(Text.translatable("skill.basedefense.metal_ring."+key),true);
        return null;
    }
    static MetalRing start(ServerPlayerEntity p){
        if(!HammerCombat.holding(p))return fail(p,"weapon");
        if(!StrengthTest.mobile(p) || p.isUsingItem() || !p.isOnGround() || p.isTouchingWater()
                || HammerCombat.swinging(p))return fail(p,"stance");
        var eye=p.getEyePos();
        var aim=p.getRotationVector();
        LivingEntity best=null;
        double score=Double.MAX_VALUE;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(5,2,5),
                v->StrengthTest.eligible(p,v))){
            var box=e.getBoundingBox();
            var offset=box.getCenter().subtract(eye);
            if(p.squaredDistanceTo(e)>25 || Math.abs(e.getY()-p.getY())>1.25)continue;
            boolean direct=box.expand(.12).raycast(eye,eye.add(aim.multiply(5.5))).isPresent();
            double dot=offset.normalize().dotProduct(aim);
            if(!direct && dot<.92)continue;
            double cost=offset.length()+(direct?0:7+25*(1-dot));
            if(cost<score){best=e;score=cost;}
        }
        if(best==null)return fail(p,"target");
        StrengthTest.plant(p,"basedefense:metal_ring");
        p.setVelocity(Vec3d.ZERO);p.velocityModified=true;
        var cast=new MetalRing(p,best);
        cast.sound(p.getPos(),ModSounds.HAMMER_GRIP,.36f,.83f);
        return cast;
    }
    private void sound(Vec3d at,SoundEvent s,float volume,float pitch){
        world.playSound(null,at.x,at.y,at.z,s,SoundCategory.PLAYERS,volume,pitch);
    }
    boolean tick(ServerPlayerEntity p,int t){
        if(p.getServerWorld()!=world || !StrengthTest.mobile(p) || p.isTouchingWater() || p.isUsingItem()
                || p.getInventory().selectedSlot!=slot || p.getMainHandStack()!=weapon || !HammerCombat.holding(p))return false;
        if(recover>=0)return t<recover;
        if(t>RING.hit(2))return true;
        if(target.getWorld()!=world || target.isRemoved() || !StrengthTest.eligible(p,target)
                || p.squaredDistanceTo(target)>64 || Math.abs(p.getY()-target.getY())>1.6)return false;
        StrengthTest.face(p,target);
        for(int i=0;i<3;i++){
            int left=RING.hit(i)-t;
            if(left==7)sound(p.getPos(),ModSounds.RING_SWING,.58f,i==1?1.06f:1);
            if(left>0 && left<=6)stride(p,left,i);
            if(left>=8 && left<=11)makeRoom(p,i);
        }
        int i=contacts.poll(t);
        if(i<0)return true;
        var box=target.getBoundingBox();
        Vec3d center=box.getCenter();
        double y=Math.max(box.minY+.05,Math.min(box.maxY-.05,p.getY()+(i==0?.86:i==1?1.44:1.06)));
        center=new Vec3d(center.x,y,center.z);
        Vec3d at=target.getBoundingBox().raycast(p.getEyePos(),center).orElse(center);
        if(p.getEyePos().distanceTo(at)>2.48 || !p.canSee(target))return true;
        var ray=new net.minecraft.world.RaycastContext(p.getEyePos(),at,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,p);
        if(world.raycast(ray).getType()!=net.minecraft.util.hit.HitResult.Type.MISS)return true;
        striking=true;
        try{
            if(!target.damage(p.getDamageSources().playerAttack(p),damage(i)))return true;
        }finally{striking=false;}
        if(target.isAlive())SkillEffects.addTremor(target,3);
        else if(i<2)recover=t+10;
        sound(at,switch(i){case 0->ModSounds.RING_ONE;case 1->ModSounds.RING_TWO;default->ModSounds.RING_THREE;},.76f,1);
        var b=PacketByteBufs.create();
        b.writeByte(i);b.writeDouble(at.x);b.writeDouble(at.y);b.writeDouble(at.z);b.writeFloat(p.getYaw());
        ServerPlayNetworking.send(p,FX,b);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)ServerPlayNetworking.send(viewer,FX,b);
        return true;
    }
    private void makeRoom(ServerPlayerEntity p,int i){
        var from=p.getPos();
        var away=from.subtract(target.getPos()).multiply(1,0,1);
        double gap=away.length()-target.getWidth()*.5;
        if(gap>=1.66 || gap<-.3 || !CounterStep.supported(world,p,from))return;
        var delta=away.normalize().multiply(Math.min((1.72-gap)*.56,i==0?.25:.18));
        move(p,from,delta);
    }
    private void stride(ServerPlayerEntity p,int left,int i){
        Vec3d from=p.getPos(),d=target.getPos().subtract(from).multiply(1,0,1);
        double gap=d.length()-target.getWidth()*.5-1.66;
        if(gap<=.01 || !CounterStep.supported(world,p,from))return;
        double max=(i==0?.83:.55)*(left==6?.35:left==5?.7:left==1?.55:1);
        Vec3d step=d.normalize().multiply(Math.min(max,gap));
        move(p,from,step);
    }
    private void move(ServerPlayerEntity p,Vec3d from,Vec3d step){
        Vec3d safe=CounterStep.sweep(world,p,from,step);
        if(safe.squaredDistanceTo(from)<1e-6)return;
        p.move(MovementType.SELF,safe.subtract(from));
        StrengthTest.syncStride(p);
    }
}
