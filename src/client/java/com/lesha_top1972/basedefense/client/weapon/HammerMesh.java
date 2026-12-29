package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import static com.lesha_top1972.basedefense.client.weapon.HammerMotion.*;

/**
 * Forged in three directions. X cuts the steel profile, Y follows the tang and
 * Z carries the two recessed maker's plates. Dimensions are model pixels.
 * All bevels and their normals are built once, never tessellated in the render loop.
 */
final class HammerMesh {
    private HammerMesh(){}
    private static final int SCALE=0x212332,BLUE=0x394556,STEEL=0x657786,
            HONED=0xb4c4c8,LIP=0xe0e6db,BLACK=0x141725,RECESS=0x10131b,
            BRONZE=0x93552b,BRASS=0xcf8a40,GOLD=0xffce7e,OXIDE=0x513328,
            HIDE=0x5d2827,CORD=0x9a4732,WOOD=0x944629;
    private static final int X=0,Y=1,Z=2;
    record Face(Vector3f a,Vector3f b,Vector3f c,Vector3f d,Vector3f n,int rgb,boolean hot){
        void draw(MatrixStack.Entry matrix,VertexConsumer sink,int light,int overlay,Finish finish){
            int col=rgb;
            if(finish!=null && a.y>=24){
                float heat=finish.heat;
                if(hot){
                    col=tint(rgb,.58f+heat*.42f);
                    light=minimum(light,heat);
                }else{
                    // The broad reflection moves across the bevels as the head rolls.
                    // Keep the oxide, leather and the dark channels between lands matte.
                    int red=rgb>>16;
                    if(red>=55 && (rgb&255)+6>=red){
                        float dot=Math.max(0,n.dot(finish.half));
                        float lobe=dot*dot;
                        lobe*=lobe;lobe*=lobe;lobe*=lobe;
                        float spec=(.19f+.44f*heat)*lobe;
                        col=mix(rgb,0xe2eeef,spec);
                        float x=(a.x+b.x+c.x+d.x)*.25f;
                        float active=finish.reverse?-x:x;
                        if(active>5.18f){
                            float edge=heat*smoothStep((active-5.18f)/2.9f);
                            col=mix(col,0xffdd98,edge*(.23f+.46f*spec));
                            light=minimum(light,edge*.78f);
                        }
                    }
                }
            }
            corner(matrix,sink,a,col,light,overlay);
            corner(matrix,sink,b,col,light,overlay);
            corner(matrix,sink,c,col,light,overlay);
            corner(matrix,sink,d,col,light,overlay);
        }
        void corner(MatrixStack.Entry matrix,VertexConsumer sink,Vector3f p,int col,int light,int overlay){
            sink.vertex(matrix.getPositionMatrix(),p.x,p.y,p.z)
                    .color(col>>16,col>>8&255,col&255,255).texture(.5f,.5f)
                    .overlay(overlay).light(light)
                    .normal(matrix.getNormalMatrix(),n.x,n.y,n.z).next();
        }
    }
    private record Finish(Vector3f half,float heat,boolean reverse){}
    private static int minimum(int light,float strength){
        int block=Math.round(15*strength)<<4;
        return (light&0xffff0000)|Math.max(light&65535,block);
    }
    private static float smoothStep(float x){
        x=Math.min(1,Math.max(0,x));
        return x*x*(3-2*x);
    }
    private static int mix(int a,int b,float k){
        int r=(int)((a>>16)*(1-k)+(b>>16)*k);
        int g=(int)((a>>8&255)*(1-k)+(b>>8&255)*k);
        int blue=(int)((a&255)*(1-k)+(b&255)*k);
        return r<<16|g<<8|blue;
    }
    private static int tint(int color,float k){
        return Math.min(255,(int)((color>>16)*k))<<16
                |Math.min(255,(int)((color>>8&255)*k))<<8|Math.min(255,(int)((color&255)*k));
    }
    private static final class Forge {
        private final List<Face> faces=new ArrayList<>();
        void quad(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int rgb){
            quad(a,b,c,d,rgb,false);
        }
        void quad(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int rgb,boolean hot){
            var normal=new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
            if(normal.lengthSquared()<1e-9f)throw new IllegalStateException("Degenerate hammer facet");
            faces.add(new Face(a,b,c,d,normal.normalize(),rgb,hot));
        }
        Vector3f point(int axis,float s,float u,float v){
            return switch(axis){
                case X->new Vector3f(s,u,v);
                case Y->new Vector3f(v,s,u);
                default->new Vector3f(u,v,s);
            };
        }
        Vector3f[] octagon(int axis,float s,float u,float v,float w,float h,float chamfer){
            float c=Math.min(Math.min(w,h)*.93f,chamfer);
            return new Vector3f[]{
                point(axis,s,u-w+c,v-h),point(axis,s,u+w-c,v-h),
                point(axis,s,u+w,v-h+c),point(axis,s,u+w,v+h-c),
                point(axis,s,u+w-c,v+h),point(axis,s,u-w+c,v+h),
                point(axis,s,u-w,v+h-c),point(axis,s,u-w,v-h+c)};
        }
        void cap(Vector3f[] a,boolean front,int color){
            for(int i=1;i<=5;i+=2){
                if(front)quad(a[0],a[i],a[i+1],a[i+2],color);
                else quad(a[0],a[i+2],a[i+1],a[i],color);
            }
        }
        void connect(Vector3f[] a,Vector3f[] b,int col){
            for(int i=0;i<8;i++){
                int j=(i+1)&7;
                float shade=switch(i){case 1,3->1.16f;case 5,7->.81f;case 6->.71f;default->1;};
                quad(a[i],a[j],b[j],b[i],tint(col,shade));
            }
        }
        // A run of cross-sections avoids internal faces between adjacent shoulders.
        final class Run {
            final int axis;
            final float u,v;
            Vector3f[] last;
            Run(int axis,float u,float v){this.axis=axis;this.u=u;this.v=v;}
            Run slice(float s,float width,float height,float bevel,int color){
                var next=octagon(axis,s,u,v,width,height,bevel);
                if(last==null)cap(next,false,color);
                else connect(last,next,color);
                last=next;
                return this;
            }
            Run round(float s,float r,int color){return slice(s,r,r,.55f*r,color);}
            void end(int color){cap(last,true,color);}
        }

