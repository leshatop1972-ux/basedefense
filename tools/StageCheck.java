package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.TestSequence;
import com.lesha_top1972.basedefense.skill.Skill;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run on the named client classpath. Optional argument is a directory for sequential PNGs. */
public class StageCheck {
    private static void check(boolean ok) { if(!ok) throw new AssertionError("scene"); }
    public static void main(String[] args)throws Exception {
        for(var skill:Skill.values()) {
            Score score=new Score(skill);
            score.put(Score.Lane.X,100,1);
            check(score.at(Score.Lane.X,5)==.5f);
            check(score.encode().equals(Score.decode(skill,score.encode()).encode()));
            try {Score.decode(skill,score.encode()+"\nX 2 NaN");throw new AssertionError();}catch(IllegalArgumentException expected){}
            score=new Score(skill);
            if(skill==Skill.STRENGTH_TEST) {
                for(float t=0;t<=score.length;t+=.25f) {
                    final int[] vertices={0};
                    TigerSweep.draw(t,score,(a,b,c,d,ca,cb,cc,cd)->{
                        for(var p:new org.joml.Vector3f[]{a,b,c,d}) check(p.isFinite());
                        for(float[] color:new float[][]{ca,cb,cc,cd}) for(float v:color) check(v>=0 && v<=1);
                        vertices[0]+=4;
                    });
                    if(TigerSweep.running(t)) check(vertices[0]>0);
                }
                check(Rehearsal.silhouette(score,31).size()>60);
                for(int stage=0;stage<TestSequence.COUNT;stage++){
                    int[] quads={0,0};
                    float t=TestSequence.hit(stage)+1;
                    TigerSweep.swing(t,score,(a,b,c,d,e,f,g,h)->quads[0]++);
                    TigerSweep.draw(t,score,(a,b,c,d,e,f,g,h)->quads[1]++);
                    check(quads[0]>0 && quads[1]>quads[0]);
                }
                int[] late={0,0};
                float tail=TestSequence.hit(4)+12;
                TigerSweep.swing(tail,score,(a,b,c,d,e,f,g,h)->late[0]++);
                TigerSweep.draw(tail,score,(a,b,c,d,e,f,g,h)->late[1]++);
                check(late[0]==0 && late[1]>0);
            }
            for(int i=0;i<=score.length*4;i++) {
                var shot=new Rehearsal(score,i*.25f,480,270,60,15,5,i%2==0,i%3==0,false,true);
                check(shot.faces.size()>55 && shot.handles.size()>=7);
                if(i>0)check(Rehearsal.path(score,i*.25f).distance(Rehearsal.path(score,(i-1)*.25f))<.36f);
            }
            for(int hit:score.hits) {
                if(skill==Skill.STRENGTH_TEST) {
                    for(boolean armor:new boolean[]{true,false}) {
                        for(int offset=-3;offset<=3;offset++){
                            var view=new Rehearsal(score,hit+offset,480,270,0,0,5,true,armor,false,true);
                            for(var p:view.handles.values()) check(p.x>0 && p.x<480 && p.y>0 && p.y<270);
                        }
                    }
                }
                var a=new Rehearsal(score,hit,480,270,0,0,5,true,false,false,true);
                var b=new Rehearsal(score,hit,480,270,0,0,5,true,false,false,false);
                if(skill==Skill.STRENGTH_TEST)check(a.faces.size()>b.faces.size()+16);
            }
        }
        var moving=new Score(Skill.STRENGTH_TEST);
        int start=TestSequence.launch(4);
        check(start-TestSequence.BACK_C>=26);
        check(TestSequence.retreat(TestSequence.REBRACE,5.7,.3)==0);
        check(TestSequence.retreat(TestSequence.REBRACE,1,.3)==2.8);
        check(TestSequence.REBRACE+TestSequence.retreatTicks(TestSequence.REBRACE)<start);
        check(Rehearsal.path(moving,start).length()>5.5f);
        check(Rehearsal.path(moving,start).distance(Rehearsal.path(moving,TestSequence.hit(4)))>4);
        check(Rehearsal.path(moving,TestSequence.hit(4)).length()<1.73f);
        for(int tick=0;tick<=moving.length;tick++){
            check(new Rehearsal(moving,tick,480,270,0,0,5,true,true,false,true,true).framed);
        }
        check(!new Rehearsal(moving,0,480,270,0,0,.4f,false,false,false,false,true).framed);
        System.out.println("Studio checks passed");
        if(args.length==0)return;
        File dir=new File(args[0]);dir.mkdirs();
        Score s=new Score(args.length>1?Skill.valueOf(args[1]):Skill.STRENGTH_TEST);
        if(args.length>2 && !args[2].equals("-"))s=Score.decode(s.skill,java.nio.file.Files.readString(java.nio.file.Path.of(args[2])));
        boolean side=args.length>3 && args[3].equals("side");
        for(int frame=0;frame<=s.length*2;frame++) {
            float t=frame*.5f;
            BufferedImage image=new BufferedImage(768,432,BufferedImage.TYPE_INT_RGB);
            var g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0,0,new Color(0x101421),0,432,new Color(0x242738)));
            g.fillRect(0,0,768,432);
            var shot=new Rehearsal(s,t,768,432,-93,12,6.6f,!side,side,false,true,args.length>3 && args[3].equals("moving"));
            for(var f:shot.faces) {
                int[] x=new int[4],y=new int[4];
                for(int i=0;i<4;i++) {x[i]=Math.round(f.points()[i].x);y[i]=Math.round(f.points()[i].y);}
                g.setColor(new Color(f.color(),true));g.fillPolygon(x,y,4);
            }
            g.dispose();
            ImageIO.write(image,"png",new File(dir,String.format(java.util.Locale.ROOT,"%04d.png",frame)));
        }
    }
}
