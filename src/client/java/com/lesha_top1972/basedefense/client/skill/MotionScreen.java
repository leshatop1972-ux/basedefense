package com.lesha_top1972.basedefense.client.skill;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.COUNTER;

import com.lesha_top1972.basedefense.skill.Skill;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import java.util.Locale;
import java.util.ArrayDeque;
import org.lwjgl.glfw.GLFW;

/** Non-pausing overlay over the actual world renderer. Changes are local to this
 * session. Clipboard export contains the complete authored curves. */
final class MotionScreen extends Screen {
    private static final Motion.Track[] CHANNELS = {Motion.HIPS,Motion.SPINE,Motion.FIST,Motion.GUARD,
            Motion.TRANSFER,Motion.SHOULDER,Motion.WRIST,Motion.RECOIL,Motion.YAW,Motion.PITCH,
            ArmPath.CROSS.shoulder().x(),ArmPath.CROSS.shoulder().y(),ArmPath.CROSS.shoulder().z(),
            ArmPath.CROSS.pole().x(),ArmPath.CROSS.pole().y(),ArmPath.CROSS.pole().z(),
            ArmPath.CROSS.tip().x(),ArmPath.CROSS.tip().y(),ArmPath.CROSS.tip().z(),
            ArmPath.OFFHAND.x(),ArmPath.OFFHAND.y(),ArmPath.OFFHAND.z(),
            Motion.REAR, Motion.LEAD, Motion.REAR_UP, Motion.LEAD_UP, Motion.BANK, Motion.FOLLOW, Motion.DIP};
    private static final String[] LABELS = {"Таз","Корпус","Кулак","Защита","Вес","Плечо","Кисть",
            "Отдача","Камера X","Камера Y",
            "1Л плечо X","1Л плечо Y","1Л плечо Z","1Л локоть X","1Л локоть Y","1Л локоть Z",
            "1Л кулак X","1Л кулак Y","1Л кулак Z","1Л левая X","1Л левая Y","1Л левая Z",
            "Шаг П","Шаг Л","Подъём П","Подъём Л","Крен","Доводка","Просадка"};
    private record State(int channel, int key, float tick, float[][] curves) {}
    private final ArrayDeque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int channel, key=1;

    private State snapshot() {
        float[][] curves = new float[CHANNELS.length][];
        for (int i=0;i<curves.length;i++) curves[i]=CHANNELS[i].snapshot();
        return new State(channel,key,MotionStudio.time(),curves);
    }

    private void checkpoint() {
        if (undo.size()>=64) undo.removeFirst();
        undo.addLast(snapshot());
        redo.clear();
    }

    private void apply(float[][] curves) {
        for (int i=0;i<CHANNELS.length;i++)
            for (int j=1;j<CHANNELS[i].count()-1;j++) CHANNELS[i].edit(j,curves[i][j*2+1]);
    }

    private void restore(ArrayDeque<State> from, ArrayDeque<State> to, String message) {
        if (from.isEmpty()) return;
        to.addLast(snapshot());
        State state=from.removeLast();
        apply(state.curves);
        channel=state.channel;
        key=state.key;
        seek(state.tick);
        status=message;
    }

    // Validate the entire export before touching any live channels.
    private void paste(String text) {
        try {
            if (text.length()>32768) throw new IllegalArgumentException();
            String[] lines=text.strip().split("\\R");
            if (lines.length!=22 && lines.length!=CHANNELS.length) throw new IllegalArgumentException();
            float[][] values=snapshot().curves;
            for (int i=0;i<lines.length;i++) {
                String prefix=LABELS[i]+" = [";
                if (!lines[i].startsWith(prefix) || !lines[i].endsWith("]")) throw new IllegalArgumentException();
                String[] pairs=lines[i].substring(prefix.length(),lines[i].length()-1).split(",",-1);
                Motion.Track track=CHANNELS[i];
                if (pairs.length!=2*track.count()) throw new IllegalArgumentException();
                values[i]=new float[pairs.length];
                for (int j=0;j<pairs.length;j++) {
                    float v=Float.parseFloat(pairs[j].trim());
                    // Import the previous 30-tick clip, keeping the new contact marker locked.
                    if ((j&1)==0 && v!=track.tick(j/2)) {
                        float mapped = v + Math.max(0,Math.min(6,v-2));
                        if (Math.abs(mapped-track.tick(j/2))<.0001f) v=track.tick(j/2);
                    }
                    if (!track.accepts(j,v)) throw new IllegalArgumentException();
                    values[i][j]=v;
                }
            }
            checkpoint();
            apply(values);
            status="Загружено";
        } catch (IllegalArgumentException ex) {
            status="Неверные кривые";
        }
    }

