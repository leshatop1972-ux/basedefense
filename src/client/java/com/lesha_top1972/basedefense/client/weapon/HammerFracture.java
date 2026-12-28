package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Short-lived hairline splits running out from the plate. Project against collision
 * surfaces once at contact. Do not paint a flat disc across stairs or over a drop. */
final class HammerFracture {
    private HammerFracture(){}
    record Split(Vector3f start,Vector3f end,Vector3f side,float delay,float thickness){
        void draw(HammerRender.Ink ink,float time){
            float age=time-delay;
            if(age<0 || age>8)return;
            float fade=1-smooth((age-2.1f)/5.9f);
            float heat=1-smooth(age/4.7f);
            var tip=new Vector3f(start).lerp(end,smooth(age/.9f));
            var wide=new Vector3f(side).mul(thickness*fade);
            var narrow=new Vector3f(wide).mul(.32f);
            ink.band(new Vector3f(start).sub(wide),new Vector3f(start).add(wide),
                    new Vector3f(tip).add(narrow),new Vector3f(tip).sub(narrow),
                    0x130f1a,0x452a25,.96f*fade,.77f*fade);
            if(heat>.01f){
                var a=new Vector3f(start).add(0,.003f,0);
                tip.y+=.003f;
                ink.shard(a,tip,narrow,.18f,0xffcf73,0xed742d,heat);
            }
        }
    }

    static List<Split> sample(ClientWorld level,Vec3d point,Vector3f forward,Random rng){
        var result=new ArrayList<Split>(32);
        for(int i=0;i<7;i++){
            float heading=(i+.33f*rng.nextFloat())*6.283185f/7;
            var axis=new Vector3f(forward).rotateY(heading);
            var cursor=new Vector3f(axis).mul(.074f);
            int count=i%3==0?5:3;
            for(int j=0;j<count;j++){
                float kink=(rng.nextFloat()-.5f)*.88f;
                var direction=new Vector3f(axis).rotateY(kink);
                var end=new Vector3f(cursor).fma(.255f+.17f*rng.nextFloat(),direction);
                float onset=.49f*j;
                float width=.061f*(1-j/(float)count)+.011f;
                if(!line(level,point,cursor,end,direction,onset,width,result))break;
                if(j==1 && i%2==0){
                    var turn=new Vector3f(direction).rotateY(kink>0?-.97f:.97f);
                    line(level,point,end,new Vector3f(end).fma(.34f,turn),turn,onset+.66f,width*.5f,result);
                }
                cursor=end;
            }
        }
        return result;
    }
    private static boolean line(ClientWorld level,Vec3d point,Vector3f start,Vector3f end,Vector3f direction,
                                float delay,float width,List<Split> out){
        if(!supported(level,point,new Vector3f(start).lerp(end,.5f)) || !supported(level,point,end))return false;
        var offset=new Vector3f(-direction.z,0,direction.x);
        out.add(new Split(new Vector3f(start).add(0,.012f,0),new Vector3f(end).add(0,.012f,0),offset,delay,width));
        return true;
    }
    private static boolean supported(ClientWorld level,Vec3d origin,Vector3f location){
        var pos=origin.add(location.x,0,location.z);
        var hit=level.raycast(new RaycastContext(pos.add(0,.12,0),pos.add(0,-.12,0),
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,
                net.minecraft.client.MinecraftClient.getInstance().player));
        return hit.getType()==HitResult.Type.BLOCK && hit.getSide()==Direction.UP
                && Math.abs(hit.getPos().y-pos.y)<.01;
    }
}
