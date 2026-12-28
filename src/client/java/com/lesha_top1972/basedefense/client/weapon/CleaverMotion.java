package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.weapon.CleaverTimings;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Heavy two-handed tracks. Grip is authored in player space, so turning the
 * chest does not rotate the cutting plane away from the actual target. */
public final class CleaverMotion {
    private CleaverMotion() {}
    static final float SIZE=1.105f;
    // time, palm xyz, blade yaw/elevation/edge, sternum pitch/yaw/roll, lunge, second hand
    static final float[] REST={0,-7.25f,7,-5,-165,-53,-44, 2,9,1,0,0};
    static final float[] GUARD={0,-4,6,-8,-30,-44,-43, 8,9,2,.16f,1};
    static final float[] DRIVE={0,-8,9,-5,-8,-6,-82, 24,35,7,.41f,0};
    static final float[] COIL={0,-5,3,-7,-73,-57,-29, 12,33,8,.33f,1};
    private static float[] at(float t,float[] source) {
        float[] v=source.clone(); v[0]=t; return v;
    }

    // Normal attacks decelerate through their follow-through. Fired attacks
    // brace for the jet, accelerate later and carry past the centre line.
    private static float[][] sweep(boolean fired) {
        return new float[][]{
            at(0,REST),
            {2,-9,3,-5,-132,-49,-30, -6,37,8,.16f,.36f},
            {4,-8,3,-6,-102,fired?1:-40,-21, fired?12:3,54,12,.23f,1},
            {5,-7,4,-9,fired?-85:-63,fired?1:-24,-20, 14,35,8,.41f,1},
            {6,-2,6,-12,0,fired?0:3,fired?0:-26, fired?30:26,-16,-5,.60f,1},
            {7.8f,6,8,-7,fired?113:92,fired?3:31,-21, 24,-57,-12,.54f,1},
            {10,5,8,-6,fired?115:93,fired?7:29,-12, 14,-46,-8,.36f,1},
            {14,3,8,-7,58,5,-18, 11,-31,-4,.24f,1},
            at(fired?21:20,GUARD)
        };
    }

    private static float[][] reverse(boolean fired) {
        return new float[][]{
            at(0,GUARD),
            {2,5,10,-6,101,fired?32:10,-167, 23,-51,-11,.39f,1},
            {3.6f,5,10,-8,80,fired?28:6,-161, fired?31:26,-45,-10,.52f,1},
            {5,-1,6,-12,0,fired?-7:0,fired?-135:-176, fired?13:20,22,7,.57f,1},
            {6.9f,-9,fired?-1:5,-7,-97,fired?-57:-10,-147, fired?-8:10,55,12,.35f,1},
            {9,-9,fired?-1:5,-6,-100,fired?-58:-12,-134, 1,43,7,.34f,1},
            {13,-6,3,-7,-71,-47,-89, 3,28,4,.25f,1},
            at(20,GUARD)
        };
    }

    private static float[][] slam(boolean fired) {
        return new float[][]{
            at(0,GUARD),
            {1.8f,-6,5,-7,-61,-36,-65, 16,29,7,.39f,1},
            {4,-6,-2,-8,-74,-77,-83, -8,28,7,.21f,1},
            {5.6f,-4,-3,-10,-14,-90,-97, -6,20,4,.14f,1},
            {6.37f,-3,-3,-10,-8,fired?-88:-82,-94, -4,9,2,.32f,1},
            {8,-2,7,-12,0,11,-90, 36,-9,-4,.62f,1},
            {9,-2,11,-10,3,31,-88, 41,-13,-5,.64f,1},
            {11,-3,fired?7:10,-10,6,fired?7:28,-86, fired?12:35,-13,-4,.5f,1},
            {14,-3,9,-9,9,18,-78, 24,-11,-2,.37f,1},
            {18,-5,8,-8,-17,2,-67, 16,5,3,.29f,1},
            at(fired?30:25,GUARD)
        };
    }

