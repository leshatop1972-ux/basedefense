package com.lesha_top1972.basedefense.client.weapon;

import com.google.gson.Gson;
import com.lesha_top1972.basedefense.client.skill.*;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.studio.QuadStream;
import org.joml.Quaternionf;
import java.nio.file.*;
import java.util.*;
import static com.lesha_top1972.basedefense.skill.TestSequence.*;
import static com.lesha_top1972.basedefense.client.weapon.Export.poseAt;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.DEG;

final class Strength {
    static void export(Path file,double gap,boolean armor,int side,boolean moving,int sub)throws Exception{
        if(!Double.isFinite(gap)||gap<.7||gap>7||Math.abs(side)!=1)throw new IllegalArgumentException("distance or side");
        var score=Score.live(Skill.STRENGTH_TEST);
        var stage=new TigerStage(score,gap,side,moving);
        var frames=new ArrayList<Map<String,Object>>();
        var hits=new ArrayList<Integer>();
        for(int i=0;i<COUNT;i++)hits.add(sub*hit(i));
        try(var quads=new QuadStream(file.resolveSibling("impact.bin"))){
            for(int i=0;i<=LENGTH*sub;i++){
                float t=i/(float)sub;
                var data=new LinkedHashMap<String,Object>();
                stage.frame(t,data,quads);
                quads.flushFrame();
                var sample=CleaverMotion.sampleTest(score,t,armor);
                var rig=sample.rig();
                float[] v=TestMotion.body(t,score);
                float weight=TestMotion.weight(t);
                var step=KatanaMotion.step(v[10],weight,0,v[11],false);
                float roll=Math.max(-.23f,Math.min(.23f,sample.roll()));
                data.put("shade",com.lesha_top1972.basedefense.client.skill.CombatShade.strength(t).channels());
                data.put("body",poseAt(rig.neck(),rig.chest().getNormalizedRotation(new Quaternionf())));
                data.put("head",poseAt(rig.neck(),new Quaternionf().rotateX(sample.pitch()+score.at(Score.Lane.HEAD,t)*DEG)));
                data.put("cleaver",poseAt(rig.grip(),rig.orientation()));
                data.put("drum",CleaverKeys.DRUM);
                data.put("heat",Math.max(TestMotion.load(t),TestMotion.fire(t)));
                data.put("right",StageAccess.arm(rig.chest(),rig.right(),rig.grip(),-1,roll,score.at(Score.Lane.ELBOW,t)));
                data.put("left",StageAccess.arm(rig.chest(),rig.left(),rig.support(),1,-roll*.6f,score.at(Score.Lane.LEFT,t)));
                data.put("legs",new float[]{12+step.drop(),step.angle(),step.roll(),weight});
                data.put("heel",sample.heel());
                frames.add(data);
            }
        }
        try(var w=Files.newBufferedWriter(file)){
            new Gson().toJson(new Export.Take("strength",sub*20,gap,armor,CleaverMotion.SIZE,hits,frames),w);
        }
    }
}
