package com.lesha_top1972.basedefense.skill;

public final class SeveranceSequence {
    private SeveranceSequence() {}
    public static final int FIRST=16, INTERVAL=6, COUNT=5, WINDOW=INTERVAL*COUNT;
    public static final int RETURN=FIRST+1+WINDOW, RELEASE=RETURN+1+WINDOW, LENGTH=RELEASE+7;
    public static final float DAMAGE=3;
    public static final SkillTimeline TIMELINE=new SkillTimeline(LENGTH,
            java.util.stream.IntStream.range(0,COUNT*2)
                    .map(i->(i<COUNT?FIRST:RETURN)+1+i%COUNT*INTERVAL).toArray());
}