    private static final float[][][] TRACKS={
        sweep(false),reverse(false),slam(false),sweep(true),reverse(true),slam(true),
        { // Thrust: long drive, second cartridge at the tip, recoil into the hip.
            at(0,DRIVE),
            {1,-7,8,-10,1,-5,-84, 30,18,6,.45f,0},
            {3,-5,6,-14,3,-2,-87, 32,-21,-3,.52f,0},
            {6.7f,-5,6,-14,3,2,-87, 29,-27,-5,.49f,0},
            {7,-5,6,-14,3,2,-87, 30,-27,-5,.49f,0},
            {8.6f,-8,3,-7,-24,-27,-79, -6,25,9,.35f,0},
            {12,-9,3,-6,-54,-38,-70, -3,31,8,.29f,0},
            {17,-8,9,-6,-64,13,-32, 16,26,5,.26f,.22f},
            at(28,GUARD)
        },
        { // Three cuts and the airborne overhead finisher.
            at(0,COIL),
            {1.5f,-7,5,-7,-82,-16,-9, 13,44,8,.31f,1},
            {3,-2,6,-12,0,1,-8, 22,-11,-3,.44f,1},
            {5,5,10,-6,96,26,-77, 23,-47,-9,.36f,1},
            {7,-2,5,-12,0,-8,-138, 17,16,4,.43f,1},
            {9,-8,0,-6,-99,-53,-96, -5,43,9,.3f,1},
            {10.8f,-7,2,-7,-77,-29,-38, 8,36,6,.32f,1},
            {12,-2,6,-12,0,4,-29, 23,-12,-4,.44f,1},
            {14,5,9,-7,86,31,-25, 24,-46,-9,.4f,1},
            {16,2,6,-8,47,-19,-55, 14,-29,-5,.45f,1},
            {18,-4,-3,-9,-19,-89,-92, -7,18,4,.19f,1},
            {20,-4,-3,-9,-8,-90,-97, -6,11,4,.17f,1},
            {21,-3,-2,-9,-5,-81,-93, 3,5,2,.32f,1},
            {22,-2,7,-12,0,14,-90, 34,-7,-4,.53f,1},
            {23,-2,11,-10,2,31,-88, 37,-12,-5,.56f,1},
            {25,-3,8,-9,7,13,-84, 20,-13,-6,.46f,1},
            {30,-4,10,-8,15,23,-76, 25,-17,-4,.38f,1},
            at(42,GUARD)
        },
        {
            at(0,REST),
            {5,-3,7,-8,51,-31,-112, 8,-14,-3,.14f,0},
            {9,-2,7,-7,64,-23,-147, 12,-12,-4,.16f,0},
            {12,-2,8,-7,61,-26,-151, 9,-10,-4,.15f,0},
            {18,-1.4f,7,-6,58,-32,-155, 13,-10,-4,.15f,0},
            {19,-1.4f,6,-6,58,-32,-155, 10,-10,-3,.15f,0},
            {25,-2,7,-7,61,-31,-142, 9,-12,-3,.14f,0},
            {27,-4,6,-8,35,-49,-108, 4,-7,-1,.13f,0},
            {31,-6,3,-7,-64,-64,-52, -3,18,3,.1f,0},
            at(38,REST)
        }
    };

    static float[] sample(int index,float t,float[] entry,float charge1,float charge2) {
        float[] v=REST.clone();
        if(index>=0 && index<TRACKS.length) {
            float[][] keys=TRACKS[index];
            v=KatanaMotion.sample(keys,phase(index,t));
            float end=keys[keys.length-1][0];
            blend(v,REST,smooth((t-Math.max(44,end+12))/10));
            if(entry!=null && index!=6 && index!=7) blend(v,entry,1-smooth(t/2));
        }
        blend(v,DRIVE,smooth(charge1));
        blend(v,COIL,smooth(charge2));
        v[3]-=1.85f*pulse(charge2,0,.43f,1);
        return v;
    }

