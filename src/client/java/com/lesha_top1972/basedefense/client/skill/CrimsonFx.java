package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.skill.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;
import static com.lesha_top1972.basedefense.skill.CrimsonScore.*;
import static com.lesha_top1972.basedefense.client.skill.TigerCamera.ease;

final class CrimsonFx {
    private static final Identifier WHITE=new Identifier("basedefense","textures/fx/skill_white.png");
    private static final FpFx FX=new FpFx(WHITE,.5f,.5f);
    private record Mark(int actor,int kind,int i,int duration,Vec3d from,Vec3d to,float born){}
    private static final ArrayDeque<Mark> marks=new ArrayDeque<>();
    private static ClientWorld world;
    private static Vec3d read(net.minecraft.network.PacketByteBuf b){
        return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
    }
    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(CrimsonCast.FX,(c,h,b,s)->{
            int id=b.readVarInt(),kind=b.readUnsignedByte(),i=b.readUnsignedByte(),duration=b.readUnsignedByte();
            var from=read(b);var to=read(b);
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || i>=COUNT || kind>4)return;
                if(c.world!=world){marks.clear();world=c.world;}
                if(kind==2 || kind==4)marks.removeIf(x->x.actor==id && x.kind==1 && x.i==i);
                if(marks.size()>=112)marks.removeFirst();
                marks.addLast(new Mark(id,kind,i,duration,from,to,SkillClient.now()));
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(world!=c.world){world=c.world;marks.clear();}
            if(!marks.isEmpty())marks.removeIf(x->SkillClient.now()-x.born>Math.max(18,x.duration+1));
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            if(ctx.consumers()==null)return;
            var m=ctx.matrixStack();
            var eye=ctx.camera().getPos();
            for(var p:ctx.world().getPlayers()){
                if(p.isInvisible() || p.squaredDistanceTo(eye)>48*48)continue;
                float t=SkillClient.bloodAge(p.getId());
                if(t<0 || t>=RELEASE || SkillClient.skillOf(p.getId())!=Skill.BLOOD_SQUALL.ordinal())continue;
                var root=p.getLerpedPos(ctx.tickDelta());
                var aim=Vec3d.fromPolar(p.getPitch(),p.getHeadYaw());
                for(int i=0;i<COUNT;i++){
                    float k=ease((t-form(i))/5);
                    if(k<=0)continue;
                    var pos=crown(root,i).add(0,.61*(1-k)+.08*Math.sin(.27*t+i)*(1-ease((t-34)/8)),0);
                    var dir=new Vec3d(0,-1,.01).lerp(aim,.16+.84*ease((t-27)/13)).normalize();
                    spear(m,ctx.consumers(),pos.subtract(eye),dir,k,false);
                }
            }
            if(world!=ctx.world())return;
            for(var h:marks){
                float t=SkillClient.now()-h.born;
                if(t<0 || h.from.squaredDistanceTo(eye)>64*64)continue;
                if(h.kind<2){
                    if(t>=h.duration)continue;
                    double u=t/h.duration;
                    var pos=path(h.from,h.to,u);
                    Vec3d dir=path(h.from,h.to,u+.01).subtract(pos).normalize();
                    spear(m,ctx.consumers(),pos.subtract(eye),dir,1,h.kind==0);
                    if(h.kind==1)streak(m,ctx.consumers(),path(h.from,h.to,Math.max(0,u-2.4/h.duration)).subtract(eye),pos.subtract(eye),.087f);
                }else{
                    if(h.kind==3 && t<16){
                        int count=h.i==6?5:CrimsonScore.raises(h.i)?3:1;
                        for(int j=0;j<count;j++){
                            float k=ease((t+.24f-j*.19f)/2.6f)*(1-ease((t-8-j*.34f)/6));
                            if(k<=0)continue;
                            double a=h.i*2.4+j*2*Math.PI/count;
                            var dir=new Vec3d(.48*Math.cos(a),1,.48*Math.sin(a)).normalize();
                            var pos=h.to.add(dir.multiply(2.64*k-1.05));
                            spear(m,ctx.consumers(),pos.subtract(eye),dir,k,false);
                        }
                    }
                    if(t<8)burst(m,ctx.consumers(),h.from.subtract(eye),t,h.i,h.kind==3);
                }
            }
        });
    }
    private static float[] color(int rgb,float gain){
        return new float[]{(rgb>>16&255)*gain/255,(rgb>>8&255)*gain/255,(rgb&255)*gain/255};
    }
    static Mesh mesh(MatrixStack m,VertexConsumerProvider buffers){
        return new Mesh(m,buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)));
    }
    record Mesh(MatrixStack m,VertexConsumer vc){
        void rod(Vector3f a,Vector3f b,float r,int color){taper(a,b,r,r,color);}
        void taper(Vector3f a,Vector3f b,float r,float s,int rgb){
            var dir=new Vector3f(b).sub(a);
            if(dir.lengthSquared()<1e-8)return;
            dir.normalize();
            var x=new Vector3f(dir).cross(Math.abs(dir.y)>.94f?new Vector3f(1,0,0):new Vector3f(0,1,0)).normalize();
            var y=new Vector3f(dir).cross(x);
            var u=new Vector3f(a).fma(r,x);
            var v=new Vector3f(b).fma(s,x);
            for(int j=0;j<4;j++){
                var off=switch(j){case 0->y;case 1->new Vector3f(x).negate();case 2->new Vector3f(y).negate();default->x;};
                var n=new Vector3f(a).fma(r,off);
                var q=new Vector3f(b).fma(s,off);
                float[] c=color(rgb,j==0?1:j==1?.68f:j==2?.38f:.84f);
                FX.quad(vc,m,u,v,q,n,c,c,c,c);
                u=n;v=q;
            }
        }
    }
    private static void spear(MatrixStack m,VertexConsumerProvider buffers,Vec3d pos,Vec3d dir,float k,boolean arrow){
        if(dir.lengthSquared()<1e-6)return;
        m.push();
        m.translate(pos.x,pos.y,pos.z);
        m.multiply(new org.joml.Quaternionf().rotationTo(new Vector3f(0,0,1),dir.toVector3f()));
        m.scale(k,k,k);
        var mesh=mesh(m,buffers);
        if(arrow){
            mesh.rod(z(-.69f),z(.1f),.026f,0xe3b16c);
            mesh.taper(z(.08f),z(.34f),.079f,0,0xffe6aa);
            mesh.taper(z(-.69f),z(-.47f),.09f,.025f,0xf4efe0);
        }else{
            mesh.taper(z(-1.48f),z(-.84f),0,.071f,0xa50f29);
            mesh.rod(z(-.84f),z(.41f),.057f,0x6c071b);
            mesh.taper(z(.11f),z(.4f),.048f,.158f,0xa21431);
            mesh.taper(z(.4f),z(1.08f),.158f,0,0xff2442);
            for(int side:new int[]{-1,1}){
                mesh.taper(z(.43f),new Vector3f(.23f*side,0,-.03f),.082f,0,0xd41739);
                mesh.taper(new Vector3f(0,side*.065f,-.87f),new Vector3f(0,side*.13f,.43f),.015f,.027f,0xff6170);
            }
            var out=FX.buffer(buffers);
            FX.star(out,m,z(.36f),.37f,.55f,1,.045f,.14f);
        }
        m.pop();
    }
    private static Vector3f z(float n){return new Vector3f(0,0,n);}
    private static void streak(MatrixStack m,VertexConsumerProvider v,Vec3d a,Vec3d b,float w){
        var p=a.toVector3f();var q=b.toVector3f();
        var vc=FX.buffer(v);
        var dark=color(0,0);var red=color(0xf61339,.86f);
        for(int axis=0;axis<2;axis++){
            var side=axis==0?new Vector3f(0,w,0):new Vector3f(w,0,0);
            FX.quad(vc,m,p,new Vector3f(q).add(side),q,new Vector3f(q).sub(side),dark,red,red,dark);
        }
    }
    private static void burst(MatrixStack m,VertexConsumerProvider v,Vec3d at,float age,int i,boolean blade){
        float k=age/8,f=1-k;
        int n=blade?18:7;
        for(int j=0;j<n;j++){
            double a=i+j*2.4;
            double r=(blade?1.4:.76)*(1-f*f*f)*(.5+j%4*.17);
            var d=new Vec3d(r*Math.cos(a),r*(.35+j%5*.27)-k*k,r*Math.sin(a));
            streak(m,v,at.add(d.multiply(k)),at.add(d),.1f*f);
        }
    }
}
