package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.weapon.fp.FpAnim;
import com.lesha_top1972.basedefense.skill.TestSequence;
import org.joml.Vector3f;
import com.lesha_top1972.basedefense.client.skill.Score;
import com.lesha_top1972.basedefense.skill.Skill;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Authored cleaver track. Y points down in the player model, up in view space. */
final class TestMotion {
    private TestMotion() {}
    // Tick, right grip, blade yaw/elevation/edge, torso pitch/yaw/roll, stance, support.
    private static final float[][] BODY = {
        CleaverMotion.REST,
        // Draw up to the shoulder, settle under the drum, then let the hips lead.
        {4,-8,7,-6,-104,-39,-51, 9,27,5,.39f,.42f},
        {9,-6,5,-8,-60,-59,-67, 16,34,7,.71f,.95f},
        {14,-4,3,-9,-24,-79,-74, 8,19,3,.58f,1},
        {18,-4,3,-9,-23,-76,-71, 10,23,5,.65f,1},
        {20,-5,7,-10,-36,-63,-61, 23,39,10,1.16f,1},
        {23,-6,7,-9,-54,-57,-52, 26,43,11,1.26f,1},
        {26,-6,6,-9,-62,-54,-51, 22,46,12,1.08f,1},
        {28,-7,8,-8,-79,-38,-44, 29,51,13,1.26f,1},
        {29.65f,-9,10,-6,-129,25,-30, 37,60,12,1.24f,1},
        {30.55f,-9,10,-6,-121,29,-30, 37,58,11,1.21f,1},
        {31.35f,-6,8,-10,-62,17,-32, 33,29,5,1.16f,1},
        {32,-2,6,-12,0,0,-37, 27,-10,-5,1.07f,1},
        {33.25f,4,2,-10,81,-40,-45, 5,-49,-12,.61f,1},
        {34.45f,6,1,-9,120,-48,-66, -5,-61,-14,.42f,1},
        // Stay high across the first flank change. Chop back, then skim low.
        {36,6,0,-9,106,-59,-81, -6,-54,-13,.29f,1},
        {39,5,1,-8,115,-46,-132, 12,-58,-12,.62f,1},
        {41,-1,6,-12,0,1,-146, 29,12,5,1.02f,1},
        {42.55f,-8,10,-6,-128,30,-123, 36,61,14,1.24f,1},
        {44.2f,-9,10,-6,-139,23,-91, 32,64,16,1.19f,1},
        {46,-8,9,-6,-148,4,-48, 16,62,11,.84f,1},
        {47.6f,-7,7,-8,-94,1,-17, 21,42,8,.91f,1},
        {49,-2,7,-12,0,0,-12, 29,-16,-6,1.2f,1},
        {50.6f,6,7,-7,136,3,-24, 22,-64,-13,1.05f,1},
        {52,6,7,-7,145,3,-27, 21,-67,-12,.93f,1},
        // Let go with the left hand. Pull the spine behind the point, drive in one line.
        {54,3,8,-8,62,13,-49, 14,-32,-6,.45f,1},
        {58,-6,8,-6,11,3,-88, 20,32,7,.62f,.16f},
        {61,-8,8,-5,-4,0,-90, 29,49,11,1.04f,0},
        {64,-8,8,-5,-5,0,-90, 32,53,10,1.22f,0},
        {66.7f,-8,8,-5,-5,0,-90, 19,54,11,.99f,0},
        {67.8f,-8,7,-7,-4,0,-90, 26,36,9,1.12f,0},
        {69,-4,6,-14,0,0,-90, 40,-20,-4,1.30f,0},
        {71,-4,6,-14,1,1,-90, 40,-23,-4,1.25f,0},
        {72.5f,-5,6,-12,2,-3,-86, 32,-12,-2,.97f,.07f},
        {74,-6,8,-8,-15,-13,-77, 16,12,3,.45f,.32f},
        // Retreat into a two-handed catch. Hold high, drop to the right heel,
        // then uncoil through a steeper rising plane than the opening cut.
        {75,-6,7,-8,-32,-35,-63, 18,28,5,.81f,.64f},
        {76.6f,-5,5,-9,-42,-59,-58, 13,32,5,.71f,1},
        {77.5f,-4,3,-9,-23,-79,-75, 5,19,2,.46f,1},
        {78.35f,-4,3,-9,-21,-80,-74, 4,18,2,.44f,1},
        {79.4f,-6,6,-9,-52,-54,-55, 21,42,9,1.05f,1},
        {80.6f,-8,9,-6,-104,-16,-40, 35,58,14,1.35f,1},
        {82,-9,10,-6,-136,18,-37, 39,64,14,1.4f,1},
        {83,-9,10,-6,-144,23,-42, 41,66,15,1.42f,1},
        {84.1f,-9,10,-6,-146,27,-46, 42,64,15,1.38f,1},
        {85,-8,10,-7,-111,31,-53, 40,48,12,1.32f,1},
        {86,-2,6,-12,0,0,-57, 29,-10,-5,1.19f,1},
        {87.1f,3,1,-11,66,-41,-67, 3,-43,-12,.58f,1},
        {88.5f,5,0,-9,112,-71,-77, -13,-62,-16,.28f,1},
        {90,6,0,-9,117,-65,-81, -10,-60,-14,.33f,1},
        {91.6f,6,0,-9,113,-63,-81, -7,-58,-13,.36f,1},
        {93,5,1,-8,97,-52,-73, 4,-46,-10,.52f,1},
        {96,-4,6,-8,-30,-44,-43, 8,9,2,.32f,1},
        {99,-8,5,-6,-108,-48,-36, 0,29,4,.11f,.24f},
        {102,-7.25f,7,-5,-165,-53,-44, 2,9,1,0,0}
    };
    // Viewmodel grip positions keep the centre of the screen clear during both holds.
    private static final float[][] GRIP = {
        {0,.30f,-.24f,-.43f},{6,.31f,-.31f,-.48f},{14,.21f,-.22f,-.56f},
        {17,.14f,-.12f,-.62f},{19,.24f,-.25f,-.46f},{25,.18f,-.15f,-.59f},
        {29,.34f,-.24f,-.52f},{30.4f,.32f,-.32f,-.52f},{32,.08f,-.19f,-.72f},
        {34,-.23f,.095f,-.49f},{37,-.24f,.11f,-.45f},{39.3f,-.25f,.04f,-.54f},
        {41,.04f,-.21f,-.7f},{43,.35f,-.36f,-.44f},{47,.37f,-.09f,-.49f},
        {49,.06f,-.19f,-.72f},{51,-.23f,-.09f,-.5f},{54,-.09f,-.31f,-.48f},
        {59,.32f,-.24f,-.41f},{63,.29f,-.11f,-.41f},{64,.24f,-.19f,-.51f},
        {67,.34f,-.12f,-.38f},{69,.12f,-.13f,-.78f},{71,.13f,-.14f,-.75f},
        {76,.23f,-.25f,-.48f},{79,.18f,-.15f,-.59f},
        {83,.34f,-.24f,-.52f},{84.4f,.32f,-.32f,-.52f},{86,.08f,-.19f,-.72f},
        {88,-.23f,.095f,-.49f},{91,-.24f,.11f,-.45f},{94,.02f,-.18f,-.56f},
        {97,.21f,-.32f,-.51f},{102,.30f,-.235f,-.43f}
    };