    static boolean combo(int clip) { return clip >= 0 && clip < 6; }

    static int contactTick(int clip) {
        return (clip < 3 ? CleaverTimings.N_HIT
                         : CleaverTimings.B_HIT)[clip % 3];
    }

    // Compress the cut around the contact frame, preserving its timestamp and the recovery.
    static float phase(int clip,float t) {
        if (!combo(clip)) return t;
        float d=t-contactTick(clip);
        return t-(clip%3==2?.32f:clip>=3?.72f:.55f)*pulse(d,-4,-1.45f,0)
                + (clip%3==2?.22f:.38f)*pulse(d,0,1.5f,4);
    }

    static float wind(int clip,float t) {
        return switch(clip) {
            case 0,3 -> pulse(t,0,3.7f,6);
            case 1,4 -> pulse(t,0,2.8f,5);
            case 2,5 -> pulse(t,0,5.6f,8);
            case 7 -> pulse(t,14,19,22);
            default -> 0;
        };
    }

    static float delay(int clip,float elapsed) {
        // Only slow the local pose. The clip clock and the next contact stay in sync.
        return (clip==7?.48f:.84f)*pulse(elapsed,0,1.35f,3.75f);
    }

    static float plantWeight(int clip,float t,float carry) {
        float end=switch(clip) {
            case 0,1,3,4 -> 14;
            case 2,5 -> 19;
            case 6 -> 16;
            case 7 -> 32;
            default -> 0;
        };
        float start=clip==6 || clip==7?1:smooth(t/2.2f);
        float w=start*(1-smooth((t-end+5)/5));
        return w+(1-w)*carry*(1-smooth(t/3));
    }

    static float load(float t) {
        return smooth((t-11)/7)*(1-smooth((t-20)/5));
    }
    private static float jet(float age,float t) {
        return pulse(age,t-.55f,t,t+1.7f);
    }
    static float exhaust(int clip,float t) {
        return switch(clip) {
            case 3 -> jet(t,4.4f);
            case 4 -> jet(t,4);
            case 5 -> jet(t,8.8f);
            case 6 -> jet(t,.35f)+jet(t,7);
            case 7 -> jet(t,2)+jet(t,6.6f)+jet(t,11.2f)+jet(t,21.8f);
            default -> 0;
        };
    }

    // Re-express a historical model-space edge in the current player frame.
    // PlayerEntityRenderer scales the model by 15/16 before drawing the item.
    record TrailRoot(net.minecraft.util.math.Vec3d pos,float yaw) {
        Vector3f relative(Vector3f point,TrailRoot now){
            var delta=pos.subtract(now.pos);
            float a=now.yaw*DEG;
            var shift=new Vector3f((float)(delta.x*Math.cos(a)+delta.z*Math.sin(a)),
                    (float)-delta.y,(float)(delta.x*Math.sin(a)-delta.z*Math.cos(a))).div(.9375f);
            return point.rotateY((yaw-now.yaw)*DEG).add(shift);
        }
    }

    public record Sample(Rig rig,float drop,float reach,float heel,float pitch,float roll) {}
    public static Sample sampleTest(com.lesha_top1972.basedefense.client.skill.Score score,float t,boolean armor) {
        float[] v=TestMotion.body(t,score);
        float support=TestMotion.weight(t);
        var step=KatanaMotion.step(v[10],support,0,v[11],false);
        float heel=TestMotion.heel(t)+score.at(com.lesha_top1972.basedefense.client.skill.Score.Lane.HEEL,t);
        return new Sample(counterbalance(solve(v,12+step.drop(),0,armor?.75f:0,0,0),t),step.drop(),10*(float)Math.sin(step.angle()),
            heel,v[7]*DEG*.21f*support,v[6]*.0016f);
    }

