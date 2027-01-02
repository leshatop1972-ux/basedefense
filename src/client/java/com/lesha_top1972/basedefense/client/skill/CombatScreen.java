package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.*;
import java.util.UUID;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/** One logical coordinate system for both the book and the inventory dossier. */
public final class CombatScreen extends Screen {
    private static final int W=496, H=308, CARD=232;
    private static final int INK=0xff111419, BASE=0xff1c2026, RULE=0xff41464c,
            PAPER=0xfff1eee5, MUTED=0xffb4bbc1, GOLD=0xffffbc63, RED=0xffff806a;
    private static final String[] RANK={"—","I","II","III","IV"};
    private static final String[] NAMES={"Блок","Блок-Тремор","Проверка на прочность","Разрезание","Разлом пространства","Металлический звон","Крыло бури","Сбой ритма","Четвёртый отзвук","Обратный прилив","Кровавый шквал","Кровавое пиршество"};
    private static final Identifier MARKS = new Identifier("basedefense","textures/fx/status_marks.png");
    private static final String PROVOKE="Провокация тремора расходует 10 Тремора, оглушает на 6 с и наносит 1 урона за каждую единицу Тремора-ожога.";
    private record Book(UUID token, Hand hand, String key, Skill first, Skill second) {}
    private final Screen parent;
    private final Book book;
    private int slot=-1, selected=-1, oldLevel;
    private Skill focus;
    private long opened=Util.getMeasuringTimeMs(), confirmed;
    private String hint;
    private int mx, my;

    public CombatScreen(Screen parent) { this(parent,null); }

    private CombatScreen(Screen parent, Book book) {
        super(Text.literal("Боевое меню"));
        this.parent=parent;
        this.book=book;
    }

    private static final Identifier MENU = new Identifier("basedefense", "textures/gui/skill/menu.png");