    static float heel(float t) {
        float k=TestSequence.poseTime(t);
        float gather=pulse(k,19,21.5f,24)+pulse(k,53,55,58)+pulse(k,75,76.5f,78);
        float drive=pulse(k,27,30,33)+pulse(k,38,40,42)+pulse(k,46,48,50)
                +pulse(k,66,68,71)+pulse(k,81,85,88);
        return weight(t)*(.31f*load(t)+.95f*cut(t)+1.14f*gather+.92f*drive);
    }

    static float weight(float t) { t=TestSequence.poseTime(t); return smooth(t/6)*(1-smooth((t-95)/7)); }
    static float load(float t) { t=TestSequence.poseTime(t); return pulse(t,4,28,32)+pulse(t,54,66,69)+pulse(t,75,84,86); }
    static float fire(float t) {
        float k=0;
        for(int i=0;i<TestSequence.COUNT;i++)
            k+=pulse(t,TestSequence.launch(i)-.4f,TestSequence.launch(i)+.3f,TestSequence.hit(i)+.8f);
        return k+.16f*load(t);
    }
    static float cut(float t) {
        float k=0;
        for(int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            k+=pulse(d,-2.2f,-.4f,3.4f);
        }
        return k;
    }
    // Brief compression at contact, then release the remaining swing into the next stance.
    static float phase(float t) { return phase(t,Score.live(Skill.STRENGTH_TEST)); }
    static float phase(float t, Score score) {
        for (int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            float end=i==4?3.65f:2.6f;
            if (d>0 && d<end) {
                float hold=i==4?1.58f:i==1||i==2?.6f:i==3?1.12f:.96f;
                return t-Math.min(.985f,.91f+score.at(Score.Lane.LAG,TestSequence.hit(i)))*(d<hold?d:hold*(end-d)/(end-hold));
            }
        }
        return t;
    }

