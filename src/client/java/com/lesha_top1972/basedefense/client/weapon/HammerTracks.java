package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;


/**
 * Hammer keys in player model pixels. Each row contains:
 * time, planted pivot, chest twist / pitch / bank,
 * grip centre in chest space XYZ, shaft skew / elevation / face roll,
 * hand separation, distance from butt to rear hand,
 * stance, heel, root lift (blocks), hip travel Z, gaze lead, elbow flare.
 * The hands share one rigid shaft; they slide on it independently of its orientation.
 */
final class HammerTracks {
    private HammerTracks(){}
    static final int PIVOT=1,TWIST=2,PITCH=3,BANK=4,X=5,Y=6,Z=7,SKEW=8,ELEVATION=9,ROLL=10,
            SPAN=11,REAR=12,STANCE=13,HEEL=14,LIFT=15,HIP=16,LOOK=17,ELBOW=18;

    static final float[] READY={0,0,-17,5,-3, .6f,6,-6.1f, 5,25,-20, 10,7, .3f,0,0,0,0,.08f};
    private static float[] rest(float t){var v=READY.clone();v[0]=t;return v;}

    // The head starts over the right shoulder. Plant first; the outside hand tightens
    // before the hips unwind. Let the far shoulder keep travelling after the blow.
    private static final float[][] DRIVE={
        READY,
        {1.45f,4,4,10,-6, .2f,6.8f,-6.3f, 2,13,-17, 10.7f,8.5f, .49f,0,0,.3f,1,.14f},
        {3.1f,13,35,5,-10, -1,4,-6.7f, -5,27,-26, 10.3f,9, .74f,.32f,0,1,-6,.25f},
        {4.35f,15,51,-3,-11, -.7f,2.4f,-7, -6,38,-36, 8.7f,9.5f, .89f,.52f,0,1.15f,-13,.36f},
        {5.1f,11,48,3,-9, -.4f,2.5f,-7, -9,39,-37, 8.5f,8.2f, .99f,.85f,0,.8f,-17,.34f},
        {5.95f,1,22,11,-5, -1,3,-7.1f, -8,32,-35, 9,5.7f, 1.07f,1.2f,0,-.2f,-16,.22f},
        {6.57f,-12,-12,15,-2, -2,3.6f,-6.9f, -4,21,-29, 8.6f,3.7f, 1.13f,1.3f,0,-1,-8,.14f},
        {7,-23,-39,17,0, -2.7f,4,-6.15f, 0,10,-25, 8,3.1f, 1.18f,1.25f,0,-1.45f,5,.07f},
        {7.95f,-37,-64,21,5, -2.4f,5.4f,-6.4f, 6,2,-22, 7.7f,3.25f, 1.27f,1.05f,0,-1.6f,19,.08f},
        {9.6f,-49,-73,24,8, -.7f,6.2f,-6.7f, 9,-3,-21, 8.8f,4.3f, 1.16f,.48f,0,-1.2f,32,.17f},
        {12,-40,-61,19,6, 1,6.3f,-6.3f, 6,-5,-12, 10,6.1f, .93f,.16f,0,-.7f,25,.24f},
        {14,-26,-50,16,4, .7f,6,-6.5f, 3,1,-7, 10.4f,7, .8f,0,0,-.4f,17,.1f},
        {17.2f,-7,-25,8,0, -.6f,5,-6.4f, 2,21,-15, 10,7.8f, .55f,0,0,.1f,3,.05f},
        {19.5f,1,-14,4,-4, .3f,5.6f,-6.2f, 5,28,-20, 10,7.4f, .36f,0,0,.08f,0,.07f},
        rest(22)
    };

