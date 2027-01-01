package com.lesha_top1972.basedefense.client.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.weather.Atmosphere;
import com.lesha_top1972.basedefense.weather.PuddleField;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.block.BlockState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

/** Bounded, local rendering. No real puddle blocks or chunk mutation; never loads chunks. */
public final class WeatherGeometry {
    record Column(int x,int y,int z, float brightness, boolean flat, boolean leaves, boolean water, boolean snow, int foliage, int edgeY, long seed,PuddleField.Patch patch) {}
    private record Segment(Vec3d a,Vec3d b,double width) {}
    private record Bolt(List<Segment> segments,int age) {}
    private record Spray(double x,double y,double z,int age,long seed,float light,float intensity) {}
    private record Leaf(Vec3d prev,Vec3d pos,int age,float rotation,int rgb,float size) {}
    private static final List<Leaf> leaves=new ArrayList<>();
    private static final List<Spray> sprays=new ArrayList<>();
    private static boolean lastForcedSnow;
    private static final List<Column> columns=new ArrayList<>();
    private static final List<Bolt> bolts=new ArrayList<>();
    private static int lastX=Integer.MIN_VALUE,lastZ=Integer.MIN_VALUE, lastQuality=-1;
    private static int ticks;
    private static final Column[] EMPTY=new Column[0];
    private static Column[] grid=EMPTY;
    private static int gridX,gridZ,gridSize,refreshStripe;