    // Tick, eye height offset, lateral shift, pitch, yaw, roll, change in vertical FOV.
    private static final float[][] CAMERA={
        {0,0,0,0,0,0,0},{10,-.28f,.10f,5,5,-6,-4},{17,-.19f,.05f,1,3,-3,-6},
        {20,-.33f,.11f,5,6,-7,-7},{26,-.36f,.12f,4,7,-8,-9},
        {30,-.41f,.14f,6,8,-10,9},{32,-.24f,0,0,0,0,12},
        {34,-.05f,-.12f,-7,-8,9,-4},{37,-.08f,-.11f,-4,-6,7,-3},
        {39,-.15f,-.14f,-3,-8,8,5},{41,-.25f,0,0,0,0,8},
        {43,-.35f,.12f,6,7,-8,-3},{46,-.21f,.12f,2,9,-7,-2},
        {49,-.23f,0,0,0,0,9},{51,-.18f,-.14f,-2,-9,8,-4},
        {55,-.09f,-.03f,1,-2,2,4},{61,-.3f,.08f,4,4,-5,-6},
        {65,-.35f,.12f,3,6,-7,-10},{68,-.38f,.07f,2,3,-3,14},
        {69,-.35f,0,0,0,0,15},{71,-.31f,-.05f,-4,-2,3,-6},
        {75,-.16f,0,2,0,0,2},{79,-.11f,.10f,-3,5,-6,3},
        {82,-.03f,.11f,-9,6,-9,-9},{84,-.06f,.08f,-10,4,-7,4},
        {86,-.31f,0,0,0,0,14},{88,-.44f,-.1f,9,-4,7,-7},
        {92,-.38f,-.09f,6,-3,5,-5},{97,-.09f,.02f,1,1,-1,1},{102,0,0,0,0,0,0}
    };
    static float[] camera(float t) { return sample(CAMERA,TestSequence.poseTime(t)); }

    static float[] body(float t) {
        return body(t,Score.live(Skill.STRENGTH_TEST));
    }
    static float[] body(float time,Score score) {
        float t=phase(time,score);
        float[] v=sample(BODY,TestSequence.poseTime(t));
        float strain=load(t)*(float)(Math.sin(2.31*t)+.5*Math.sin(3.79*t));
        v[3]+=.14f*strain;
        v[5]+=.85f*strain;
        v[7]+=.55f*strain;
        score.body(v,time);
        return v;
    }
    static void view(FpAnim.Pose out,float t) {
        float[] v=body(t),g=sample(GRIP,TestSequence.poseTime(phase(t)));
        float force=load(t);
        out.g.set(g[1],g[2],g[3]+.006f*force*(float)Math.sin(t*2.31));
        // Move the shoulder girdle with the weapon instead of stretching the forearm at full reach.
        float swing=v[8]/56f, reach=cut(t);
        float key=TestSequence.poseTime(t);
        float thrust=pulse(key,66,69,75);
        out.ar.set(.3f+.065f*swing,-.42f+.08f*thrust,.082f+.09f*swing-.107f*reach-.068f*thrust+.026f*pulse(key,38,41.5f,44)-.028f*pulse(key,37,39.5f,41));
        out.al.set(-.3f+.065f*swing,-.42f,.082f-.075f*swing-.085f*reach-.069f*pulse(key,48,51,54));
        // Foreshorten the outer arc for the hand lens. Keep the edge crossing the reticle on contact.
        float lens=weight(t);
        out.q.rotationZ((float)Math.PI).mul(direction(v[4]*(1-.33f*lens),v[5]*(1-.18f*lens),v[6]));
        Vector3f axis=out.q.transform(new Vector3f(0,1,0));
        float release=pulse(key,56,68,76);
        out.lp.set(-.34f-.08f*release,-.54f+.31f*release,-.26f-.21f*release).lerp(new Vector3f(out.g).fma(-.249f,axis),v[11]);
        out.sq.set(out.q);
        out.la.set(-.65f,-.18f,-.74f).lerp(out.q.transform(new Vector3f(-.9f,.42f,0)),v[11]);
        Vector3f back=out.q.transform(new Vector3f(0,0,-1));
        out.ext[4]=back.x; out.ext[5]=back.y; out.ext[6]=back.z;
        out.ext[0]=out.ext[1]=out.saya=0;
        out.ext[2]=fire(t);
        out.ext[3]=.4f*cut(t);
        out.trail=cut(t);
        out.glow=.39f*force;
        float[] c=camera(t);
        out.cam.set(0,0,c[5]);
        out.fov=1;
    }
}
