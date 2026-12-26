package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.Chemistry;
import com.lesha_top1972.basedefense.chemistry.ChemistryJournalState;
import com.lesha_top1972.basedefense.chemistry.ChemistrySamples;
import com.lesha_top1972.basedefense.chemistry.LabData;
import com.lesha_top1972.basedefense.chemistry.LabEquipment;
import java.util.Set;
import java.util.LinkedHashSet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Shared scientific catalog. Responsive panel layout, source filters, sample status and inspection. */
final class ChemistryJournalScreen extends Screen {
    private static final String PREFIX = "screen.basedefense.chemistry.";
    private static final String[] TABS = {"sources", "substances", "reactions", "equipment", "research"};
    private static final String[] FILTERS = {"all", "minerals", "liquids", "gases", "organic"};
    private static final int PANEL = 0xFF111B22, BACK = 0xFF0D151B, RAISED = 0xFF1C2A33,
            BORDER = 0xFF324A55, MUTE = 0xFF91A7B0, TEXT = 0xFFE4EEF0, TEAL = 0xFF78D7C7,
            TEAL_DARK = 0xFF255449, AMBER = 0xFFD9B780, GREEN = 0xFF83D39A;
    private static final int ROW_H = 27;
    private List<ChemistryJournalState.Discovery> entries;
    private Set<String> analyses, experiments;
    private int tab, filter, page, detailScroll, equipmentScroll, detailMaxScroll, equipmentMaxScroll;
    private int left, top, panelWidth, panelHeight, contentX, contentY, contentW, contentH, listW, detailX, detailW, perPage;
    private String selected;
    private CatalogButton previous, next;
    private final CatalogButton[] filters = new CatalogButton[FILTERS.length];

    ChemistryJournalScreen(List<ChemistryJournalState.Discovery> initial, Set<String> analyses, Set<String> experiments) {
        super(Text.translatable(PREFIX + "catalog_title"));
        entries = List.copyOf(initial);
        this.analyses=Set.copyOf(analyses); this.experiments=Set.copyOf(experiments);
    }

    void update(List<ChemistryJournalState.Discovery> snapshot, Set<String> analyses, Set<String> experiments) {
        entries = List.copyOf(snapshot);
        this.analyses=Set.copyOf(analyses); this.experiments=Set.copyOf(experiments);
        refresh();
    }

    private static Text text(String key, Object... args) { return Text.translatable(PREFIX + key, args); }
    private boolean isList() { return tab == 0 || tab == 4; }

    private List<ChemistryJournalState.Discovery> filtered() {
        List<ChemistryJournalState.Discovery> list = new ArrayList<>(entries);
        if (filter != 0) list.removeIf(e -> !ChemistrySamples.category(e.source()).equals(FILTERS[filter]));
        if (tab == 4) {
            Collections.reverse(list);
            list.sort(Comparator.comparingLong(ChemistryJournalState.Discovery::day).reversed());
        }
        return list;
    }

    private int pageCount(List<ChemistryJournalState.Discovery> list) {
        return Math.max(1, (list.size() + Math.max(1, perPage) - 1) / Math.max(1, perPage));
    }