        void head(){
            // Chisel at the back. The four stepped widths keep the silhouette
            // recognisable in profile even when the weapon rolls almost edge-on.
            new Run(X,EYE,0)
                .slice(PEEN,2.34f,.43f,.27f,HONED)
                .slice(-7.92f,2.55f,.73f,.36f,LIP)
                .slice(-6.3f,2.75f,1.43f,.48f,STEEL)
                .slice(-5.24f,2.8f,1.85f,.73f,BLUE)
                .slice(-5.08f,3.07f,2.25f,.86f,HONED)
                .slice(-4.44f,3.07f,2.25f,.86f,SCALE)
                .slice(-4.24f,3.26f,2.63f,.85f,BRASS)
                .slice(-3.96f,3.26f,2.63f,.85f,BRONZE)
                .slice(-3.7f,3.72f,3.25f,1.05f,STEEL)
                .slice(2.55f,3.72f,3.25f,1.05f,BLUE)
                .slice(2.86f,3.41f,2.94f,.86f,BLACK)
                .slice(3.21f,3.41f,2.94f,.86f,BRASS)
                .slice(3.53f,3.2f,2.74f,.92f,OXIDE)
                .slice(4.65f,3.2f,2.74f,.92f,SCALE)
                .slice(5.3f,4.21f,3.92f,1.15f,STEEL)
                .slice(5.61f,4.45f,4.14f,1.15f,HONED)
                .slice(6.3f,4.45f,4.14f,1.15f,BLUE)
                .slice(6.49f,4.22f,3.91f,1.1f,BLACK)
                .slice(6.78f,4.22f,3.91f,1.1f,BRONZE)
                .slice(6.92f,4.45f,4.14f,1.15f,BRASS)
                .slice(7.93f,4.45f,4.14f,1.15f,STEEL)
                .slice(8.37f,4.04f,3.73f,1.05f,LIP)
                .slice(8.42f,3.57f,3.26f,.94f,SCALE)
                .slice(8.5f,3.36f,3.05f,.86f,STEEL).end(BLUE);
            // Individually worn contact lands with dark channels cut between them.
            for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++){
                if(Math.abs(y)+Math.abs(z)==4)continue;
                float u=EYE+1.27f*y,v=1.14f*z;
                float x=PLATE-.012f*Math.abs(y+z);
                quad(point(X,x,u-.56f,v-.49f),point(X,x,u+.56f,v-.49f),
                     point(X,x,u+.56f,v+.49f),point(X,x,u-.56f,v+.49f),
                     tint(HONED,.73f+.04f*Math.floorMod(y*13+z*7,6)));
            }
            for(int side:new int[]{-1,1}){
                cheek(side);
                scars(side);
            }
        }

