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
    private static net.minecraft.util.math.Vec3d anchor;
    private static int target;

    private static void switchTo(MinecraftClient c,Perspective view) {
        if (c.options.getPerspective()==view) return;
        c.options.setPerspective(view);
        if (c.world!=null) {
            c.gameRenderer.onCameraEntitySet(view.isFirstPerson()?c.getCameraEntity():null);
            c.worldRenderer.scheduleTerrainUpdate();
        }
    }

    static void begin(MinecraftClient c,int foe,net.minecraft.util.math.Vec3d aim) {
        if (c.player==null || !c.player.isAlive() || c.player.isSpectator()) return;
        if (saved==null) saved=c.options.getPerspective();
        owner=c.player;
        entryYaw=owner.getYaw();
        target=foe;
        anchor=aim==null?null:owner.getPos().lerp(aim,.5);
        if(aim!=null) {
            var d=aim.subtract(owner.getPos());
            if(d.horizontalLengthSquared()>.001)entryYaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        }
        switchTo(c,Perspective.THIRD_PERSON_BACK);
    }

    static void tick(MinecraftClient c) {
        if (saved==null) return;
        if (owner!=c.player || c.world==null || !owner.isAlive() || owner.isSpectator()
                || owner.getWorld()!=c.world || !SkillClient.casting(owner.getId())) end(c);
        else {
            if(anchor!=null) {
                Entity foe=c.world.getEntityById(target);
                if(foe!=null && foe.isAlive()) {
                    var d=foe.getPos().subtract(owner.getPos());
                    float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
                    if(d.horizontalLengthSquared()>.001) {
                        owner.setYaw(owner.getYaw()+net.minecraft.util.math.MathHelper.wrapDegrees(yaw-owner.getYaw()));
                        c.player.setHeadYaw(owner.getYaw());
                    }
                }
            }
            switchTo(c,Perspective.THIRD_PERSON_BACK);
        }
    }

    static void end(MinecraftClient c) {
        if (saved!=null) switchTo(c,saved);
        saved=null;
        owner=null;
        anchor=null;
    }

    /** Fix the midpoint at cast start. Fall back to the player if a wall blocks the pivot. */
    public static net.minecraft.util.math.Vec3d pivot(Entity actor,float delta,float height) {
        var eye=actor.getLerpedPos(delta).add(0,height,0);
        var target=anchor==null?eye:anchor.add(0,height,0);
        var ray=new net.minecraft.world.RaycastContext(eye,target,
                net.minecraft.world.RaycastContext.ShapeType.VISUAL,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,actor);
        return actor.getWorld().raycast(ray).getType()==net.minecraft.util.hit.HitResult.Type.MISS?target:eye;
    }

    /** Camera-only compression during the contact. No server clock or input slowdown. */
    static float compression(Score score,float t) {
        for(int h:score.hits) {
            float d=t-h;
            if(d>=0 && d<3) return .034f*Math.max(0,score.at(Score.Lane.SHAKE,t))
                    *(ease(d/.48f)-ease((d-.48f)/2.52f));
        }
        return 0;
    }
    public static void impact(net.minecraft.client.util.math.MatrixStack matrices) {
        if(owner==null) return;
        float t=SkillClient.testAge(owner.getId());
        if(t<0)return;
        var scale=MinecraftClient.getInstance().options.getFovEffectScale().getValue();
        float k=compression(Score.live(com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST),t)*scale.floatValue();
        if(k>0) matrices.scale(1+k,1-k*.53f,1);
    }

    public record Shot(float yaw,float pitch,float height,float distance) {}
    private static float ease(float t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    // Keep a stable line of action while the fighter changes flanks. Don't spin with every turn.
    public static Shot shot(Entity actor) {
        if (owner!=actor) return null;
        int id=actor.getId();
        var skill=com.lesha_top1972.basedefense.skill.Skill.byOrdinal(SkillClient.skillOf(id));
        if(skill==null)return null;
        float t=switch(skill) {
            case STRENGTH_TEST->SkillClient.testAge(id);
            case BLOCK_TREMOR->SkillClient.counterTime(id);
            default->SkillClient.age(id);
        };
        if (t<0) return null;
        Score score=Score.live(skill);
        if (skill!=com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST &&
                score.at(Score.Lane.ORBIT,t)==0 && score.at(Score.Lane.TILT,t)==0 && score.at(Score.Lane.ZOOM,t)==0) return null;
        return direct(score,t,entryYaw,actor.getYaw(),actor.getPitch(),actor.getStandingEyeHeight());
    }

    static Shot direct(Score score,float t,float start,float facing,float look,float height) {
        Shot shot=score.skill==com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST?
                frame(t,start,facing,look,height):new Shot(facing,look,height,4);
        return new Shot(shot.yaw+score.at(Score.Lane.ORBIT,t),
                Math.max(-85,Math.min(85,shot.pitch+score.at(Score.Lane.TILT,t))),
                shot.height,Math.max(1.5f,shot.distance+score.at(Score.Lane.ZOOM,t)));
    }

    static Shot frame(float t,float start,float facing,float look,float height) {
        return new Shot(start-90,6,1.35f,8.5f);
    }
}
