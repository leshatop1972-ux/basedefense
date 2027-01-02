package com.lesha_top1972.basedefense.skill;

/**
 * Real ticks paired with authored ticks. Compress holds independently of cuts.
 * Preserve every tick used by movement, collision, sound and damage.
 */
public final class WeaponTempo {
    private WeaponTempo() {}
    private record Track(int next, int... knots) {
        int length() { return knots[knots.length-2]; }
        float sample(float t) {
            if (t <= 0) return 0;
            for (int i=2; i<knots.length; i+=2) {
                if (t <= knots[i]) {
                    float f=(t-knots[i-2])/(knots[i]-knots[i-2]);
                    return knots[i-1]+(knots[i+1]-knots[i-1])*f;
                }
            }
            return knots[knots.length-1];
        }
    }

    // Keep both 30-tick cut windows. Link on the first settling step.
    private static final Track CUT = new Track(80, 0,0, 85,85);
    // Separate crossing, overhead lift, scabbard lock and afterglow.
    private static final Track RIFT = new Track(65, 0,0, 11,17, 18,24, 31,45, 43,64, 53,74, 65,99, 70,104);
    // Preserve the pivot and both approaches. Take time from the high guard and rebound.
    private static final Track STORM = new Track(83, 0,0, 8,13, 27,32, 40,55, 64,79, 70,91, 79,100, 88,120);
    // Three retreats, the brace, and all five lunges retain their original step sizes.
    private static final Track TEST = new Track(129, 0,0, 10,30, 65,85, 72,98, 94,120,
            101,134, 124,157, 135,177);

    private static Track track(Skill skill) {
        return switch (skill) {
            case SEVERANCE -> CUT;
            case SPACE_RIFT -> RIFT;
            case STORM_WING -> STORM;
            case STRENGTH_TEST -> TEST;
            default -> null;
        };
    }
    public static int duration(Skill skill) {
        var track=track(skill);
        return track==null ? skill.duration : track.length();
    }
    public static float score(Skill skill,float age) {
        var track=track(skill);
        return track==null ? age : track.sample(age);
    }
    public static int next(Skill skill) {
        if(skill==Skill.BLOOD_FEAST)return CrimsonScore.FEAST.hit(6)+10;
        var track=track(skill);
        return track==null ? Integer.MAX_VALUE : track.next;
    }
    // Keep the original line through the last hit. Only then pivot back
    // through the visible flank. A small target sidestep cannot flip the turn.
    public static float returnYaw(boolean rift,float score,float line,float previous,float target,int side) {
        float start=rift?79:72;
        if(score<=start)return line;
        float delta=(float)Math.IEEEremainder(target-previous,360);
        if(Math.abs(delta)>155 && Math.abs(Math.IEEEremainder(previous-line,360))<1)
            delta=Math.copySign(Math.abs(delta),rift?side:-side);
        float limit=rift?26:32;
        return previous+Math.max(-limit,Math.min(limit,delta));
    }

    public static boolean accepts(Skill skill,int age) {
        return age>=next(skill)-5 && age<duration(skill);
    }
}
