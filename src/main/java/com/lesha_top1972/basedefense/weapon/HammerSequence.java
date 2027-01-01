package com.lesha_top1972.basedefense.weapon;

/** Single clock for authored motion, sound, input buffering and server contacts. */
public final class HammerSequence {
    private HammerSequence(){}
    public static final int WINDOW=34;
    public static final double REACH=3.35;
    public enum Beat {
        DRIVE(7,12,22,5,48,6),
        HOOK(7,12,21,5,42,7),
        WHEEL(11,17,27,6,87,8),
        ANVIL(15,26,36,7,30,12);
        public final int hit,next,length,buffer,halfArc,damage;
        Beat(int hit,int next,int length,int buffer,int halfArc,int damage){
            this.hit=hit;
            this.next=next;
            this.length=length;
            this.buffer=buffer;
            this.halfArc=halfArc;
            this.damage=damage;
        }
        public boolean finisher(){return this==ANVIL;}
        public boolean backswing(){return this==HOOK;}
        public int landing(){return finisher()?hit+2:-1;}
        public int whoosh(){return hit-(this==WHEEL?6:finisher()?5:4);}
        public boolean canBuffer(int age){return age>=next-buffer && age<next;}
    }
    private static final Beat[] ORDER=Beat.values();
    public static boolean valid(int stage){return stage>=0 && stage<ORDER.length;}
    public static Beat beat(int stage){return ORDER[stage];}

    /** Each accepted press accounts for at most one beat. The client never selects a stage. */
    public static final class Clock {
        private int stage=-1,start;
        private boolean queued;
        public int stage(){return stage;}
        public int age(int now){return now-start;}
        public Beat current(){return beat(stage);}
        public boolean expired(int now){
            return stage<0 || age(now)>=Math.max(WINDOW+1,current().length);
        }
        public boolean press(int now){
            if(stage<0 || age(now)>=current().next){
                stage=stage<0 || age(now)>WINDOW?0:(stage+1)%ORDER.length;
                start=now;
                queued=false;
                return true;
            }
            if(current().canBuffer(age(now)))queued=true;
            return false;
        }
        public void queueFallback(){queued=true;}
        public boolean advance(int now){
            return queued && age(now)>=current().next && press(now);
        }
    }
}
