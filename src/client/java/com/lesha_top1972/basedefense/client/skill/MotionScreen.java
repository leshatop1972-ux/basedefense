package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skill;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import java.util.Locale;

/** Non-pausing overlay over the actual world renderer. Changes are local to this
 * session. Clipboard export contains the complete authored curves. */
final class MotionScreen extends Screen {
    private static final Motion.Track[] CHANNELS = {Motion.HIPS,Motion.SPINE,Motion.FIST,Motion.GUARD,
            Motion.TRANSFER,Motion.SHOULDER,Motion.WRIST,Motion.RECOIL,Motion.YAW,Motion.PITCH};
    private static final String[] LABELS = {"Таз","Корпус","Кулак","Защита","Вес","Плечо","Кисть",
            "Отдача","Камера X","Камера Y"};
    private int channel, key=1;
    private boolean dragging;
    private String status = "ESC — выход";
    MotionScreen() { super(Text.literal("Движение")); }

    private Motion.Track track() { return CHANNELS[channel]; }
    private void seek(float t) { MotionStudio.show(Skill.BLOCK_TREMOR,Math.max(0,Math.min(30,t)),0); }
    private void button(int x,int y,int w,String text,Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run()).dimensions(x,y,w,17).build());
    }
    private void change(float delta) {
        if (track()==Motion.FIST && track().tick(key)==11) {status="Тик удара фиксирован";return;}
        track().edit(key,track().value(key)+delta);
        seek(track().tick(key));
        status="Локальная правка";
    }
    @Override protected void init() {
        seek(track().tick(key));
        int x=width/2-151;
        button(x,6,58,"Пуск",()->MotionStudio.show(Skill.BLOCK_TREMOR,0,1));
        button(x+60,6,48,"×0.25",()->MotionStudio.show(Skill.BLOCK_TREMOR,0,.25f));
        button(x+110,6,43,"Пауза",()->seek(MotionStudio.time()));
        button(x+155,6,42,"Удар",()->seek(11));
        button(x+199,6,49,"Сброс",()->{
            for(var t:CHANNELS) t.reset();
            status="Сброшено";
        });
        button(x+250,6,52,"Копия",()->{
            StringBuilder out=new StringBuilder();
            for(int i=0;i<CHANNELS.length;i++) out.append(LABELS[i]).append(" = ")
                    .append(java.util.Arrays.toString(CHANNELS[i].snapshot())).append('\n');
            client.keyboard.setClipboard(out.toString());
            status="Кривые в буфере";
        });
        int y=height-22;
        button(x,y,25,"<",()->{channel=(channel+CHANNELS.length-1)%CHANNELS.length;key=1;seek(track().tick(key));});
        button(x+87,y,25,">",()->{channel=(channel+1)%CHANNELS.length;key=1;seek(track().tick(key));});
        button(x+118,y,32,"- I",()->{key=Math.max(1,key-1);seek(track().tick(key));});
        button(x+152,y,32,"I +",()->{key=Math.min(track().count()-2,key+1);seek(track().tick(key));});
        button(x+190,y,31,"- .05",()->change(-.05f));
        button(x+271,y,31,"+ .05",()->change(.05f));
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void removed(){MotionStudio.stop();super.removed();}
    private void scrub(double x) {seek(Math.round((x-12)*300/(width-24))*.1f);}
    @Override public boolean mouseClicked(double x,double y,int b){
        if(b==0 && y>=height-63 && y<height-25){dragging=true;scrub(x);return true;}
        return super.mouseClicked(x,y,b);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(dragging){scrub(x);return true;}
        return super.mouseDragged(x,y,b,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        dragging=false;return super.mouseReleased(x,y,b);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int x=width/2-151,y=height-22,span=width-24;
        float t=MotionStudio.time();
        c.fill(0,height-75,width,height,0xe510121a);
        c.drawTextWithShadow(textRenderer,String.format(Locale.ROOT,"%.1f / 30   %.3f с    Ключ %d  ·  %.1f",t,t/20,key,track().tick(key)),10,height-72,0xffeeeeee);
        c.drawTextWithShadow(textRenderer,status,width-10-textRenderer.getWidth(status),height-72,0xffb1c4da);
        c.drawTextWithShadow(textRenderer,LABELS[channel],x+30,y+4,0xffffffff);
        c.drawTextWithShadow(textRenderer,String.format(Locale.ROOT,"%.2f",track().value(key)),x+227,y+4,0xffffca79);
        int contact=12+span*11/30;
        c.fill(contact,height-61,contact+1,height-25,0xffed654c);
        for(int i=0;i<=span;i++){
            int h=height-43-Math.round(track().at(30f*i/span)*6);
            c.fill(i+12,h,i+13,h+2,0xff86bad1);
        }
        for(int i=0;i<track().count();i++){
            int a=12+Math.round(span*track().tick(i)/30),h=height-43-Math.round(track().value(i)*6);
            c.fill(a-2,h-2,a+3,h+3,i==key?0xffffb85e:0xffafdae6);
        }
        int cursor=12+Math.round(span*t/30);
        c.fill(cursor,height-61,cursor+1,height-25,0xffffffff);
        super.render(c,mx,my,delta);
    }
}
