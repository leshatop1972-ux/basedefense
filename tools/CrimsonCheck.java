package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.client.weapon.BloodBladesMotion;
import com.lesha_top1972.basedefense.effect.BleedClock;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.weapon.BloodBladesSequence;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.skill.CrimsonScore.*;

public final class CrimsonCheck {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        for(int t=0;t<110;t++)check(com.lesha_top1972.basedefense.skill.WeaponTempo.accepts(Skill.BLOOD_FEAST,t)==(t>=93 && t<106),"follow");
        check(Skill.BLOOD_SQUALL.spiritOnUse==-15 && Skill.BLOOD_FEAST.spiritOnUse==-10,"cost");
        check(BleedClock.extend(137,3)==737,"partial unit");
        for(int i=0;i<4;i++){
            check(BleedClock.damage(i)==i+1,"damage");
            for(int t=1;t<=4800;t++)check(BleedClock.label(BleedClock.badge(t,i)).equals((1+(t-1)/200)+"·"+(i+1)),"badge");
        }
        for(int n=1;n<=12;n++){
            int[] count=new int[n];
            for(int i=0;i<COUNT;i++)count[recipient(i,n)]++;
            for(int i=0;i<n;i++)check(count[i]==COUNT/n+(i<COUNT%n?1:0),"distribution");
        }
        for(int i=0;i<COUNT;i++){
            var from=crown(Vec3d.ZERO,i);
            check(form(i)+5<RELEASE && Math.abs(from.horizontalLength()-1.96)<.001,"crown");
            for(int z=1;z<=28;z++){
                var to=new Vec3d(0,1,z);
                int n=flight(from.distanceTo(to));
                check(n<=RECOVERY-RELEASE+2 && path(from,to,1).distanceTo(to)<1e-5,"flight");
            }
        }
        var cursor=FEAST.start();
        int damage=0,units=0,raises=0;
        for(int t=0;t<=FEAST.duration();t++){
            int i=cursor.poll(t);
            if(i<0)continue;
            check(index(t)==i && t==FEAST.hit(i) && cursor.poll(t)<0,"cut");
            damage+=DAMAGE;units+=units(i);raises+=raises(i)?1:0;
            check(units(i)==(i%2==0?3:0) && raises(i)==(i==3||i==5),"bleed order");
            var r=BloodBladesMotion.blocking(t,false);
            Vector3f end=BloodBladesSequence.beat(cut(i)).right()?r.endR():r.endL();
            end.rotateY(-(float)Math.toRadians(r.turn()));
            check(Math.abs(end.x)<3.1f && end.z< -30 && end.y<11,"edge alignment "+i);
        }
        check(damage==42 && units==12 && raises==2 && COUNT*DAMAGE==48,"totals");
        for(var skill:new Skill[]{Skill.BLOOD_SQUALL,Skill.BLOOD_FEAST}){
            var score=new Score(skill);
            for(float t=0;t<=skill.duration;t+=.25f){
                for(boolean armor:new boolean[]{false,true})
                    check(Rehearsal.silhouette(score,t).size()>60 && !new Rehearsal(score,t,480,270,70,7,5,true,armor,false,true).faces.isEmpty(),"stage");
            }
        }
        System.out.println("Crimson poses, casts, distribution and bleed clock OK");
    }
}
