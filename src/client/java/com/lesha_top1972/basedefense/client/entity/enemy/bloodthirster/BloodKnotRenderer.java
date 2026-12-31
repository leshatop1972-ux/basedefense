package com.lesha_top1972.basedefense.client.entity.enemy.bloodthirster;

import com.lesha_top1972.basedefense.entity.enemy.bloodthirster.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.RotationAxis;

public final class BloodKnotRenderer extends EntityRenderer<BloodKnotEntity> {
    private static final Identifier WHITE = new Identifier("minecraft","textures/misc/white.png");
    private static final double[][] EDGE = {{0,.19},{.17,.39},{.35,.37},{.48,.17},{.43,-.05},
            {.24,-.25},{0,-.49},{-.24,-.25},{-.43,-.05},{-.48,.17},{-.35,.37},{-.17,.39}};
    public BloodKnotRenderer(EntityRendererFactory.Context ctx) { super(ctx); }
    @Override public Identifier getTexture(BloodKnotEntity e) { return WHITE; }

    private static Vec3d rim(int i,double z) {
        double[] p = EDGE[i%EDGE.length];
        return new Vec3d(p[0],p[1],z);
    }

    static void heart(MatrixStack stack, VertexConsumerProvider buffers, float time, float scale, float hp) {
        stack.push();
        float pulse = scale*(1+.1f*(float)Math.pow(Math.max(0,Math.sin(time*.48)),6));
        stack.scale(pulse,pulse,pulse);
        var mesh = new CrimsonRibbon.Mesh(stack.peek().getPositionMatrix(),buffers.getBuffer(CrimsonRibbon.LAYER));
        for (int i=0;i<EDGE.length;i++) {
            Vec3d a=rim(i,0), b=rim(i+1,0);
            for (int sign : new int[]{-1,1}) {
                Vec3d c=rim(i,.22*sign).multiply(.74), d=rim(i+1,.22*sign).multiply(.74);
                Vec3d peak=new Vec3d(0,-.04,.32*sign);
                mesh.quad(a,b,d,c,i%3==0 ? 0xff8270 : 0x76102a,255);
                mesh.quad(c,d,peak,peak,i%2==0 ? 0xe70e35 : 0xaa0022,255);
                if (i%4==1 || (hp<.6 && i%2==0))
                    mesh.strip(c,peak,new Vec3d(.014,.012,.006),0xffd7b1,250);
            }
        }
        stack.pop();
    }

    @Override public void render(BloodKnotEntity e,float yaw,float delta,MatrixStack stack,
                                  VertexConsumerProvider buffers,int light) {
        if (!(e.getWorld().getEntityById(e.ownerId()) instanceof BloodthirsterEntity b)) return;
        float t=b.age+delta;
        stack.push();
        stack.translate(0,.475,0);
        var mesh=new CrimsonRibbon.Mesh(stack.peek().getPositionMatrix(),buffers.getBuffer(CrimsonRibbon.LAYER));
        if (e.index()<=0) {
            Vec3d end=b.getLerpedPos(delta).subtract(e.getLerpedPos(delta)).add(0,1.975,0);
            Vec3d axis=end.normalize();
            Vec3d side=axis.crossProduct(new Vec3d(0,1,0)).normalize();
            Vec3d up=axis.crossProduct(side);
            double radius=e.heart()?.026:.075;
            Vec3d last=Vec3d.ZERO;
            for (int i=1;i<=36;i++) {
                double u=i/36.0;
                Vec3d next=end.multiply(u).add(side.multiply(.044*Math.sin(18*u-t*.3)*Math.sin(Math.PI*u)));
                double wave=Math.pow(Math.max(0,Math.cos(16*u-t*.42)),5);
                mesh.strip(last,next,side.multiply(radius),0x95001c,245);
                mesh.strip(last,next,up.multiply(radius),0xea123e,245);
                mesh.strip(last,next,side.multiply(.015+wave*.038),0xffbda3,210);
                last=next;
            }
        }
        if (e.heart()) {
            stack.multiply(dispatcher.getRotation());
            stack.multiply(RotationAxis.POSITIVE_Y.rotation((float)Math.sin(t*.1)*.48f));
            heart(stack,buffers,t,1.06f,e.getHealth()/10f);
        } else {
            stack.multiply(dispatcher.getRotation());
            double r=.11+.022*Math.sin(t*.42-e.index());
            mesh.quad(new Vec3d(-r,0,0),new Vec3d(0,r*1.6,0),new Vec3d(r,0,0),new Vec3d(0,-r*1.6,0),0xff425b,236);
            mesh.strip(new Vec3d(0,-r,0),new Vec3d(0,r,0),new Vec3d(.023,0,0),0xffecd5,255);
        }
        stack.pop();
    }
}