    private static final java.util.Random rng=new java.util.Random(912747);
    static void reset() { SnowGeometry.reset(); sprays.clear(); columns.clear(); bolts.clear(); leaves.clear(); grid=EMPTY;gridSize=0; lastX=lastZ=Integer.MIN_VALUE; lastQuality=-1; ticks=refreshStripe=0; }
    static void bolt(Vec3d p,long seed) {
        if(bolts.size()>=5) return;
        java.util.Random rnd=new java.util.Random(seed);
        List<Segment> segments=new ArrayList<>();
        double yaw=rnd.nextDouble()*Math.PI*2;
        Vec3d axis=new Vec3d(Math.cos(yaw),0,Math.sin(yaw));
        Vec3d side=new Vec3d(-axis.z,0,axis.x);
        Vec3d node=p.subtract(axis.multiply(105)).add(0,22,0);
        // Broad cloud-to-cloud crawler, with several independent downward forks.
        for(int i=0;i<15;i++) {
            Vec3d next=node.add(axis.multiply(12+rnd.nextDouble()*7)).add(side.multiply((rnd.nextDouble()-.5)*23)).add(0,(rnd.nextDouble()-.5)*15,0);
            jagged(segments,node,next,1.02,rnd,2);
            if(i==2||i==5||i==8||i==11||i==13) {
                Vec3d q=next;
                int steps=4+rnd.nextInt(4);
                double sign=(i%2==0?1:-1);
                for(int j=0;j<steps;j++) {
                    Vec3d n=q.add(side.multiply(sign*(6+rnd.nextDouble()*17))).add(axis.multiply((rnd.nextDouble()-.4)*12)).add(0,-(8+rnd.nextDouble()*15),0);
                    jagged(segments,q,n,.65*(1-j/(float)(steps+1)),rnd,1);
                    if(j==1||j==3) {
                        Vec3d tip=n.add(side.multiply(sign*(8+rnd.nextDouble()*20))).add(0,-17-rnd.nextDouble()*15,0);
                        jagged(segments,n,tip,.28,rnd,2);
                    }
                    q=n;
                }
            }
            node=next;
        }
        bolts.add(new Bolt(List.copyOf(segments),0));
    }
    private static void jagged(List<Segment> out,Vec3d a,Vec3d b,double width,java.util.Random r,int depth) {
        if(depth==0) {out.add(new Segment(a,b,width));return;}
        Vec3d mid=a.lerp(b,.48).add((r.nextDouble()-.5)*4.5,(r.nextDouble()-.5)*3.0,(r.nextDouble()-.5)*4.5);
        jagged(out,a,mid,width,r,depth-1);jagged(out,mid,b,width,r,depth-1);
    }
    private static long hash(int x,int z) { long h=x*0x632BE59BD9B4E019L ^ z*0x9E3779B97F4A7C15L; h^=h>>>30;h*=0xBF58476D1CE4E5B9L;return h^(h>>>27); }
    private static float unit(long h,int shift) { return ((h>>>shift)&65535)/65535f; }
    static void tick(MinecraftClient c) {
        ticks++;
        if (!WeatherClient.active()) { reset(); return; }
        for(int i=bolts.size()-1;i>=0;i--) {
            Bolt bolt=bolts.get(i);
            if(bolt.age>=34) bolts.remove(i); else bolts.set(i,new Bolt(bolt.segments,bolt.age+1));
        }
        Vec3d camera=c.gameRenderer.getCamera().getPos();
        int cx=MathHelper.floor(camera.x),cz=MathHelper.floor(camera.z),q=WeatherClient.quality();
        if (rainInactive() && leaves.isEmpty()) { SnowGeometry.reset();sprays.clear();columns.clear(); grid=EMPTY;gridSize=0;lastX=Integer.MIN_VALUE; return; }
        int radius=q==0?10:q==1?15:20;
        if(lastForcedSnow!=WeatherClient.forcedSnow()){
            grid=EMPTY;gridSize=0;lastX=Integer.MIN_VALUE;lastForcedSnow=WeatherClient.forcedSnow();
            sprays.clear();SnowGeometry.reset();
        }
        if (Math.abs((long)cx-lastX)>3 || Math.abs((long)cz-lastZ)>3 || q!=lastQuality || gridSize!=radius*2+1) {
            moveGrid(c.world,cx,cz,q,radius); lastX=cx;lastZ=cz;lastQuality=q;
        } else if(ticks%4==0) refresh(c.world,lastX,lastZ,q,radius);
        float rain=WeatherClient.rain(1),wet=WeatherClient.wet(1),wind=WeatherClient.wind();
        for(int i=leaves.size()-1;i>=0;i--) {
            Leaf leaf=leaves.get(i);
            Vec3d old=leaf.pos;
            float flutter=(float)Math.sin(leaf.rotation+leaf.age*.40)*.025f;
            Vec3d next=old.add(WeatherClient.windX(1)*.29+flutter,-.032+flutter*.25,WeatherClient.windZ(1)*.29-flutter);
            BlockPos p=BlockPos.ofFloored(next);
            if(leaf.age>105 || !c.world.isChunkLoaded(p.getX()>>4,p.getZ()>>4) || !c.world.getBlockState(p).getCollisionShape(c.world,p).isEmpty() || next.squaredDistanceTo(camera)>32*32) leaves.remove(i);
            else leaves.set(i,new Leaf(old,next,leaf.age+1,leaf.rotation+.10f,leaf.rgb,leaf.size));
        }
        SnowGeometry.tick(columns,camera,q,rain);
        for(int i=sprays.size()-1;i>=0;i--){
            Spray sp=sprays.get(i);
            if(sp.age>=9) sprays.remove(i); else sprays.set(i,new Spray(sp.x,sp.y,sp.z,sp.age+1,sp.seed,sp.light,sp.intensity));
        }
        if(columns.isEmpty()) return;
        int trials=Math.max(2,(int)((q==0?8:q==1?18:30)*Math.max(.20f,rain)));
        for(int i=0;i<trials;i++) {
            Column col=columns.get(rng.nextInt(columns.size()));
            if(col.snow) continue;
            double dx=col.x-camera.x,dz=col.z-camera.z;
            if(Math.abs(col.y-camera.y)>14 || dx*dx+dz*dz>14*14) continue;
            double x=col.x+.12+rng.nextDouble()*.76,z=col.z+.12+rng.nextDouble()*.76;
            if (rain>.07 && rng.nextFloat()<rain*rain*.92 && (col.flat || col.water)) {
                // Neutral translucent airborne droplets replace saturated vanilla blue squares.
                if(sprays.size()<(q==0?48:q==1?105:160))
                    sprays.add(new Spray(x,col.y+.027,z,0,rng.nextLong(),col.brightness,rain));
            }
            if(col.leaves && wet>.20 && rng.nextFloat()<wet*.17) {
                // Drips emerge under a leaf canopy, not through a solid roof.
                BlockPos under=new BlockPos(col.x,col.y-2,col.z);
                if(c.world.getBlockState(under).isAir()) c.world.addParticle(ParticleTypes.FALLING_WATER,x,col.y-1.04,z,0,0,0);
            }
            if (wind>.30 && col.leaves && rng.nextFloat()<.20*wind && leaves.size()<(q==0?9:q==1?30:65)) {
                Vec3d pos=new Vec3d(x,col.y+.25,z);
                leaves.add(new Leaf(pos,pos,0,rng.nextFloat()*6.28f,col.foliage,.045f+rng.nextFloat()*.06f));
            }
        }
    }

