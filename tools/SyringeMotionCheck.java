package com.lesha_top1972.basedefense.client.item;

import com.lesha_top1972.basedefense.item.SyringeItem;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

public final class SyringeMotionCheck {
    private static void require(boolean valid,String message) {
        if(!valid)throw new AssertionError(message);
    }
    /** Capture actual submitted vertices, including the sprite UVs. */
    private static final class Geometry implements VertexConsumer {
        final List<Vector3f> vertices=new ArrayList<>();
        final List<Integer> colors=new ArrayList<>();
        final List<float[]> uv=new ArrayList<>();
        private Vector3f position;
        private int rgb=0xffffff;
        private float u,v;
        public VertexConsumer vertex(double x,double y,double z){position=new Vector3f((float)x,(float)y,(float)z);return this;}
        public VertexConsumer color(int r,int g,int b,int a){rgb=r<<16|g<<8|b;return this;}
        public VertexConsumer texture(float x,float y){u=x;v=y;return this;}
        public VertexConsumer overlay(int a,int b){return this;}
        public VertexConsumer light(int a,int b){return this;}
        public VertexConsumer normal(float x,float y,float z){return this;}
        public void next(){vertices.add(position); colors.add(rgb); uv.add(new float[]{u,v});}
        public void fixedColor(int r,int g,int b,int a){}
        public void unfixColor(){}
    }
    public static void main(String[] args) throws Exception {
        require(SyringeItem.USE_TICKS==80 && SyringeItem.COOLDOWN_TICKS==600,"timings");
        require(SyringeItem.SPEED_TICKS==1800 && SyringeItem.REGEN_TICKS==400 && SyringeItem.HUNGER_TICKS==600,"status lengths");
        require(SyringeItem.Formula.ADRENALINE.spirit==5 && SyringeItem.Formula.NEUROSTIM.spirit==20
                && SyringeItem.Formula.OVERDRIVE.spirit==50 && SyringeItem.OVERDRIVE_COST==10,"formula");
        float maxThird=0;
        for(boolean right:new boolean[]{false,true}){
            float previous=.39f;
            for(int i=0;i<=640;i++){
                float t=i/8f;
                for(var formula:SyringeItem.Formula.values()){
                    Geometry g=new Geometry();
                    MatrixStack matrices=new MatrixStack();
                    SyringeRender.drawFlat(formula,t,right,0,0,matrices,g,0);
                    require(g.vertices.size()==4 && matrices.isEmpty(),"single quad, balanced matrices");
                    var a=g.vertices.get(0);
                    var b=g.vertices.get(1);
                    var tip=g.vertices.get(3);
                    float length=a.distance(tip);
                    require(Math.abs(a.distance(b)-.117f)<.0001f,"fixed width");
                    require(Math.abs((a.x+b.x)*.5f-(right?.48f:-.48f))<.0001f,"fixed grip");
                    require(Math.abs(length-previous)<.002f,"continuous stretch");
                    if(i==0||i==640)require(Math.abs(length-.39f)<.0001f,"rest");
                    if(i==256)require(length>.51f,"contact");
                    for(var v:g.vertices)require(Math.abs(v.z+.77f)<.0001f && (right?v.x:-v.x)>.1f,"flat, clear aim");
                    require(Math.abs(g.uv.get(0)[0]-formula.ordinal()/3f)<.0001f,"formula UV");
                    previous=length;
                }
                if(i%2==0){
                    PlayerEntityModel<?> pm=new PlayerEntityModel<>(TexturedModelData.of(
                            PlayerEntityModel.getTexturedModelData(Dilation.NONE,!right),64,64).createModel(),!right);
                    var state=new SyringeRender.ThirdPose();
                    SyringeRender.sampleThird(pm,t,right,state);
                    require(state.grip.isFinite()&&state.axis.isFinite()&&state.contact.isFinite(),"third pose");
                    require(Math.abs(state.axis.length()-1)<.001f,"TP axis");
                    if(t>=32 && t<=62) maxThird=Math.max(maxThird,new Vector3f(state.grip).fma(-7*.72f,state.axis).distance(state.contact));
                }
            }
        }
        require(maxThird<1.6f,"TP tip drifts off contact");
        System.out.println("3846 flat sprites, 642 third-person poses OK");
    }
}