    // Lift with the rear peen, beginning low on the opposite side. The rear leg
    // drives the torso upright before the upper hand brakes the climbing head.
    private static final float[][] HOOK={
        READY,
        {1.95f,-41,-64,17,7, 1,6.7f,-6.2f, 7,-6,-24, 10,6.6f, .92f,.16f,0,-.5f,21,.24f},
        {3.55f,-52,-69,24,10, .4f,7,-6.2f, 10,-6,-40, 9.7f,6.3f, 1.15f,.2f,0,.2f,29,.31f},
        {4.7f,-57,-68,26,9, -.8f,6.6f,-6.1f, 8,-6,-53, 9.1f,6, 1.27f,.37f,0,.55f,38,.38f},
        {5.55f,-51,-66,23,6, -1,6.2f,-6.4f, 8,-6,-55, 8.5f,4.5f, 1.21f,.52f,0,.2f,36,.29f},
        {6.32f,-41,-59,17,3, -1.7f,5.6f,-6.6f, 6,-5,-42, 7.8f,3.6f, 1.12f,.89f,0,-.65f,30,.19f},
        {7,-29,-53,10,0, -2.4f,5.1f,-6.7f, 3,3,-34, 7.5f,3.1f, .89f,1.27f,0,-1.17f,16,.07f},
        {7.86f,-6,-25,-1,-5, -2,2,-7.1f, -2,29,-39, 7.3f,3.1f, .61f,1.61f,.06f,-.96f,4,.14f},
        {9.35f,20,8,-11,-10, -1,1,-7.25f, -5,55,-45, 6.6f,4.5f, .45f,1.9f,.09f,-.17f,-10,.28f},
        {10.65f,27,24,-9,-8, -.55f,1.6f,-7.2f, -6,54,-30, 7,6.3f, .54f,1.41f,.025f,.5f,-17,.31f},
        {12,24,25,-3,-6, 0,2.7f,-7, -4,47,-21, 8.2f,7.5f, .66f,.71f,0,.7f,-14,.23f},
        {14.85f,12,8,5,-2, -.4f,4.7f,-6.5f, 0,31,-19, 9.4f,8.2f, .65f,.24f,0,.25f,-7,.16f},
        {18,1,-12,7,-3, .2f,6.5f,-6.1f, 4,20,-21, 10.5f,7.5f, .4f,0,0,0,0,.11f},
        rest(21)
    };

    // A short grip carries mass through the blind half of the pivot. Let the lever
    // out only as the front foot lands. The eyes pick up the target before the head.
    private static final float[][] WHEEL={
        READY,
        {2,23,31,1,-7, -.3f,3.5f,-6.8f, -6,41,-20, 9,8.7f, .72f,.57f,0,.53f,-16,.3f},
        {3.7f,30,39,14,-9, -.2f,5.5f,-6.4f, -9,17,-8, 10.6f,10, 1.07f,.31f,0,.9f,-31,.32f},
        {4.9f,19,34,19,-6, 1,5.2f,-6, -11,5,1, 10.2f,11.1f, 1.13f,.62f,0,.6f,-39,.3f},
        {6.3f,-30,9,15,-5, 1.7f,4.4f,-6.2f, -8,3,4, 9.3f,11.3f, .73f,1.13f,.14f,-.15f,-36,.24f},
        {7.7f,-121,17,10,6, 1.4f,4,-6.4f, -7,8,8, 9.7f,10.2f, .38f,1.83f,.34f,0,-41,.25f},
        {8.7f,-204,31,13,9, .4f,3.8f,-6.6f, -5,11,7, 10,8.6f, .46f,1.53f,.32f,.1f,-49,.22f},
        {9.6f,-282,24,16,7, -.9f,3.7f,-6.8f, -7,10,4, 9.8f,6.6f, .7f,1.29f,.16f,-.4f,-48,.18f},
        {10.3f,-335,-4,13,5, -1.6f,3.9f,-6.8f, -6,9,1, 8.5f,4.1f, .93f,1.25f,.04f,-.9f,-24,.11f},
        {11,-380,-42,14,0, -2.8f,4,-6.2f, -1,8,-2, 7.6f,2.8f, 1.19f,1.22f,0,-1.45f,10,.04f},
        {12.04f,-405,-68,17,-6, -2.1f,4.7f,-6.5f, 6,7,-6, 7.8f,3.5f, 1.22f,1.31f,0,-1.46f,25,.1f},
        {13.8f,-426,-73,20,-7, 0,5.5f,-6.5f, 10,4,-8, 9.1f,5, 1.05f,.82f,0,-1.07f,33,.19f},
        {15.55f,-425,-63,16,-3, .7f,6.3f,-6.2f, 7,0,-11, 9.7f,6.4f, .95f,.51f,0,-.68f,35,.27f},
        {17,-411,-54,15,3, 1,6.6f,-6.4f, 5,-3,-16, 10,7.3f, .9f,.21f,0,-.4f,27,.29f},
        {20,-389,-37,10,6, .9f,6.3f,-6.4f, 7,6,-19, 10.2f,7.6f, .73f,.16f,0,-.1f,14,.22f},
        {23.4f,-364,-15,4,-1, .3f,5.3f,-6.2f, 5,27,-22, 10,7.3f, .41f,0,0,.1f,1,.09f},
        {27,-360,-17,5,-3, .6f,6,-6.1f, 5,25,-20, 10,7, .3f,0,0,0,0,.08f}
    };

