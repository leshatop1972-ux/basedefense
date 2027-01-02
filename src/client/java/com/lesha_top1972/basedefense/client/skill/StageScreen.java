package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.TestSequence;
import com.lesha_top1972.basedefense.sound.ModSounds;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static com.lesha_top1972.basedefense.client.skill.Score.Lane.*;

/** Detached rehearsal. No world entity, position packets, damage, or inventory changes. */
final class StageScreen extends Screen {
    private record Button(int x,int y,int w,Runnable action) {}
    private final List<Button> buttons=new ArrayList<>();
    private final ArrayDeque<Score> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private final EnumMap<Skill,Score> drafts=new EnumMap<>(Skill.class);
    private Score s;
    private Score.Lane lane=X;
    private Rehearsal scene;
    private float t,start,end,speed=1,yaw=58,pitch=14,zoom=5;
    private boolean moving;
    private boolean play=true,auto=true,armor,ghost,fx=true,audio,handles;
    private long last;
    private int scroll,drag,moveKey;
    private String status="";
    private static final int TOP=42,SIDE=97;
    private static final float[] RATES={.1f,.25f,.5f,1,1.5f,2};
    private int rate=3;

    StageScreen() {
        super(Text.literal("Студия движений"));
        for(Skill skill:Skill.values()) drafts.put(skill,Score.live(skill).copy());
        select(Skill.STRENGTH_TEST);
    }
    private void select(Skill skill) {
        if(s!=null) drafts.put(s.skill,s);
        s=drafts.get(skill);
        undo.clear();redo.clear();start=t=0;end=s.length;last=0;lane=s.skill==Skill.BLOOD_FEAST?VOLUME:X;scroll=0;
        drag=0;scene=null;status="";
    }
    private List<Score.Lane> lanes() {
        var result=new ArrayList<>(List.of(Score.Lane.values()));
        if(s.skill==Skill.STRENGTH_TEST)result.removeAll(List.of(OFFX,OFFY,OFFZ));
        if(s.skill!=Skill.STRENGTH_TEST)result.removeAll(List.of(YAW,PITCH,EDGE,SHAKE,SCALE,FLARE,HUE,TRAIL,LAG));
        if(s.skill==Skill.BLOOD_FEAST)return List.of(RUN,VOLUME);
        if(s.skill.hands!=null || s.skill.crimson())result.removeAll(List.of(ORBIT,TILT,ZOOM));
        if(s.skill==Skill.BLOCK)result.removeAll(List.of(RUN,VOLUME));
        return result;
    }
    private int rows(){return Math.max(1,(height-TOP-91)/12);}
    private int boxW(){return width-SIDE;}
    private int boxH(){return height-TOP-70;}
    private int sub(){return Math.round(t*10);}
    private void checkpoint(){undo.addLast(s.copy());if(undo.size()>64)undo.removeFirst();redo.clear();status="Черновик";}
    private void restore(ArrayDeque<Score> from,ArrayDeque<Score> to) {
        if(!from.isEmpty()){to.addLast(s);s=from.removeLast();status="Черновик";}
    }
    private void seek(float value){t=Math.max(0,Math.min(s.length,Math.round(value*10)/10f));play=false;}
    private void toggle(){if(!play && (t<start || t>=end))t=start;play=!play;last=0;}
    private void edit(float value){play=false;s.put(lane,sub(),value);}
    private void nudge(int dir){checkpoint();edit(s.at(lane,t)+dir*lane.limit*.04f);}
    private void apply() {
        // Validate a complete loop before persisting any local override.
        for (int i=0;i<=s.length;i++) {
            try { new Rehearsal(s,i,320,180,45,10,5,true,armor,false,true); }
            catch (IllegalStateException ex) {status="Ошибка позы, тик "+i;return;}
        }
        try { StudioFiles.save(s);s.apply();status="Сохранено локально"; }
        catch(java.io.IOException ex){status="Ошибка записи";}
    }
    private void sound(float a,float b) {
        if(!audio||client.player==null||client.world==null)return;
        if(s.skill==Skill.STRENGTH_TEST){
            if(a==0 && b>0)cue(ModSounds.TEST_LOAD,0);
            if(a<TestSequence.BACK_B && b>=TestSequence.BACK_B)cue(ModSounds.CLEAVER_IGNITE,TestSequence.BACK_B,.86f);
            if(a<TestSequence.BACK_C && b>=TestSequence.BACK_C)cue(ModSounds.TEST_LOAD,TestSequence.BACK_C,1.56f);
        }
        for(int i=0;i<s.hits.length;i++){
            int hit=s.hits[i];
            if(s.skill==Skill.STRENGTH_TEST) {
                int launch=TestSequence.launch(i);
                if(a<launch && b>=launch) cue(i==3?ModSounds.TEST_DRIVE:ModSounds.TEST_CUT,launch,TestSequence.swingPitch(i));
            }
            if(s.skill.crimson()){
                if(s.skill==Skill.BLOOD_SQUALL && a<5 && b>=5)cue(ModSounds.CRIMSON_CROWN,5,1);
                if(a<hit && b>=hit)cue(s.skill==Skill.BLOOD_FEAST?ModSounds.CRIMSON_IMPALE:ModSounds.CRIMSON_VOLLEY,hit,1);
                continue;
            }
            if(s.skill.hands!=null){
                var combo=s.skill.hands;
                if(a<hit-4 && b>=hit-4)cue(ModSounds.HAND_SWEEP,hit-4,combo.provoke(i)?.76f:1.2f-i*.09f);
                if(combo.provoke(i) && a<39 && b>=39)cue(ModSounds.HAND_DRAW,39,1);
                if(a<hit && b>=hit)cue(combo.provoke(i)?ModSounds.HAND_ECHO:combo.vulnerability(i)>0?ModSounds.HAND_RISE:
                        combo.right(i)?ModSounds.HAND_HOOK:ModSounds.HAND_JAB,hit,1);
                continue;
            }
            if(a<hit && b>=hit)cue(s.skill==Skill.BLOCK_TREMOR?SoundEvents.ENTITY_PLAYER_ATTACK_STRONG:
                    i==4?ModSounds.TEST_BREAK:ModSounds.TEST_HIT,hit,s.skill==Skill.STRENGTH_TEST?TestSequence.impactPitch(i):1);
        }
    }
    private void cue(net.minecraft.sound.SoundEvent ev,float tick){cue(ev,tick,1);}
    private void cue(net.minecraft.sound.SoundEvent ev,float tick,float pitch){
        var p=client.player;
        client.world.playSound(p.getX(),p.getY(),p.getZ(),ev,net.minecraft.sound.SoundCategory.PLAYERS,
                .77f*(1+s.at(VOLUME,tick)),pitch,false);
    }
    private void advance(){
        long now=System.nanoTime();
        if(last!=0 && play) {
            float prior=t;
            t+=Math.min(3,(now-last)/50000000f)*speed;
            sound(prior,Math.min(t,end));
            if(t>=end)t=start+(t-start)%(end-start);
        }
        last=now;
    }
    @Override public boolean shouldPause(){return false;}
    private int mouseX,mouseY;
    private void label(DrawContext c,String str,int x,int y,int color) {
        c.drawTextWithShadow(textRenderer,str,x,y,color);
    }
    private void btn(DrawContext c,int x,int y,int w,String str,boolean active,Runnable click){
        buttons.add(new Button(x,y,w,click));
        boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+16;
        c.fill(x,y,x+w-1,y+16,hover?0xff495875:active?0xff994431:0xff252f42);
        c.getMatrices().push();c.getMatrices().translate(x+w*.5f,y+4,0);
        float k=Math.min(1,(w-4f)/Math.max(1,textRenderer.getWidth(str)));
        c.getMatrices().scale(k,k,1);
        c.drawCenteredTextWithShadow(textRenderer,str,0,0,0xfff3ebdc);
        c.getMatrices().pop();
    }
    private void scene(DrawContext c) {
        scene=new Rehearsal(s,t,boxW(),boxH(),yaw,pitch,zoom,auto,armor,ghost,fx,moving);
        c.enableScissor(0,TOP,boxW(),TOP+boxH());
        c.fillGradient(0,TOP,boxW(),TOP+boxH(),0xff101421,0xff262c3d);
        c.draw();
        var vc=c.getVertexConsumers().getBuffer(RenderLayer.getGui());
        var m=c.getMatrices().peek().getPositionMatrix();
        for(var face:scene.faces){
            var p=face.points();
            float area=0;
            for(int i=0;i<4;i++)area+=p[i].x*p[(i+1)%4].y-p[i].y*p[(i+1)%4].x;
            for(int i=0;i<4;i++){
                var v=p[area>0?3-i:i];
                vc.vertex(m,v.x,v.y+TOP,0).color(face.color()).next();
            }
        }
        c.draw();
        if(handles) scene.handles.forEach((l,p)->{
            int x=(int)p.x,y=TOP+(int)p.y;
            c.fill(x-3,y-3,x+4,y+4,0xff131e28);
            c.fill(x-2,y-2,x+3,y+3,l==lane?0xffffac57:0xff7df6ea);
        });
        if(handles && boxW()>220) label(c,"ЛКМ — сустав   Shift — глубина",6,TOP+5,0xffb4c6d9);
        if(s.skill==Skill.STRENGTH_TEST)label(c,scene.framed?"В кадре  ·  Tab к удару":"Выход за кадр",6,TOP+boxH()-13,scene.framed?0xff73e2bd:0xffff735f);
        c.disableScissor();
    }
    @Override public void render(DrawContext c,int mx,int my,float delta) {
        mouseX=mx;mouseY=my;buttons.clear();advance();
        c.fill(0,0,width,height,0xff101522);
        int a=(width-4)/9;
        btn(c,2,2,a,"Блок",s.skill==Skill.BLOCK,()->select(Skill.BLOCK));
        btn(c,a+2,2,a,"Блок-тремор",s.skill==Skill.BLOCK_TREMOR,()->select(Skill.BLOCK_TREMOR));
        btn(c,2*a+2,2,a,"Тесак",s.skill==Skill.STRENGTH_TEST,()->select(Skill.STRENGTH_TEST));
        btn(c,3*a+2,2,a,"Сбой",s.skill==Skill.FAULT_BEAT,()->select(Skill.FAULT_BEAT));
        btn(c,4*a+2,2,a,"Отзвук",s.skill==Skill.FOURTH_ECHO,()->select(Skill.FOURTH_ECHO));
        btn(c,5*a+2,2,a,"Прилив",s.skill==Skill.UNDERTOW,()->select(Skill.UNDERTOW));
        btn(c,6*a+2,2,a,"Шквал",s.skill==Skill.BLOOD_SQUALL,()->select(Skill.BLOOD_SQUALL));
        btn(c,7*a+2,2,a,"Пир",s.skill==Skill.BLOOD_FEAST,()->select(Skill.BLOOD_FEAST));
        btn(c,8*a+2,2,a,"Применить",false,this::apply);
        int w=(width-4)/(s.skill==Skill.STRENGTH_TEST?8:7);
        btn(c,2,21,w,play?"Пауза":"Пуск",play,this::toggle);
        btn(c,2+w,21,w,"×"+speed,false,()->{rate=(rate+1)%RATES.length;speed=RATES[rate];});
        btn(c,2+2*w,21,w,"Камера",auto,()->auto=!auto);
        btn(c,2+3*w,21,w,"Броня",armor,()->armor=!armor);
        btn(c,2+4*w,21,w,"Тени",ghost,()->ghost=!ghost);
        btn(c,2+5*w,21,w,"FX",fx,()->fx=!fx);
        btn(c,2+6*w,21,w,"Звук",audio,()->audio=!audio);
        if(s.skill==Skill.STRENGTH_TEST)btn(c,2+7*w,21,w,"Бег",moving,()->moving=!moving);
        scene(c);
        int x=boxW()+3;
        btn(c,x,TOP,SIDE-5,"Суставы",handles,()->{handles=!handles;play=false;});
        var options=lanes();
        scroll=Math.max(0,Math.min(scroll,options.size()-rows()));
        for(int j=0;j<rows() && j+scroll<options.size();j++){
            var l=options.get(j+scroll);int y=TOP+19+12*j;
            if(l==lane)c.fill(x,y,width-2,y+12,0xff34435b);
            label(c,l.label,x+3,y+2,l==lane?0xffffba63:0xffb8c5dc);
            if(!s.keys.get(l).isEmpty())c.fill(width-8,y+4,width-4,y+8,0xff79d3bf);
        }
        int n=options.size();
        if(rows()<n) {
            int y0=TOP+19,span=rows()*12;
            c.fill(width-2,y0+scroll*span/n,width,y0+(scroll+rows())*span/n,0xff90adcc);
        }
        int y=height-67;
        label(c,String.format(Locale.ROOT,"%.1f / %d  ·  %s  %+.2f",t,s.length,lane.label,s.at(lane,t)),6,y,0xffe6ecf6);
        if(textRenderer.getWidth(status)<width-190) label(c,status,width-textRenderer.getWidth(status)-6,y,0xff83dfcc);
        int span=width-16;
        c.fill(8,y+13,width-8,y+44,0xff161d29);
        c.fill(8+(int)(span*start/s.length),y+13,8+(int)(span*end/s.length),y+44,0xff233043);
        for(int hit:s.hits){
            int q=8+hit*span/s.length;c.fill(q,y+13,q+2,y+44,0xffdf5b42);
        }
        for(int i=0;i<span;i++){
            int h=y+28-Math.round(12*s.at(lane,s.length*i/(float)span)/lane.limit);
            c.fill(8+i,h,9+i,h+1,0xff62ccb9);
        }
        s.keys.get(lane).forEach((k,v)->{
            int q=8+k*span/(s.length*10),h=y+28-Math.round(12*v/lane.limit);
            c.fill(q-2,h-2,q+3,h+3,0xffffbe62);
        });
        int q=8+Math.round(span*t/s.length);c.fill(q,y+12,q+1,y+45,0xffffffff);
        w=(width-4)/8;int z=height-19;
        btn(c,2,z,w,"−",false,()->nudge(-1));btn(c,2+w,z,w,"+",false,()->nudge(1));
        btn(c,2+2*w,z,w,"Ключ",s.keys.get(lane).containsKey(sub()),()->{checkpoint();edit(s.at(lane,t));});
        btn(c,2+3*w,z,w,"Удалить",false,()->{checkpoint();s.keys.get(lane).remove(sub());});
        btn(c,2+4*w,z,w,"Вход",start>0,()->{if(t<end-.2f)start=t;});
        btn(c,2+5*w,z,w,"Выход",end<s.length,()->{if(t>start+.2f)end=t;});
        btn(c,2+6*w,z,w,"Весь",false,()->{start=0;end=s.length;});
        btn(c,2+7*w,z,w,"Сброс",false,()->{checkpoint();s=new Score(s.skill);});
    }
    private void scrub(double x){seek((float)(x-8)/(width-16)*s.length);}
    @Override public boolean mouseClicked(double x,double y,int button){
        for(var b:buttons) if(button==0&&x>=b.x&&x<b.x+b.w&&y>=b.y&&y<b.y+16){b.action.run();return true;}
        if(y>=height-55&&y<=height-22){
            for(int k:s.keys.get(lane).keySet()) {
                if(Math.abs(x-8-k*(width-16f)/(s.length*10))<4){
                    seek(k*.1f);checkpoint();moveKey=k;drag=4;return true;
                }
            }
            drag=1;scrub(x);return true;
        }
        if(y<TOP||y>=height-70)return false;
        if(x>=boxW()){
            int i=(int)(y-TOP-19)/12+scroll;
            if(i>=0&&i<lanes().size())lane=lanes().get(i);
            return true;
        }
        if(handles&&button==0&&scene!=null) {
            for(var e:scene.handles.entrySet()) if(Math.hypot(e.getValue().x-x,e.getValue().y+TOP-y)<7){
                lane=e.getKey();play=false;checkpoint();drag=3;return true;
            }
        }
        drag=2;auto=false;return true;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(drag==1)scrub(x);
        else if(drag==4){
            scrub(x);
            var curve=s.keys.get(lane);
            if(sub()!=moveKey && !curve.containsKey(sub())){
                curve.put(sub(),curve.remove(moveKey));
                moveKey=sub();
            }
            edit((float)((height-39-y)/12)*lane.limit);
        }
        else if(drag==2){yaw+=dx*.65f;pitch=Math.max(-80,Math.min(80,pitch+(float)dy*.5f));}
        else if(drag==3){
            var other=lane==X?(hasShiftDown()?Z:Y):lane==OFFX?(hasShiftDown()?OFFZ:OFFY):lane==YAW?PITCH:lane==LEAN?TURN:null;
            double delta=lane==STANCE||lane==HEEL?-dy:lane==LEAN?dy:dx;
            edit(s.at(lane,t)+(float)delta*lane.limit/46);
            if(other!=null)s.put(other,sub(),s.at(other,t)+(float)(lane==LEAN?dx:dy)*other.limit/46);
        } else return false;
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int b){drag=0;return true;}
    @Override public boolean mouseScrolled(double x,double y,double amount){
        if(x>=boxW())scroll-=(int)Math.signum(amount)*3;
        else {auto=false;zoom=Math.max(2,Math.min(14,zoom-(float)amount*.5f));}
        return true;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(hasControlDown()){
            if(code==GLFW.GLFW_KEY_S){apply();return true;}
            if(code==GLFW.GLFW_KEY_Z){restore(undo,redo);return true;}
            if(code==GLFW.GLFW_KEY_Y){restore(redo,undo);return true;}
            if(code==GLFW.GLFW_KEY_C){client.keyboard.setClipboard(s.encode());status="Скопировано";return true;}
            if(code==GLFW.GLFW_KEY_V){
                try { Score next=Score.decode(s.skill,client.keyboard.getClipboard());checkpoint();s=next; }
                catch(IllegalArgumentException ex){status="Неверные ключи";}
                return true;
            }
        }
        if(code==GLFW.GLFW_KEY_TAB && s.hits.length>0){
            boolean back=hasShiftDown();
            int next=back?s.hits[s.hits.length-1]:s.hits[0];
            for(int i=0;i<s.hits.length;i++){
                int h=s.hits[back?s.hits.length-1-i:i];
                if(back?h<t:h>t){next=h;break;}
            }
            seek(next);return true;
        }
        if(code==GLFW.GLFW_KEY_SPACE){toggle();return true;}
        if(code==GLFW.GLFW_KEY_LEFT||code==GLFW.GLFW_KEY_RIGHT){
            seek(t+(code==GLFW.GLFW_KEY_LEFT?-1:1)*(hasShiftDown()?1:.1f));return true;
        }
        return super.keyPressed(code,scan,mods);
    }
}