        // Gouges in the sacrificial outer rim. One bright lip and one darker cut
        // per mark, on the two visible flats of the replaceable striking shoe.
        void scars(int sign){
            float z=4.155f*sign;
            for(int i=0;i<3;i++){
                float x=7.92f,u=EYE-2.21f+i*1.94f+(sign>0?.32f:0);
                float depth=i==1?.36f:.73f;
                var a=point(Z,z,x,u);
                var b=point(Z,z,x-depth,u+.35f);
                var c=point(Z,z,x-depth,u+.42f);
                var d=point(Z,z,x,u+.27f);
                var e=point(Z,z,x,u+.39f);
                var f=point(Z,z,x-depth,u+.46f);
                if(sign==1){quad(d,c,b,a,SCALE);quad(e,f,c,d,HONED);}
                else{quad(a,b,c,d,SCALE);quad(d,c,f,e,HONED);}
            }
        }

        void cheek(int sign){
            float u=-.53f;
            if(sign==1)new Run(Z,u,EYE)
                .slice(3.2f,2.94f,3.1f,.94f,BLACK).slice(3.53f,2.63f,2.83f,.83f,HONED)
                .slice(3.69f,2.63f,2.83f,.83f,SCALE).slice(3.76f,2.37f,2.55f,.77f,BRASS).end(RECESS);
            else new Run(Z,u,EYE)
                .slice(-3.76f,2.37f,2.55f,.77f,RECESS).slice(-3.69f,2.63f,2.83f,.83f,BRASS)
                .slice(-3.53f,2.63f,2.83f,.83f,SCALE).slice(-3.2f,2.94f,3.1f,.94f,HONED).end(BLACK);
            for(int a:new int[]{-1,1}){
                for(int b:new int[]{-1,1}){
                    float x=u+1.67f*a,y=EYE+1.86f*b;
                    var rim=octagon(Z,sign*3.78f,x,y,.34f,.34f,.2f);
                    var stud=octagon(Z,sign*3.93f,x,y,.23f,.23f,.13f);
                    connect(sign>0?rim:stud,sign>0?stud:rim,BRONZE);
                    cap(stud,sign>0,GOLD);
                }
            }
            // Split lozenge around a hot vertical pin, also used on the pommel.
            for(int d:new int[]{-1,1}){
                stroke(sign,u,1.91f,d*1.68f,0,d*1.05f,0,0,1.14f,BRASS,false);
                stroke(sign,u,-1.91f,d*1.68f,0,d*1.05f,0,0,1.14f,BRONZE,false);
            }
            stroke(sign,u,1.08f,.49f,0,0,-1.08f,-.49f,0,GOLD,true);
        }
        void stroke(int sign,float u,float a,float bx,float by,float cx,float cy,float dx,float dy,int color,boolean glow){
            float z=3.81f*sign;
            var p=point(Z,z,u,EYE+a);
            var q=point(Z,z,u+bx,EYE+by);
            var r=point(Z,z,u+cx,EYE+cy);
            var s=point(Z,z,u+dx,EYE+Math.copySign(Math.abs(dy),a));
            if(new Vector3f(q).sub(p).cross(new Vector3f(s).sub(p)).z*sign<0)quad(p,s,r,q,color,glow);
            else quad(p,q,r,s,color,glow);
        }