    // The finishing lift: brace, gather close, leap, suspend, let the head fall,
    // absorb through the knees, rebound once and lever the head back to guard.
    private static final float[][] ANVIL={
        READY,
        {2.2f,-46,-51,15,5, 1,6.8f,-6.5f, 5,-2,-28, 10.3f,8.2f, .91f,0,0,-.4f,29,.28f},
        {4.25f,-27,-43,23,8, .5f,6.9f,-6.4f, 3,2,-52, 10.4f,9.8f, 1.15f,0,0,.1f,24,.32f},
        {5.85f,-16,-33,27,6, -.6f,6.6f,-6.3f, -1,7,-69, 10.2f,10, 1.27f,.32f,0,.95f,14,.34f},
        {7.2f,-11,-37,17,2, -.7f,4.7f,-6.4f, 1,31,-73, 8.9f,9.7f, 1.01f,1.1f,.08f,.64f,6,.31f},
        {8.6f,-6,-42,3,-4, -.4f,2.8f,-7.2f, 12,54,-79, 7.4f,8.4f, .62f,1.33f,.44f,.15f,1,.27f},
        {10.25f,-7,-48,-4,-6, -.35f,1.85f,-7.4f, 16,63,-84, 7.1f,7, .37f,1.6f,.83f,0,-9,.29f},
        {11.75f,-10,-49,-6,-4, -.45f,1.43f,-7.65f, 18,68,-87, 6.8f,6.5f, .31f,1.71f,.91f,-.05f,-15,.36f},
        {12.85f,-14,-50,-3,-3, -.4f,1.52f,-7.6f, 19,69,-88, 6.95f,6.2f, .4f,1.6f,.79f,-.24f,-12,.33f},
        {13.65f,-17,-50,5,-3, -.6f,2,-7.13f, 17,66,-89, 7.1f,5.7f, .55f,1.35f,.59f,-.6f,-4,.29f},
        {14.35f,-21,-50,16,-2, -1.2f,2.6f,-6.5f, 13,46,-90, 7.1f,4.5f, .83f,1.21f,.3f,-1.15f,16,.2f},
        {15,-24,-49,27,0, -2.7f,4,-6, 1,14,-90, 7.9f,2.8f, 1.21f,1.1f,0,-1.7f,18,.08f},
        {15.68f,-25,-48,32,2, -3,5.5f,-5.7f, 0,-4,-90, 7.6f,2.7f, 1.32f,.72f,0,-1.97f,18,.05f},
        {16.6f,-25,-48,34,2, -2.35f,5.8f,-5.9f, 0,-4,-90, 8.1f,3, 1.34f,.37f,0,-1.89f,17,.12f},
        {17.65f,-24,-49,27,1, -1.64f,4.9f,-6.3f, -1,3,-87, 8.7f,3.75f, 1.22f,.31f,0,-1.62f,16,.23f},
        {19.4f,-24,-49,30,1, -1.12f,5.6f,-6.3f, 0,-3,-87, 9.6f,4.3f, 1.24f,.14f,0,-1.48f,17,.29f},
        {21.9f,-23,-47,26,3, .1f,6.5f,-6.4f, 1,-3,-79, 10.7f,6.25f, 1.18f,.07f,0,-.92f,18,.32f},
        {24.4f,-20,-39,21,5, .7f,6.6f,-6.4f, 2,3,-58, 10.9f,8.4f, .91f,0,0,-.42f,16,.28f},
        {26,-14,-30,16,3, .7f,6.25f,-6.4f, 4,8,-41, 10.8f,8.6f, .81f,0,0,.13f,13,.24f},
        {29,-6,-18,9,-2, -.3f,4.7f,-6.7f, 5,26,-24, 10.4f,8.3f, .63f,.12f,0,.51f,6,.15f},
        {32.4f,1,-12,3,-5, -.2f,5,-6.4f, 5,33,-17, 10,7.5f, .41f,.08f,0,.24f,0,.12f},
        rest(36)
    };
    private static final float[][][] ALL={DRIVE,HOOK,WHEEL,ANVIL};

