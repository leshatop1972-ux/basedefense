package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.SkillTimeline;
import com.lesha_top1972.basedefense.skill.TestSequence;
import java.util.*;

/** Sparse local offsets. Durations and damage are always owned by the server. */
public final class Score {
    public enum Lane {
        LEAN("Корпус",28), TURN("Поворот",40), BANK("Крен",20), STANCE("Присед",.42f),
        X("Кисть X",5), Y("Кисть Y",5), Z("Кисть Z",5), ELBOW("Локоть П",.75f),
        LEFT("Локоть Л",.75f), OFFX("Левая X",4), OFFY("Левая Y",4), OFFZ("Левая Z",4),
        YAW("Оружие X",48), PITCH("Оружие Y",46), EDGE("Кромка",48),
        STEP("Выпад",2), HEEL("Стопа",1.4f), HEAD("Голова",24),
        ORBIT("Ракурс",65), TILT("Наклон",24), ZOOM("Дистанция",2.7f), SHAKE("Импульс",1),
        SCALE("Размер FX",.72f), FLARE("Яркость",.95f), HUE("Цвет",180), TRAIL("След",.8f),
        LAG("Стоп-кадр",.12f), VOLUME("Звук пробы",1), RUN("Путь пробы",1.5f);
        final String label;
        final float limit;
        Lane(String label,float limit) { this.label=label;this.limit=limit; }
    }
    private static final EnumMap<Skill,Score> LIVE=new EnumMap<>(Skill.class);
    public final Skill skill;
    final int length;
    final int[] hits;
    final EnumMap<Lane,TreeMap<Integer,Float>> keys=new EnumMap<>(Lane.class);
    static { for (Skill skill:Skill.values()) LIVE.put(skill,new Score(skill)); }
    public static Score live(Skill s) { return LIVE.get(s); }
    void apply() { LIVE.put(skill,copy()); }
    Score(Skill s) {
        skill=s;
        length=s==Skill.BLOCK_TREMOR?SkillTimeline.COUNTER.duration():s.duration;
        hits=s==Skill.BLOOD_SQUALL?new int[]{com.lesha_top1972.basedefense.skill.CrimsonScore.RELEASE}
                :s==Skill.BLOOD_FEAST?java.util.stream.IntStream.range(0,7).map(com.lesha_top1972.basedefense.skill.CrimsonScore.FEAST::hit).toArray()
                :s.hands!=null?java.util.stream.IntStream.range(0,s.hands.clock.count()).map(s.hands.clock::hit).toArray()
                :s==Skill.STRENGTH_TEST?java.util.stream.IntStream.range(0,TestSequence.COUNT).map(TestSequence::hit).toArray()
                :s==Skill.BLOCK_TREMOR?new int[]{SkillTimeline.COUNTER.hit(0)}:new int[0];
        for(Lane l:Lane.values()) keys.put(l,new TreeMap<>());
    }
    Score copy() {
        Score out=new Score(skill);
        keys.forEach((l,k)->out.keys.get(l).putAll(k));
        return out;
    }

    void put(Lane lane,int sub,float value) {
        if (sub<0 || sub>length*10 || !Float.isFinite(value)) throw new IllegalArgumentException();
        keys.get(lane).put(sub,Math.max(-lane.limit,Math.min(lane.limit,value)));
    }
    public float at(Lane lane,float t) {
        var curve=keys.get(lane);
        if(curve.isEmpty() || t<0 || t>length) return 0;
        float sub=t*10;
        var a=curve.floorEntry((int)Math.floor(sub));
        var b=curve.ceilingEntry((int)Math.ceil(sub));
        int start=a==null?0:a.getKey(),end=b==null?length*10:b.getKey();
        float left=a==null?0:a.getValue(),right=b==null?0:b.getValue();
        if (start==end) return a==null?right:left;
        float u=(sub-start)/(end-start);
        return left+(right-left)*u*u*(3-2*u);
    }
    public void body(float[] v,float t) {
        v[1]+=at(Lane.X,t); v[2]+=at(Lane.Y,t); v[3]+=at(Lane.Z,t);
        v[4]+=at(Lane.YAW,t); v[5]+=at(Lane.PITCH,t); v[6]+=at(Lane.EDGE,t);
        v[7]+=at(Lane.LEAN,t); v[8]+=at(Lane.TURN,t); v[9]+=at(Lane.BANK,t);
        v[10]=Math.max(0,Math.min(1.42f,v[10]+at(Lane.STANCE,t)));
    }
    String encode() {
        StringBuilder b=new StringBuilder("BD1 "+skill.id);
        keys.forEach((l,k)->k.forEach((tick,v)->b.append('\n').append(l).append(' ').append(tick).append(' ').append(v)));
        return b.toString();
    }
    static Score decode(Skill skill,String raw) {
        if(raw.length()>131072) throw new IllegalArgumentException();
        String[] lines=raw.strip().split("\\R");
        if(!lines[0].equals("BD1 "+skill.id)) throw new IllegalArgumentException();
        Score s=new Score(skill);
        for(int i=1;i<lines.length;i++) {
            var line=lines[i].split(" ");
            if(line.length!=3) throw new IllegalArgumentException();
            Lane lane=Lane.valueOf(line[0]);
            float v=Float.parseFloat(line[2]);
            if(Math.abs(v)>lane.limit) throw new IllegalArgumentException();
            s.put(lane,Integer.parseInt(line[1]),v);
        }
        return s;
    }
}
