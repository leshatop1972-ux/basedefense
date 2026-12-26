package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** Scientific UI with a live process display; slots and status are synced by vanilla screen handlers. */
final class LabScreen extends HandledScreen<LabScreenHandler> {
    private static final int BG=0xff101a20, WELL=0xff0c1419, LINE=0xff3a555e, TEXT=0xffe1eef0, MUTED=0xff9bb3bc, TEAL=0xff86d9c9;
    private static final String P="screen.basedefense.chemistry.lab.";
    private ButtonWidget start;
    LabScreen(LabScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler,inventory,title); backgroundWidth=LabScreenHandler.W; backgroundHeight=LabScreenHandler.H;
    }
    private static Text t(String key,Object... args) { return Text.translatable(P+key,args); }
    @Override protected void init() {
        super.init();
        start=addDrawableChild(ButtonWidget.builder(t("start"), btn -> {
            if (client!=null && client.interactionManager!=null) client.interactionManager.clickButton(handler.syncId,0);
        }).dimensions(x+124,y+91,111,19).build());
    }
    @Override protected void handledScreenTick() { super.handledScreenTick(); start.active=handler.status()==LabBlockEntity.READY && !handler.busy(); }
    @Override protected void drawForeground(DrawContext ctx,int mx,int my) {
        ctx.drawText(textRenderer,textRenderer.trimToWidth(title.getString(),196),34,9,TEXT,false);
        ctx.drawText(textRenderer,t("input"),12,32,MUTED,false);
        ctx.drawText(textRenderer,t("output"),123,32,MUTED,false);
        ctx.drawText(textRenderer,t("inventory"),44,130,MUTED,false);
        if(handler.kind()==LabEquipment.Kind.REACTION) {
            ctx.drawText(textRenderer,"A",27,74,TEAL,false); ctx.drawText(textRenderer,"B",67,74,TEAL,false);
        } else ctx.drawText(textRenderer,t("single"),24,74,MUTED,false);
        String status=t("status."+handler.status()).getString();
        ctx.drawText(textRenderer,textRenderer.trimToWidth(status,222),12,114,handler.status()==0?TEAL:MUTED,false);
        String progress=handler.busy() ? Math.max(1,(handler.remaining()+19)/20)+" s" : "—";
        ctx.drawText(textRenderer,progress,12,94,TEAL,false);
    }
    private void rect(DrawContext ctx,int a,int b,int w,int h,int fill) {
        ctx.fill(x+a,y+b,x+a+w,y+b+h,fill); ctx.drawBorder(x+a,y+b,w,h,LINE);
    }
    @Override protected void drawBackground(DrawContext ctx,float delta,int mx,int my) {
        rect(ctx,0,0,backgroundWidth,backgroundHeight,BG);
        rect(ctx,5,4,238,24,0xff1c3038);
        ctx.drawItem(new ItemStack(LabEquipment.block(handler.kind())),x+11,y+7);
        rect(ctx,10,41,95,46,WELL); rect(ctx,118,38,120,45,WELL);
        for(int i=0;i<2;i++) {
            int sx=i==0?24:64;
            rect(ctx,sx-1,52,18,18,i==1&&handler.kind()!=LabEquipment.Kind.REACTION?0xff1d262b:0xff263841);
            if(i==1&&handler.kind()!=LabEquipment.Kind.REACTION) {
                ctx.fill(x+sx+2,y+57,x+sx+14,y+59,LINE);
            }
        }
        for(int i=0;i<12;i++) rect(ctx,122+(i%6)*19,42+(i/6)*19,18,18,0xff23353d);
        rect(ctx,12,105,95,5,WELL);
        float frac=handler.duration()>0?1f-handler.remaining()/(float)handler.duration():0;
        int fill=MathHelper.clamp((int)(93*frac),0,93);
        if(handler.busy()) {
            ctx.fill(x+13,y+106,x+13+fill,y+109,TEAL);
            int pulse=(int)((System.currentTimeMillis()/75)%86);
            ctx.fill(x+15+pulse,y+46,x+19+pulse,y+48,TEAL);
        }
        ctx.fill(x+10,y+126,x+238,y+127,LINE);
        for(int r=0;r<3;r++) for(int c=0;c<9;c++) rect(ctx,43+c*18,141+r*18,18,18,0xff23353d);
        for(int c=0;c<9;c++) rect(ctx,43+c*18,199,18,18,0xff23353d);
    }
    @Override public void render(DrawContext ctx,int mx,int my,float delta) {
        renderBackground(ctx); super.render(ctx,mx,my,delta); drawMouseoverTooltip(ctx,mx,my);
    }
}
