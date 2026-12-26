package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.weapon.fp.FpAnim;
import com.lesha_top1972.basedefense.skill.TestSequence;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Authored cleaver track. Y points down in the player model, up in view space. */
final class TestMotion {
    private TestMotion() {}
    // Tick, right grip, blade yaw/elevation/edge, torso pitch/yaw/roll, stance, support.
    private static final float[][] BODY = {
        CleaverMotion.REST,
        {5,-7,6,-6,-78,-44,-50, 9,29,5,.31f,.62f},
        {11,-5,6,-8,-39,-68,-64, 17,35,9,.68f,1},
        {17,-4,4,-9,-23,-78,-75, 8,25,6,.69f,1},
        {19,-5,7,-8,-37,-68,-65, 19,36,10,.77f,1},
        {24,-4,5,-9,-29,-75,-73, 15,29,7,.73f,1},
        {27,-5,7,-8,-38,-66,-64, 23,39,11,.79f,1},
        {29,-7,9,-6,-70,-22,-45, 28,49,12,.72f,1},
        {30.6f,-8,10,-7,-79,24,-35, 30,44,10,.61f,1},
        {32,-2,6,-12,0,0,-37, 21,-10,-5,.68f,1},
        {34,5,1,-9,74,-51,-56, 1,-49,-11,.4f,1},
        {36,6,1,-9,86,-54,-81, 3,-48,-9,.33f,1},
        {39,5,2,-8,84,-36,-132, 10,-48,-10,.46f,1},
        {41,-1,6,-12,0,1,-146, 25,12,5,.63f,1},
        {43,-8,10,-6,-95,28,-123, 29,51,12,.56f,1},
        {46,-8,9,-6,-109,11,-48, 18,52,10,.48f,1},
        {47.6f,-7,6,-8,-81,-5,-17, 14,38,7,.43f,1},
        {49,-2,6,-12,0,0,-12, 26,-16,-6,.64f,1},
        {51,6,7,-7,108,6,-24, 22,-56,-10,.54f,1},
        {54,3,8,-8,62,13,-49, 14,-32,-6,.45f,1},
        {58,-6,8,-6,11,3,-88, 20,32,7,.62f,.16f},
        {62,-8,8,-5,-4,0,-90, 23,40,9,.72f,0},
        {64,-7,7,-8,-2,0,-90, 26,32,6,.75f,0},
        {66.7f,-8,8,-5,-5,0,-90, 19,42,9,.74f,0},
        {69,-4,6,-14,0,0,-90, 34,-20,-4,.78f,0},
        {71,-4,6,-14,1,1,-90, 35,-23,-4,.75f,0},
        {74,-6,8,-8,-15,-13,-77, 16,12,3,.45f,.32f},
        {78,-6,4,-7,-60,-48,-61, 9,36,9,.55f,1},
        {82,-6,-2,-8,-56,-82,-87, -8,29,7,.34f,1},
        {84.2f,-4,-3,-10,-18,-88,-91, -5,17,5,.27f,1},
        {86,-2,7,-12,0,9,-82, 35,-9,-5,.69f,1},
        {88,2,11,-9,28,30,-58, 39,-24,-8,.73f,1},
        {91,3,10,-8,37,24,-55, 33,-27,-7,.66f,1},
        {96,-4,6,-8,-30,-44,-43, 8,9,2,.21f,1},
        {99,-8,5,-6,-108,-48,-36, 0,29,4,.11f,.24f},
        {102,-7.25f,7,-5,-165,-53,-44, 2,9,1,0,0}
    };
    // Viewmodel grip positions keep the centre of the screen clear during both holds.
    private static final float[][] GRIP = {
        {0,.30f,-.24f,-.43f},{6,.31f,-.31f,-.48f},{14,.23f,-.36f,-.52f},
        {17,.19f,-.28f,-.61f},{19,.25f,-.36f,-.46f},{25,.22f,-.31f,-.55f},
        {29,.38f,-.36f,-.46f},{31,.36f,-.35f,-.55f},{32,.08f,-.19f,-.72f},
        {34,-.23f,.06f,-.5f},{37,-.24f,.04f,-.43f},{40,-.26f,-.09f,-.56f},
        {41,.04f,-.21f,-.7f},{43,.35f,-.36f,-.44f},{47,.39f,-.19f,-.48f},
        {49,.06f,-.19f,-.72f},{51,-.23f,-.23f,-.47f},{54,-.09f,-.31f,-.48f},
        {59,.32f,-.24f,-.41f},{63,.27f,-.21f,-.43f},{64,.24f,-.19f,-.51f},
        {67,.33f,-.24f,-.35f},{69,.12f,-.13f,-.78f},{71,.13f,-.14f,-.75f},
        {76,.3f,-.3f,-.43f},{82,.24f,.02f,-.45f},{84,.14f,.19f,-.51f},
        {86,.04f,-.21f,-.73f},{88,-.12f,-.37f,-.59f},{92,-.13f,-.34f,-.48f},
        {97,.21f,-.32f,-.51f},{102,.30f,-.235f,-.43f}
    };

