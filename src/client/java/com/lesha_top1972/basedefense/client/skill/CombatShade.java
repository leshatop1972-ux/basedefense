package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.TestSequence;
import static com.lesha_top1972.basedefense.client.skill.TigerCamera.ease;

/** ARGB at the rim, transparent inner stop and full-frame tint, in draw order. */
public record CombatShade(int divisor,int rim,int inner,int tint) {
    private static final int[] RUSH={17,48,72}, HEAVY={0,3,4};
    public static CombatShade storm(float t,float strength){
        float hold=ease(t/15)-ease((t-96)/18);
        float focus=ease((t-78)/15)-ease((t-94)/5);
        float hit=0;
        for(int i=0;i<3;i++){
            float d=t-com.lesha_top1972.basedefense.skill.SkillTimeline.STORM.hit(i);
            hit+=(.62f+.19f*i)*(ease((d+4)/4)-ease(d/5));
        }
        return new CombatShade(3,((int)((78*hold+82*focus+49*hit)*strength)<<24)|0x071335,
                0x000a2242,((int)((27*hit+13*focus)*strength)<<24)|0x071941);
    }
    public static CombatShade ring(float t){
        float weight=0;
        for(int i=0;i<3;i++){
            float d=t-com.lesha_top1972.basedefense.skill.SkillTimeline.RING.hit(i);
            weight+=(.65f+.17f*i)*(ease((d+10)/9)-ease((d-.5f)/5));
        }
        return new CombatShade(3,((int)(weight*143)<<24)|0x100836,0x000f113b,((int)(weight*19)<<24)|0x10072a);
    }
    public static CombatShade rift(float t,float strength){
        float draw=ease(t/18)-ease((t-22)/10)+ease((t-32)/31)-ease((t-78)/20);
        float split=.6f*(ease((t-19)/3)-ease((t-22)/7))+ease((t-65)/3)-ease((t-68)/3);
        return new CombatShade(3,((int)((149*draw+89*split)*strength)<<24)|0x060b2a,
                0x00061538,((int)((26*draw+21*split)*strength)<<24)|0x03062a);
    }
    public static CombatShade severance(float age,float strength){
        float draw=ease(age/15)-ease((age-16)/5);
        float rush=0;
        for(int hit:RUSH){
            float d=age-hit;
            rush+=ease((d+3)/3)-ease(d/5);
        }
        float hold=ease(age/12)-ease((age-73)/8);
        int edge=((int)((58*hold+84*rush+48*draw)*strength)<<24)|0x1e0906;
        return new CombatShade(3,edge,0x00230902,((int)(47*rush*strength)<<24)|0x210904);
    }

    public static CombatShade strength(float age){
        for(int i:HEAVY){
            float d=age-TestSequence.hit(i);
            if(d<0 || d>=2.6f)continue;
            float k=(1-d/2.6f)*(i==4?1:.62f);
            return new CombatShade(4,((int)(153*k)<<24)|0x340207,0x00110000,((int)(45*k)<<24)|0x240614);
        }
        return new CombatShade(4,0x340207,0x00110000,0x240614);
    }

    public int[] channels(){
        return new int[]{divisor,rim>>>24,rim&0xffffff,inner,tint>>>24,tint&0xffffff};
    }
}