    // Release the second grip for the straight drive, then catch the handle on retreat.
    static Rig counterbalance(Rig r,float time){
        float k=com.lesha_top1972.basedefense.skill.TestSequence.poseTime(time);
        float open=smooth((k-55)/6)*(1-smooth((k-71)/4));
        if(open>0){
            float reach=pulse(k,66,69,74);
            Vector3f arm=new Vector3f(3.2f+2*reach,1.4f+2*reach,-6+12*reach);
            r.support().lerp(r.chest().transform(arm).add(r.left()),open);
        }
        return r;
    }

    // The same base and point as the held cleaver. Convert from model pixels to
    // the local (forward +Z, up +Y) space used by the world effect.
    public static Vector3f edge(Sample pose,float u){
        var q=pose.rig().orientation().transform(new Vector3f(.55f+.2f*u,7.5f+11.1f*u,0).mul(SIZE))
                .add(pose.rig().grip());
        return new Vector3f(q.x,24-q.y,-q.z).mul(.9375f/16);
    }

    public record Rig(Matrix3f chest,Vector3f neck,Vector3f right,Vector3f left,Vector3f grip,
               Vector3f support,Quaternionf orientation) {}

    static Rig solve(float[] v,float hipY,float hipZ,float armor,float sway,float load) {
        Matrix3f chest=new Matrix3f().rotateZ(v[9]*DEG).rotateY(v[8]*DEG).rotateX(v[7]*DEG);
        Vector3f neck=chest.transform(new Vector3f(0,-12,0)).add(0,hipY,hipZ);
        Vector3f right=chest.transform(new Vector3f(-6,2,0)).add(neck);
        Vector3f left=chest.transform(new Vector3f(6,2,0)).add(neck);
        Quaternionf q=direction(v[4],v[5],v[6]);
        Vector3f axis=q.transform(new Vector3f(0,1,0));
        Vector3f palm=new Vector3f(v[1],v[2]+hipY-12,v[3]+hipZ);
        float shoulder=smooth((-v[4]-90)/55);
        palm.x-=armor*shoulder;
        palm.y+=.27f*sway*shoulder;
        Vector3f spacing=new Vector3f(axis).mul(4.3f);
        Vector3f second=new Vector3f(left).add(spacing);
        for(int i=0;i<6;i++) {
            limit(palm,second,8.8f,smooth(v[11]));
            limit(palm,right,8.8f,1);
        }
        // Keep the pommel in front of the breastplate. An outward thrust
        // can pass by the shoulder instead. Preserve the primary hand's reach.
        Vector3f local=chest.transformTranspose(new Vector3f(palm).sub(neck));
        Vector3f shaft=chest.transformTranspose(new Vector3f(axis));
        float clear=0;
        for(float d=0;d<=6.5f;d+=.5f) {
            float across=1-smooth((Math.abs(local.x-d*shaft.x)-4.9f)/1.65f);
            float depth=local.z-d*shaft.z+3.35f;
            clear=Math.max(clear,depth*across);
        }
        if(clear>0) {
            palm.add(chest.transform(new Vector3f(0,0,-clear)));
            limit(palm,right,9.38f,1);
        }
        Vector3f off=new Vector3f(left).add(.65f,8.2f,-1.4f-2.8f*sway);
        off.lerp(new Vector3f(palm).sub(spacing),smooth(v[11]));
        if(load>0) {
            // Loader base at the opened hinge, including the width of the casing.
            Vector3f port=q.transform(new Vector3f(-2.834f,-.18f,1.116f).mul(SIZE)).add(palm);
            off.lerp(port,load);
        }
        limit(off,left,9.3f,1);
        return new Rig(chest,neck,right,left,palm,off,q);
    }
    private static void limit(Vector3f p,Vector3f origin,float max,float weight) {
        float d=p.distance(origin);
        if(d>max) p.lerp(origin,weight*(1-max/d));
    }
}
