package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.StormWing;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;
import java.util.HashMap;

/** Only observed weapon positions produce a ribbon. Only server marks produce impacts. */
final class StormFx {
    private record Edge(float time,Vec3d heel,Vec3d tip){}
    private record Wind(float birth,Vec3d feet,Vec3d dir,Vec3d tip,float age){}
    private record Mark(int stage,Vec3d a,Vec3d b,float birth){}
    private static final HashMap<Integer,ArrayDeque<Edge>> ribbons=new HashMap<>();
    private static final HashMap<Integer,Wind> winds=new HashMap<>();
    private static final ArrayDeque<Mark> marks=new ArrayDeque<>();
    private static ClientWorld world;
    static void bind(ClientWorld w){
        if(world!=w){marks.clear();ribbons.clear();winds.clear();world=w;}
    }
    static boolean empty(){return marks.isEmpty() && ribbons.isEmpty() && winds.isEmpty();}
    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(StormWing.FX,(c,h,b,s)->{
            int stage=b.readByte();
            var from=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            var to=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            c.execute(()->{
                if(c.getNetworkHandler()!=h || c.world==null || stage< -1 || stage>2)return;
                bind(c.world);
                if(marks.size()>=48)marks.removeFirst();
                marks.addLast(new Mark(stage,from,to,SpearClient.now()));
            });
        });
    }
    static void storm(PlayerEntity p,SpearMotion.Rig rig,float age){
        var client=MinecraftClient.getInstance();
        if(client.world==null || p.getWorld()!=client.world)return;
        bind(client.world);
        float now=SpearClient.now(),delta=client.getTickDelta();
        float yaw=MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw);
        Vec3d dir=Vec3d.fromPolar(0,yaw),feet=p.getLerpedPos(delta).add(0,StormMotion.lift(age),0);
        Vec3d tip=stormPoint(rig.point(SpearMotion.LENGTH),feet,yaw);
        winds.put(p.getId(),new Wind(now,feet,dir,tip,age));
        if(!(age>=15 && age<=24 || age>=46 && age<=70 || age>=91 && age<=100))return;
        var path=ribbons.computeIfAbsent(p.getId(),id->new ArrayDeque<>());
        var prev=path.peekLast();
        if(prev!=null && now-prev.time<.075f)return;
        Vec3d heel=stormPoint(rig.point(27),feet,yaw);
        if(prev!=null && (now-prev.time>1.75 || prev.heel.squaredDistanceTo(heel)>64))path.clear();
        path.addLast(new Edge(now,heel,tip));
    }
    static Vec3d stormPoint(Vector3f v,Vec3d feet,float yaw){
        return feet.add(new Vec3d(v.x/16,1.501-v.y/16,-v.z/16).rotateY(-yaw*KatanaMotion.DEG));
    }


    static void draw(StormArt brush,Vec3d eye,float now){
        winds.values().removeIf(w->now-w.birth>.6f);
        for(Wind w:winds.values())if(eye.squaredDistanceTo(w.feet)<48*48)
            brush.wind(w.feet.subtract(eye),w.dir,w.tip.subtract(eye),w.age);
        for(var it=marks.iterator();it.hasNext();){
            Mark m=it.next();
            double t=Math.max(0,now-m.birth);
            if(t>=(m.stage<0?12:22))it.remove();
            else if(eye.squaredDistanceTo(m.b)<48*48){
                if(m.stage<0)brush.wake(m.a.subtract(eye),m.b.subtract(eye),t);
                else brush.impact(m.b.subtract(eye),m.a,m.stage,t);
            }
        }
        for(var it=ribbons.values().iterator();it.hasNext();){
            var path=it.next();
            while(!path.isEmpty() && now-path.getFirst().time>3.6f)path.removeFirst();
            if(path.isEmpty()){it.remove();continue;}
            Vec3d base=null,tip=null;
            for(Edge edge:path){
                Vec3d a=edge.heel.subtract(eye),b=edge.tip.subtract(eye);
                if(base!=null){
                    double f=Math.pow(1-(now-edge.time)/3.6,1.6);
                    brush.quad(base,a,b,tip,.55*f,0x0c1541);
                    brush.quad(base.lerp(tip,.57),a.lerp(b,.57),b,tip,.87*f,0x438fff);
                    brush.quad(base.lerp(tip,.87),a.lerp(b,.87),b,tip,f,0xd7ffff);
                }
                base=a;tip=b;
            }
        }
    }
}
