package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Headless centreline tests in model coordinates. Does not approximate custom armour meshes. */
public final class KatanaMotionCheck {
    private static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
    }

    private static Rig inspect(float[] v,float armor,float sway) {
        var r=solve(v,12,0,v[7]*DEG,v[8]*DEG,v[9]*DEG,v[10],armor,sway);
        check(r.sword().isFinite() && r.handL().isFinite() && r.handR().isFinite(),"invalid pose");
        check(Math.abs(r.rotation().lengthSquared()-1)<.001,"orientation");
        if (v[11]==1) {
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
        int[][] hits={{4},{3},{3,11},{2}};
        for(float armor:new float[]{0,.62f}) {
            for(int index=0;index<4;index++) {
                Rig prev=null;
                for(int i=0;i<=4400;i++) {
                    float t=i*.01f;
                    try {
                        Rig r=inspect(clip(index,t),armor,0);
                        if(prev!=null) {
                            check(prev.sword().distance(r.sword())<.22f,"grip snap");
                            check(Math.abs(prev.rotation().dot(r.rotation()))>.995f,"blade flip");
                        }
                        prev=r;
                    } catch(AssertionError e) { throw new AssertionError("cut "+index+" t="+t,e); }
                }
                for(int t:hits[index]) {
                    var r=inspect(clip(index,t),armor,0);
                    check(r.rotation().transform(new Vector3f(0,1,0)).z<-.93f,"blade not forward at contact");
                }
            }
            // Earliest and delayed combo inputs, a draw from idle and interrupted guards.
            for(int gap=6;gap<=20;gap+=2) {
                for(int i=0;i<=130;i++) {
                    float t=i*.01f;
                    inspect(pose(0,t,-1,100,0,0),armor,0);
                    inspect(pose(1,t,0,gap,0,0),armor,0);
                    inspect(pose(2,t,1,gap,0,0),armor,0);
                    inspect(pose(-1,100,-1,100,t/1.3f,0),armor,0);
                    inspect(pose(-1,100,-1,100,0,t/1.3f),armor,0);
                }
            }
            for(int i=-10;i<=10;i++) {
                inspect(REST,armor,i*.1f);
                inspect(LOAD,armor,i*.1f);
                inspect(BLOCK,armor,i*.1f);
            }
        }
        System.out.println("Katana motion checks passed");
    }
}
