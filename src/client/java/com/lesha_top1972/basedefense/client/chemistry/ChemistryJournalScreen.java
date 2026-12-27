package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.*;
import java.text.Normalizer;
import java.util.function.BooleanSupplier;

/** A searchable, linked catalog. Only knowledge present in the shared server snapshot is shown. */
final class ChemistryJournalScreen extends Screen {
    private static final String P="screen.basedefense.chemistry.";
    private static final String[] TABS={"sources","substances","reactions","equipment"};
    private static final String[] SOURCE_FILTERS={"all","minerals","liquids","gases","organic"};
    private static final String[] SUBSTANCE_FILTERS={"all","solid","liquid","gas"};
    private static final int PANEL=ChemistryPalette.PANEL,LIST=ChemistryPalette.SURFACE,RAISED=ChemistryPalette.RAISED,
            LINE=ChemistryPalette.BORDER,TEXT=ChemistryPalette.TEXT,MUTE=ChemistryPalette.MUTED,
            ACCENT=ChemistryPalette.ACCENT,SELECT=ChemistryPalette.SELECTED,AMBER=ChemistryPalette.WARNING;
    private static final int ROW=24;
    private List<ChemistryJournalState.Discovery> entries;
    private Set<String> analyses,experiments;
    private record Entry(String id,Text name,ItemStack icon,String group){}
    private record Link(int x,int y,int w,int h,int target,String id){}
    private final List<Link> links=new ArrayList<>();
    private List<Entry> visible=List.of();
    private int tab,filter,first,detailScroll,detailMax;
    private String selected,query="";
    private int left,top,pw,ph,cx,cw,cy,ch,lw,dx,dw,capacity;
    private int mouseX,mouseY;
    private TextFieldWidget search;
    private CatalogButton previous,next;
    private final CatalogButton[] filters=new CatalogButton[5];