    static float[] keys(int stage,float t,float[] entry){
        if(stage<0)return READY.clone();
        var clip=ALL[stage];

        // Substitute the previous *actual* release as the first knot. Blending the
        // whole clip from idle would momentarily reel the head back between blows.
        // Keep the original neighbouring knots for the continuous tangent at 2.
        var v=entry==null || t>=clip[2][0]?sample(clip,t):
                sample(new float[][]{entry,clip[1],clip[2],clip[3]},t);
        // Secondary arcs have their own peaks. All settle before the next legal
        // handoff so that carrying the last pose never applies an accent twice.
        switch(stage){
            case 0 -> {
                float load=pulse(t,0,2.3f,4.3f),coil=pulse(t,1.7f,4.65f,7);
                float drag=pulse(t,7,9,12);
                v[PITCH]+=10*load-7*coil+6*drag;
                v[PIVOT]+=27*coil-21*drag;
                v[LOOK]-=19*coil-14*drag;
                v[BANK]-=8*coil-7*drag;
                v[STANCE]+=.28f*load;
                v[ELEVATION]+=13*coil;
                v[HIP]+=1.2f*load;
            }
            case 1 -> {
                float dip=pulse(t,0,4.2f,7),snap=pulse(t,7,9.1f,12);
                v[PIVOT]+=-23*dip+31*snap;
                v[LOOK]+=15*dip-17*snap;
                v[BANK]+=10*dip-8*snap;
                v[PITCH]+=6*dip-6*snap;
                v[HEEL]+=.65f*dip;
                v[LIFT]+=.32f*snap;
                v[ROLL]-=21*dip;
                v[ELEVATION]+=9*snap;
            }
            case 2 -> {
                float crouch=pulse(t,0,4.6f,6.7f),fly=pulse(t,5.7f,8.1f,11);
                float skid=pulse(t,11,13.5f,17);
                v[PIVOT]+=19*crouch-26*skid;
                v[TWIST]+=14*crouch-12*fly;
                v[PITCH]+=9*crouch-7*fly+5*skid;
                v[BANK]+=13*fly-6*skid;
                v[LIFT]+=.26f*fly;
                v[HEEL]+=.44f*fly;
                v[HIP]+=1.2f*crouch;
            }
            case 3 -> {
                float wind=pulse(t,0,5.9f,10),hang=pulse(t,7,11.6f,15);
                float bury=pulse(t,15,17.3f,21),lever=pulse(t,18,22,26);
                v[PIVOT]+=-29*wind+23*hang-11*lever;
                v[LOOK]+=18*wind-15*hang;
                v[LIFT]+=.43f*hang;
                v[HEEL]+=.68f*hang;
                v[PITCH]+=7*wind-8*hang+7*bury-5*lever;
                v[BANK]+=8*wind-8*hang+9*lever;
                v[ROLL]+=18*wind-12*lever;
                v[HIP]+=1.32f*wind-.7f*bury;
            }
        }
        return v;
    }
    static float[] handoff(float[] pose){
        float[] next=pose.clone();
        next[0]=0;
        next[PIVOT]=(float)Math.IEEEremainder(next[PIVOT],360);
        return next;
    }
}
