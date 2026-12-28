package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.BloodBladesCombat;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** World-space calligraphy only for successful server hits. */
final class BloodBladesImpact {
    private BloodBladesImpact(){}
    private record Cut(Vec3d point,long born,float fraction,int stage,Vector3f across,Vector3f forward){}
    private static final ArrayDeque<Cut> live=new ArrayDeque<>();
    private static ClientWorld world;
    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(BloodBladesCombat.CUT,(c,h,b,s)->{
            var at=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            int stage=b.readByte();
            float yaw=b.readFloat();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !valid(stage) || c.player==null
                        || c.player.squaredDistanceTo(at)>48*48)return;
                if(world!=c.world){world=c.world;live.clear();}
                if(live.size()>=32)live.removeFirst();
                var f=Vec3d.fromPolar(0,yaw).toVector3f();
                live.addLast(new Cut(at,world.getTime(),c.getTickDelta(),stage,new Vector3f(f.z,0,-f.x),f));
            });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(BloodBladesImpact::draw);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,c)->{world=null;live.clear();});
    }
    private static void draw(WorldRenderContext ctx){
        if(world!=ctx.world()){live.clear();world=null;return;}
        if(live.isEmpty() || ctx.consumers()==null)return;
        var m=ctx.matrixStack();
        var out=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(HammerRender.WHITE));
        for(var it=live.iterator();it.hasNext();){
            var cut=it.next();
            float t=world.getTime()-cut.born+ctx.tickDelta()-cut.fraction;
            if(t>9 || t< -1){it.remove();continue;}
            var pos=cut.point.subtract(ctx.camera().getPos());
            if(t<0 || pos.lengthSquared()>48*48)continue;
            m.push();
            m.translate(pos.x,pos.y,pos.z);
            var ink=new HammerRender.Ink(m.peek(),out);
            float angle=switch(cut.stage){
                case 0 -> .86f;
                case 1 -> 2.25f;
                case 2 -> .04f;
                case 3 -> -.12f;
                case 4 -> .16f;
                case 5 -> 1.38f;
                default -> -.79f;
            };
            stroke(ink,cut,angle,t);
            if(finisher(cut.stage) && t>=.65f)stroke(ink,cut,.79f,t-.65f);
            int count=finisher(cut.stage)?17:cut.stage==2?6:9;
            for(int i=0;i<count;i++){
                // Most fragments escape along the cut, with a few transverse splinters.
                float a=angle+(i%2==0?0:3.14159f)+(i%5-2)*(i%4==0?.69f:.17f);
                var ray=new Vector3f(cut.across).mul((float)Math.cos(a)).add(0,(float)Math.sin(a),0)
                        .fma((i%5-2)*.26f,cut.forward);
                float age=t-.19f*(i%4),life=4+i%6;
                if(age<0 || age>=life)continue;
                float dist=(.16f+.054f*(i%5))*age;
                var tip=new Vector3f(ray).mul(dist+.19f).add(0,-.023f*age*age,0);
                var foot=new Vector3f(tip).fma(-.18f-.07f*(i%5),ray);
                var width=new Vector3f(ray).cross(cut.forward).normalize(.04f*(1-age/life));
                ink.shard(foot,tip,width,.66f,0x86061c,i%3==0?0xffe4ad:0xff373a,1-smooth(age/life));
            }
            m.pop();
        }
    }
    private static void stroke(HammerRender.Ink ink,Cut c,float a,float t){
        float fade=1-smooth(t/6);
        if(fade<=0)return;
        float x=(float)Math.cos(a),y=(float)Math.sin(a);
        var dir=new Vector3f(c.across).mul(x).add(0,y,0).fma(.17f,c.forward);
        var side=new Vector3f(c.across).mul(-y).add(0,x,0);
        if(c.stage==2){
            dir.set(c.forward).fma(.13f,c.across);
            side.set(c.across);
        }
        float length=(finisher(c.stage)?1.75f:c.stage==4?1.51f:c.stage==2?.91f:1.18f)*(.36f+.64f*smooth(t/1.7f));
        // A folded ridge keeps the mark visible from beside the duel as well.
        var depth=(c.stage==2?new Vector3f(0,1,0):new Vector3f(c.forward)).mul(.09f*fade);
        var start=new Vector3f(dir).mul(-length*.79f);
        var end=new Vector3f(dir).mul(length);
        ink.shard(start,end,depth,.43f,0xaa0a21,0xff9845,.83f*fade);
        ink.shard(start,end,new Vector3f(side).mul(.16f*fade),.43f,0x430416,0xfb1034,.94f*fade);
        ink.shard(start,end,new Vector3f(side).mul(.047f*fade),.49f,0xff4128,0xffedcd,fade);
        var shift=new Vector3f(side).mul(.12f+.07f*t);
        ink.shard(shift,new Vector3f(end).add(shift),new Vector3f(side).mul(.037f*fade),.29f,0xb50022,0xff673a,fade);
    }
}
