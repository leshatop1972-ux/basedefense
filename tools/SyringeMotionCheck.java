package com.lesha_top1972.basedefense.client.item;

import com.lesha_top1972.basedefense.item.SyringeItem;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.io.PrintWriter;

public final class SyringeMotionCheck {
    private static void require(boolean valid,String message) {
        if(!valid)throw new AssertionError(message);
    }
    /** Capture actual submitted vertices, including vanilla cuboids/sleeves and the moving plunger. */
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
    private static Geometry arm(SyringeViewMotion.ArmFrame frame,boolean right,boolean slim,boolean sleeve){
        Geometry g=new Geometry();
        SyringeViewArms.drawLayer(frame,right,slim,sleeve,new MatrixStack(),g,0);
        require(g.vertices.size()==24,"arm is not exactly six rigid faces");
        int u=right?40:sleeve?48:32, v=right?sleeve?32:16:48;
        int width=slim?3:4;
        for(float[] uv:g.uv)require(uv[0]*64>=u-.001f&&uv[0]*64<=u+8+2*width+.001f
                &&uv[1]*64>=v-.001f&&uv[1]*64<=v+16+.001f,"arm UV outside vanilla skin region");
        return g;
    }
    private static Geometry syringe(SyringeViewMotion.Pose pose,float t){
        Geometry g=new Geometry();
        SyringeRender.drawGeometry(SyringeItem.Formula.ADRENALINE,pose.grip(),pose.axis(),
                SyringeViewMotion.SCALE,SyringeMotion.press(t),new MatrixStack(),g,0,0);
        return g;
    }
    private static void verifyArm(SyringeViewMotion.ArmFrame frame,Geometry g,boolean slim,boolean sleeve) {
        float w=(slim?1.5f:2f)+(sleeve?.25f:0);
        float d=2+(sleeve?.25f:0);
        float padding=sleeve?.25f:0;
        for(Vector3f v:g.vertices){
            Vector3f q=new Vector3f(v).sub(frame.origin());
            float x=q.dot(frame.across())/SyringeViewMotion.PIXEL;
            float y=q.dot(frame.direction())/SyringeViewMotion.LENGTH_PIXEL;
            float z=q.dot(frame.normal())/SyringeViewMotion.PIXEL;
            require(Math.abs(Math.abs(x)-w)<.001f && Math.min(Math.abs(y+padding),Math.abs(y-12-padding))<.001f
                    && Math.abs(Math.abs(z)-d)<.001f,"distorted arm / incorrect local axes");
        }
        require(new Vector3f(frame.across()).cross(frame.direction()).dot(frame.normal())>.999f,"reflected/ twisted axis");
    }
    private static float minDepth=10, highest=0, minY=10, minYTime=0, maxArea=0;
    private static void verifyProjection(Geometry g,float time,boolean right) {
        // 70° is vanilla's independent hand FOV; add pitch/yaw/roll beyond the actual ±2.5° sway limit, and both
        // narrower/wider projection angles to cover immersion, water and camera modifications.
        for(float pitch:new float[]{-3,3}) for(float roll:new float[]{-3,3}) for(float yaw:new float[]{-3,3}){
            Quaternionf swing=new Quaternionf().rotationXYZ((float)Math.toRadians(pitch),(float)Math.toRadians(yaw),(float)Math.toRadians(roll));
            Vector3f v=new Vector3f();
            for(Vector3f vertex:g.vertices){
                swing.transform(vertex,v).add(0,0,.012f);
                require(v.isFinite() && v.z<-.40f,"near plane at "+time+" right="+right+" "+v);
                minDepth=Math.min(minDepth,-v.z);
                // For any FOV from 55..90°, 90° gives the highest projection of a below-horizon vertex.
                // Testing that extreme bounds every smaller FOV as well.
                float y=.5f+.5f*v.y/v.z;
                if(y<minY){minY=y;minYTime=time;}
                highest=Math.max(highest, .5f-.5f*v.y/(v.z*(float)Math.tan(Math.toRadians(35))));
            }
        }
    }
    private record Point(float x,float y) {}
    private static float cross(Point a,Point b,Point c){
        return (b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x);
    }
    /** Clip the convex hull of the actual projected vertices. Summing hulls bounds occupied
        area conservatively (opaque surfaces can only occupy their hull; overlap counts twice). */
    private static float silhouette(Geometry g,float aspect) {
        float tangent=(float)Math.tan(Math.toRadians(35));
        List<Point> points=new ArrayList<>();
        for(Vector3f v:g.vertices)points.add(new Point(.5f-.5f*v.x/(v.z*tangent*aspect),.5f+.5f*v.y/(v.z*tangent)));
        points.sort(Comparator.comparingDouble(Point::x).thenComparingDouble(Point::y));
        List<Point> hull=new ArrayList<>();
        for(Point p:points){
            while(hull.size()>=2&&cross(hull.get(hull.size()-2),hull.get(hull.size()-1),p)<=0)hull.remove(hull.size()-1);
            hull.add(p);
        }
        int lower=hull.size();
        for(int i=points.size()-2;i>=0;i--){
            Point p=points.get(i);
            while(hull.size()>lower&&cross(hull.get(hull.size()-2),hull.get(hull.size()-1),p)<=0)hull.remove(hull.size()-1);
            hull.add(p);
        }
        if(hull.size()>1)hull.remove(hull.size()-1);
        for(int edge=0;edge<4&&!hull.isEmpty();edge++){
            List<Point> clipped=new ArrayList<>();
            Point prev=hull.get(hull.size()-1);
            float distance=edgeDistance(prev,edge);
            for(Point next:hull){
                float d=edgeDistance(next,edge);
                if((d>=0)!=(distance>=0)){
                    float k=distance/(distance-d);
                    clipped.add(new Point(prev.x+k*(next.x-prev.x),prev.y+k*(next.y-prev.y)));
                }
                if(d>=0)clipped.add(next);
                prev=next;distance=d;
            }
            hull=clipped;
        }
        float area=0;
        for(int i=0;i<hull.size();i++){
            Point a=hull.get(i),b=hull.get((i+1)%hull.size());
            area+=a.x*b.y-b.x*a.y;
        }
        return Math.abs(area)*.5f;
    }
    private static float edgeDistance(Point p,int edge){
        return switch(edge){case 0->p.x;case 1->1-p.x;case 2->p.y;default->1-p.y;};
    }
    private static void dump(PrintWriter out,Geometry g,int part,float time) {
        if(out==null)return;
        for(int i=0;i<g.vertices.size();i++){
            Vector3f v=g.vertices.get(i);
            out.printf(java.util.Locale.ROOT,"%.2f,%d,%d,%.6f,%.6f,%.6f,%06x,%.5f,%.5f%n",
                    time,part,i,v.x,v.y,v.z,g.colors.get(i),g.uv.get(i)[0],g.uv.get(i)[1]);
        }
    }
    public static void main(String[] args) throws Exception {
        require(SyringeItem.USE_TICKS==80 && SyringeItem.COOLDOWN_TICKS==600,"timings");
        require(SyringeItem.SPEED_TICKS==1800 && SyringeItem.REGEN_TICKS==400 && SyringeItem.HUNGER_TICKS==600,"status lengths");
        require(SyringeItem.Formula.ADRENALINE.spirit==5 && SyringeItem.Formula.NEUROSTIM.spirit==20
                && SyringeItem.Formula.OVERDRIVE.spirit==50 && SyringeItem.OVERDRIVE_COST==10,"formula");
        float maxFirst=0,maxThird=0,maxStep=0;
        PrintWriter out=args.length==0?null:new PrintWriter(args[0]);
        for(boolean right:new boolean[]{false,true}){
            float previous=0;
            SyringeViewMotion.Pose last=null;
            for(int i=0;i<=640;i++){
                float t=i/8f;
                float press=SyringeMotion.press(t);
                require(press>=previous && press>=0 && press<=1,"plunger");
                previous=press;
                var pose=SyringeViewMotion.sample(t,right);
                require(pose.grip().isFinite() && pose.axis().isFinite() && pose.contact().isFinite(),"first pose");
                require(Math.abs(pose.axis().length()-1)<.001f,"FP axis");
                if(last!=null)maxStep=Math.max(maxStep,last.grip().distance(pose.grip()));
                last=pose;
                if(t>=32 && t<=62){
                    float error=new Vector3f(pose.grip()).fma(-SyringeViewMotion.NEEDLE,pose.axis()).distance(pose.contact());
                    maxFirst=Math.max(maxFirst,error);
                    float y=.5f+.5f*pose.contact().y/(pose.contact().z*(float)Math.tan(Math.toRadians(35)));
                    require(y>.60f&&y<.96f,"needle contact not visible at "+t+" y="+y);
                }
                boolean capture=right&&(t==0||t==10||t==16||t==25||t==32||t==44||t==60||t==69||t==76||t==80);
                Geometry item=syringe(pose,t);
                verifyProjection(item,t,right);
                for(boolean slim:new boolean[]{false,true})for(boolean sleeve:new boolean[]{false,true}){
                    Geometry main=arm(pose.main(),right,slim,sleeve);
                    Geometry off=arm(pose.support(),!right,slim,sleeve);
                    verifyArm(pose.main(),main,slim,sleeve);
                    verifyArm(pose.support(),off,slim,sleeve);
                    verifyProjection(main,t,right);
                    verifyProjection(off,t,right);
                    if(!slim&&sleeve)for(float aspect:new float[]{4/3f,16/9f})maxArea=Math.max(maxArea,silhouette(main,aspect)+silhouette(off,aspect)+silhouette(item,aspect));
                    if(capture&&!slim&&!sleeve){dump(out,off,0,t);dump(out,main,1,t);}
                }
                if(capture)dump(out,item,2,t);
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
        if(out!=null)out.close();
        System.out.printf("1282 FP poses x four skins, 642 TP poses, both hands, actual mesh vertices. FP contact %.6f blocks, TP %.3f px, min camera depth %.3f blocks, highest at 70° with sway %.1f%% screen height, max grip step %.4f blocks/0.125t%n",
                maxFirst,maxThird,minDepth,100*highest,maxStep);
        System.out.printf("Highest at any tested FOV: y=%.4f at tick %.3f; nominal coverage upper bound %.1f%% of screen%n",minY,minYTime,100*maxArea);
        require(minY>=.565f,"viewmodel intrudes into aiming area at "+minYTime+" y="+minY);
        require(maxArea<.23f,"viewmodel occupies too much of the screen");
        require(maxFirst<.001f,"FP tip drifts off contact");
        require(maxThird<1.6f,"TP tip drifts off contact");
        require(maxStep<.025f,"FP grip jumps");
    }
}
