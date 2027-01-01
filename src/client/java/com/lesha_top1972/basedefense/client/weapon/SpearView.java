package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.weapon.BloodSwordCombat;
import com.lesha_top1972.basedefense.weapon.SpearSequence;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

/** The player's eye ray owns aim. Only the render camera is displaced. */
public final class SpearView {
    private SpearView(){}
    static final double FOCUS=3.6;
    private static int side=1;
    public static int shoulderSide(){return side;}
    private static float shoulder=1,oldShoulder=1,zoom,oldZoom;
    private static float headroom,oldHeadroom;
    private static Entity owner;
    private static double clearance;
    private static Vec3d anchor;
    private static float wallScale=1;
    private static boolean renderingEntities;
    private static long lastFrame;
    private static boolean visible;
    private static float screenX,screenY;
    private static int color;
    public record Frame(Vec3d position,float yaw,float pitch){}

    static void init(){
        var swap=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.basedefense.spear_shoulder",
                InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_LEFT_ALT,"category.basedefense"));
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            while(swap.wasPressed())if(enabled(c) && c.currentScreen==null)side=-side;
            oldShoulder=shoulder;
            shoulder+=MathHelper.clamp(side-shoulder,-.4f,.4f);
            oldZoom=zoom;
            zoom+=MathHelper.clamp(enabled(c) && c.player.isInSneakingPose()?1-zoom:-zoom,-.25f,.25f);
            oldHeadroom=headroom;
            headroom+=MathHelper.clamp((HammerClient.holdingLocal()?1:0)-headroom,-.14f,.14f);
            if(!enabled(c)){owner=null;visible=false;oldHeadroom=headroom=0;}
        });
        WorldRenderEvents.BEFORE_ENTITIES.register(ctx->renderingEntities=true);
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            renderingEntities=false;
            project(ctx);
        });
        HudRenderCallback.EVENT.register(SpearView::draw);
    }
    private static boolean enabled(MinecraftClient c){
        var p=c.player;
        return p!=null && c.world!=null && p==c.getCameraEntity() && (SpearClient.holdingLocal() || BloodBladesClient.holdingLocal() || HammerClient.holdingLocal())
                && p.isAlive() && !p.isSleeping() && !p.hasVehicle() && !p.isSwimming() && !p.isFallFlying()
                && !p.isUsingItem() && (!SkillClient.casting(p.getId()) || SkillClient.ringAge(p.getId())>=0 || SkillClient.stormAge(p.getId())>=0)
                && c.options.getPerspective()==Perspective.THIRD_PERSON_BACK;
    }
    // Only suppress the local world model if the camera has been pushed inside the helmet.
    public static boolean insideModel(Entity actor){
        return renderingEntities && actor==owner && clearance<.68 && enabled(MinecraftClient.getInstance());
    }
    static Vec3d direction(float pitch,float yaw){
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        return new Vec3d(-Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p));
    }
    static Vec3d offset(float yaw,float pitch,float lateral,float focus){
        return offset(yaw,pitch,lateral,focus,0);
    }
    // Reserve space above the shoulder for the overhead arc on equip. The camera
    // does not chase the hammer or zoom when the combo changes stage.
    static Vec3d offset(float yaw,float pitch,float lateral,float focus,float room){
        var forward=direction(pitch,yaw);
        var right=direction(0,yaw+90);
        var up=right.crossProduct(forward);
        double vertical=Math.max(0,Math.min(1,(90-Math.abs(pitch))/24.0));
        double lift=room*(1-.75*focus);
        return forward.multiply(-3.45+.88*focus-.48*lift)
                .add(right.multiply(lateral*(1.48-.32*focus)*vertical))
                .add(up.multiply((.78-.28*focus+.24*lift)*vertical));
    }
    // Keep the selected shoulder and existing collision probes throughout a chain.
    static float ringWidth(float age,float side){
        float d=RingMotion.offset(age);
        // Hold a wider line across all three blows, with only a small recoil
        // on each impact. Ease back before the first legal follow-up.
        float spread=KatanaMotion.smooth(age/9)*KatanaMotion.smooth((com.lesha_top1972.basedefense.skill.SkillTimeline.RING_NEXT-age)/6);
        float recoil=KatanaMotion.pulse(d,-2,1,6);
        float scoop=KatanaMotion.pulse(age,14,25,36)*Math.max(0,side);
        return 1+spread*(.84f+.72f*scoop+(RingMotion.beatIndex(age)==2?.27f:.16f)*recoil);
    }
    static Frame compose(Vec3d eye,Vec3d forward,Vec3d displacement,float baseYaw){
        Vec3d target=forward.multiply(FOCUS).subtract(displacement);
        float yaw=target.horizontalLengthSquared()<1e-8?baseYaw:
                (float)Math.toDegrees(Math.atan2(-target.x,target.z));
        float pitch=(float)Math.toDegrees(Math.atan2(-target.y,Math.sqrt(target.horizontalLengthSquared())));
        return new Frame(eye.add(displacement),baseYaw+(float)Math.IEEEremainder(yaw-baseYaw,360),pitch);
    }
    // Sweep a small box along the full diagonal, including shoulder offset and overhead clearance.
    private static double available(BlockView world,Entity player,Vec3d eye,Vec3d offset){
        double length=offset.length(),limit=length;
        for(int i=0;i<=8;i++){
            Vec3d from=i==8?eye:eye.add((i&1)==0?-.11:.11,(i&2)==0?-.11:.11,(i&4)==0?-.11:.11);
            var hit=world.raycast(new RaycastContext(from,from.add(offset),RaycastContext.ShapeType.VISUAL,
                    RaycastContext.FluidHandling.NONE,player));
            if(hit.getType()!=HitResult.Type.MISS)limit=Math.min(limit,Math.max(0,from.distanceTo(hit.getPos())-.08));
        }
        return limit;
    }
    static float slide(float current,float target,double dt){
        float step=(float)Math.min(.28,Math.max(0,dt)*(target<current?7:4));
        return current+Math.max(-step,Math.min(step,target-current));
    }
    // Smooth only short horizontal steps. Never filter mouse input, eye height or teleports.
    static Vec3d follow(Vec3d previous,Vec3d eye,double dt){
        if(previous==null || dt>.15 || previous.squaredDistanceTo(eye)>2.25)return eye;
        double dx=previous.x-eye.x,dz=previous.z-eye.z;
        double lag=Math.min(Math.exp(-Math.max(0,dt)*29),.18/Math.max(.18,Math.sqrt(dx*dx+dz*dz)));
        return eye.add(dx*lag,0,dz*lag);
    }
    static double recover(double current,double limit,double dt){
        return Math.min(limit,current+Math.min(.1,Math.max(0,dt))*7);
    }
    public static Frame frame(BlockView world,Entity player,float yaw,float pitch,float delta){
        var c=MinecraftClient.getInstance();
        if(!enabled(c) || c.player!=player){owner=null;return null;}
        Vec3d eye=player.getCameraPosVec(delta);
        float shoulderNow=MathHelper.lerp(delta,oldShoulder,shoulder);
        float zoomNow=MathHelper.lerp(delta,oldZoom,zoom);
        float room=KatanaMotion.smooth(MathHelper.lerp(delta,oldHeadroom,headroom));
        float ring=SkillClient.ringAge(player.getId());
        if(ring>=0)shoulderNow*=ringWidth(ring,shoulderNow);
        if(SpearClient.active(c.player)){
            var spear=SpearClient.state(c.player);
            shoulderNow*=1+spear.framing(spear.age())*(1-zoomNow);
        }
        if(BloodBladesClient.holdingLocal()){
            var blades=BloodBladesClient.state(c.player);
            if(blades!=null){
                float arc=BloodBladesMotion.framing(blades.stage,blades.elapsed())*(1-zoomNow);
                shoulderNow*=1+.83f*arc;
                room+=.55f*arc;
            }
        }
        long now=System.nanoTime();
        double dt=(now-lastFrame)*1e-9;
        anchor=owner==player && (ring>=0 || SpearClient.active(c.player) || BloodBladesClient.dashing(c.player))?follow(anchor,eye,dt):eye;
        Vec3d damping=anchor.subtract(eye);
        float desired=1;
        if(owner!=player)wallScale=1;
        // Probe the requested full shoulder first, even while centered. Otherwise a
        // stationary wall makes the camera oscillate between the two positions.
        var shift=offset(yaw,pitch,shoulderNow,zoomNow,room).add(damping);
        double limit=available(world,player,eye,shift);
        // Keep the rear view usable alongside a parallel wall.
        if(limit<shift.length()-.15 && Math.abs(shoulderNow)>.01){
            var centered=offset(yaw,pitch,0,zoomNow,room).add(damping);
            double back=available(world,player,eye,centered);
            if(back>limit+.25)desired=0;
        }
        // Approach the centered fallback continuously. Recheck the interpolated diagonal
        // every frame so easing can never take the camera through a wall.
        wallScale=slide(wallScale,desired,dt);
        if(wallScale<1){
            shift=offset(yaw,pitch,shoulderNow*wallScale,zoomNow,room).add(damping);
            limit=available(world,player,eye,shift);
        }
        clearance=owner!=player?limit:recover(clearance,limit,dt);
        lastFrame=now;owner=player;
        // Apply the same translation to the focus and camera, avoiding corrective yaw.
        double ratio=clearance/shift.length();
        return compose(eye.add(damping.multiply(ratio)),direction(pitch,yaw),shift.subtract(damping).multiply(ratio),yaw);
    }

    // Use the same central ray, box entry and ally filters as SpearCombat. Never send a target.
    private static void project(WorldRenderContext ctx){
        visible=false;
        var c=MinecraftClient.getInstance();
        if(!enabled(c) || owner!=c.player || c.options.hudHidden || c.currentScreen!=null)return;
        var p=c.player;
        Vec3d eye=p.getCameraPosVec(ctx.tickDelta()),forward=p.getRotationVec(ctx.tickDelta());
        boolean blades=BloodBladesClient.holdingLocal();
        boolean hammer=HammerClient.holdingLocal();
        double reach=hammer?com.lesha_top1972.basedefense.weapon.HammerSequence.REACH:
                blades?com.lesha_top1972.basedefense.weapon.BloodBladesSequence.REACH:SpearSequence.REACH;
        Vec3d end=eye.add(forward.multiply(reach+1e-6));
        var block=ctx.world().raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,p));
        Vec3d stop=block.getPos();
        double nearest=Double.POSITIVE_INFINITY;
        for(var mob:ctx.world().getEntitiesByClass(LivingEntity.class,new Box(eye,stop).expand(.1),
                e->e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !BloodSwordCombat.excluded(p,e))){
            var box=mob.getBoundingBox();
            Vec3d point=box.contains(eye)?eye:box.raycast(eye,stop).orElse(null);
            if(point!=null)nearest=Math.min(nearest,Math.min(reach,eye.distanceTo(point)));
        }
        color=hammer && Double.isFinite(nearest)?0xffffbf63:blades && Double.isFinite(nearest)?0xffff4b51:tint(nearest);
        double distance=Double.isFinite(nearest)?nearest:Math.min(FOCUS,eye.distanceTo(stop));
        var relative=eye.add(forward.multiply(distance)).subtract(ctx.camera().getPos());
        var clip=new Vector4f((float)relative.x,(float)relative.y,(float)relative.z,1)
                .mul(ctx.matrixStack().peek().getPositionMatrix()).mul(ctx.projectionMatrix());
        if(clip.w<=.01f || !clip.isFinite())return;
        screenX=.5f+.5f*clip.x/clip.w;
        screenY=.5f-.5f*clip.y/clip.w;
        visible=screenX>=0 && screenX<=1 && screenY>=0 && screenY<=1;
    }
    static int tint(double d){
        return !Double.isFinite(d) || d>SpearSequence.REACH?0xfff6f6ef:
                SpearSequence.tipRange(d)?0xffffcc50:0xff65e1ee;
    }
    private static void draw(DrawContext g,float delta){
        var c=MinecraftClient.getInstance();
        if(!visible || !enabled(c) || c.options.hudHidden || c.currentScreen!=null)return;
        // Half a GUI pixel per stroke, including the outline. Keep the former outer span.
        var m=g.getMatrices();
        m.push();
        float pixel=(float)(1/c.getWindow().getScaleFactor());
        float line=Math.max(pixel,.5f);
        m.translate(screenX*g.getScaledWindowWidth()-line*.5f,screenY*g.getScaledWindowHeight()-line*.5f,0);
        m.scale(line,line,1);
        int x=0,y=0;
        for(int pass=1;pass>=0;pass--){
            int ink=pass==1?0xc0101319:color;
            for(int sign:new int[]{-1,1}){
                int a=sign*Math.round(4/line);
                int extent=Math.round(1/line);
                g.fill(x+a-extent-pass,y-pass,x+a+extent+1+pass,y+1+pass,ink);
                g.fill(x-pass,y+a-extent-pass,x+1+pass,y+a+extent+1+pass,ink);
            }
            g.fill(x-pass,y-pass,x+1+pass,y+1+pass,ink);
        }
        m.pop();
    }
}
