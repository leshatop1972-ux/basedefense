package com.lesha_top1972.basedefense.client.weapon;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;
import java.util.Random;
import java.util.List;
import static com.lesha_top1972.basedefense.client.weapon.HammerRender.Ink;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Contact marks are in world space. The actor can turn or retreat without dragging
 * dust or sparks along. Hard surfaces use the block palette sent by the server. */
final class HammerImpact {
    private HammerImpact(){}
    private static final ArrayDeque<Mark> LIVE=new ArrayDeque<>();
    private static ClientWorld world;
    private record Fleck(Vector3f origin,Vector3f velocity,float delay,float life,float width,int tint){}
    private record Mark(long born,float fraction,Vec3d point,int stage,int material,
                        Vector3f normal,Vector3f across,Vector3f along,Fleck[] sparks,
                        List<HammerFracture.Split> floor,boolean secondary){}

    static void init(){
        WorldRenderEvents.AFTER_ENTITIES.register(HammerImpact::draw);
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{world=null;LIVE.clear();});
    }

    static void add(ClientWorld level,Vec3d point,int stage,int material,Direction face,float yaw,boolean secondary){
        if(world!=level){LIVE.clear();world=level;}
        var client=MinecraftClient.getInstance();
        if(client.player==null || client.player.squaredDistanceTo(point)>48*48)return;
        boolean hard=material!=0,finish=stage==3;
        var forward=Vec3d.fromPolar(0,yaw).toVector3f();
        var left=new Vector3f(forward.z,0,-forward.x);
        // Lay the fan on the contacted face, or perpendicular to the actual swing.
        var normal=material>0?new Vector3f(face.getOffsetX(),face.getOffsetY(),face.getOffsetZ()):switch(stage){
            case 0->new Vector3f(left).mul(-.74f).add(0,.53f,0).fma(-.44f,forward);
            case 1->new Vector3f(left).mul(.81f).add(0,-.56f,0).fma(-.19f,forward);
            case 2->new Vector3f(left).negate().fma(-.29f,forward);
            default->new Vector3f(0,1,0).fma(-.14f,forward);
        };
        normal.normalize();
        var across=new Vector3f(normal).cross(forward);
        if(across.lengthSquared()<.015f)across.set(normal).cross(left);
        across.normalize();
        var along=new Vector3f(across).cross(normal).normalize();
        var rng=new Random(Double.doubleToLongBits(point.z)^Double.doubleToLongBits(point.x)^level.getTime());
        int count=secondary?14:(finish?22:stage==2?14:10)+(hard?6:0);
        var sparks=new Fleck[count];
        var block=material>0?new BlockStateParticleEffect(ParticleTypes.BLOCK,Block.getStateFromRawId(material)):null;
        for(int i=0;i<count;i++){
            float angle=(i+rng.nextFloat())*6.283185f/count;
            var ray=new Vector3f(across).mul((float)Math.cos(angle)).fma((float)Math.sin(angle),along);
            var start=new Vector3f(ray).mul(.03f+.13f*rng.nextFloat()).fma(.025f,normal);
            float speed=(.13f+.26f*rng.nextFloat())*(finish?1.36f:1);
            var velocity=new Vector3f(ray).mul(speed).fma((hard?.15f:-.12f)+.18f*rng.nextFloat(),normal);
            velocity.y+=.032f;
            float lag=i%4==2?.85f+rng.nextFloat():rng.nextFloat()*.42f;
            int color=material<0 && i%3==0?0xbfdde9:hard?0xffb74f:0xe59152;
            sparks[i]=new Fleck(start,velocity,lag,(finish?6:4)+rng.nextFloat()*3,
                    .012f+rng.nextFloat()*.026f,color);
            if(block!=null && (finish || i%2==0)){
                level.addParticle(block,point.x+start.x,point.y+start.y,point.z+start.z,
                        velocity.x*.71,velocity.y*.79,velocity.z*.71);
            }
        }
        List<HammerFracture.Split> floor=finish && block!=null && face==Direction.UP
                ?HammerFracture.sample(level,point,forward,rng):List.of();
        if(secondary && floor.isEmpty())return;
        if(LIVE.size()>=32)LIVE.removeFirst();
        LIVE.addLast(new Mark(level.getTime(),client.getTickDelta(),point,stage,material,normal,across,along,sparks,floor,secondary));
    }

    private static Vector3f travel(Fleck f,float t){
        return new Vector3f(f.origin).fma(t*(1-.044f*t),f.velocity).add(0,-.019f*t*t,0);
    }
    private static void draw(WorldRenderContext ctx){
        if(world!=ctx.world()){world=null;LIVE.clear();return;}
        if(LIVE.isEmpty() || ctx.consumers()==null)return;
        var camera=ctx.camera().getPos();
        var matrix=ctx.matrixStack();
        var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(HammerRender.WHITE));
        for(var it=LIVE.iterator();it.hasNext();){
            var mark=it.next();
            float t=world.getTime()-mark.born+ctx.tickDelta()-mark.fraction;
            if(t>12 || t< -1){it.remove();continue;}
            if(t<0 || camera.squaredDistanceTo(mark.point)>48*48)continue;
            var offset=mark.point.subtract(camera);
            matrix.push();
            matrix.translate(offset.x,offset.y,offset.z);
            var ink=new Ink(matrix.peek(),sink);
            var view=offset.toVector3f();
            if(view.lengthSquared()<.01f)view.set(0,0,1);
            view.normalize();
            for(var split:mark.floor)split.draw(ink,t);
            if(mark.secondary){matrix.pop();continue;}
            burst(ink,mark,t,view);
            for(var f:mark.sparks){
                float a=t-f.delay;
                if(a<0 || a>f.life)continue;
                float fade=1-smooth(a/f.life);
                var tip=travel(f,a);
                if(mark.material>0 && tip.dot(mark.normal)<0)continue;
                var tail=travel(f,Math.max(0,a-(.52f+fade*1.02f)));
                var side=new Vector3f(tip).sub(tail).cross(view);
                if(side.lengthSquared()<1e-6f)continue;
                side.normalize(f.width*fade);
                ink.shard(tail,tip,side,.78f,f.tint,0xffefbb,fade);
            }
            matrix.pop();
        }
    }

    private static void burst(Ink ink,Mark mark,float t,Vector3f view){
        boolean heavy=mark.stage==3;
        float size=heavy?1.62f:mark.stage==2?1.19f:.93f;
        float decay=1-smooth(t/(heavy?4:2.7f));
        if(decay>.01f){
            var side=new Vector3f(mark.normal).cross(view);
            if(side.lengthSquared()<.01f)side.set(mark.across);
            side.normalize();
            var vert=new Vector3f(view).cross(side);
            // A short, asymmetric crush along the incoming blow, with a bright
            // compressed centre and two thin shear splinters travelling sideways.
            float spread=(.36f+smooth(t/1.74f)*.68f)*size;
            var core=new Vector3f(view).mul(-.046f);
            for(int j:new int[]{-1,1}){
                var tip=new Vector3f(core).fma(spread*j,side).fma(spread*.16f,vert);
                ink.shard(core,tip,new Vector3f(vert).mul(size*.132f*decay),.27f,0xb44520,0xffc462,decay);
                ink.shard(core,tip,new Vector3f(vert).mul(size*.052f*decay),.16f,0xffefa8,0xffe29d,decay);
            }
            ink.shard(new Vector3f(core).fma(.44f*size,mark.normal),
                    new Vector3f(core).fma(-spread,mark.normal),side.mul(.15f*size*decay),
                    .39f,0xf7993c,0xfff1c1,decay);
        }
        // Irregular wedges split away from the broad plate. No persistent decal
        // and no full-screen flash, even if the camera is against the wall.
        int n=heavy?13:mark.stage==1?6:8;
        for(int i=0;i<n;i++){
            float age=t-(i%3)*.31f;
            float life=heavy?6.5f:4.3f;
            if(age<0 || age>life)continue;
            float u=age/life,fade=1-smooth(u);
            float angle=(i+.15f*(i%3))*6.283185f/n;
            var ray=new Vector3f(mark.across).mul((float)Math.cos(angle)).fma((float)Math.sin(angle),mark.along);
            var width=new Vector3f(ray).cross(mark.normal).mul(size*.11f*fade);
            float length=size*(.82f+.109f*((i*5)%6));
            float end=length*(.21f+.79f*(1-(1-u)*(1-u)*(1-u)));
            var origin=new Vector3f(mark.normal).mul(.048f+(mark.material>0?.034f:.09f)*age);
            var a=new Vector3f(origin).fma(end*(.1f+.9f*smooth(u)),ray);
            var b=origin.fma(end,ray);
            ink.shard(a,b,width,.34f,0x382333,0x965029,fade*.76f);
            ink.shard(a,b,width.mul(.32f),.56f,0xff9133,0xffda85,fade);
        }
    }
}