    @Override protected void init() {
        detailScroll = equipmentScroll = 0;
        panelWidth = Math.min(540, width - 12);
        panelHeight = Math.min(288, height - 12);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        contentX = left + 10; contentW = panelWidth - 20;
        contentY = top + 77; contentH = Math.max(27, panelHeight - 105);
        listW = Math.max(102, Math.min(205, (contentW - 6) * 44 / 100));
        detailX = contentX + listW + 6; detailW = contentW - listW - 6;
        perPage = Math.max(1, (contentH - 5) / ROW_H);
        int navW = contentW / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            addDrawableChild(new CatalogButton(contentX + i * navW, top + 35, navW - 3, 18, text("tab." + TABS[i]),
                    b -> { tab = index; page = 0; selected = null; detailScroll = equipmentScroll = 0; refresh(); }, () -> tab == index));
        }
        int fw = contentW / FILTERS.length;
        for (int i = 0; i < FILTERS.length; i++) {
            int index = i;
            filters[i] = addDrawableChild(new CatalogButton(contentX + i * fw, top + 57, fw - 3, 16,
                    text("filter." + FILTERS[i]), b -> { filter = index; page = 0; selected = null; detailScroll = 0; refresh(); }, () -> filter == index));
        }
        int foot = top + panelHeight - 22;
        previous = addDrawableChild(new CatalogButton(contentX, foot, 22, 16, Text.literal("‹"),
                b -> changePage(-1), () -> false));
        next = addDrawableChild(new CatalogButton(contentX + 26, foot, 22, 16, Text.literal("›"),
                b -> changePage(1), () -> false));
        addDrawableChild(new CatalogButton(left + panelWidth - 64, foot, 54, 16, text("close"),
                b -> close(), () -> false));
        refresh();
    }

    private void changePage(int shift) {
        page = MathHelper.clamp(page + shift, 0, pageCount(filtered()) - 1);
        selected = null; detailScroll = 0; refresh();
    }

    private void refresh() {
        List<ChemistryJournalState.Discovery> list = filtered();
        page = MathHelper.clamp(page, 0, pageCount(list) - 1);
        if (isList()) {
            int first = page * Math.max(1, perPage);
            int end = Math.min(list.size(), first + Math.max(1, perPage));
            boolean inPage = false;
            for (int i = first; i < end; i++) if (list.get(i).source().equals(selected)) inPage = true;
            if (!inPage) { selected = first < list.size() ? list.get(first).source() : null; detailScroll = 0; }
        }
        for (CatalogButton button : filters) if (button != null) button.visible = isList();
        if (previous != null) { previous.visible = isList(); previous.active = page > 0; }
        if (next != null) { next.visible = isList(); next.active = page + 1 < pageCount(list); }
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(left - 2, top - 2, left + panelWidth + 2, top + panelHeight + 2, 0xB8000000);
        context.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        context.drawBorder(left, top, panelWidth, panelHeight, BORDER);
        context.fill(left + 1, top + 1, left + panelWidth - 1, top + 31, RAISED);
        context.fill(left + 1, top + 30, left + panelWidth - 1, top + 31, TEAL_DARK);
        context.fill(left + 2, top + 2, left + 4, top + 30, TEAL);
        context.drawItem(new ItemStack(Chemistry.JOURNAL), left + 11, top + 7);
        context.drawText(textRenderer, getTitle(), left + 33, top + 6, TEXT, false);
        context.drawText(textRenderer, text("shared"), left + 33, top + 18, MUTE, false);
        if (panelWidth >= 390) {
            Text sync = text("live");
            int x = left + panelWidth - textRenderer.getWidth(sync) - 13;
            context.fill(x - 11, top + 10, x - 6, top + 15, GREEN);
            context.drawText(textRenderer, sync, x, top + 8, GREEN, false);
            rightText(context, text("record_count", entries.size()), left + panelWidth - 13, top + 20, MUTE);
        }

        if (isList()) {
            listPanel(context, mouseX, mouseY);
            List<ChemistryJournalState.Discovery> list = filtered();
            int x = contentX + 55;
            String footer = text("pages_short", page + 1, pageCount(list), list.size()).getString();
            context.drawText(textRenderer, textRenderer.trimToWidth(footer, Math.max(12, panelWidth - 140)), x, top + panelHeight - 18, MUTE, false);
        } else if (tab == 3) {
            equipmentPanel(context);
        } else if (tab == 1 || tab == 2) {
            researchPanel(context);
        } else {
            context.fill(contentX, top + 57, contentX + contentW, contentY + contentH, BACK);
            context.drawBorder(contentX, top + 57, contentW, contentY + contentH - top - 57, BORDER);
            int x = contentX + 12, y = top + 70;
            context.drawText(textRenderer, text("tab." + TABS[tab]), x, y, TEAL, false);
            context.fill(x, y + 14, contentX + contentW - 12, y + 15, BORDER);
            context.drawTextWrapped(textRenderer, text("empty." + TABS[tab]), x, y + 24, contentW - 24, MUTE);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    private void listPanel(DrawContext context, int mx, int my) {
        context.fill(contentX, contentY, contentX + listW, contentY + contentH, BACK);
        context.drawBorder(contentX, contentY, listW, contentH, BORDER);
        context.fill(detailX, contentY, detailX + detailW, contentY + contentH, BACK);
        context.drawBorder(detailX, contentY, detailW, contentH, BORDER);
        List<ChemistryJournalState.Discovery> list = filtered();
        if (list.isEmpty()) {
            context.enableScissor(contentX + 2, contentY + 2, contentX + listW - 2, contentY + contentH - 2);
            context.drawTextWrapped(textRenderer, entries.isEmpty() ? text("empty.sources") : text("no_matches"),
                    contentX + 7, contentY + 8, listW - 14, MUTE);
            context.disableScissor();
            context.drawTextWrapped(textRenderer, text("select_source"), detailX + 9, contentY + 8, detailW - 18, MUTE);
            detailMaxScroll = 0;
            return;
        }
        int start = page * perPage;
        for (int i = start; i < Math.min(start + perPage, list.size()); i++) {
            ChemistryJournalState.Discovery entry = list.get(i);
            int y = contentY + 3 + (i - start) * ROW_H;
            boolean active = entry.source().equals(selected);
            boolean hover = mx >= contentX + 3 && mx < contentX + listW - 3 && my >= y && my < y + ROW_H - 1;
            context.fill(contentX + 3, y, contentX + listW - 3, y + ROW_H - 2, active ? TEAL_DARK : hover ? RAISED : (i % 2 == 0 ? 0xFF14212A : BACK));
            if (active) context.fill(contentX + 3, y, contentX + 5, y + ROW_H - 2, TEAL);
            context.drawItem(ChemistrySamples.displayStack(entry.source()), contentX + 8, y + 4);
            int tx = contentX + 28;
            String name = text("source." + entry.source()).getString();
            context.drawText(textRenderer, textRenderer.trimToWidth(name, listW - 37), tx, y + 3, TEXT, false);
            Text status = text(analyses.contains(entry.source()) ? "analysis_done" : entry.sampled() ? "sample_acquired" : "source_observed");
            context.drawText(textRenderer, textRenderer.trimToWidth(status.getString(), listW - 37), tx, y + 14, entry.sampled() ? GREEN : MUTE, false);
        }
        for (ChemistryJournalState.Discovery entry : list) if (entry.source().equals(selected)) {
            detailPanel(context, entry); break;
        }
    }

    private void detailPanel(DrawContext context, ChemistryJournalState.Discovery entry) {
        int x = detailX + 9, startY = contentY + 8, innerW = detailW - 18;
        context.enableScissor(detailX + 2, contentY + 2, detailX + detailW - 4, contentY + contentH - 2);
        int y = startY - detailScroll;
        context.fill(x, y, x + 34, y + 34, RAISED);
        context.drawBorder(x, y, 34, 34, BORDER);
        context.getMatrices().push();
        context.getMatrices().translate(x + 1, y + 1, 0);
        context.getMatrices().scale(2f, 2f, 1f);
        context.drawItem(ChemistrySamples.displayStack(entry.source()), 0, 0);
        context.getMatrices().pop();
        int tx = x + 41, titleW = Math.max(20, innerW - 41);
        int titleY = wrapped(context, text("source." + entry.source()), tx, y + 1, titleW, TEXT);
        wrapped(context, text("filter." + ChemistrySamples.category(entry.source())), tx, titleY + 2, titleW, TEAL);
        y = Math.max(y + 42, titleY + 17);
        context.fill(x, y, x + innerW, y + 1, BORDER); y += 7;
        y = label(context, text("label_status"), x, y);
        y = wrapped(context, text(entry.sampled() ? "sample_acquired" : "source_observed"), x, y, innerW, entry.sampled() ? GREEN : AMBER) + 6;
        ChemistrySamples.SampleItem sample = ChemistrySamples.get(entry.source());
        if (sample != null) {
            y = label(context, text("label_sample"), x, y);
            y = wrapped(context, sample.measure(), x, y, innerW, TEXT) + 6;
        }
        y = label(context, text("label_origin"), x, y);
        y = wrapped(context, text("desc." + entry.source()), x, y, innerW, TEXT) + 6;
        y = label(context, text("label_discovery"), x, y);
        y = wrapped(context, text("discovered", entry.researcher(), entry.day()), x, y, innerW, TEXT) + 6;
        y = label(context, text("label_analysis"), x, y);
        LabData.Source source = LabData.source(entry.source());
        if (analyses.contains(entry.source()) && source != null) {
            y = wrapped(context, text("analysis_done"), x, y, innerW, GREEN) + 5;
            for (String id : source.components()) {
                LabData.Substance component = LabData.substance(id);
                if(component == null) continue;
                String formula = component.formula();
                Text line = component.item().getName().copy().append(formula.isEmpty() ? "" : " · "+formula);
                y = wrapped(context, line, x, y, innerW, TEXT);
            }
            y += 5;
            y = wrapped(context, text("separator", LabEquipment.block(source.separator()).getName()), x, y, innerW, TEAL);
        } else y = wrapped(context, text("analysis_pending"), x, y, innerW, AMBER);
        context.disableScissor();
        detailMaxScroll = Math.max(0, y + detailScroll + 7 - (contentY + contentH));
        drawScroll(context, detailX + detailW - 4, contentY + 3, contentH - 6, detailScroll, detailMaxScroll);
    }

    private void equipmentPanel(DrawContext context) {
        int topY = top + 57, h = contentY + contentH - topY;
        context.fill(contentX, topY, contentX + contentW, topY + h, BACK);
        context.drawBorder(contentX, topY, contentW, h, BORDER);
        context.enableScissor(contentX + 2, topY + 2, contentX + contentW - 4, topY + h - 2);
        int y = topY + 8 - equipmentScroll;
        context.drawText(textRenderer, text("collection_tools"), contentX + 8, y, TEAL, false); y += 17;
        List<Item> equipment = new ArrayList<>(ChemistrySamples.tools());
        equipment.addAll(LabEquipment.items());
        for (Item item : equipment) {
            String id = net.minecraft.registry.Registries.ITEM.getId(item).getPath();
            int rowY = y;
            int dx = contentX + 50;
            context.fill(contentX + 8, y, contentX + 43, y + 35, RAISED);
            context.drawBorder(contentX + 8, y, 35, 35, BORDER);
            context.getMatrices().push();
            context.getMatrices().translate(contentX + 9, y + 1, 0);
            context.getMatrices().scale(2, 2, 1);
            context.drawItem(new ItemStack(item), 0, 0);
            context.getMatrices().pop();
            context.drawText(textRenderer, item.getName(), dx, y + 2, TEXT, false);
            y = wrapped(context, text("tool." + id), dx, y + 14, contentW - 61, MUTE);
            y = Math.max(y + 5, rowY + 41);
            context.fill(contentX + 8, y, contentX + contentW - 9, y + 1, BORDER);
            y += 6;
        }
        context.disableScissor();
        equipmentMaxScroll = Math.max(0, y + equipmentScroll - topY - h + 3);
        drawScroll(context, contentX + contentW - 4, topY + 3, h - 6, equipmentScroll, equipmentMaxScroll);
    }

    private void researchPanel(DrawContext ctx) {
        int topY=top+57, h=contentY+contentH-topY;
        ctx.fill(contentX,topY,contentX+contentW,topY+h,BACK);
        ctx.drawBorder(contentX,topY,contentW,h,BORDER);
        ctx.enableScissor(contentX+2,topY+2,contentX+contentW-4,topY+h-2);
        int x=contentX+9, y=topY+8-equipmentScroll;
        if(tab==1) {
            Set<String> discovered = new LinkedHashSet<>();
            for (LabData.Source source : LabData.sources()) if (analyses.contains(source.id())) discovered.addAll(source.components());
            for (String id : experiments) { LabData.Experiment e=LabData.experiment(id); if(e!=null) discovered.add(e.output()); }
            ctx.drawText(textRenderer,text("substances_count",discovered.size()),x,y,TEAL,false); y+=17;
            if(discovered.isEmpty()) y=wrapped(ctx,text("empty.substances"),x,y,contentW-22,MUTE);
            for(LabData.Substance component:LabData.substances()) {
                if(!discovered.contains(component.id())) continue;
                ctx.drawItem(new ItemStack(component.item()),x,y+2);
                y=wrapped(ctx,component.item().getName(),x+24,y+1,contentW-47,TEXT);
                Text info=text("phase."+component.phase()).copy().append(component.formula().isEmpty()?"":"  ·  "+component.formula());
                y=wrapped(ctx,info,x+24,y+1,contentW-47,MUTE)+4;
                ctx.fill(x,y,contentX+contentW-9,y+1,BORDER); y+=5;
            }
        } else {
            ctx.drawText(textRenderer,text("experiments_count",experiments.size()),x,y,TEAL,false); y+=17;
            if(experiments.isEmpty()) y=wrapped(ctx,text("empty.reactions"),x,y,contentW-22,MUTE);
            for(LabData.Experiment e:LabData.experiments()) {
                if(!experiments.contains(e.id())) continue;
                ctx.drawItem(LabData.product(e.output()),x,y);
                Text line=LabData.substance(e.a()).item().getName().copy().append(" + ").append(LabData.substance(e.b()).item().getName());
                y=wrapped(ctx,line,x+23,y,contentW-45,TEXT);
                y=wrapped(ctx,Text.literal("→ ").append(LabData.substance(e.output()).item().getName()),x+23,y+2,contentW-45,TEAL)+8;
                ctx.fill(x,y,contentX+contentW-9,y+1,BORDER); y+=5;
            }
        }
        ctx.disableScissor();
        equipmentMaxScroll=Math.max(0,y+equipmentScroll-topY-h+3);
        drawScroll(ctx,contentX+contentW-4,topY+3,h-6,equipmentScroll,equipmentMaxScroll);
    }

    private void drawScroll(DrawContext context, int x, int y, int h, int current, int max) {
        if (max <= 0 || h < 8) return;
        int thumb = Math.max(8, h * h / (h + max));
        int offset = (h - thumb) * MathHelper.clamp(current, 0, max) / max;
        context.fill(x, y, x + 2, y + h, BORDER);
        context.fill(x, y + offset, x + 2, y + offset + thumb, TEAL);
    }
    private int label(DrawContext ctx, Text label, int x, int y) {
        ctx.drawText(textRenderer, label, x, y, MUTE, false);
        return y + 11;
    }
    private int wrapped(DrawContext ctx, Text value, int x, int y, int w, int color) {
        for (OrderedText line : textRenderer.wrapLines(value, Math.max(12, w))) {
            ctx.drawText(textRenderer, line, x, y, color, false);
            y += 11;
        }
        return y;
    }
    private void rightText(DrawContext ctx, Text value, int right, int y, int color) {
        ctx.drawText(textRenderer, value, right - textRenderer.getWidth(value), y, color, false);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button == 0 && isList() && x >= contentX + 3 && x < contentX + listW - 3 && y >= contentY + 3 && y < contentY + contentH) {
            int index = page * perPage + (int)(y - contentY - 3) / ROW_H;
            List<ChemistryJournalState.Discovery> list = filtered();
            if (index < Math.min((page + 1) * perPage, list.size())) {
                selected = list.get(index).source(); detailScroll = 0;
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseScrolled(double x, double y, double amount) {
        if (isList() && x >= detailX && x < detailX + detailW && y >= contentY && y < contentY + contentH) {
            detailScroll = MathHelper.clamp(detailScroll - (int)(amount * 22), 0, detailMaxScroll);
            return true;
        }
        if (isList() && x >= contentX && x < contentX + listW && y >= contentY && y < contentY + contentH) {
            changePage(amount > 0 ? -1 : 1); return true;
        }
        if ((tab == 1 || tab == 2 || tab == 3) && x >= contentX && x < contentX + contentW && y >= top + 57 && y < contentY + contentH) {
            equipmentScroll = MathHelper.clamp(equipmentScroll - (int)(amount * 24), 0, equipmentMaxScroll); return true;
        }
        return super.mouseScrolled(x, y, amount);
    }
    @Override public boolean shouldPause() { return false; }

    private static final class CatalogButton extends ButtonWidget {
        private final BooleanSupplier selected;
        CatalogButton(int x, int y, int w, int h, Text text, PressAction action, BooleanSupplier selected) {
            super(x, y, w, h, text, action, DEFAULT_NARRATION_SUPPLIER);
            this.selected = selected;
        }
        @Override protected void renderButton(DrawContext ctx, int mx, int my, float delta) {
            int x = getX(), y = getY();
            boolean on = selected.getAsBoolean();
            int fill = on ? TEAL_DARK : isHovered() || isFocused() ? RAISED : BACK;
            ctx.fill(x, y, x + getWidth(), y + getHeight(), fill);
            ctx.drawBorder(x, y, getWidth(), getHeight(), on ? TEAL : BORDER);
            if (on) ctx.fill(x + 1, y + getHeight() - 2, x + getWidth() - 1, y + getHeight() - 1, TEAL);
            TextRenderer font = MinecraftClient.getInstance().textRenderer;
            String label = font.trimToWidth(getMessage().getString(), getWidth() - 5);
            ctx.drawText(font, label, x + (getWidth() - font.getWidth(label)) / 2, y + (getHeight() - 8) / 2,
                    active ? on ? TEAL : TEXT : MUTE, false);
        }
    }
}
