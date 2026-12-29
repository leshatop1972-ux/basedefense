package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import com.lesha_top1972.basedefense.skill.SeveranceSequence;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.TestSequence;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Headless centreline tests in model coordinates. Does not approximate custom armour meshes. */
public final class SeveranceCheck {
    private static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
    }

    private static Rig inspect(float[] v,float armor,float opening,float age) {
        var r=solve(v,12,0,v[7]*DEG,v[8]*DEG,v[9]*DEG,v[10],armor,0,opening);
        if(age>=0){
            r=RiftMotion.raise(r,age);
            if(age>=22 && age<=60)check(r.left().distance(r.handL())<9.9f,"left grip");
            if(age>=32 && age<=52)check(r.handL().y<r.neck().y-9 && r.handR().y<r.neck().y-9,"height");
            if(age>=33 && age<46)check(r.sword().distance(r.saya())>.0001,"early");
            if(age>=46)check(r.sword().distance(r.saya())<.001,"seat");
        }
        check(r.sword().isFinite() && r.handL().isFinite() && r.handR().isFinite(),"invalid pose");
        check(Math.abs(r.rotation().lengthSquared()-1)<.001,"orientation");
        if (v[11]==1 && opening==0) {
            check(r.sword().distance(r.saya())<.001 && Math.abs(r.rotation().dot(r.sheath()))>.9999f,"seating");
        }
        if (v[12]==1) check(r.right().distance(r.handR())<9.9f,"right grip");
        if (v[13]==1) check(r.left().distance(r.handL())<9.9f,"left grip");
        for(int part=0;part<2;part++) {
            var origin=part==0?r.sword():r.saya();
            var rotation=part==0?r.rotation():r.sheath();
            for(float u=3;u<=19;u+=.5f) {
                var b=rotation.transform(new Vector3f(0,u,0)).add(origin).sub(r.neck());
                check(b.y>=0 || b.y< -9 || Math.abs(b.x)>4.5f || Math.abs(b.z)>4.5f,"helmet");
                r.torso().transformTranspose(b);
                check(b.y<=0 || b.y>=12 || Math.abs(b.x)>5 || Math.abs(b.z)>3,"chest");
            }
        }
        return r;
    }

    public static void main(String[] args) {
        var timeline=com.lesha_top1972.basedefense.skill.SeveranceSequence.TIMELINE;
        check(timeline.count()==10 && timeline.duration()==85,"length");
        for(int i=0;i<10;i++) check(timeline.hit(i)==(i<5?17:48)+6*(i%5),"hit");
        int passes=0;
        Vec3d actor=Vec3d.ZERO, axis=new Vec3d(1,0,0);
        for(int tick=0;tick<timeline.duration();tick++) {
            if (!SeveranceSequence.crosses(tick)) continue;
            check(tick==timeline.hit(passes*5),"pass and first cut out of sync");
            Vec3d foe=passes==0?new Vec3d(2,0,0):new Vec3d(2,0,.35);
            var pass=SeveranceSequence.plan(actor,foe,.8,axis);
            check(pass!=null && pass.step().length()<=SeveranceSequence.MAX_PASS,"invalid stride");
            Vec3d end=actor.add(pass.step());
            check(foe.subtract(actor).dotProduct(foe.subtract(end))<0,"did not cross");
            actor=end;
            axis=pass.axis().negate();
            passes++;
        }
        check(passes==2,"partial or repeated pass");
        check(SeveranceSequence.plan(actor,actor,.8,axis).axis().dotProduct(axis)>.99,"overlap");
        check(SeveranceSequence.plan(actor,actor.add(7.1,0,0),.8,axis)==null,"range");
        check(SeveranceSequence.plan(actor,actor.add(6,0,0),1.2,axis).step().length()>8,"long pass");
        var cursor=timeline.start();
        int count=0;
        for(int tick=0;tick<=85;tick+=5) {
            int hit;
            while((hit=cursor.poll(tick))>=0) check(hit==count++,"duplicate or missing hit");
        }
        check(count==10 && count*com.lesha_top1972.basedefense.skill.SeveranceSequence.DAMAGE==30,"damage");
        var skill=Skill.SEVERANCE;
        check(skill.holdsStance() && Skill.STRENGTH_TEST.holdsStance(),"series interrupted by hit");
        check(!Skill.BLOCK.holdsStance() && !Skill.BLOCK_TREMOR.holdsStance(),"defensive skills changed");
        for(int tick=0;tick<skill.duration;tick++) {
            Vec3d impulse=new Vec3d(Math.cos(tick),.4,Math.sin(tick));
            Vec3d motion=skill.holdsStance()?TestSequence.grounded(impulse):impulse;
            check(motion.equals(Vec3d.ZERO),"knockback at tick "+tick);
        }
        check(TestSequence.grounded(new Vec3d(.2,-.08,.4)).equals(new Vec3d(0,-.08,0)),"gravity");
        check(skill.cooldownTicks(false)==500 && skill.spiritOnUse==5 && skill.duration==timeline.duration(),"skill");
        for(float armor:new float[]{0,.62f}) for(int i=0;i<=8500;i++) {
            float t=i*.01f;
            try { inspect(SeveranceMotion.pose(t),armor,SeveranceMotion.opening(t),-1); }
            catch(AssertionError e){throw new AssertionError("tick "+t+" armor "+armor,e);}
        }
        var rift=SeveranceSequence.RIFT;
        var single=rift.start();
        check(rift.count()==1 && rift.hit(0)==68 && SeveranceSequence.RIFT_PASS==22 && rift.duration()==104 && SeveranceSequence.RIFT_DAMAGE==30,"single cut");
        check(Skill.SPACE_RIFT.holdsStance() && Skill.SPACE_RIFT.spiritOnUse==15
                && Skill.SPACE_RIFT.cooldown==500 && Skill.SPACE_RIFT.duration==rift.duration(),"rift");
        for(int i=0;i<=rift.duration();i++){
            check(single.poll(i)==(i==68?0:-1) && single.poll(i)==-1,"duplicate rift hit");
        }
        for(float armor:new float[]{0,.62f}) for(int i=0;i<=rift.duration()*100;i++){
            float t=i*.01f;
            t=RiftMotion.frame(t);
            check((i<6800)==(t<46),"rift sync");
            try { inspect(RiftMotion.pose(t,CutDirection.LIVE),armor,RiftMotion.opening(t),t); }
            catch(AssertionError e){throw new AssertionError("rift tick "+t+" armor "+armor,e);}
        }
        System.out.println("Severance and Space Rift contacts and poses OK");
    }
}
