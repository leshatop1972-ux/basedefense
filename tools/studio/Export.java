package com.lesha_top1972.basedefense.client.weapon;

import com.google.gson.Gson;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.client.skill.StageAccess;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.nio.file.*;
import java.util.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.skill.SeveranceSequence.*;

/** Level floor with optional pursuit after the crossing. Time in game ticks, positions in model pixels under root. */
public final class Export {
    private static final int SUB=3;
    private final Vec3d foe,first,second;
    private final boolean armor;
    private final int side;
    private boolean rift,moving;
    record Take(String skill,int fps,double target,boolean armor,float scale,List<Integer> hits,List<Map<String,Object>> frames){}
    private Export(double gap,boolean armor,int side){
        if(!Double.isFinite(gap)||gap<.7||gap>7||Math.abs(side)!=1)throw new IllegalArgumentException("distance or side");
        this.armor=armor;
        this.side=side;
        foe=new Vec3d(0,0,gap);
        var pass=Objects.requireNonNull(plan(Vec3d.ZERO,foe,.6,new Vec3d(0,0,1)));
        first=pass.step();
        second=first.add(Objects.requireNonNull(plan(first,foe,.6,pass.axis().negate())).step());
    }
    // One tick of visual interpolation per server move. No collision or network simulation.
    private Vec3d position(float t){
        if(rift)return first.multiply(smooth(t-RIFT_PASS+1));
        return first.multiply(smooth(t-FIRST)).add(second.subtract(first).multiply(smooth(t-RETURN)));
    }
    // Approximate a foe closing to melee distance in the captured gameplay.
    // No modification of the actors or targeting rules in a running game.
    private Vec3d target(float tick){
        if(!moving)return foe;
        float advance=smooth((tick-RIFT_PASS-1)/21);
        return foe.add(.14*advance,0,(first.z-foe.z-.61)*advance);
    }
    static float[] poseAt(Vector3f p,Quaternionf q){
        return new float[]{p.x,p.y,p.z,q.w,q.x,q.y,q.z};
    }
    private Map<String,Object> frame(float tick,CutDirection art){
        float t=rift?RiftMotion.frame(tick):tick;
        float[] v=rift?RiftMotion.pose(t,art):SeveranceMotion.pose(t,art);
        float opening=rift?RiftMotion.opening(t):SeveranceMotion.opening(t);
        float plant=smooth(t/4)*smooth(((rift?66:LENGTH)-t)/3);
        var step=step(v[10]*1.22f,plant,0,v[12],false);
        float hip=12+step.drop(), lean=v[7]*DEG, twist=v[8]*DEG, bank=v[9]*DEG;
        var r=solve(v,hip,0,lean,twist,bank,step.angle(),armor?.62f:0,0,opening);
        if(rift)r=RiftMotion.raise(r,t);
        float glance=rift?RiftMotion.glance(t):pulse(t,22,42,48)-pulse(t,53,69,80);
        float yaw=rift?0:180*smooth(t-RETURN);
        Vec3d pos=position(tick);
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("root",new double[]{pos.x,pos.z,yaw});
        var enemy=target(tick);
        if(moving)data.put("foe",new double[]{enemy.x,enemy.z,180*(1-smooth((tick-RIFT_PASS)/6))});
        data.put("camera",StageAccess.camera(tick,pos,position(tick-3),enemy,side,yaw,rift));
        data.put("shade",rift?com.lesha_top1972.basedefense.client.skill.CombatShade.rift(tick,1).channels():com.lesha_top1972.basedefense.client.skill.CombatShade.severance(t,1).channels());
        data.put("body",poseAt(r.neck(),r.torso().getNormalizedRotation(new Quaternionf())));
        data.put("head",poseAt(r.neck(),new Quaternionf().rotateY((twist*.32f+glance*.83f)*plant)
                .rotateX(plant*(lean*.32f-.045f))));
        data.put("katana",poseAt(r.sword(),r.rotation()));
        // Guard star uses an additive pass in the game. The blade is drawn before yaw turns.

        if(opening>.02f){
            var center=r.rotation().transform(new Vector3f(0,2.44f*SCALE,0)).add(r.sword()).div(16);
            List<Float> light=new ArrayList<>(120);
            FpFx.starGeometry(center,.16f+.36f*pulse(t,11,15,17),opening,rift?.19f:1,rift?.86f:.5f,rift?1:.12f,
                    (a,b,c,d,dark,hot)->{
                        int index=0;
                        for(var point:new Vector3f[]{a,b,c,d}){
                            float[] col=(index++%2==0)?dark:hot;
                            Collections.addAll(light,point.x,(float)pos.z-point.z,1.501f-point.y,col[0],col[1],col[2]);
                        }
                    });
            data.put("star",light);
        }
        data.put("saya",poseAt(r.saya(),r.sheath()));
        float roll=v[12]*v[6]*.003f;
        data.put("right",StageAccess.arm(r.torso(),r.right(),r.handR(),-1,roll));
        data.put("left",StageAccess.arm(r.torso(),r.left(),r.handL(),1,-roll*.6f));
        data.put("legs",new float[]{hip,step.angle(),step.roll(),plant});
        return data;
    }
    public static void main(String[] args)throws Exception{
        var skill=com.lesha_top1972.basedefense.skill.Skill.byId(args[4].equals("strength")?"strength_test":args[4]);
        if(skill!=null){
            int[] samples=new int[SUB*com.lesha_top1972.basedefense.skill.WeaponTempo.duration(skill)+1];
            for(int i=0;i<samples.length;i++)
                samples[i]=Math.round(SUB*com.lesha_top1972.basedefense.skill.WeaponTempo.score(skill,i/(float)SUB));
            Files.writeString(Path.of(args[0]).resolveSibling("tempo.json"),new Gson().toJson(samples));
        }
        if(args[4].equals("storm_wing")){
            SpearStage.storm(Path.of(args[0]),Double.parseDouble(args[1]),Boolean.parseBoolean(args[2]),Integer.parseInt(args[3]),SUB);
            return;
        }
        if(args[4].equals("spear")){
            SpearStage.export(Path.of(args[0]),Double.parseDouble(args[1]),Boolean.parseBoolean(args[2]),Integer.parseInt(args[3]),SUB);
            return;
        }
        if(args[4].equals("metal_ring")){
            RingStage.export(Path.of(args[0]),Double.parseDouble(args[1]),Boolean.parseBoolean(args[2]),Integer.parseInt(args[3]),SUB);
            return;
        }
        Fittings.write(Path.of(args[0]).resolveSibling("fittings.json"),args[4].equals("strength"));
        if(args[4].equals("strength")){
            Strength.export(Path.of(args[0]),Double.parseDouble(args[1]),Boolean.parseBoolean(args[2]),
                Integer.parseInt(args[3]),Boolean.parseBoolean(args[5]),SUB);
            return;
        }
        CutDirection art=switch(args.length>6?args[6]:"live"){
            case "live" -> CutDirection.LIVE;
            case "base" -> new CutDirection(0,0,0);
            case "arc" -> new CutDirection(1,1,0);
            case "fracture" -> new CutDirection(0,0,1);
            default -> throw new IllegalArgumentException("direction");
        };
        var stage=new Export(Double.parseDouble(args[1]),Boolean.parseBoolean(args[2]),Integer.parseInt(args[3]));
        stage.rift=args[4].equals("space_rift");
        stage.moving=stage.rift && Boolean.parseBoolean(args[5]);
        var sequence=stage.rift?RIFT:TIMELINE;
        List<Integer> hits=new ArrayList<>();
        for(int i=0;i<sequence.count();i++)hits.add(sequence.hit(i)*SUB);
        List<Map<String,Object>> frames=new ArrayList<>();
        for(int i=0;i<=sequence.duration()*SUB;i++)frames.add(stage.frame(i/(float)SUB,art));
        new ImpactTrack(art).write(Path.of(args[0]).resolveSibling("impact.bin"),stage.target(RIFT_HIT),stage.first,stage.second,SUB,stage.rift,frames);
        try(var w=Files.newBufferedWriter(Path.of(args[0]))){
            new Gson().toJson(new Take(args[4],SUB*20,stage.foe.z,stage.armor,SCALE,hits,frames),w);
        }
    }
}