    static float weight(float t) { return smooth(t/6)*(1-smooth((t-95)/7)); }
    static float load(float t) { return pulse(t,4,28,32)+pulse(t,54,66,69)+pulse(t,75,84,86); }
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
    static float[] body(float t) {
        float[] v=sample(BODY,t);
        float strain=load(t)*(float)(Math.sin(2.31*t)+.5*Math.sin(3.79*t));
        v[3]+=.14f*strain;
        v[5]+=.85f*strain;
        v[7]+=.55f*strain;
        return v;
    }
    static void view(FpAnim.Pose out,float t) {
        float[] v=body(t),g=sample(GRIP,t);
        float force=load(t);
        out.g.set(g[1],g[2],g[3]+.006f*force*(float)Math.sin(t*2.31));
        // Move the shoulder girdle with the weapon instead of stretching the forearm at full reach.
        float swing=v[8]/56f, reach=cut(t);
        float thrust=pulse(t,66,69,75);
        out.ar.set(.3f+.065f*swing,-.42f+.08f*thrust+.13f*pulse(t,77,84,87),.082f+.09f*swing-.107f*reach-.068f*thrust+.026f*pulse(t,38,41.5f,44));
        out.al.set(-.3f+.065f*swing,-.42f+.07f*pulse(t,77,84,87),.082f-.075f*swing-.085f*reach-.069f*pulse(t,48,51,54)+.07f*pulse(t,77,80,84));
        out.q.rotationZ((float)Math.PI).mul(direction(v[4],v[5],v[6]));
        Vector3f axis=out.q.transform(new Vector3f(0,1,0));
        out.lp.set(-.34f,-.54f,-.26f).lerp(new Vector3f(out.g).fma(-.249f,axis),v[11]);
        out.sq.set(out.q);
        out.la.set(-.65f,-.18f,-.74f).lerp(out.q.transform(new Vector3f(-.9f,.42f,0)),v[11]);
        Vector3f back=out.q.transform(new Vector3f(0,0,-1));
        out.ext[4]=back.x; out.ext[5]=back.y; out.ext[6]=back.z;
        out.ext[0]=out.ext[1]=out.saya=0;
        out.ext[2]=fire(t);
        out.ext[3]=.4f*cut(t);
        out.trail=cut(t);
        out.glow=.39f*force;
        out.cam.set((v[7]-10)*-.095f,v[8]*.051f,-v[9]*.28f);
        out.fov=1-.041f*force;
        for(int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            float accent=(i==1||i==2?.65f:1)*pulse(d,0,.7f,4);
            out.fov+=.087f*pulse(d,-2.6f,-.45f,2.8f)-.026f*accent;
            out.cam.x+=(i==0?3:i==4?-4:-1.6f)*accent;
            out.cam.z+=(i==1?-2:2)*accent;
        }
    }
}
