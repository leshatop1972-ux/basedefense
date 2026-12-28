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
        var out=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(HammerRender.WHITE));
        for(var it=live.iterator();it.hasNext();){
            var cut=it.next();
            float t=world.getTime()-cut.born+ctx.tickDelta()-cut.fraction;
            if(t>12 || t< -1){it.remove();continue;}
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
            boolean finale=finisher(cut.stage);
            float power=finale?1.46f:cut.stage==4?1.15f:1;
            burst(ink,cut,angle,t,power);
            stroke(ink,cut,angle,t);
            if(finale && t>=1.1f){
                stroke(ink,cut,.79f,t-1.1f);
                burst(ink,cut,.79f,t-1.1f,1.19f);
            }
            int count=finale?23:cut.stage==2?9:13;
            for(int i=0;i<count;i++){
                // Most fragments escape along the cut, with a few transverse splinters.
                float a=angle+(i%2==0?0:3.14159f)+(i%5-2)*(i%4==0?.69f:.17f);
                var ray=new Vector3f(cut.across).mul((float)Math.cos(a)).add(0,(float)Math.sin(a),0)
                        .fma((i%5-2)*.26f,cut.forward);
                float age=t-.19f*(i%4),life=4+i%6;
                if(age<0 || age>=life)continue;
                float dist=power*(.19f+.053f*(i%5))*age;
                var tip=new Vector3f(ray).mul(dist+.19f).add(0,-.023f*age*age,0);
                var foot=new Vector3f(tip).fma(-.25f-.11f*(i%5),ray);
                var width=new Vector3f(ray).cross(cut.forward).normalize(.065f*power*(1-age/life));
                ink.shard(foot,tip,width,.66f,0x86061c,i%3==0?0xffe4ad:0xff373a,1-smooth(age/life));
            }
            m.pop();
        }
    }
    // A short, asymmetric fan of hard facets. Keep its centre on the server contact.
    private static void burst(HammerRender.Ink ink,Cut c,float angle,float age,float power){
        if(age>=3.7f)return;
        float size=power*(.23f+.77f*smooth(age/1.45f));
        float fade=1-smooth(age/3.7f);
        for(int i=0;i<10;i++){
            float a=angle+6.283185f*i/10+.09f*(i%3);
            var ray=new Vector3f(c.across).mul((float)Math.cos(a)).add(0,(float)Math.sin(a),0);
            var side=new Vector3f(ray).cross(c.forward);
            ray.fma(-.14f*(i%4),c.forward);
            var tip=new Vector3f(ray).mul(size*(i%5==0?1.34f:.54f+.17f*(i%3)));
            var root=new Vector3f(ray).mul(-.12f*size);
            ink.shard(root,tip,new Vector3f(side).mul(.23f*size*fade),.31f,0x730013,0xf51615,.84f*fade);
            ink.shard(root,new Vector3f(tip).mul(.81f),side.mul(.125f*size*fade),.21f,
                    0xffecac,0xff5517,fade);
        }
    }
    private static void stroke(HammerRender.Ink ink,Cut c,float a,float t){
        float fade=1-smooth(t/(finisher(c.stage)?10:6.5f));
        if(fade<=0)return;
        float x=(float)Math.cos(a),y=(float)Math.sin(a);
        var dir=new Vector3f(c.across).mul(x).add(0,y,0).fma(.17f,c.forward);
        var side=new Vector3f(c.across).mul(-y).add(0,x,0);
        if(c.stage==2){
            dir.set(c.forward).fma(.13f,c.across);
            side.set(c.across);
        }
        float length=(finisher(c.stage)?2.5f:c.stage==4?2.04f:c.stage==2?1.45f:1.57f)*(.42f+.58f*smooth(t/1.48f));
        // A folded ridge keeps the mark visible from beside the duel as well.
        var depth=(c.stage==2?new Vector3f(0,1,0):new Vector3f(c.forward)).mul(.09f*fade);
        var start=new Vector3f(dir).mul(-length*.79f);
        var end=new Vector3f(dir).mul(length);
        ink.shard(start,end,depth,.43f,0xaa0a21,0xff9845,.83f*fade);
        ink.shard(start,end,new Vector3f(side).mul(.23f*fade),.43f,0x430416,0xfb1034,.94f*fade);
        ink.shard(start,end,new Vector3f(side).mul(.081f*fade),.49f,0xff9428,0xfff5cb,fade);
        var shift=new Vector3f(side).mul(.12f+.07f*t);
        ink.shard(shift,new Vector3f(end).add(shift),new Vector3f(side).mul(.037f*fade),.29f,0xb50022,0xff673a,fade);
    }
}
