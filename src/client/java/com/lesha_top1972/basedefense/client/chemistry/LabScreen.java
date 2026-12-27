package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** One shared visual language, six purpose-built workspaces. Only usable slots are displayed. */
final class LabScreen extends HandledScreen<LabScreenHandler> {
    private static final int BG=ChemistryPalette.PANEL,WELL=ChemistryPalette.SURFACE,LINE=ChemistryPalette.BORDER,
            TEXT=ChemistryPalette.TEXT,MUTED=ChemistryPalette.MUTED,SLOT=ChemistryPalette.SLOT;
    private static final String P="screen.basedefense.chemistry.lab.";
    private ButtonWidget start;
    private final LabLayout.Layout layout;
    private final int accent, dim;
    LabScreen(LabScreenHandler handler,PlayerInventory inventory,Text title) {
        super(handler,inventory,title);backgroundWidth=LabLayout.WIDTH;backgroundHeight=LabLayout.HEIGHT;
        layout=LabLayout.of(handler.kind());
        accent=switch(handler.kind()){
            case ANALYZER -> ChemistryPalette.ACCENT; case MORTAR -> 0xff785a30; case FILTER -> 0xff496651;
            case CENTRIFUGE -> 0xff625d40; case FRACTIONATOR -> 0xff804f32; case REACTION -> 0xff6b506c;
        };
        dim=blend(BG,accent,.13f);
    }
    private static int blend(int a,int b,float t) {
        int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t),g=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t),bl=(int)((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|(r<<16)|(g<<8)|bl;
    }
    private static Text t(String key,Object... args){return Text.translatable(P+key,args);}
    @Override protected void init() {
        super.init();
        start=addDrawableChild(new StartButton(x+76,y+105,96,18,t("action."+handler.kind().id),btn->{
            if(client!=null&&client.interactionManager!=null)client.interactionManager.clickButton(handler.syncId,0);
        }));
        start.active=handler.status()==LabBlockEntity.READY&&!handler.busy();
    }
    private final class StartButton extends ButtonWidget {
        StartButton(int xx,int yy,int w,int h,Text title,PressAction action) {
            super(xx,yy,w,h,title,action,DEFAULT_NARRATION_SUPPLIER);
        }
        @Override protected void renderButton(DrawContext ctx,int mx,int my,float delta){
            int fill=active?(isHovered()||isFocused()?blend(BG,accent,.23f):dim):WELL;
            ctx.fill(getX(),getY(),getX()+getWidth(),getY()+getHeight(),fill);
            ctx.drawBorder(getX(),getY(),getWidth(),getHeight(),active?accent:LINE);
            String s=textRenderer.trimToWidth(getMessage().getString(),getWidth()-6);
            ctx.drawText(textRenderer,s,getX()+(getWidth()-textRenderer.getWidth(s))/2,getY()+5,active?TEXT:MUTED,false);
        }
    }
    @Override protected void handledScreenTick(){super.handledScreenTick();start.active=handler.status()==LabBlockEntity.READY&&!handler.busy();}
    private void centerText(DrawContext ctx,Text text,int cx,int yy,int max,int color){
        String s=textRenderer.trimToWidth(text.getString(),max);
        ctx.drawText(textRenderer,s,cx-textRenderer.getWidth(s)/2,yy,color,false);
    }
    @Override protected void drawForeground(DrawContext ctx,int mx,int my){
        ctx.drawText(textRenderer,textRenderer.trimToWidth(title.getString(),198),33,9,TEXT,false);
        var inputs=layout.inputs();var outputs=layout.outputs();
        if(handler.kind()==LabEquipment.Kind.REACTION){
            centerText(ctx,Text.literal("A"),inputs[0].x()+8,inputs[0].y()-11,28,accent);
            centerText(ctx,Text.literal("B"),inputs[1].x()+8,inputs[1].y()-11,28,accent);
        } else centerText(ctx,t("single"),inputs[0].x()+8,inputs[0].y()-12,54,MUTED);
        int cx=(outputs[0].x()+outputs[outputs.length-1].x())/2+8;
        centerText(ctx,t(handler.kind()==LabEquipment.Kind.ANALYZER?"return":"output"),cx,outputs[0].y()-12,92,MUTED);
        ctx.drawText(textRenderer,t("inventory"),44,139,MUTED,false);
        String status=handler.busy()?t("remaining",Math.max(1,(handler.remaining()+19)/20)).getString():t("status."+handler.status()).getString();
        centerText(ctx,Text.literal(status),W()/2,128,220,handler.busy()||handler.status()==0?accent:MUTED);
    }
    private int W(){return backgroundWidth;}
    private void rect(DrawContext ctx,int a,int b,int w,int h,int fill,int border){
        ctx.fill(x+a,y+b,x+a+w,y+b+h,fill);ctx.drawBorder(x+a,y+b,w,h,border);
    }
    private void slot(DrawContext ctx,LabLayout.Point p,boolean input){
        rect(ctx,p.x()-1,p.y()-1,18,18,input?dim:SLOT,input?blend(LINE,accent,.5f):LINE);
    }
    private void fill(DrawContext c,int xx,int yy,int w,int h,int color){
        if(w>0&&h>0)c.fill(x+xx,y+yy,x+xx+w,y+yy+h,color);
    }
    private void line(DrawContext c,int x1,int y1,int x2,int y2,int color){
        int dx=Math.abs(x2-x1),dy=-Math.abs(y2-y1),sx=x1<x2?1:-1,sy=y1<y2?1:-1,err=dx+dy;
        while(true){fill(c,x1,y1,1,1,color);if(x1==x2&&y1==y2)break;int e=2*err;if(e>=dy){err+=dy;x1+=sx;}if(e<=dx){err+=dx;y1+=sy;}}
    }
    private void disc(DrawContext c,int cx,int cy,int radius,int color){
        for(int dy=-radius;dy<=radius;dy++){int n=(int)Math.sqrt(radius*radius-dy*dy);fill(c,cx-n,cy+dy,n*2+1,1,color);}
    }
    private void schematic(DrawContext c,float progress){
        int ax=layout.artX(),ay=layout.artY(),aw=layout.artW(),ah=layout.artH(),cx=ax+aw/2,cy=ay+ah/2;
        long frame=handler.busy()?System.currentTimeMillis()/65:0;
        int metal=ChemistryPalette.METAL,deep=ChemistryPalette.DEEP,glass=blend(WELL,accent,.18f),bright=ChemistryPalette.HIGHLIGHT;
        switch(handler.kind()){
            case ANALYZER -> {
                rect(c,ax,ay+2,aw,ah-4,ChemistryPalette.RAISED,LINE);
                rect(c,ax+5,ay+8,aw-10,ah-20,WELL,deep);
                for(int k=1;k<6;k++)fill(c,ax+6+k*(aw-12)/6,ay+9,1,ah-22,ChemistryPalette.GRID);
                for(int k=1;k<4;k++)fill(c,ax+6,ay+9+k*(ah-22)/4,aw-12,1,ChemistryPalette.GRID);
                int lastY=cy;
                for(int i=0;i<aw-13;i++){
                    int yy=cy+(int)(Math.sin(i*.33+frame*.22)*6+Math.sin(i*.89+frame*.15)*3);
                    if(i>0)line(c,ax+6+i-1,lastY,ax+6+i,yy,handler.busy()?accent:ChemistryPalette.METAL);
                    lastY=yy;
                }
                if(handler.busy())fill(c,ax+6+(int)((aw-13)*progress),ay+10,2,ah-24,accent);
                fill(c,ax+8,ay+ah-9,24,2,metal);fill(c,ax+aw-15,ay+ah-10,6,4,handler.busy()?accent:glass);
            }
            case MORTAR -> {
                int bottom=ay+ah-8,l=cx-34,r=cx+34;
                // Ceramic bowl with beveled walls and moving pestle.
                fill(c,l-2,bottom-1,72,4,deep);fill(c,l+9,bottom-9,50,9,0xff9b9c8d);
                for(int i=0;i<15;i++)fill(c,l+i/2,bottom-26+i,68-i,1,i<3?0xffe1dbc0:0xffb9b9a5);
                fill(c,l,bottom-28,68,4,0xffe4ddc5);fill(c,l+7,bottom-26,54,2,0xff726d60);
                if(handler.busy())for(int i=0;i<12;i++){int k=(i*13+(int)frame)%48;fill(c,l+10+k,bottom-23+(i%3),2,2,accent);}
                int stroke=handler.busy()?(int)(3+3*Math.sin(frame*.65)):0;
                for(int yy=0;yy<29;yy++)fill(c,cx-4+(29-yy)/4,ay+7+yy+stroke,8,1,yy%5==0?metal:0xff989a90);
                rect(c,cx+3,ay+3+stroke,12,10,deep,metal);
            }
            case FILTER -> {
                int fx=cx-18,top=ay+4;
                fill(c,ax+8,top+2,3,ah-10,metal);fill(c,ax+6,ay+ah-5,aw-12,3,deep);
                rect(c,fx-8,top,52,19,glass,metal);fill(c,fx-5,top+8,46,8,blend(glass,accent,.5f));fill(c,fx-3,top+3,2,11,bright);
                for(int i=0;i<12;i++)fill(c,fx-6+i,top+19+i,48-2*i,1,i<3?metal:glass);
                fill(c,cx+1,top+31,5,9,metal);fill(c,cx+2,top+32,3,7,accent);
                rect(c,fx-4,top+45,44,18,glass,metal);
                fill(c,fx-2,top+57,40,4+(int)(3*progress),blend(accent,glass,.5f));
                if(handler.busy())fill(c,cx+2,top+39+(int)(frame%5),2,3,bright);
                line(c,ax+11,top+7,fx-8,top+7,metal);line(c,ax+11,top+33,cx+1,top+33,metal);
            }
            case CENTRIFUGE -> {
                int radius=29; disc(c,cx,cy,radius,metal);disc(c,cx,cy,radius-2,deep);disc(c,cx,cy,radius-5,WELL);
                disc(c,cx,cy,radius-8,glass);disc(c,cx,cy,radius-10,deep);
                double rotation=handler.busy()?frame*.47:0;
                for(int i=0;i<6;i++){
                    double a=rotation+i*Math.PI/3;int xx=cx+(int)(17*Math.cos(a)),yy=cy+(int)(17*Math.sin(a));
                    line(c,cx,cy,xx,yy,metal);disc(c,xx,yy,5,glass);disc(c,xx,yy,3,handler.busy()?accent:metal);
                }
                disc(c,cx,cy,7,metal);disc(c,cx,cy,4,accent);
                fill(c,cx-22,ay+ah-2,44,2,deep);
            }
            case FRACTIONATOR -> {
                int tx=cx-25,ty=ay+5;
                rect(c,tx,ty,38,ah-10,deep,metal);fill(c,tx+3,ty+4,32,ah-18,glass);
                for(int n=0;n<4;n++){
                    int yy=ty+9+n*14;
                    fill(c,tx+3,yy,32,2,metal);fill(c,tx+4,yy+3,30,5,blend(glass,accent,.18f+n*.14f));
                    line(c,tx+38,yy,ax+aw-7,yy,metal);fill(c,ax+aw-10,yy-2,5,5,accent);
                    if(handler.busy())fill(c,tx+7+(int)((frame+n*7)%24),yy+3,2,3,bright);
                }
                fill(c,tx+11,ty-4,16,4,metal);fill(c,tx+14,ty+ah-10,10,3,accent);
                line(c,tx-7,ty+ah-18,tx,ty+ah-18,metal);
            }
            case REACTION -> {
                int fx=cx,fy=ay+5,base=ay+ah-5;
                rect(c,fx-8,fy,16,21,glass,metal);fill(c,fx-10,fy,20,3,bright);
                for(int yy=0;yy<29;yy++){
                    int half=8+yy/2;
                    fill(c,fx-half,fy+20+yy,half*2,1,metal);
                    fill(c,fx-half+2,fy+20+yy,half*2-4,1,yy>10?blend(glass,accent,.55f):glass);
                }
                fill(c,fx-22,fy+49,44,3,metal);fill(c,fx-24,base,48,3,deep);
                if(handler.busy())for(int n=0;n<7;n++){
                    int xx=fx-12+(n*9)%25,yy=fy+46-(int)((frame+n*5)%18);
                    fill(c,xx,yy,2,2,bright);
                }
                line(c,ax+1,cy-12,fx-10,cy-12,LINE);line(c,ax+1,cy+11,fx-12,cy+11,LINE);
                line(c,fx+23,cy+8,ax+aw-1,cy+8,LINE);
            }
        }
    }
    @Override protected void drawBackground(DrawContext ctx,float delta,int mx,int my){
        rect(ctx,0,0,W(),backgroundHeight,BG,LINE);
        fill(ctx,1,1,W()-2,26,ChemistryPalette.RAISED);fill(ctx,2,2,3,23,accent);
        ctx.drawItem(new ItemStack(LabEquipment.block(handler.kind())),x+10,y+5);
        for(var p:layout.inputs())slot(ctx,p,true);
        for(var p:layout.outputs())slot(ctx,p,false);
        float progress=handler.duration()>0?MathHelper.clamp(1f-handler.remaining()/(float)handler.duration(),0f,1f):0;
        schematic(ctx,progress);
        fill(ctx,8,124,W()-16,2,WELL);
        if(handler.busy())fill(ctx,8,124,(int)((W()-16)*progress),2,accent);
        fill(ctx,12,136,W()-24,1,LINE);
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)rect(ctx,LabLayout.INVENTORY_X-1+c*18,LabLayout.INVENTORY_Y-1+r*18,18,18,SLOT,LINE);
        for(int c=0;c<9;c++)rect(ctx,LabLayout.INVENTORY_X-1+c*18,LabLayout.INVENTORY_Y+57,18,18,SLOT,LINE);
    }
    @Override public void render(DrawContext ctx,int mx,int my,float delta){
        renderBackground(ctx);super.render(ctx,mx,my,delta);drawMouseoverTooltip(ctx,mx,my);
    }
}