    static void initNetwork() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof CreativeInventoryScreen inventory)) return;
            int x = (width - 195) / 2 - 23, y = (height - 136) / 2 + 4;
            var button = ButtonWidget.builder(Text.empty(), b -> {
                if (inventory.getScreenHandler().getCursorStack().isEmpty())
                    client.setScreen(new CombatScreen(inventory));
            }).dimensions(x, y, 20, 18).tooltip(Tooltip.of(Text.literal("Боевое меню"))).build();
            Screens.getButtons(screen).add(button);
            ScreenEvents.afterRender(screen).register((s, draw, mx, my, delta) ->
                    draw.drawTexture(MENU, x + 3, y + 2, 0, 0, 14, 14, 14, 14));
        });
        ClientPlayNetworking.registerGlobalReceiver(SkillBook.OPEN,(client,handler,buf,sender)->{
            Book offer=new Book(buf.readUuid(),buf.readEnumConstant(Hand.class),buf.readString(),
                    Skill.byOrdinal(buf.readVarInt()),Skill.byOrdinal(buf.readVarInt()));
            client.execute(()->{
                if (client.player==null || !client.player.isAlive()) return;
                client.player.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN,.85f,.9f);
                client.setScreen(new CombatScreen(null,offer));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(SkillBook.RESULT,(client,handler,buf,sender)->{
            UUID token=buf.readUuid();
            boolean ok=buf.readBoolean();
            client.execute(()->{
                if (client.currentScreen instanceof CombatScreen screen && screen.book!=null
                        && screen.book.token.equals(token)) {
                    if (ok) screen.confirmed=Util.getMeasuringTimeMs();
                    else screen.close();
                }
            });
        });
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { client.setScreen(parent); }
    @Override public void tick() {
        if (client.player==null || !client.player.isAlive()) { client.setScreen(null); return; }
        if (confirmed!=0 && Util.getMeasuringTimeMs()-confirmed>850) close();
        else if (book!=null && selected<0 &&
                !client.player.getStackInHand(book.hand).getTranslationKey().equals(book.key)) close();
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (client.options.inventoryKey.matchesKey(key,scan)) { close(); return true; }
        if (key==256 && slot>=0) { slot=-1; focus=null; return true; }
        return super.keyPressed(key,scan,modifiers);
    }

    private float scale() { return Math.min(1.35f,Math.min((width-8f)/W,(height-8f)/H)); }
    private void locate(double x,double y) {
        mx=(int)Math.floor((x-width*.5)/scale()+W*.5);
        my=(int)Math.floor((y-height*.5)/scale()+H*.5);
    }
    private boolean over(int x,int y,int w,int h) { return mx>=x && mx<x+w && my>=y && my<y+h; }
    private void label(DrawContext d,String text,int x,int y,int color) {
        d.drawText(textRenderer,text,x,y,color,false);
    }
    private void right(DrawContext d,String text,int x,int y,int color) {
        label(d,text,x-textRenderer.getWidth(text),y,color);
    }
    private void center(DrawContext d,String text,int x,int y,int color) {
        label(d,text,x-textRenderer.getWidth(text)/2,y,color);
    }
    private boolean creativeMenu() { return book == null && client.player.isCreative(); }
    private int rank(Skill skill) {
        int learned = SkillClient.levels[skill.ordinal()];
        return creativeMenu() ? Math.max(1, learned) : learned;
    }
    private static int tint(Skill skill) {
        return switch(skill) { case BLOCK -> GOLD; case BLOCK_TREMOR, FAULT_BEAT, BLOOD_SQUALL, BLOOD_FEAST -> RED; case UNDERTOW -> 0xffcc87ff; case STRENGTH_TEST -> 0xffff9448; case SEVERANCE -> 0xffe47a35; case FOURTH_ECHO, STORM_WING, METAL_RING, SPACE_RIFT -> 0xff77caff; };
    }
    private static void icon(DrawContext d,Skill skill,int x,int y,int size) {
        d.drawTexture(new Identifier("basedefense","textures/gui/skill/"+skill.id+".png"),
                x,y,0,0,size,size,size,size);
    }

    @Override public void render(DrawContext d,int mouseX,int mouseY,float delta) {
        if (client.player==null) return;
        locate(mouseX,mouseY);
        hint=null;
        long age=Util.getMeasuringTimeMs()-opened;
        d.fill(0,0,width,height,Math.min(178,(int)age)<<24);
        var mat=d.getMatrices();
        mat.push();
        mat.translate((width-W*scale())/2,(height-H*scale())/2,0);
        mat.scale(scale(),scale(),1);
        int accent=book==null?GOLD:book.key.contains("ruby")?RED:book.key.contains("gold")?0xffffd360:0xffde986a;
        d.fill(0,0,W,H,INK);
        d.fill(0,0,W,2,accent);
        d.fill(12,11,16,23,accent);
        label(d,book==null?"БОЕВОЕ МЕНЮ":Text.translatable(book.key).getString(),23,13,accent);
        right(d,book!=null?"ВЫБЕРИ ОДИН НАВЫК":creativeMenu()?"КРЕАТИВ  /  ВСЕ НАВЫКИ":"ПРОФИЛЬ  /  НАВЫКИ",W-42,13,MUTED);
        center(d,"×",W-20,12,over(W-32,4,24,23)?RED:PAPER);
        if (book==null) profile(d);
        else {
            for (int i=0;i<2;i++) {
                if (confirmed!=0 && i!=selected) continue;
                int x=confirmed!=0?(W-CARD)/2:12+i*240;
                int lift=Math.max(0,12-(int)Math.max(0,age-i*65)/14);
                card(d,i==0?book.first:book.second,x,33+lift,i);
            }
        }
        String foot=book!=null?"Esc   Закрыть и сохранить выбор":slot<0?
                "ЛКМ   Выбрать слот       ПКМ   Снять навык":"ЛКМ   Выбрать навык       Esc   Назад";
        label(d,foot,12,H-15,MUTED);
        if (book==null && locked()) right(d,"Смена закрыта   "+lockLabel(),W-12,H-15,RED);
        mat.pop();
        if (hint!=null) d.drawOrderedTooltip(textRenderer,textRenderer.wrapLines(Text.literal(hint),Math.min(205,width-28)),mouseX,mouseY);
    }

    private boolean locked() { return SkillClient.lockSeconds()>0 || SkillClient.casting(client.player.getId()); }
    private String lockLabel() { return SkillClient.lockSeconds()>0?SkillClient.lockSeconds()+" с":"Идёт навык"; }
    private void meter(DrawContext d,int y,String name,String value,float fraction,int color,boolean signed) {
        label(d,name,24,y,MUTED);
        right(d,value,228,y,PAPER);
        d.fill(24,y+12,228,y+16,RULE);
        int start=signed?126:24;
        int end=start+Math.round((signed?102:204)*Math.max(-1,Math.min(1,fraction)));
        d.fill(Math.min(start,end),y+12,Math.max(start,end),y+16,color);
        if (signed) d.fill(125,y+10,127,y+18,PAPER);
    }
    private static int slotX(int i) { return i<3?24+i*43:151+(i-3)*41; }

    private void profile(DrawContext d) {
        var p=client.player;
        d.fill(12,33,244,285,BASE);
        if (slot<0) {
            d.fillGradient(16,37,240,123,0xff121519,0xff303740);
            InventoryScreen.drawEntity(d,128,120,39,128-mx,55-my,p);
            label(d,p.getName().getString(),24,44,PAPER);
            meter(d,129,"Здоровье",Math.round(p.getHealth()*10)/10f+" / "+Math.round(p.getMaxHealth()),
                    p.getHealth()/p.getMaxHealth(),0xffd96e61,false);
            int spirit=SkillClient.spirit;
            meter(d,151,"Сила духа",(spirit>0?"+":"")+spirit+" / 100",spirit/100f,spirit<0?RED:0xff65c9ce,true);
            label(d,"Скорость передвижения",24,176,MUTED);
            right(d,Math.round(p.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED)*1000)+"%",228,176,PAPER);
            label(d,"Сопротивление отбрасыванию",24,190,MUTED);
            right(d,Math.round(p.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE)*100)+"%",228,190,PAPER);
            d.fill(24,205,230,206,RULE);
            label(d,"БОЕВЫЕ",24,212,GOLD);
            label(d,"ПАССИВНЫЕ",151,212,MUTED);
            for (int i=0;i<5;i++) {
                int x=slotX(i);
                boolean hover=over(x,227,36,36);
                Skill skill=Skill.byId(SkillClient.SLOTS[i]);
                d.fill(x,227,x+36,263,hover?GOLD:skill==null?RULE:tint(skill));
                d.fill(x+1,228,x+35,262,INK);
                if (skill!=null) {
                    icon(d,skill,x+2,229,32);
                    if (hover || focus==null) focus=skill;
                } else center(d,"+",x+18,241,hover?GOLD:MUTED);
                String key=i<3?SkillClient.key(i).getBoundKeyLocalizedText().getString():"P"+(i-2);
                center(d,textRenderer.trimToWidth(key,36),x+18,269,MUTED);
            }
            if (focus!=null && !java.util.Arrays.asList(SkillClient.SLOTS).contains(focus.id)) focus=null;
        } else {
            label(d,slot<3?"БОЕВЫЕ НАВЫКИ":"ПАССИВНЫЕ НАВЫКИ",24,46,GOLD);
            right(d,"СЛОТ "+(slot+1),230,46,MUTED);
            int y=65, pitch=listPitch();
            for (Skill skill:Skill.values()) {
                if (!listed(skill)) continue;
                boolean hover=over(22,y,212,pitch-2);
                if (focus==null) focus=skill;
                d.fill(22,y,234,y+pitch-2,hover?RULE:INK);
                if (focus==skill) d.fill(22,y,24,y+pitch-2,tint(skill));
                icon(d,skill,28,y+1,pitch-4);
                label(d,NAMES[skill.ordinal()],pitch<24?50:71,y+3,PAPER);
                int pos=java.util.Arrays.asList(SkillClient.SLOTS).indexOf(skill.id);
                if(pitch<24) label(d,RANK[rank(skill)]+(pos<0?"":" / "+(pos+1)),189,y+3,tint(skill));
                else label(d,"Ур. "+RANK[rank(skill)]+(pos<0?"":"    В слоте "+(pos+1)),71,y+pitch-13,tint(skill));
                y+=pitch;
            }
            if (y==65) center(d,"Нет изученных навыков",128,139,MUTED);
            label(d,"<   Назад",24,263,over(20,252,95,28)?GOLD:PAPER);
        }
        if (focus!=null) card(d,focus,252,33,-1);
        else {
            d.fill(252,33,484,285,BASE);
            center(d,slot>=3?"Пассивные навыки":"Карточка навыка",368,142,GOLD);
            center(d,slot>=3?"Пока нет доступных навыков":creativeMenu()?"Выбери слот слева":"Изучай навыки с помощью книг",368,163,MUTED);
        }
    }

    private int listPitch() {
        int count=0;
        for(Skill skill:Skill.values())if(listed(skill))count++;
        return Math.min(31,187/Math.max(1,count));
    }

    private boolean listed(Skill skill) { return rank(skill)>0 && skill.passive()==(slot>=3); }

    private void card(DrawContext d,Skill skill,int x,int y,int index) {
        int color=tint(skill), level=rank(skill);
        boolean choosing=index>=0;
        boolean hover=choosing && over(x,33,CARD,252) && selected<0;
        if (hover) y-=2;
        d.fill(x,y,x+CARD,y+252,hover?color:RULE);
        d.fill(x+1,y+1,x+CARD-1,y+251,BASE);
        d.fillGradient(x+1,y+1,x+CARD-1,y+64,0xff303239,INK);
        d.fill(x,y,x+CARD,y+2,color);
        icon(d,skill,x+6,y+6,54);
        label(d,NAMES[skill.ordinal()],x+67,y+11,PAPER);
        label(d,skill==Skill.SPACE_RIFT?"АТАКА":(skill.crimson() || skill.hands!=null || skill==Skill.STORM_WING || skill==Skill.STRENGTH_TEST || skill==Skill.SEVERANCE || skill==Skill.METAL_RING)?"АТАКА  /  СЕРИЯ":skill==Skill.BLOCK?"ЗАЩИТА":"ЗАЩИТА  /  ОТВЕТ",x+67,y+27,color);
        right(d,RANK[level],x+CARD-10,y+27,PAPER);
        label(d,"КД "+skill.cooldown/20+" с     СД "+skill.spiritOnUse,x+67,y+44,MUTED);
        label(d,"ОСОБЕННОСТИ",x+10,y+71,color);
        d.fill(x+95,y+75,x+222,y+76,RULE);
        switch (skill) {
            case BLOCK -> {
                label(d,"−60% получаемого урона",x+10,y+85,PAPER);
                label(d,"ПРИ БЛОКЕ",x+10,y+108,color);
                row(d,x,y+121,0,0,PAPER,SPIRIT_GAIN,RETURN_TREMOR);
            }
            case BLOCK_TREMOR -> {
                label(d,"АТАКИ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                row(d,x,y+121,1,10,PAPER,COUNTER_TREMOR,PROVOCATION);
            }
            case FAULT_BEAT, FOURTH_ECHO, UNDERTOW -> {
                var combo=skill.hands;
                for(int i=0;i<combo.clock.count();i++){
                    int top=y+121+i*16;
                    if(combo.provoke(i))row(d,x,top,i+1,combo.damage,color,ONE_TREMOR,PROVOCATION);
                    else if(combo.vulnerability(i)>0)row(d,x,top,i+1,combo.damage,color,VULNERABILITY);
                    else if(combo.tremor>0)row(d,x,top,i+1,combo.damage,PAPER,combo.tremor==1?ONE_TREMOR:TWO_TREMOR);
                    else row(d,x,top,i+1,combo.damage,PAPER);
                }
            }
            case STORM_WING -> {
                label(d,"Копьё",x+10,y+83,PAPER);
                label(d,"+0,5 к серии за ед. СД выше 0",x+10,y+95,color);
                if(over(x+8,y+92,216,14))hint="СД при запуске. Бонус делится поровну между тремя ударами.";
                label(d,"АТАКИ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                row(d,x,y+121,1,10,PAPER,BLEED_TWO);
                row(d,x,y+137,2,10,PAPER);
                row(d,x,y+153,3,10,PAPER,BLEED_UP);
            }
            case BLOOD_SQUALL -> {
                label(d,"Лук",x+10,y+83,PAPER);
                label(d,"8 копий по ближайшим целям",x+10,y+95,color);
                label(d,"КАЖДОЕ КОПЬЁ  /  УРОН",x+10,y+108,color);
                row(d,x,y+121,1,com.lesha_top1972.basedefense.skill.CrimsonScore.DAMAGE,PAPER,BLEED_THREE);
            }
            case BLOOD_FEAST -> {
                label(d,"Кровавые клинки",x+10,y+83,PAPER);
                label(d,"АТАКИ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                for(int i=0;i<7;i++){
                    int top=y+121+16*i;
                    if(com.lesha_top1972.basedefense.skill.CrimsonScore.units(i)>0)row(d,x,top,i+1,6,PAPER,BLEED_THREE);
                    else if(com.lesha_top1972.basedefense.skill.CrimsonScore.raises(i))row(d,x,top,i+1,6,color,BLEED_UP);
                    else row(d,x,top,i+1,6,PAPER);
                }
            }
            case METAL_RING -> {
                label(d,"Двуручный молот",x+10,y+85,PAPER);
                label(d,"АТАКИ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                for(int i=0;i<3;i++) row(d,x,y+121+i*16,i+1,
                        com.lesha_top1972.basedefense.skill.MetalRing.damage(i),PAPER,RING_TREMOR);
            }
            case SPACE_RIFT -> {
                label(d,"Любая катана",x+10,y+85,PAPER);
                label(d,"АТАКА  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                d.fill(x+8,y+121,x+224,y+150,INK);
                label(d,"01",x+12,y+125,MUTED);
                label(d,"30",x+35,y+125,GOLD);
                label(d,"+1 Связывание",x+60,y+125,PAPER);
                label(d,"+10 Забытые воспоминания",x+60,y+138,color);
                if (over(x+58,y+121,164,14)) hint="Цель теряет 10% скорости за единицу.";
                if (over(x+58,y+135,164,15)) hint="Себе при использовании. Хранятся до смерти. Пока без действия.";
            }
            case SEVERANCE -> {
                label(d,"Любая катана",x+10,y+85,PAPER);
                label(d,"ПРОХОДЫ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                for (int i=0;i<2;i++) {
                    int top=y+121+16*i;
                    d.fill(x+8,top,x+224,top+15,INK);
                    label(d,"0"+(i+1),x+12,top+4,MUTED);
                    label(d,"5 × 3",x+35,top+4,GOLD);
                    if (i==1) {
                        label(d,"+1 Уязвимость",x+78,top+4,PAPER);
                        if(over(x+75,top,145,15)) hint="Получаемый урон увеличен на 10%.";
                    }
                }
            }
            case STRENGTH_TEST -> {
                label(d,"+2% урона за ед. Внутренней силы",x+10,y+84,PAPER);
                label(d,"+25% урона при полном барабане",x+10,y+95,PAPER);
                label(d,"АТАКИ  /  БАЗОВЫЙ УРОН",x+10,y+108,color);
                for (int i=0;i<TestSequence.COUNT;i++) {
                    int damage=(int)TestSequence.damage(i,1);
                    int top=y+121+16*i;
                    switch (i) {
                        case 0 -> row(d,x,top,1,damage,PAPER,IGNITION);
                        case 3 -> row(d,x,top,4,damage,PAPER,TEST_TREMOR);
                        case 4 -> row(d,x,top,5,damage,color,PROVOCATION,VULNERABILITY);
                        default -> row(d,x,top,i+1,damage,PAPER);
                    }
                }
            }
        }
        String action;
        if (confirmed!=0) action=oldLevel==4?"Максимальный уровень":oldLevel==0?"Навык изучен":"Уровень повышен до "+RANK[level];
        else if (choosing) action=level==0?"Изучить   I":level==4?"IV  •  Потратить без улучшения":"Улучшить   "+RANK[level]+" → "+RANK[level+1];
        else action=slot<0?"Уровень   "+RANK[level]+" / IV":locked()?"Смена недоступна":"Установить в слот "+(slot+1);
        boolean enabled=choosing?selected<0:slot>=0 && !locked();
        boolean hot=enabled && over(x+8,y+221,216,23);
        int button=choosing && level==4?RED:color;
        d.fill(x+8,y+221,x+224,y+244,hot?button:INK);
        center(d,action,x+116,y+229,hot?INK:button);
    }

    private record Effect(int mark,String label,String tip) {}
    private static final String TREMOR_TIP="Тремор накапливается на цели и расходуется при провокации.";
    private static final Effect SPIRIT_GAIN=new Effect(-1,"+5 СД",null);
    private static final String BLEED_TIP="Каждая единица длится 10 с. За попадание носитель теряет 1–4 ОЗ по уровню эффекта.";
    private static final Effect BLEED_TWO=new Effect(1,"+2 Кровотёка",BLEED_TIP);
    private static final Effect BLEED_THREE=new Effect(1,"+3 Кровотёка",BLEED_TIP);
    private static final Effect BLEED_UP=new Effect(1,"+1 ур. Кровотёка","Повышает уровень до IV без продления эффекта.");
    private static final Effect ONE_TREMOR=new Effect(0,"+1 Тремор",TREMOR_TIP);
    private static final Effect TWO_TREMOR=new Effect(0,"+2 Тремора",TREMOR_TIP);
    private static final Effect RING_TREMOR=new Effect(0,"+3 Тремора",TREMOR_TIP);
    private static final Effect RETURN_TREMOR=new Effect(0,"+3 Тремора атакующему",TREMOR_TIP);
    private static final Effect COUNTER_TREMOR=new Effect(0,"+6 Тремора",TREMOR_TIP);
    private static final Effect TEST_TREMOR=new Effect(0,"+"+TestSequence.STACKS+" Тремора",TREMOR_TIP);
    private static final Effect PROVOCATION=new Effect(0,"Провокация тремора",PROVOKE);
    private static final Effect IGNITION=new Effect(2,"Зажигание тремора",
            "Весь Тремор цели превращается в Тремор-ожог.");
    private static final Effect VULNERABILITY=new Effect(9,"+2 Уязвимости",
            "Две единицы Уязвимости увеличивают получаемый урон на 20%.");

    // One number and damage value per hit, even when it applies multiple effects.
    private void row(DrawContext d,int x,int y,int hit,int damage,int color,Effect... effects) {
        int height=15*Math.max(1,effects.length);
        d.fill(x+8,y,x+224,y+height,over(x+8,y,216,height)?RULE:INK);
        if (hit>0) {
            int baseline=y+(height-8)/2;
            label(d,"0"+hit,x+12,baseline,MUTED);
            right(d,Integer.toString(damage),x+52,baseline,GOLD);
            d.fill(x+57,y+3,x+58,y+height-3,RULE);
        }
        int left=x+(hit>0?63:12);
        for (int i=0;i<effects.length;i++) {
            Effect effect=effects[i];
            int top=y+15*i;
            if (effect.mark>=0)
                d.drawTexture(MARKS,left,top+1,(effect.mark%6)*13,(effect.mark/6)*13,13,13,78,65);
            label(d,effect.label,left+15,top+4,color);
            if (over(left,top,x+224-left,15)) hint=effect.tip;
        }
    }

    private void equip(int pos,String id) {
        if (locked()) return;
        var buf=PacketByteBufs.create();
        buf.writeVarInt(pos);
        buf.writeString(id);
        ClientPlayNetworking.send(SkillBook.EQUIP,buf);
        slot=-1;
        focus=Skill.byId(id);
        client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(),.55f,1.1f);
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        locate(x,y);
        if (button==0 && over(W-32,4,24,23)) { close(); return true; }
        if (book!=null) {
            if (button!=0 || selected>=0 || Util.getMeasuringTimeMs()-opened<240) return true;
            for (int i=0;i<2;i++) if (over(20+i*240,252,216,23)) {
                selected=i;
                oldLevel=rank(i==0?book.first:book.second);
                var buf=PacketByteBufs.create();
                buf.writeUuid(book.token);
                buf.writeBoolean(i==1);
                ClientPlayNetworking.send(SkillBook.PICK,buf);
                break;
            }
            return true;
        }
        if (slot<0) {
            for (int i=0;i<5;i++) if (over(slotX(i),227,36,36)) {
                if (button==1) equip(i,"");
                if (button==0) { slot=i; focus=Skill.byId(SkillClient.SLOTS[i]); }
                return true;
            }
        } else if (button==0) {
            if (over(20,252,95,28)) { slot=-1; focus=null; return true; }
            int top=65, pitch=listPitch();
            for (Skill skill:Skill.values()) {
                if (!listed(skill)) continue;
                if (over(22,top,212,pitch-2)) { focus=skill; return true; }
                top+=pitch;
            }
            if (focus!=null && over(260,254,216,23)) equip(slot,focus.id);
        }
        return true;
    }
}
