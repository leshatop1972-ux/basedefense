package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.TestSequence;
import com.lesha_top1972.basedefense.client.weapon.SpearView;
import com.lesha_top1972.basedefense.skill.WeaponTempo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import com.lesha_top1972.basedefense.skill.Skill;

/** Only a server-confirmed local cast owns the view. Never change another player's perspective. */
public final class SkillView {
    private SkillView() {}
    private static Perspective saved;
    private static Entity owner;
    static float cutYaw;
    private static float entryYaw,axis,previousAxis;
    private static Vec3d lastFoe;
    private static final Vec3d[] history=new Vec3d[4];
    private static int side;
    private static float avoidance,previousAvoidance,requested;
    private static double foeWidth,foeHeight;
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
        lastFoe=aim;
        if(aim!=null) {
            var d=aim.subtract(owner.getPos());
            if(d.horizontalLengthSquared()>.001)entryYaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
            cutYaw=previousAxis=axis=entryYaw;
            Vec3d mid=owner.getPos().lerp(aim,.5);
            java.util.Arrays.fill(history,mid);
            Vec3d center=mid.add(0,1.25,0);
            side=clearance(center,entryYaw+74,6)>clearance(center,entryYaw-74,6)+.85?1:-1;
            if(SkillClient.stormAge(owner.getId())>=0)side=-SpearView.shoulderSide();
            avoidance=previousAvoidance=requested=0;
            foeWidth=.6;foeHeight=1.9;
        }
        switchTo(c,Perspective.THIRD_PERSON_BACK);
    }

    static void tick(MinecraftClient c) {
        if (saved==null) return;
        if (owner!=c.player || c.world==null || !owner.isAlive() || owner.isSpectator()
                || owner.getWorld()!=c.world || !SkillClient.casting(owner.getId())
                || (lastFoe!=null && SkillClient.cinematicAge(owner.getId())<0)) end(c);
        else {
            if(lastFoe!=null) {
                previousAxis=axis;
                Entity foe=c.world.getEntityById(target);
                if(foe!=null && foe.isAlive()) {
                    lastFoe=foe.getPos();
                    foeWidth=foe.getWidth(); foeHeight=foe.getHeight();
                    var d=foe.getPos().subtract(owner.getPos());
                    float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
                    if(d.horizontalLengthSquared()>.001) {
                        // Follow a circling opponent gradually. Ignore the short, intentional
                        // flank changes that otherwise make the whole stage spin with the attacker.
                        float age=SkillClient.testAge(owner.getId());
                        if(age>=0 && !TigerSweep.running(age) && d.horizontalLengthSquared()>4 && age<TestSequence.hit(4)){
                            float error=net.minecraft.util.math.MathHelper.wrapDegrees(yaw-axis);
                            float follow=Math.copySign(Math.max(0,Math.abs(error)-13),error)*.12f;
                            axis+=Math.max(-2.5f,Math.min(2.5f,follow));
                        }
                        if(SkillClient.handAge(owner.getId())>=0 || SkillClient.bloodAge(owner.getId())>=0){
                            float error=net.minecraft.util.math.MathHelper.wrapDegrees(yaw-axis);
                            axis+=Math.max(-4,Math.min(4,error*.18f));
                        }
                        float storm=SkillClient.stormAge(owner.getId());
                        if(storm>=0 && storm<17)cutYaw=yaw;
                        if(storm>=17 && storm<34)yaw=cutYaw+com.lesha_top1972.basedefense.skill.StormWing.pivot(storm);
                        float slice=SkillClient.sliceAge(owner.getId());
                        boolean rift=SkillClient.rift(owner.getId());
                        if(slice>=(rift?21:16)){
                            yaw=d.horizontalLengthSquared()>36 ? owner.getYaw() :
                                    WeaponTempo.returnYaw(rift,slice,cutYaw,owner.getYaw(),yaw,side);
                        }
                        owner.setYaw(owner.getYaw()+net.minecraft.util.math.MathHelper.wrapDegrees(yaw-owner.getYaw()));
                        c.player.setHeadYaw(owner.getYaw());
                    }
                }
                System.arraycopy(history,0,history,1,3);
                history[0]=owner.getPos().lerp(lastFoe,.5);
                previousAvoidance=avoidance;
                float time=SkillClient.cinematicAge(owner.getId());
                if(time>=0 && SkillClient.ringAge(owner.getId())<0 && owner.age%3==0) {
                    var base=compose(c,time,1,0);
                    steer(base);
                }
                avoidance+=Math.max(-4,Math.min(4,(requested-avoidance)*.32f));
            }
            switchTo(c,Perspective.THIRD_PERSON_BACK);
        }
    }

    static void end(MinecraftClient c) {
        if (saved!=null) switchTo(c,saved);
        saved=null;
        owner=null;
        lastFoe=null;
    }

    private static double clearance(Vec3d center,float yaw,float pitch) {
        Vec3d end=center.subtract(Vec3d.fromPolar(pitch,yaw).multiply(9));
        return center.distanceTo(owner.getWorld().raycast(new RaycastContext(center,end,
                RaycastContext.ShapeType.VISUAL,RaycastContext.FluidHandling.NONE,owner)).getPos());
    }

    // Keep the chosen side. Prefer a small detour to cutting through a wall or flipping the scene.
    private static void steer(TigerCamera.Frame base) {
        double main=clearance(base.pivot(),base.yaw(),base.pitch());
        if(main>=base.distance()-.25) {requested=0;return;}
        float best=0;
        double room=main;
        for(int offset:new int[]{-26,26,-43,43}) {
            double free=Math.min(base.distance(),clearance(base.pivot(),base.yaw()+offset,base.pitch()));
            if(free>room+.7) {room=free;best=offset;}
        }
        requested=best;
    }

    private static TigerCamera.Frame compose(MinecraftClient c,float t,float delta,float turn) {
        Entity e=c.world.getEntityById(target);
        Vec3d foe=e!=null && e.isAlive()?e.getLerpedPos(delta):lastFoe;
        Vec3d actor=owner.getLerpedPos(delta);
        Vec3d lag=TigerCamera.lag(actor,foe,history[3].lerp(history[2],delta));
        var window=c.getWindow();
        double aspect=window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight());
        if(SkillClient.bloodAge(owner.getId())>=0)
            return CrimsonBow.frame(SkillClient.skillOf(owner.getId())==Skill.BLOOD_SQUALL.ordinal(),
                    t,previousAxis+(axis-previousAxis)*delta,side,turn,actor,foe,MotionStudio.cameraStrength());
        if(SkillClient.handAge(owner.getId())>=0)
            return TigerCamera.hands(Skill.byOrdinal(SkillClient.skillOf(owner.getId())).hands,t,
                    previousAxis+(axis-previousAxis)*delta,side,turn,actor,foe,lag,foeHeight,foeWidth,
                    Math.tan(Math.toRadians(c.options.getFov().getValue()*.5)),Math.max(.4,aspect),MotionStudio.cameraStrength());
        if (SkillClient.stormAge(owner.getId())>=0)
            return TigerCamera.storm(t,axis,side,turn,actor,foe,lag,foeHeight,foeWidth,
                    Math.tan(Math.toRadians(c.options.getFov().getValue()*.5)),Math.max(.4,aspect),MotionStudio.cameraStrength());
        if (SkillClient.rift(owner.getId()))
            return TigerCamera.rift(t,axis,side,turn,actor,foe,lag,foeHeight,foeWidth,
                    Math.tan(Math.toRadians(c.options.getFov().getValue()*.5)),Math.max(.4,aspect),MotionStudio.cameraStrength());
        if (SkillClient.sliceAge(owner.getId())>=0) {
            return TigerCamera.severance(t,axis,side,turn,actor,foe,lag,foeHeight,foeWidth,
                    Math.tan(Math.toRadians(c.options.getFov().getValue()*.5)),Math.max(.4,aspect),MotionStudio.cameraStrength());
        }
        return TigerCamera.compose(Score.live(Skill.STRENGTH_TEST),t,previousAxis+(axis-previousAxis)*delta,side,turn,actor,foe,lag,
                foeHeight,foeWidth,Math.tan(Math.toRadians(c.options.getFov().getValue()*.5)),Math.max(.4,aspect),MotionStudio.cameraStrength());
    }

    public record View(Vec3d pivot,float yaw,float pitch,float distance,boolean cinematic) {}
    public static View view(Entity actor,float delta) {
        if(owner!=actor || SkillClient.ringAge(actor.getId())>=0)return null;
        Vec3d eye=actor.getLerpedPos(delta).add(0,actor.getStandingEyeHeight(),0);
        if(lastFoe==null) {
            var shot=shot(actor);
            return shot==null?null:new View(eye,shot.yaw,shot.pitch,shot.distance,false);
        }
        float t=SkillClient.cinematicAge(actor.getId());
        if(t<0)return null;
        var scene=compose(MinecraftClient.getInstance(),t,delta,previousAvoidance+(avoidance-previousAvoidance)*delta);
        boolean front=saved==Perspective.THIRD_PERSON_FRONT;
        // Resolve the camera before the first legal follow-up, even if the
        // player lets the entire recovery run. Keep both fighters in the middle.
        Skill skill=Skill.byOrdinal(SkillClient.skillOf(actor.getId()));
        float elapsed=SkillClient.elapsed(actor.getId());
        float yaw=actor.getYaw(delta)+(front?180:0), pitch=actor.getPitch(delta)*(front?-1:1);
        float distance=saved.isFirstPerson()?1.15f:4;
        Vec3d pivot=eye;
        if(skill==Skill.STORM_WING){
            var shoulder=SpearView.frame(actor.getWorld(),actor,yaw,pitch,delta);
            if(shoulder!=null){
                pivot=shoulder.position();
                yaw=shoulder.yaw();
                pitch=shoulder.pitch();
                distance=0;
            }
        }
        float in=skill.hands!=null?7:skill==Skill.STRENGTH_TEST?12:skill==Skill.STORM_WING?10:9;
        float out=switch(skill){
            case STRENGTH_TEST -> 12;
            case SPACE_RIFT -> 12;
            case STORM_WING -> 8;
            default -> 6;
        };
        float mix=ease(elapsed/in)*ease(((skill.hands!=null || skill==Skill.BLOOD_SQUALL?skill.duration:WeaponTempo.next(skill))-elapsed)/out);
        var frame=new TigerCamera.Frame(pivot.lerp(scene.pivot(),mix),
                yaw+(float)Math.IEEEremainder(scene.yaw()-yaw,360)*mix,
                pitch+(scene.pitch()-pitch)*mix,distance+(scene.distance()-distance)*mix);
        var ray=new RaycastContext(eye,frame.pivot(),RaycastContext.ShapeType.VISUAL,
                RaycastContext.FluidHandling.NONE,actor);
        var hit=actor.getWorld().raycast(ray);
        Vec3d center=hit.getType()==net.minecraft.util.hit.HitResult.Type.MISS?frame.pivot():hit.getPos().lerp(eye,.1);
        return new View(center,frame.yaw(),frame.pitch(),frame.distance(),true);
    }

    /** Camera-only compression during the contact. No server clock or input slowdown. */
    static float compression(Score score,float t) {
        for(int h:score.hits) {
            float d=t-h;
            if(d>=0 && d<3) return .034f*Math.max(0,(h==TestSequence.hit(4)?.78f:.28f)+score.at(Score.Lane.SHAKE,t))
                    *(ease(d/.48f)-ease((d-.48f)/2.52f));
        }
        return 0;
    }
    public static void impact(net.minecraft.client.util.math.MatrixStack matrices) {
        if(owner==null) return;
        if(SkillClient.handAge(owner.getId())>=0){
            HandFx.recoil(matrices,owner.getId(),MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue());
            return;
        }
        float t=SkillClient.testAge(owner.getId());
        if(t<0)return;
        var scale=MinecraftClient.getInstance().options.getFovEffectScale().getValue();
        float k=compression(Score.live(com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST),t)*scale.floatValue()*MotionStudio.cameraStrength();
        if(k>0) matrices.scale(1+k,1-k*.53f,1);
    }

    public record Shot(float yaw,float pitch,float height,float distance) {}
    private static float ease(float t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    // Keep a stable line of action while the fighter changes flanks. Don't spin with every turn.
    private static Shot shot(Entity actor) {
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
        return direct(score,t,actor.getYaw(),actor.getPitch(),actor.getStandingEyeHeight());
    }

    static Shot direct(Score score,float t,float facing,float look,float height) {
        Shot shot=new Shot(facing,look,height,4);
        return new Shot(shot.yaw+score.at(Score.Lane.ORBIT,t),
                Math.max(-85,Math.min(85,shot.pitch+score.at(Score.Lane.TILT,t))),
                shot.height,Math.max(1.5f,shot.distance+score.at(Score.Lane.ZOOM,t)));
    }

}
