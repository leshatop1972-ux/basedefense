package com.lesha_top1972.basedefense.skill;

/** One clock for the server, IK, camera, studio markers and card. */
public enum HandCombo {
    BREAK(10,2,new SkillTimeline(33,9,22)),
    ECHO(8,1,new SkillTimeline(78,8,18,31,64)),
    TIDE(12,0,new SkillTimeline(42,11,29));

    public final int damage,tremor;
    public final SkillTimeline clock;
    HandCombo(int damage,int tremor,SkillTimeline clock){
        this.damage=damage;
        this.tremor=tremor;
        this.clock=clock;
    }
    public boolean provoke(int i){return this==ECHO && i==3;}
    public int vulnerability(int i){return this==TIDE && i==1?2:0;}
    public boolean right(int i){return (i&1)==1;}
    // Distance from player centre to the near face. Keep a slight overlap
    // at full reach, including the shorter hook and rising punch.
    public double gap(int i){
        return switch(this){
            case BREAK -> i==0?.98:1.02;
            case ECHO -> i==1?.89:i==3?1.08:1;
            case TIDE -> i==0?.95:.88;
        };
    }
    // Signed movement per server tick, before collision sweep. Wind up even
    // at point blank, then spend most of the gap on the two drive frames.
    public double stride(int i,int left,double distance){
        double remaining=distance-gap(i);
        if(provoke(i) && left>=13 && left<=18)
            return Math.min(0,Math.max(-.27,distance-2.57));
        if(left>=5 && left<=7 && !provoke(i)){
            double load=vulnerability(i)>0?.82:right(i)?.69:.48;
            return Math.min(0,Math.max(-load*(left==7?.25:left==6?.5:.25),remaining-load));
        }
        if(left<1 || left>4)return 0;
        double share=switch(left){case 4 -> .055;case 3 -> .36;case 2 -> .88;default -> 1;};
        double cap=i==0?1.55:provoke(i)?1.23:.98;
        return Math.max(-.09,Math.min(cap,remaining*share));
    }
    public double height(int i){
        return switch(this){
            case BREAK -> i==0?1.32:1.12;
            case ECHO -> i==0?1:i==1?1.38:i==2?1.26:1.19;
            case TIDE -> i==0?1.34:1.22;
        };
    }
}