    ChemistryJournalScreen(List<ChemistryJournalState.Discovery> initial, Set<String> analyses,Set<String> experiments) {
        super(Text.translatable(P+"catalog_title"));
        entries=List.copyOf(initial);this.analyses=Set.copyOf(analyses);this.experiments=Set.copyOf(experiments);
    }
    void update(List<ChemistryJournalState.Discovery> snapshot,Set<String> analyses,Set<String> experiments){
        entries=List.copyOf(snapshot);this.analyses=Set.copyOf(analyses);this.experiments=Set.copyOf(experiments);
        refresh();
    }
    private static Text t(String key,Object... args){return Text.translatable(P+key,args);}
    private static Text sourceName(String id){return t("source."+id);}
    private Set<String> knownSubstances(){
        Set<String> result=new LinkedHashSet<>();
        for(LabData.Source source:LabData.sources())if(analyses.contains(source.id()))result.addAll(source.components());
        for(String id:experiments){LabData.Experiment e=LabData.experiment(id);if(e!=null){result.add(e.a());result.add(e.b());result.add(e.output());}}
        return result;
    }
    private String[] categories(){return tab==0?SOURCE_FILTERS:tab==1?SUBSTANCE_FILTERS:new String[0];}
    private static String normalized(String value){return Normalizer.normalize(value,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
    private List<Entry> list(){
        List<Entry> result=new ArrayList<>();
        switch(tab){
            case 0 -> {
                Set<String> seen=new LinkedHashSet<>();for(var e:entries)seen.add(e.source());seen.addAll(analyses);
                for(String id:seen)if(Chemistry.knownSource(id))
                    result.add(new Entry(id,sourceName(id),ChemistrySamples.displayStack(id),ChemistrySamples.category(id)));
            }
            case 1 -> {
                Set<String> known=knownSubstances();
                for(LabData.Substance s:LabData.substances())if(known.contains(s.id()))
                    result.add(new Entry(s.id(),s.item().getName(),new ItemStack(s.item()),s.phase()));
            }
            case 2 -> {
                for(LabData.Experiment e:LabData.experiments())if(experiments.contains(e.id()))
                    result.add(new Entry(e.id(),LabData.substance(e.output()).item().getName(),LabData.product(e.output()),""));
            }
            case 3 -> {
                List<Item> items=new ArrayList<>(ChemistrySamples.tools());items.addAll(LabEquipment.items());
                for(Item item:items)result.add(new Entry(Registries.ITEM.getId(item).getPath(),item.getName(),new ItemStack(item),""));
            }
        }
        String needle=normalized(query.strip());
        String[] cat=categories();
        if(filter>0&&filter<cat.length)result.removeIf(e->!e.group().equals(cat[filter]));
        if(!needle.isEmpty())result.removeIf(e->{
            if(normalized(e.name().getString()).contains(needle))return false;
            LabData.Substance s=tab==1?LabData.substance(e.id()):null;
            return s==null||!normalized(s.formula()).contains(needle);
        });
        if(tab!=3)result.sort(Comparator.comparing(e->e.name().getString().toLowerCase(Locale.ROOT)));
        return result;
    }
    @Override protected void init(){
        pw=Math.min(492,width-12);ph=Math.min(294,height-12);
        left=(width-pw)/2;top=(height-ph)/2;cx=left+9;cw=pw-18;
        lw=Math.max(96,Math.min(180,(cw-7)*40/100));dx=cx+lw+7;dw=cw-lw-7;
        int nw=cw/TABS.length;
        for(int i=0;i<TABS.length;i++){
            final int index=i;
            addDrawableChild(new CatalogButton(cx+i*nw,top+29,nw-2,19,t("tab."+TABS[i]),b->switchTab(index),()->tab==index));
        }
        search=addDrawableChild(new TextFieldWidget(textRenderer,cx+6,top+58,cw-12,13,t("journal.search")));
        search.setDrawsBackground(false); search.setEditableColor(TEXT); search.setUneditableColor(MUTE);
        search.setMaxLength(80);search.setText(query);search.setSuggestion(query.isEmpty()?t("journal.search").getString():null);
        search.setChangedListener(s->{query=s;first=0;selected=null;detailScroll=0;search.setSuggestion(s.isEmpty()?t("journal.search").getString():null);refresh();});
        for(int i=0;i<filters.length;i++){
            final int f=i;
            filters[i]=addDrawableChild(new CatalogButton(cx,top+75,24,15,Text.empty(),b->{filter=f;first=0;selected=null;detailScroll=0;refresh();},()->filter==f));
        }
        int foot=top+ph-22;
        previous=addDrawableChild(new CatalogButton(cx,foot,21,16,Text.literal("‹"),b->move(-capacity),()->false));
        next=addDrawableChild(new CatalogButton(cx+25,foot,21,16,Text.literal("›"),b->move(capacity),()->false));
        addDrawableChild(new CatalogButton(left+pw-64,foot,55,16,t("close"),b->close(),()->false));
        reflow();refresh();
    }
    private void reflow(){
        String[] cat=categories();cy=top+(cat.length==0?76:94);ch=Math.max(ROW,top+ph-28-cy);
        capacity=Math.max(1,ch/ROW);
        for(int i=0;i<filters.length;i++){
            CatalogButton b=filters[i];if(b==null)continue;b.visible=i<cat.length;
            if(b.visible){int w=cw/cat.length;b.setX(cx+i*w);b.setWidth(w-2);
                b.setMessage(t((tab==0||i==0?"filter.":"journal.filter.")+cat[i]));}
        }
    }
    private void switchTab(int nextTab){
        if(tab==nextTab)return;
        tab=nextTab;filter=0;first=0;detailScroll=0;detailMax=0;selected=null;query="";
        search.setText("");search.setFocused(false);reflow();refresh();
    }
    private void navigate(int nextTab,String id){
        switchTab(nextTab);filter=0;query="";search.setText("");search.setFocused(false);reflow();
        visible=list();int index=-1;
        for(int i=0;i<visible.size();i++)if(visible.get(i).id().equals(id)){index=i;break;}
        if(index>=0){selected=id;first=Math.min(index,Math.max(0,visible.size()-capacity));detailScroll=0;}
        refresh();
    }
    private void move(int delta){
        first=MathHelper.clamp(first+delta,0,Math.max(0,visible.size()-capacity));
        refresh();
    }
    private void refresh(){
        visible=list();first=MathHelper.clamp(first,0,Math.max(0,visible.size()-capacity));
        if(visible.stream().noneMatch(e->e.id().equals(selected))){
            selected=visible.isEmpty()?null:visible.get(first).id();detailScroll=0;detailMax=0;
        }
        if(previous!=null){previous.active=first>0;next.active=first+capacity<visible.size();}
    }
    @Override public void render(DrawContext ctx,int mx,int my,float delta){
        mouseX=mx;mouseY=my;links.clear();renderBackground(ctx);
        ctx.fill(left-2,top-2,left+pw+2,top+ph+2,0x70000000);
        ctx.fill(left,top,left+pw,top+ph,PANEL);ctx.drawBorder(left,top,pw,ph,LINE);
        ctx.fill(left+1,top+1,left+pw-1,top+25,RAISED);ctx.fill(left+2,top+2,left+4,top+24,ACCENT);
        ctx.drawItem(new ItemStack(Chemistry.JOURNAL),left+10,top+5);
        ctx.drawText(textRenderer,getTitle(),left+32,top+8,TEXT,false);
        ctx.fill(cx,top+53,cx+cw,top+71,LIST);
        ctx.drawBorder(cx,top+53,cw,18,search.isFocused()?ACCENT:LINE);
        ctx.fill(cx,cy,cx+lw,cy+ch,LIST);ctx.fill(dx,cy,dx+dw,cy+ch,LIST);
        ctx.enableScissor(cx,cy,cx+lw,cy+ch);
        if(visible.isEmpty())ctx.drawTextWrapped(textRenderer,query.isEmpty()?t("empty."+TABS[tab]):t("no_matches"),cx+8,cy+8,lw-16,MUTE);
        for(int i=first;i<Math.min(first+capacity,visible.size());i++){
            Entry e=visible.get(i);int yy=cy+(i-first)*ROW;
            boolean sel=e.id().equals(selected),hover=mx>=cx&&mx<cx+lw&&my>=yy&&my<yy+ROW;
            if(sel||hover)ctx.fill(cx+1,yy+1,cx+lw-1,yy+ROW-1,sel?SELECT:RAISED);
            if(sel)ctx.fill(cx+1,yy+1,cx+3,yy+ROW-1,ACCENT);
            ctx.drawItem(e.icon(),cx+6,yy+4);
            int reserve=tab==0?9:0;
            String name=textRenderer.trimToWidth(e.name().getString(),lw-33-reserve);
            ctx.drawText(textRenderer,name,cx+27,yy+8,TEXT,false);
            if(tab==0){int clr=analyses.contains(e.id())?ACCENT:0xff999c91;ctx.fill(cx+lw-8,yy+10,cx+lw-4,yy+14,clr);}
        }
        ctx.disableScissor();
        Entry e=visible.stream().filter(x->x.id().equals(selected)).findFirst().orElse(null);
        if(e!=null)detail(ctx,e);
        int end=Math.min(first+capacity,visible.size());
        if(end>0)ctx.drawText(textRenderer,(first+1)+"–"+end+" / "+visible.size(),cx+51,top+ph-18,MUTE,false);
        super.render(ctx,mx,my,delta);
    }
    private void detail(DrawContext ctx,Entry e){
        int x=dx+8,w=dw-16,y=cy+8-detailScroll;
        ctx.enableScissor(dx+2,cy+2,dx+dw-2,cy+ch-2);
        ctx.getMatrices().push();ctx.getMatrices().translate(x,y,0);ctx.getMatrices().scale(2f,2f,1);ctx.drawItem(e.icon(),0,0);ctx.getMatrices().pop();
        int titleEnd=wrapped(ctx,e.name(),x+39,y+3,w-39,TEXT);
        if(tab==1){
            LabData.Substance s=LabData.substance(e.id());
            if(s!=null&&!s.formula().isEmpty())titleEnd=wrapped(ctx,Text.literal(s.formula()),x+39,titleEnd+2,w-39,ACCENT);
        }
        y=Math.max(y+39,titleEnd+7);
        switch(tab){
            case 0 -> y=sourceDetail(ctx,e.id(),x,y,w);
            case 1 -> y=substanceDetail(ctx,e.id(),x,y,w);
            case 2 -> y=reactionDetail(ctx,e.id(),x,y,w);
            case 3 -> y=wrapped(ctx,t("tool."+e.id()),x,y,w,TEXT);
        }
        ctx.disableScissor();
        detailMax=Math.max(0,y+detailScroll+8-(cy+ch));
        detailScroll=MathHelper.clamp(detailScroll,0,detailMax);scrollbar(ctx);
    }
    private int sourceDetail(DrawContext ctx,String id,int x,int y,int w){
        LabData.Source source=LabData.source(id);
        y=wrapped(ctx,t("desc."+id),x,y,w,MUTE)+9;
        if(source==null)return y;
        y=section(ctx,t("journal.separation"),x,y,w);
        y=wrapped(ctx,method(source),x,y,w,TEXT)+9;
        y=section(ctx,t("journal.composition"),x,y,w);
        if(!analyses.contains(id))return wrapped(ctx,t("journal.analyze_first"),x,y,w,AMBER);
        for(String part:source.components()){
            LabData.Substance substance=LabData.substance(part);
            if(substance!=null)y=linkRow(ctx,new ItemStack(substance.item()),substance.item().getName(),null,x,y,w,1,part);
        }
        return y;
    }
    private Text method(LabData.Source source){
        Text device=LabEquipment.block(source.separator()).getName();
        return LabData.mineral(source.id())?LabEquipment.block(LabEquipment.Kind.MORTAR).getName().copy().append(" → ").append(device):device;
    }
    private int substanceDetail(DrawContext ctx,String id,int x,int y,int w){
        y=section(ctx,t("journal.obtain"),x,y,w);
        boolean any=false;
        for(LabData.Source source:LabData.sources()){
            if(!analyses.contains(source.id())||!source.components().contains(id))continue;
            y=linkRow(ctx,ChemistrySamples.displayStack(source.id()),sourceName(source.id()),method(source),x,y,w,0,source.id());any=true;
        }
        for(LabData.Experiment e:LabData.experiments())if(experiments.contains(e.id())&&e.output().equals(id)){
            Text ingredients=LabData.substance(e.a()).item().getName().copy().append(" + ").append(LabData.substance(e.b()).item().getName());
            y=linkRow(ctx,new ItemStack(LabEquipment.block(LabEquipment.Kind.REACTION)),ingredients,LabEquipment.block(LabEquipment.Kind.REACTION).getName(),x,y,w,2,e.id());any=true;
        }
        if(!any)y=wrapped(ctx,t("journal.no_sources"),x,y,w,MUTE);
        return y;
    }
    private int reactionDetail(DrawContext ctx,String id,int x,int y,int w){
        LabData.Experiment e=LabData.experiment(id);if(e==null)return y;
        y=wrapped(ctx,LabEquipment.block(LabEquipment.Kind.REACTION).getName(),x,y,w,ACCENT)+8;
        y=section(ctx,t("journal.ingredients"),x,y,w);
        for(String part:List.of(e.a(),e.b())){LabData.Substance s=LabData.substance(part);if(s!=null)y=linkRow(ctx,LabData.product(part),s.item().getName(),null,x,y,w,1,part);}
        y+=7;y=section(ctx,t("journal.product"),x,y,w);
        LabData.Substance result=LabData.substance(e.output());
        return linkRow(ctx,LabData.product(e.output()),result.item().getName(),null,x,y,w,1,e.output());
    }
    private int section(DrawContext ctx,Text name,int x,int y,int w){
        ctx.fill(x,y,x+w,y+1,LINE);ctx.drawText(textRenderer,name,x,y+5,ACCENT,false);return y+18;
    }
    private int linkRow(DrawContext ctx,ItemStack stack,Text title,Text extra,int x,int y,int w,int to,String id){
        int tx=x+22,tw=Math.max(20,w-29);
        int lines=textRenderer.wrapLines(title,tw).size();
        int more=extra==null?0:textRenderer.wrapLines(extra,tw).size();
        int h=Math.max(23,5+(lines+more)*11+(extra==null?0:2));
        boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=Math.max(y,cy+2)&&mouseY<Math.min(y+h,cy+ch-2);
        if(hover)ctx.fill(x,y,x+w,y+h,RAISED);
        ctx.drawItem(stack,x+1,y+3);
        int yy=wrapped(ctx,title,tx,y+3,tw,TEXT);
        if(extra!=null)wrapped(ctx,extra,tx,yy+1,tw,MUTE);
        ctx.drawText(textRenderer,"›",x+w-6,y+5,ACCENT,false);
        if(y+h>cy+2&&y<cy+ch-2)links.add(new Link(x,Math.max(y,cy+2),w,Math.min(y+h,cy+ch-2)-Math.max(y,cy+2),to,id));
        return y+h+1;
    }
    private int wrapped(DrawContext ctx,Text value,int x,int y,int w,int color){
        for(OrderedText line:textRenderer.wrapLines(value,Math.max(12,w))){ctx.drawText(textRenderer,line,x,y,color,false);y+=11;}return y;
    }
    private void scrollbar(DrawContext ctx){
        if(detailMax<=0)return;
        int h=ch-6,bar=Math.max(9,h*h/(h+detailMax)),pos=(h-bar)*detailScroll/detailMax;
        ctx.fill(dx+dw-3,cy+3,dx+dw-2,cy+3+h,LINE);ctx.fill(dx+dw-3,cy+3+pos,dx+dw-2,cy+3+pos+bar,ACCENT);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(super.mouseClicked(x,y,button))return true;
        if(button!=0)return false;
        if(x>=cx&&x<cx+lw&&y>=cy&&y<cy+ch){
            int index=first+(int)(y-cy)/ROW;
            if(index<visible.size()&&index<first+capacity){selected=visible.get(index).id();detailScroll=0;search.setFocused(false);return true;}
        }
        for(Link link:links)if(x>=link.x()&&x<link.x()+link.w()&&y>=link.y()&&y<link.y()+link.h()){navigate(link.target(),link.id());return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double amount){
        if(x>=dx&&x<dx+dw&&y>=cy&&y<cy+ch){detailScroll=MathHelper.clamp(detailScroll-(int)(amount*27),0,detailMax);return true;}
        if(x>=cx&&x<cx+lw&&y>=cy&&y<cy+ch){move(amount>0?-2:2);return true;}
        return super.mouseScrolled(x,y,amount);
    }
    @Override public boolean shouldPause(){return false;}
    private static final class CatalogButton extends ButtonWidget{
        private final BooleanSupplier selected;
        CatalogButton(int x,int y,int w,int h,Text text,PressAction action,BooleanSupplier selected){
            super(x,y,w,h,text,action,DEFAULT_NARRATION_SUPPLIER);this.selected=selected;
        }
        @Override protected void renderButton(DrawContext ctx,int mx,int my,float delta){
            int x=getX(),y=getY();boolean on=selected.getAsBoolean();
            ctx.fill(x,y,x+getWidth(),y+getHeight(),on?SELECT:isHovered()||isFocused()?RAISED:LIST);
            if(on)ctx.fill(x,y+getHeight()-2,x+getWidth(),y+getHeight(),ACCENT);
            TextRenderer font=MinecraftClient.getInstance().textRenderer;
            String name=font.trimToWidth(getMessage().getString(),getWidth()-6);
            ctx.drawText(font,name,x+(getWidth()-font.getWidth(name))/2,y+(getHeight()-8)/2,active?on?ACCENT:TEXT:MUTE,false);
        }
    }
}
