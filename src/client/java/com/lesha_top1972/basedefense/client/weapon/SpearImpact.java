package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.SpearCombat;
import com.lesha_top1972.basedefense.weapon.SpearSequence;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;

/** World-anchored marks. The server supplies the actual entry point, even on a lethal hit. */
final class SpearImpact {
    private static final Identifier WHITE=new Identifier("basedefense","textures/fx/skill_white.png");
    private record Hit(Vec3d at,Vec3d direction,int clip,boolean gold,boolean primary,float birth){}
    private static final ArrayDeque<Hit> hits=new ArrayDeque<>();
    private static ClientWorld level;
    private static void bind(ClientWorld world){
        StormFx.bind(world);
        if(level!=world){hits.clear();level=world;}
    }
    private record Air(SeveranceFx.RenderBrush brush) implements StormArt {
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
            brush.quad(a,b,c,d,alpha,rgb);
        }
        public void gradient(Vec3d a,Vec3d b,Vec3d c,Vec3d d,int ca,int cb,int cc,int cd){
            brush.gradient(a,b,c,d,ca,cb,cc,cd);
        }
    }
    static void init(){
        StormFx.init();
        ClientPlayNetworking.registerGlobalReceiver(SpearCombat.IMPACT,(client,h,b,s)->{
            int clip=b.readByte();
            var at=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            var axis=Vec3d.fromPolar(b.readFloat(),b.readFloat());
            boolean gold=b.readBoolean(),primary=b.readBoolean();
            client.execute(()->{
                if(client.world==null || client.getNetworkHandler()!=h || !SpearSequence.validClip(clip))return;
                bind(client.world);
                if(hits.size()>=32)hits.removeFirst();
                hits.addLast(new Hit(at,axis,clip,gold,primary,SpearClient.now()));
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->bind(null));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            bind(ctx.world());
            if((hits.isEmpty() && StormFx.empty()) || ctx.consumers()==null)return;
            var eye=ctx.camera().getPos();
            var brush=new SeveranceFx.RenderBrush(ctx.matrixStack(),ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
            float now=SpearClient.now();
            if(!StormFx.empty())StormFx.draw(new Air(brush),eye,now);
            for(var it=hits.iterator();it.hasNext();){
                Hit hit=it.next();
                float age=now-hit.birth;
                if(age>=13){it.remove();continue;}
                if(eye.squaredDistanceTo(hit.at)<48*48)
                    paint(brush,hit.at.subtract(eye),hit.direction,hit.clip,hit.gold,hit.primary,Math.max(0,age));
            }
        });
    }

    private static final InkStroke.Ink STEEL=new InkStroke.Ink(0x041d38,0x136497,0x41ddff,0xf2ffff);
    private static final InkStroke.Ink GOLD=new InkStroke.Ink(0x32182a,0xae4523,0xffae27,0xfff9bd);
    static void paint(ImpactArt ink,Vec3d p,Vec3d axis,int clip,boolean gold,boolean primary,double t){
        var palette=gold?GOLD:STEEL;
        var side=axis.crossProduct(new Vec3d(0,1,0));
        side=side.lengthSquared()<1e-5?new Vec3d(1,0,0):side.normalize();
        var up=side.crossProduct(axis);
        boolean finish=SpearSequence.finisher(clip);
        double power=finish?1.22:clip==2 || clip==5?1:.77;
        double f=t/(finish?11:7);
        if(primary){
            // Broad strokes follow the tilt of each cut. Linear hits split along the point.
            double slope=switch(clip){case 3,8->-.63;case 4,6->.81;case 2,9->-1.35;default->0;};
            var along=axis.add(up.multiply(slope)).normalize();
            var across=side.crossProduct(along);
            double fade=Math.max(0,1-f);
            ink.stroke(palette,p,along,across,side,1.52*power,.03,.139*power*fade,fade,1,clip);
            ink.threads(palette,p,axis,up,side,power*1.35,f,clip);
            if(slope!=0 || clip==1)
                ink.sickle(palette,p,clip==1?side:axis,clip==1?axis:up,clip==1?up:side,
                        .78*power,.19,t,8,slope>0?3.84:.74);
            // A transverse star remains legible when viewing the thrust along
            // the shaft. Its empty centre leaves the reticle and point clear.
            double flash=Math.max(0,1-t/(finish?7:5));
            if(flash>0){
                int hot=(Math.max(1,(int)(255*flash))<<24)|palette.edge();
                int rim=(Math.max(1,(int)(240*flash))<<24)|palette.body();
                for(int j=0;j<8;j++){
                    double a=j*Math.PI/4+(clip==6?-.36:.28);
                    var ray=up.multiply(Math.cos(a)).add(side.multiply(Math.sin(a)));
                    var width=axis.crossProduct(ray).multiply(.084*power*flash);
                    var root=p.add(ray.multiply(.09));
                    var joint=p.add(ray.multiply(.34*power));
                    var end=p.add(ray.multiply((j%2==0?1.18:.61)*power*(1+.05*t)));
                    ink.gradient(root,joint.add(width),end,joint.subtract(width),hot,rim,0x015381af,rim);
                    ink.gradient(root,joint.add(width.multiply(.4)),end,joint.subtract(width.multiply(.4)),hot,hot,rim,hot);
                }
            }
            if(gold || finish)
                ink.pressure(palette,p.add(axis.multiply(.065*t)),up,side.multiply(1.65),axis,.37*power,t,10,clip);
            if(finish){
                ink.pressure(STEEL,p.subtract(axis.multiply(.61)),side,up.multiply(1.7),axis,.45,t-1,11,3);
                if(clip==9)ink.drift(palette,p.add(0,-.42,0),axis,side,up,.81,t,13,8);
                else ink.threads(STEEL,p,axis.negate(),up,side,2.35,(t-1)/10,12);
            }
        }
        // Secondary victims get a smaller spark fan, never another full-screen burst.
        for(int j=0;j<(primary?finish?19:11:5);j++){
            double a=j*2.4+clip,u=t/(5+j%6);
            if(u>=1)continue;
            var ray=up.multiply(Math.sin(a)).add(side.multiply(Math.cos(a))).add(axis.multiply(.6+.24*(j%4)));
            var q=p.add(ray.multiply((.1+u*(1.65-u)*power)*(primary?1:.52))).add(0,-.39*u*u,0);
            var w=axis.multiply(.053*(1-u));
            int opacity=Math.max(1,(int)(252*(1-u*u)))<<24;
            ink.gradient(q.subtract(ray.multiply(.32*(1-u))),q.add(w),q.add(ray.multiply(.19*(1-u))),q.subtract(w),
                    0x01204177,opacity|palette.hot(),opacity|palette.edge(),opacity|palette.body());
        }
    }
}