    @Override public boolean keyPressed(int code,int scan,int mods) {
        if (hasControlDown()) {
            if (code==GLFW.GLFW_KEY_Z) { restore(undo,redo,"Отменено"); return true; }
            if (code==GLFW.GLFW_KEY_Y) { restore(redo,undo,"Возвращено"); return true; }
            if (code==GLFW.GLFW_KEY_V) { paste(client.keyboard.getClipboard()); return true; }
        }
        if (code==GLFW.GLFW_KEY_LEFT || code==GLFW.GLFW_KEY_RIGHT) {
            float step=hasShiftDown()?1f:.1f;
            seek(MotionStudio.time()+(code==GLFW.GLFW_KEY_LEFT?-step:step));
            return true;
        }
        return super.keyPressed(code,scan,mods);
    }
    private boolean dragging;
    private String status = "ESC — выход";
    MotionScreen() { super(Text.literal("Движение")); }

    private Motion.Track track() { return CHANNELS[channel]; }
    private void seek(float t) { MotionStudio.show(Skill.BLOCK_TREMOR,Math.max(0,Math.min(COUNTER.duration(),t)),0); }
    private void button(int x,int y,int w,String text,Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run()).dimensions(x,y,w,17).build());
    }
    private void change(float delta) {
        if (track()==Motion.FIST && track().tick(key)==COUNTER.hit(0)) {status="Тик удара фиксирован";return;}
        checkpoint();
        track().edit(key,track().value(key)+((channel>=10 && channel<22) || channel>=26 ? delta*.2f : delta));
        seek(track().tick(key));
        status="Локальная правка";
    }
    @Override protected void init() {
        seek(track().tick(key));
        int x=width/2-151;
        button(x,6,58,"Пуск",()->MotionStudio.show(Skill.BLOCK_TREMOR,0,1));
        button(x+60,6,48,"×0.25",()->MotionStudio.show(Skill.BLOCK_TREMOR,0,.25f));
        button(x+110,6,43,"Пауза",()->seek(MotionStudio.time()));
        button(x+155,6,42,"Удар",()->seek(COUNTER.hit(0)));
        button(x+199,6,49,"Сброс",()->{
            checkpoint();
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
        button(x+190,y,31,"−",()->change(-.05f));
        button(x+271,y,31,"+",()->change(.05f));
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void removed(){MotionStudio.stop();super.removed();}
    private void scrub(double x) {seek(Math.round((x-12)*COUNTER.duration()*10/(width-24))*.1f);}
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
        c.drawCenteredTextWithShadow(textRenderer,"← → 0.1 тика   Shift 1 тик   Ctrl+Z / Y / V",width/2,27,0xffe4e8ed);
        float t=MotionStudio.time();
        c.fill(0,height-75,width,height,0xe510121a);
        c.drawTextWithShadow(textRenderer,String.format(Locale.ROOT,"%.1f / %d   %.3f с    Ключ %d  ·  %.1f",t,COUNTER.duration(),t/20,key,track().tick(key)),10,height-72,0xffeeeeee);
        c.drawTextWithShadow(textRenderer,status,width-10-textRenderer.getWidth(status),height-72,0xffb1c4da);
        String label=LABELS[channel];
        int labelWidth=textRenderer.getWidth(label);
        c.getMatrices().push();
        c.getMatrices().translate(x+28,y+4,0);
        c.getMatrices().scale(Math.min(1,56f/labelWidth),1,1);
        c.drawTextWithShadow(textRenderer,label,0,0,0xffffffff);
        c.getMatrices().pop();
        c.drawTextWithShadow(textRenderer,String.format(Locale.ROOT,"%.2f",track().value(key)),x+227,y+4,0xffffca79);
        for (int i=0;i<COUNTER.count();i++) {
            int contact=12+span*COUNTER.hit(i)/COUNTER.duration();
            c.fill(contact,height-61,contact+1,height-25,0xffed654c);
        }
        float scale=6;
        if(channel>=10){
            float peak=.1f;
            for(int i=0;i<track().count();i++) peak=Math.max(peak,Math.abs(track().value(i)));
            scale=15f/peak;
        }
        for(int i=0;i<=span;i++){
            int h=height-43-Math.round(track().at((float)COUNTER.duration()*i/span)*scale);
            c.fill(i+12,h,i+13,h+2,0xff86bad1);
        }
        for(int i=0;i<track().count();i++){
            int a=12+Math.round(span*track().tick(i)/COUNTER.duration()),h=height-43-Math.round(track().value(i)*scale);
            c.fill(a-2,h-2,a+3,h+3,i==key?0xffffb85e:0xffafdae6);
        }
        int cursor=12+Math.round(span*t/COUNTER.duration());
        c.fill(cursor,height-61,cursor+1,height-25,0xffffffff);
        super.render(c,mx,my,delta);
    }
}
