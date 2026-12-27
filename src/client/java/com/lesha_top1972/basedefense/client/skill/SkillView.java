package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.TestSequence;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;

/** Only a server-confirmed local cast owns the view. Never change another player's perspective. */
public final class SkillView {
    private SkillView() {}
    private static Perspective saved;
    private static Entity owner;
    private static float entryYaw;
    private static net.minecraft.util.math.Vec3d last,previous;

    private static void switchTo(MinecraftClient c,Perspective view) {
        if (c.options.getPerspective()==view) return;
        c.options.setPerspective(view);
        if (c.world!=null) {
            c.gameRenderer.onCameraEntitySet(view.isFirstPerson()?c.getCameraEntity():null);
            c.worldRenderer.scheduleTerrainUpdate();
        }
    }

    static void begin(MinecraftClient c) {
        if (c.player==null || !c.player.isAlive() || c.player.isSpectator()) return;
        if (saved==null) saved=c.options.getPerspective();
        owner=c.player;
        entryYaw=owner.getYaw();
        previous=last=owner.getPos();
        switchTo(c,Perspective.THIRD_PERSON_BACK);
    }

    static void tick(MinecraftClient c) {
        if (saved==null) return;
        if (owner!=c.player || c.world==null || !owner.isAlive() || owner.isSpectator()
                || owner.getWorld()!=c.world || !SkillClient.casting(owner.getId())) end(c);
        else {
            previous=last;
            last=owner.getPos();
            switchTo(c,Perspective.THIRD_PERSON_BACK);
        }
    }

    static void end(MinecraftClient c) {
        if (saved!=null) switchTo(c,saved);
        saved=null;
        owner=null;
    }

    /** A delayed camera pivot lets the actor travel through the frame. Check the offset before clipping the boom. */
    public static net.minecraft.util.math.Vec3d pivot(Entity actor,float delta,float height) {
        var eye=actor.getLerpedPos(delta).add(0,height,0);
        var lag=previous.lerp(last,delta).add(0,height,0);
        double distance=eye.distanceTo(lag);
        if (distance<.001 || distance>4) return eye;
        var target=eye.lerp(lag,Math.min(.92,1.12/distance));
        var ray=new net.minecraft.world.RaycastContext(eye,target,
                net.minecraft.world.RaycastContext.ShapeType.VISUAL,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,actor);
        return actor.getWorld().raycast(ray).getType()==net.minecraft.util.hit.HitResult.Type.MISS?target:eye;
    }

    public record Shot(float yaw,float pitch,float height,float distance) {}
    private static float ease(float t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    // Keep a stable line of action while the fighter changes flanks. Don't spin with every turn.
    public static Shot shot(Entity actor) {
        if (owner!=actor) return null;
        float t=SkillClient.testAge(actor.getId());
        if (t<0) return null;
        return frame(t,entryYaw,actor.getYaw(),actor.getPitch(),actor.getStandingEyeHeight());
    }

    static Shot frame(float t,float start,float facing,float look,float height) {
        float weight=ease(t/10)*ease((TestSequence.LENGTH-t)/10);
        float travel=0,impact=0;
        for(int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            travel+=ease((d+6)/5)*ease((3-d)/4);
            impact+=ease((d+.5f)/1.5f)*ease((6-d)/5);
        }
        float orbit=32+10*ease((t-35)/20)-24*ease((t-70)/16);
        float yaw=facing+weight*(float)Math.IEEEremainder(start+orbit-facing,360);
        float pitch=look+weight*(11+5*travel-4*impact-look);
        return new Shot(yaw,pitch,height+weight*(1.17f+.22f*travel-height),
                4+weight*(.65f+1.15f*travel-.48f*impact));
    }
}