        void haft(){
            new Run(Y,0,0)
                .round(0,1.13f,BLACK).round(.28f,1.46f,HONED)
                .round(.65f,1.53f,BLUE).round(1.3f,1.53f,SCALE)
                .round(1.5f,1.35f,BRASS).round(1.82f,1.35f,BRONZE)
                .round(2.09f,.96f,OXIDE).round(2.51f,.86f,WOOD)
                .round(2.73f,1.02f,BRASS).round(3.02f,1.02f,BRONZE)
                .round(3.16f,.88f,BLACK).round(19.74f,.88f,HIDE)
                .round(19.92f,1.03f,BRASS).round(20.32f,1.03f,BRONZE)
                .round(20.48f,.88f,OXIDE).round(21.97f,.97f,WOOD)
                .round(22.25f,1.25f,BRASS).round(22.7f,1.25f,BRONZE)
                .round(22.91f,1.13f,BLACK).round(24.79f,1.28f,BLUE)
                .round(25.14f,1.68f,HONED).round(25.98f,1.68f,SCALE)
                .round(26.14f,1.94f,BRASS).round(26.53f,1.94f,BRONZE)
                .round(26.85f,2.32f,STEEL).round(27.45f,2.32f,SCALE).end(BLACK);
            new Run(Y,0,0).round(34.42f,1.85f,BLACK)
                .round(34.69f,1.64f,BRASS).round(34.87f,1.64f,BLUE)
                .round(35.04f,1.36f,HONED).end(SCALE);
            // Sloped leather overlaps. Wind the upper grip the other way around.
            for(int i=0;i<14;i++){
                float y=3.54f+i*1.19f;
                var a=octagon(Y,y,0,0,.897f,.897f,.49f);
                var b=octagon(Y,y+.76f,0,0,.97f,.97f,.54f);
                var c=octagon(Y,y+.94f,0,0,.903f,.903f,.5f);
                for(var ring:new Vector3f[][]{a,b,c})for(var pt:ring){
                    pt.y+=pt.x*(i<7?.29f:-.29f);
                }
                connect(a,b,i==6 || i==7?OXIDE:i%2==0?0x76342b:HIDE);
                connect(b,c,i==6 || i==7?BRASS:CORD);
            }
            // Recessed steel tang held by two brass wedges.
            for(int sign:new int[]{-1,1}){
                float z=sign*1.285f;
                var a=point(Z,z,-.37f,24.84f);
                var b=point(Z,z,.37f,24.84f);
                var c=point(Z,z,.19f,25.98f);
                var d=point(Z,z,-.19f,25.98f);
                quad(a,b,c,d,GOLD);
            }
        }
        // At a distance the handle wrap and the individual lands are subpixel.
        // Keep both working ends, the steel/bronze bands and the same lever length.
        Face[] silhouette(){
            new Run(X,EYE,0)
                .slice(PEEN,2.34f,.43f,.27f,HONED)
                .slice(-5.1f,2.9f,2.08f,.7f,STEEL)
                .slice(-4,3.46f,2.96f,.85f,BRASS)
                .slice(-3.7f,3.72f,3.25f,1.05f,HONED)
                .slice(2.55f,3.72f,3.25f,1.05f,BLUE)
                .slice(3.21f,3.2f,2.74f,.92f,BRASS)
                .slice(4.65f,3.2f,2.74f,.92f,SCALE)
                .slice(5.61f,4.45f,4.14f,1.15f,HONED)
                .slice(6.55f,4.45f,4.14f,1.15f,BLUE)
                .slice(6.92f,4.45f,4.14f,1.15f,BRASS)
                .slice(7.93f,4.45f,4.14f,1.15f,STEEL)
                .slice(PLATE,3.79f,3.45f,.97f,LIP).end(HONED);
            new Run(Y,0,0).round(0,1.28f,STEEL)
                .round(1.65f,1.46f,BLUE).round(2.56f,.96f,BRASS)
                .round(20,.96f,HIDE).round(21,1,BRASS)
                .round(24.8f,1.32f,BLUE).round(26.92f,2.29f,BRASS)
                .round(27.35f,2.29f,SCALE).end(BLACK);
            return faces.toArray(Face[]::new);
        }
        Face[] build(){
            head();haft();
            return faces.toArray(Face[]::new);
        }
    }
    private static final Face[] IRON=new Forge().build();
    private static final Face[] DISTANT=new Forge().silhouette();
    static Face[] studioFaces(){return IRON.clone();}
    static int facets(){return IRON.length;}
    static int distantFacets(){return DISTANT.length;}
    static void draw(MatrixStack.Entry transform,VertexConsumer sink,int light,int overlay,float heat){
        draw(transform,sink,light,overlay,heat,false);
    }
    static void draw(MatrixStack.Entry transform,VertexConsumer sink,int light,int overlay,float heat,boolean distant){
        var half=transform.getNormalMatrix().transformTranspose(new Vector3f(-.37f,.56f,.74f)).normalize();
        var finish=new Finish(half,Math.abs(heat),heat<0);
        for(var face:distant?DISTANT:IRON)face.draw(transform,sink,light,overlay,finish);
    }
}