    // Wet materials continue on the GPU while the CPU drops empty rain/puddle columns.
    private static boolean rainInactive() { return WeatherClient.rain(1)<.065f&&WeatherClient.wet(1)<.20f; }
    private static boolean within(int x,int z,int cx,int cz,int radius) {
        return (x-cx)*(x-cx)+(z-cz)*(z-cz)<=radius*radius;
    }
    private static void moveGrid(ClientWorld w,int cx,int cz,int q,int radius) {
        Column[] previous=grid;
        int oldX=gridX,oldZ=gridZ,oldSize=gridSize;
        gridSize=radius*2+1;gridX=cx-radius;gridZ=cz-radius;
        grid=new Column[gridSize*gridSize];
        float sky=w.getSkyBrightness(1);
        boolean reuse=q==lastQuality&&oldSize==gridSize;
        for(int ix=0;ix<gridSize;ix++) for(int iz=0;iz<gridSize;iz++) {
            int x=gridX+ix,z=gridZ+iz;
            if(!within(x,z,cx,cz,radius)) continue;
            int ox=x-oldX,oz=z-oldZ;
            // Moving 4 blocks reuses the overlapping disc, only scan the newly revealed border.
            Column old=reuse&&ox>=0&&oz>=0&&ox<oldSize&&oz<oldSize?previous[ox*oldSize+oz]:null;
            grid[ix*gridSize+iz]=old!=null&&w.isChunkLoaded(x>>4,z>>4)?old:scan(w,x,z,q,sky);
        }
        rebuildList();
    }
    private static void refresh(ClientWorld w,int cx,int cz,int q,int radius) {
        float sky=w.getSkyBrightness(1);
        int stripe=refreshStripe++%5;
        // All visible columns refresh each second, but the scan is spread across five ticks.
        for(int ix=stripe;ix<gridSize;ix+=5) for(int iz=0;iz<gridSize;iz++) {
            int x=gridX+ix,z=gridZ+iz;
            if(within(x,z,cx,cz,radius))grid[ix*gridSize+iz]=scan(w,x,z,q,sky);
        }
        rebuildList();
    }
    private static void rebuildList() {
        columns.clear();
        for(Column col:grid) if(col!=null) columns.add(col);
    }
    private static Column scan(ClientWorld w,int x,int z,int q,float sky) {
        if(!w.isChunkLoaded(x>>4,z>>4)) return null;
        int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,x,z);
        BlockPos pos=new BlockPos(x,y,z);
        var biome=w.getBiome(pos).value();
        var type=Atmosphere.precipitation(biome,pos,WeatherClient.forcedSnow());
        if(type==Biome.Precipitation.NONE)return null;
        boolean snow=type==Biome.Precipitation.SNOW;
        BlockState ground=w.getBlockState(pos.down());
        boolean leaves=ground.isIn(BlockTags.LEAVES);
        boolean water=!ground.getFluidState().isEmpty();
        BlockState top=w.getBlockState(pos);
        boolean flat=!leaves&&!water&&ground.isFullCube(w,pos.down())&&top.isAir();
        int foliage=leaves?biome.getFoliageColor():0;
        float lum=.18f+.82f*Math.max(w.getLightLevel(LightType.BLOCK,pos),w.getLightLevel(LightType.SKY,pos)*sky)/15f;
        long seed=hash(x,z);
        int edgeY=y;
        if(q>0&&flat&&!snow&&unit(seed,25)<.20) {
            int dx=(seed&1)==0?1:-1;
            if(w.isChunkLoaded((x+dx)>>4,z>>4))edgeY=w.getTopY(Heightmap.Type.MOTION_BLOCKING,x+dx,z);
        }
        PuddleField.Patch patch=flat&&!snow?PuddleField.at(x,z):null;
        if(patch!=null&&!patch.mayTouch(x,z))patch=null;
        return new Column(x,y,z,MathHelper.clamp(lum,.16f,1),flat,leaves,water,snow,foliage,edgeY,seed,patch);
    }

    static void render(WorldRenderContext ctx) {
        if(!WeatherClient.active() || ctx.matrixStack()==null || ctx.camera().getSubmersionType()!=CameraSubmersionType.NONE) return;
        float d=ctx.tickDelta(),rain=WeatherClient.rain(d),wet=WeatherClient.wet(d);
        if(rain<.065 && wet<.486 && leaves.isEmpty() && sprays.isEmpty() && SnowGeometry.empty()) return;
        int quality=WeatherClient.quality();
        Vec3d cam=ctx.camera().getPos();
        Matrix4f mat=ctx.matrixStack().peek().getPositionMatrix();
        var forward=ctx.camera().getHorizontalPlane();
        float fx=forward.x(),fz=forward.z();
        BufferBuilder b=Tessellator.getInstance().getBuffer();
        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false); RenderSystem.disableCull(); RenderSystem.setShaderColor(1,1,1,1);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            b.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float time=(ticks+d);
            if(wet>.486f&&(quality==0||WetShader.program==null)) for(Column col:columns) {
                double dx=col.x+.5-cam.x,dz=col.z+.5-cam.z;
                float dist=(float)Math.sqrt(dx*dx+dz*dz);
                if(puddleAllowed(col,wet) && dist<(quality==0?10:quality==1?14:18) && Math.abs(col.y-cam.y)<12)
                    puddle(b,mat,cam,col,wet,dist);
            }
            float density=MathHelper.clamp((rain-.045f)/.955f,0,1);
            float gateLimit=density*density*.86f+density*.07f;
            float windX=WeatherClient.windX(d),windZ=WeatherClient.windZ(d);
            int count=quality==0?2:quality==1?4:6;
            if(rain>.08) for(Column col:columns) {
                if(col.snow)continue;
                float dx=(float)(col.x+.5-cam.x),dz=(float)(col.z+.5-cam.z);
                float dist=(float)Math.sqrt(dx*dx+dz*dz);
                if(dist<.24f || col.y>cam.y+9) continue;
                // Broad backwards cone: preserve near drops and peripheral vision even with large FOV.
                if(dist>8f && dx*fx+dz*fz < -dist*.60f) continue;
                float fade=MathHelper.clamp(1-dist/(quality==0?11:quality==1?16:21),0,1);
                for(int i=0;i<count;i++) {
                    long h=col.seed+i*0x9E3779B97F4A7C15L;
                    float gate=unit(h,9);
                    if(gate>gateLimit) continue;
                    float len=.15f+unit(h,26)*(.24f+rain*.68f)+rain*.36f;
                    float speed=.34f+unit(h,42)*.42f+rain*.38f;
                    float cycle=19+unit(h,0)*5;
                    float fall=(time*speed+unit(h,16)*cycle)%cycle;
                    float y=(float)(cam.y+11)-fall;
                    double x=col.x+.17+unit(h,6)*.66+windX*(fall-cycle*.5)*.63;
                    double z=col.z+.17+unit(h,32)*.66+windZ*(fall-cycle*.5)*.63;
                    Column surface=surface(x,z);
                    if(surface==null || surface.snow || y<Math.max(surface.y,cam.y-9) || y>cam.y+10) continue;
                    double tiltX=windX*len*.63,tiltZ=windZ*len*.63;
                    double width=(.0035+unit(h,22)*.0055+rain*.0035)*(1+dist*.023);
                    float alpha=(.085f+.25f*rain)*(.39f+.61f*fade)*col.brightness;
                    streak(b,mat,cam,x,y,z,x-tiltX,y+len,z-tiltZ,width,dx,dz,.68f,.78f,.86f,alpha);
                }
            }
            for(Leaf leaf:leaves) leaf(b,mat,cam,leaf,d);
            for(Spray sp:sprays) spray(b,mat,cam,sp,d,quality);
            if(quality>0 && rain>.24f) runoff(b,mat,cam,time,rain);
            BufferRenderer.drawWithGlobalProgram(b.end());
            if (quality>0 && WetShader.program!=null && wet>.486f) {
                RenderSystem.setShader(()->WetShader.program);
                WetShader.update(d,rain);
                b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE);
                for(Column col:columns) {
                    double dist=Math.hypot(col.x+.5-cam.x,col.z+.5-cam.z);
                    if(!puddleAllowed(col,wet) || dist>(quality==1?14:19) || Math.abs(col.y-cam.y)>12) continue;
                    PuddleField.Patch patch=col.patch;
                    float fill=patch.fill(wet);
                    puddleVertex(b,mat,cam,col,patch,col.x,col.z,fill,rain);
                    puddleVertex(b,mat,cam,col,patch,col.x+1,col.z,fill,rain);
                    puddleVertex(b,mat,cam,col,patch,col.x+1,col.z+1,fill,rain);
                    puddleVertex(b,mat,cam,col,patch,col.x,col.z+1,fill,rain);
                }
                BufferRenderer.drawWithGlobalProgram(b.end());
            }
            SnowGeometry.render(ctx);
        } finally {
            RenderSystem.depthMask(true); RenderSystem.enableCull(); RenderSystem.disableBlend();
        }
    }
    static Column surface(double x,double z) {
        int ix=MathHelper.floor(x)-gridX,iz=MathHelper.floor(z)-gridZ;
        return ix>=0 && iz>=0 && ix<gridSize && iz<gridSize ? grid[ix*gridSize+iz] : null;
    }
    private static boolean puddleAllowed(Column c,float wet) {
        if(c.patch==null||c.patch.fill(wet)<.04f) return false;
        PuddleField.Patch p=c.patch;
        // Keep the basin on one exposed, contiguous level; never wet isolated crenellations.
        Column center=surface(p.x(),p.z());
        if(center==null||!center.flat||center.y!=c.y) return false;
        int neighbors=0;
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            if(Math.abs(x)+Math.abs(z)!=1) continue;
            Column n=surface(c.x+x+.5,c.z+z+.5);
            if(n!=null&&n.flat&&n.y==c.y) neighbors++;
        }
        if(neighbors<2) return false;
        for(int i=0;i<=2;i++) for(int j=0;j<=2;j++)
            if(PuddleField.Patch.edge(p.u(c.x+i*.5,c.z+j*.5),p.v(c.x+i*.5,c.z+j*.5),p.fill(wet))>-.12) return true;
        return false;
    }
    private static void puddleVertex(BufferBuilder b,Matrix4f m,Vec3d cam,Column c,PuddleField.Patch p,double x,double z,float fill,float rain) {
        double y=c.y+.004,dx=x-cam.x,dz=z-cam.z,dy=y-cam.y;
        float grazing=(float)(1-Math.abs(dy)/Math.max(.001,Math.sqrt(dx*dx+dz*dz+dy*dy)));
        b.vertex(m,(float)dx,(float)dy,(float)dz).color(c.brightness,grazing,rain,fill)
                .texture((float)p.u(x,z),(float)p.v(x,z)).next();
    }
    private static void puddle(BufferBuilder b,Matrix4f m,Vec3d cam,Column c,float wet,float dist) {
        PuddleField.Patch p=c.patch; float fill=p.fill(wet);
        // Same continuous field in low quality; 4x4 tessellation joins across block edges.
        int density=4;
        for(int i=0;i<density;i++) for(int j=0;j<density;j++) {
            for(int k=0;k<4;k++) {
                double x=c.x+(i+(k==1||k==2?1:0))/(double)density;
                double z=c.z+(j+(k>=2?1:0))/(double)density;
                float edge=(float)PuddleField.Patch.edge(p.u(x,z),p.v(x,z),fill);
                float a=MathHelper.clamp(edge*8,0,1)*fill*.45f;
                float l=c.brightness;
                vert(b,m,cam,x,c.y+.004,z,.27f*l,.36f*l,.43f*l,a);
            }
        }
    }
    private static void runoff(BufferBuilder b,Matrix4f m,Vec3d cam,float t,float rain) {
        // Drips at exposed edges, on ground-height discontinuities (roof edges/cliffs).
        for(Column c:columns) {
            if(c.snow || c.leaves || c.water || !c.flat || unit(c.seed,25)>.20 || c.y<cam.y+1 || c.y>cam.y+12) continue;
            int dx=(c.seed&1)==0?1:-1;
            int other=c.edgeY;
            if(other>=c.y-2) continue;
            double x=c.x+(dx>0?1.025:-.025),z=c.z+.15+unit(c.seed,47)*.7;
            double fall=(t*.20+unit(c.seed,10)*3.2)%3.2;
            double y=c.y-fall;
            if(y<other) continue;
            streak(b,m,cam,x,y,z,x-.015,y+.25+rain*.3,z,.012,x-cam.x,z-cam.z,.62f,.75f,.84f,rain*.34f*c.brightness);
        }
    }
    private static void spray(BufferBuilder b,Matrix4f m,Vec3d cam,Spray s,float d,int q) {
        float age=(s.age+d)/9f;
        if(age>=1||s.y<cam.y-10||Math.hypot(s.x-cam.x,s.z-cam.z)>15)return;
        for(int i=0;i<(q==0?2:4);i++){
            long h=s.seed+i*0x9E3779B97F4A7C15L;
            double angle=unit(h,12)*Math.PI*2;
            double travel=age*(.08+.13*unit(h,28));
            double x=s.x+Math.cos(angle)*travel,z=s.z+Math.sin(angle)*travel;
            double y=s.y+Math.sin(Math.PI*age)*(.045+.105*unit(h,4))*s.intensity;
            double len=.018+.025*unit(h,37);
            float a=(1-age)*(.28f+.32f*s.intensity)*s.light;
            streak(b,m,cam,x,y,z,x-Math.cos(angle)*len,y+len*.75,z-Math.sin(angle)*len,.0038,x-cam.x,z-cam.z,.78f,.83f,.86f,a);
        }
    }
    private static void leaf(BufferBuilder b,Matrix4f m,Vec3d cam,Leaf leaf,float d) {
        Vec3d p=leaf.prev.lerp(leaf.pos,d);
        double r=leaf.rotation+d*.1,w=leaf.size,h=w*1.55;
        Vec3d along=new Vec3d(Math.cos(r)*h,Math.sin(r)*h,.45*h);
        Vec3d side=new Vec3d(-Math.sin(r)*w,Math.cos(r)*w,Math.sin(r*.7)*w);
        float red=((leaf.rgb>>16)&255)/255f*.64f,green=((leaf.rgb>>8)&255)/255f*.70f,blue=(leaf.rgb&255)/255f*.53f;
        float alpha=Math.min(1,Math.min(leaf.age/6f,(106-leaf.age)/12f));
        Vec3d a=p.add(along),c=p.subtract(along),left=p.add(side),right=p.subtract(side);
        vert(b,m,cam,a.x,a.y,a.z,red,green,blue,alpha);
        vert(b,m,cam,left.x,left.y,left.z,red*.7f,green*.7f,blue*.7f,alpha);
        vert(b,m,cam,c.x,c.y,c.z,red,green,blue,alpha);
        vert(b,m,cam,right.x,right.y,right.z,red*1.12f,green*1.12f,blue*1.12f,alpha);
    }
    static float boltFlash() {
        float f=0;
        for(Bolt b:bolts) f=Math.max(f,lightningPulse(b.age));
        return f;
    }
    private static float lightningPulse(float age) {
        // Multiple broad sheet flashes, a sustained crawler and long, low afterglow.
        float a=(float)(Math.exp(-Math.pow((age-1.5)/1.8,2))*.82+Math.exp(-Math.pow((age-6)/2.1,2))*.56
                +Math.exp(-Math.pow((age-12)/2.4,2))*.66+Math.exp(-Math.pow((age-20)/3.4,2))*.37);
        return MathHelper.clamp(a,0,1);
    }
    public static void renderSkyLightning(Matrix4f m,Vec3d cam,float d) {
        if(bolts.isEmpty()||MinecraftClient.getInstance().options.getHideLightningFlashes().getValue()) return;
        BufferBuilder b=Tessellator.getInstance().getBuffer();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableBlend(); RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA,com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE);
        b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        for(Bolt bolt:bolts) {
            float age=bolt.age+d, pulse=lightningPulse(age), linger=.20f*Math.max(0,1-age/34);
            for(Segment seg:bolt.segments) {
                Vec3d a=seg.a.subtract(cam),q=seg.b.subtract(cam);
                if(a.lengthSquared()<.01||q.lengthSquared()<.01) continue;
                Vec3d p1=a.normalize().multiply(35),p2=q.normalize().multiply(35);
                Vec3d tangent=p2.subtract(p1);
                Vec3d side=tangent.crossProduct(p1).normalize();
                if(side.lengthSquared()<.01) continue;
                double width=Math.max(.021,seg.width*35/Math.max(45,a.length())*.42);
                skyRibbon(b,m,p1,p2,side.multiply(width*5),.22f,.40f,.80f,(pulse+linger)*.13f);
                skyRibbon(b,m,p1,p2,side.multiply(width*2.1),.52f,.72f,1,(pulse+linger)*.33f);
                skyRibbon(b,m,p1,p2,side.multiply(width),.87f,.94f,1,Math.min(1,.18f+1.75f*pulse)*Math.max(.15f,1-age/37));
            }
        }
        BufferRenderer.drawWithGlobalProgram(b.end());RenderSystem.defaultBlendFunc();
    }
    private static void skyRibbon(BufferBuilder b,Matrix4f m,Vec3d a,Vec3d q,Vec3d side,float r,float g,float bl,float alpha) {
        for(Vec3d v:new Vec3d[]{a.add(side),a.subtract(side),q.subtract(side),q.add(side)})
            b.vertex(m,(float)v.x,(float)v.y,(float)v.z).color(r,g,bl,MathHelper.clamp(alpha,0,1)).next();
    }
    private static void streak(BufferBuilder b,Matrix4f m,Vec3d cam,double x,double y,double z,double tx,double ty,double tz,double width,double dx,double dz,float r,float g,float bl,float a) {
        double n=Math.max(.01,Math.hypot(dx,dz)),ox=dz/n*width,oz=-dx/n*width;
        vert(b,m,cam,x-ox,y,z-oz,r,g,bl,a*.5f); vert(b,m,cam,x+ox,y,z+oz,r,g,bl,a);
        vert(b,m,cam,tx+ox,ty,tz+oz,r,g,bl,a*.33f);vert(b,m,cam,tx-ox,ty,tz-oz,r,g,bl,0);
    }
    private static void vert(BufferBuilder b,Matrix4f m,Vec3d c,double x,double y,double z,float r,float g,float bl,float a) {
        b.vertex(m,(float)(x-c.x),(float)(y-c.y),(float)(z-c.z)).color(MathHelper.clamp(r,0,1),MathHelper.clamp(g,0,1),MathHelper.clamp(bl,0,1),MathHelper.clamp(a,0,1)).next();
    }
}
