package com.lesha_top1972.basedefense.client.weather;

import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Bounded, advected world-space snow. The shared precipitation grid handles biome edges and roof collision. */
final class SnowGeometry {
    private static final Identifier TEXTURE=new Identifier("basedefense","textures/environment/snowflakes.png");
    private static final List<Flake> flakes=new ArrayList<>();
    private static final Random rng=new Random(7251981L);
    private static final class Flake {
        double x,y,z,px,py,pz;
        float phase,spin,size,fall,drift,age,life,brightness;
        int tile;
        boolean powder;
    }
    static boolean empty(){return flakes.isEmpty();}
    static void reset(){flakes.clear();}
    static void tick(List<WeatherGeometry.Column> columns,Vec3d camera,int q,float intensity) {
        float storm=WeatherModel.blizzard(intensity);
        float wx=WeatherClient.windX(1),wz=WeatherClient.windZ(1);
        int cap=q==0?650:q==1?1800:3300;
        double radius=q==0?11:q==1?16:21;
        // Swap-removal avoids moving thousands of objects and allocates no per-frame vectors.
        for(int i=flakes.size()-1;i>=0;i--){
            Flake f=flakes.get(i);
            f.px=f.x;f.py=f.y;f.pz=f.z;f.age++;
            float wobble=(float)Math.sin(f.phase+f.age*.12f);
            float curl=(float)Math.cos(f.phase*.72f+f.age*.15f);
            float wind=(.13f+.32f*storm)*f.drift;
            f.x+=wx*wind+wobble*(.016+.034*storm);
            f.z+=wz*wind+curl*(.016+.034*storm);
            f.y+=f.powder?.006+curl*.025:-f.fall*(1+.60*storm)+wobble*.012;
            WeatherGeometry.Column surface=WeatherGeometry.surface(f.x,f.z);
            double dx=f.x-camera.x,dz=f.z-camera.z;
            if(f.age>=f.life||surface==null||!surface.snow()||f.y<surface.y()+.025||f.y<camera.y-10||f.y>camera.y+14
                    ||dx*dx+dz*dz>radius*radius||flakes.size()>cap){
                int end=flakes.size()-1;flakes.set(i,flakes.get(end));flakes.remove(end);
            }
        }
        if(intensity<.055||columns.isEmpty())return;
        int trials=(int)((q==0?20:q==1?48:78)*(intensity*.65+.35)+storm*(q==0?52:q==1?100:165));
        for(int i=0;i<trials&&flakes.size()<cap;i++){
            WeatherGeometry.Column c=columns.get(rng.nextInt(columns.size()));
            if(!c.snow())continue;
            double x=c.x()+rng.nextDouble(),z=c.z()+rng.nextDouble();
            double y=camera.y-7+rng.nextDouble()*20;
            boolean powder=storm>.25&&rng.nextFloat()<storm*.21&&Math.abs(c.y()-camera.y)<5&&!c.water();
            if(powder)y=c.y()+.11+rng.nextDouble()*.65;
            if(y<c.y()+.08||y>camera.y+13)continue;
            Flake f=new Flake();
            f.x=f.px=x;f.y=f.py=y;f.z=f.pz=z;
            f.phase=rng.nextFloat()*6.283f;f.spin=(rng.nextFloat()-.5f)*.16f;
            f.tile=rng.nextInt(4);
            f.size=powder?.045f+rng.nextFloat()*.08f:.014f+rng.nextFloat()*.047f;
            // A few larger foreground flakes, rather than uniformly huge flat sprites.
            if(!powder&&rng.nextFloat()<.045f)f.size*=1.5f;
            f.fall=.035f+rng.nextFloat()*.052f;f.drift=.7f+rng.nextFloat()*.65f;
            f.life=powder?18+rng.nextInt(27):64+rng.nextInt(85);
            f.powder=powder;f.brightness=c.brightness();flakes.add(f);
        }
    }
    static void render(WorldRenderContext ctx){
        if(flakes.isEmpty())return;
        float d=ctx.tickDelta(),r=WeatherClient.rain(d),storm=WeatherModel.blizzard(r);
        if(r<.02)return;
        float wx=WeatherClient.windX(d),wz=WeatherClient.windZ(d);
        Vec3d cam=ctx.camera().getPos();
        Matrix4f mat=ctx.matrixStack().peek().getPositionMatrix();
        Vector3f right=new Vector3f(1,0,0).rotate(ctx.camera().getRotation());
        Vector3f up=new Vector3f(0,1,0).rotate(ctx.camera().getRotation());
        // Project the wind into the billboard plane for stretched powder grains in the gale.
        float dirX=right.x*wx-right.y*.18f+right.z*wz;
        float dirY=up.x*wx-up.y*.18f+up.z*wz;
        float windAngle=(float)Math.atan2(dirY,dirX);
        int q=WeatherClient.quality();
        float range=q==0?11:q==1?16:21;
        int old=RenderSystem.getShaderTexture(0);
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
            RenderSystem.setShaderTexture(0,TEXTURE);
            BufferBuilder b=Tessellator.getInstance().getBuffer();
            b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
            for(Flake f:flakes){
                float x=(float)(MathHelper.lerp(d,f.px,f.x)-cam.x),y=(float)(MathHelper.lerp(d,f.py,f.y)-cam.y),z=(float)(MathHelper.lerp(d,f.pz,f.z)-cam.z);
                float dist=(float)Math.sqrt(x*x+y*y+z*z);
                if(dist<.30||dist>range)continue;
                float fade=MathHelper.clamp((range-dist)/(range*.30f),0,1)*MathHelper.clamp((dist-.30f)/.75f,0,1);
                float age=f.age+d;
                fade*=Math.min(1,Math.min(age/7,(f.life-age)/13));
                float alpha=fade*MathHelper.clamp(r*1.65f,0,1)*(f.powder?.49f:.84f)*(.55f+.45f*f.brightness);
                if(alpha<.105)continue;
                float rotation=f.powder?windAngle:f.phase+age*f.spin;
                float stretch=f.powder?2.8f:1f+storm*.50f;
                if(!f.powder)rotation=MathHelper.lerp(storm*.68f,rotation,windAngle+f.phase*.10f);
                float c=(float)Math.cos(rotation),s=(float)Math.sin(rotation);
                float a=f.size*stretch,bb=f.size*(f.powder?.53f:1);
                float rx=(right.x*c+up.x*s)*a,ry=(right.y*c+up.y*s)*a,rz=(right.z*c+up.z*s)*a;
                float ux=(up.x*c-right.x*s)*bb,uy=(up.y*c-right.y*s)*bb,uz=(up.z*c-right.z*s)*bb;
                float u=(f.tile%2)*.5f,v=(f.tile/2)*.5f;
                float l=.37f+.63f*f.brightness;
                // Keep snow white, slightly blue in shadow, rather than neon particles.
                float red=l*.91f,green=l*.96f,blue=l;
                vertex(b,mat,x-rx-ux,y-ry-uy,z-rz-uz,u,v+.5f,red,green,blue,alpha);
                vertex(b,mat,x+rx-ux,y+ry-uy,z+rz-uz,u+.5f,v+.5f,red,green,blue,alpha);
                vertex(b,mat,x+rx+ux,y+ry+uy,z+rz+uz,u+.5f,v,red,green,blue,alpha);
                vertex(b,mat,x-rx+ux,y-ry+uy,z-rz+uz,u,v,red,green,blue,alpha);
            }
            BufferRenderer.drawWithGlobalProgram(b.end());
        } finally {RenderSystem.setShaderTexture(0,old);}
    }
    private static void vertex(BufferBuilder b,Matrix4f m,float x,float y,float z,float u,float v,float r,float g,float bl,float alpha){
        b.vertex(m,x,y,z).texture(u,v).color(r,g,bl,MathHelper.clamp(alpha,0,1)).next();
    }
}
