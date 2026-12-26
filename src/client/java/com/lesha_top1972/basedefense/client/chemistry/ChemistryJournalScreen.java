package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.Chemistry;
import com.lesha_top1972.basedefense.chemistry.ChemistryJournalState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.Comparator;
import java.util.List;

/** A world-specific research notebook with a live, server-provided discovery list. */
final class ChemistryJournalScreen extends Screen {
    private static final String PREFIX = "screen.basedefense.chemistry.";
    private static final String[] TABS = {"sources", "substances", "reactions", "equipment", "research"};
    private static final int INK = 0xFF302B22, MUTED = 0xFF6F6250, PAPER = 0xFFE7D9B9;
    private static final int BORDER = 0xFF867457;
    private List<ChemistryJournalState.Discovery> entries;
    private int tab, page, left, top, panelWidth, panelHeight, perPage;
    private ButtonWidget previous, next;
    private final ButtonWidget[] tabs = new ButtonWidget[TABS.length];

    ChemistryJournalScreen(List<ChemistryJournalState.Discovery> initial) {
        super(Text.translatable(PREFIX + "title"));
        this.entries = List.copyOf(initial);
    }

    void update(List<ChemistryJournalState.Discovery> snapshot) {
        entries = List.copyOf(snapshot);
        refreshButtons();
    }

    private static Text text(String key, Object... args) {
        return Text.translatable(PREFIX + key, args);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(382, width - 12);
        panelHeight = Math.min(246, height - 12);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        perPage = Math.max(1, (panelHeight - 96) / 26);
        int tabWidth = (panelWidth - 18) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            tabs[i] = addDrawableChild(ButtonWidget.builder(text("tab." + TABS[i]), b -> {
                tab = index; page = 0; refreshButtons();
            }).dimensions(left + 9 + i * tabWidth, top + 43, tabWidth - 2, 19).build());
        }
        previous = addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
            page--; refreshButtons();
        }).dimensions(left + 12, top + panelHeight - 25, 25, 18).build());
        next = addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
            page++; refreshButtons();
        }).dimensions(left + 40, top + panelHeight - 25, 25, 18).build());
        addDrawableChild(ButtonWidget.builder(text("close"), b -> close())
                .dimensions(left + panelWidth - 66, top + panelHeight - 25, 54, 18).build());
        refreshButtons();
    }

    private boolean isList() { return tab == 0 || tab == 4; }

    private int pages() { return Math.max(1, (entries.size() + Math.max(1, perPage) - 1) / Math.max(1, perPage)); }

    private void refreshButtons() {
        page = MathHelper.clamp(page, 0, pages() - 1);
        for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) tabs[i].active = i != tab;
        if (previous != null) previous.active = isList() && page > 0;
        if (next != null) next.active = isList() && page + 1 < pages();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(left, top, left + panelWidth, top + panelHeight, 0xFF3A2B23);
        context.fill(left + 4, top + 4, left + panelWidth - 4, top + panelHeight - 4, PAPER);
        context.drawBorder(left + 6, top + 6, panelWidth - 12, panelHeight - 12, BORDER);
        context.drawItem(new ItemStack(Chemistry.JOURNAL), left + 13, top + 12);
        context.drawText(textRenderer, getTitle(), left + 36, top + 12, INK, false);
        context.drawText(textRenderer, text("shared"), left + 36, top + 25, MUTED, false);
        int x = left + 13, y = top + 69;
        context.fill(x, y, left + panelWidth - 13, y + 1, BORDER);
        ChemistryJournalState.Discovery hovered = null;
        if (isList()) {
            if (entries.isEmpty()) {
                context.drawTextWrapped(textRenderer, text(tab == 0 ? "empty.sources" : "empty.research"),
                        x + 4, y + 11, panelWidth - 36, INK);
            } else {
                List<ChemistryJournalState.Discovery> sorted = tab == 0 ? entries :
                        entries.stream().sorted(Comparator.comparingLong(ChemistryJournalState.Discovery::day).reversed()).toList();
                int start = page * perPage;
                for (int i = start; i < Math.min(start + perPage, sorted.size()); i++) {
                    ChemistryJournalState.Discovery entry = sorted.get(i);
                    int rowY = y + 5 + (i - start) * 26;
                    if ((i - start) % 2 == 0) context.fill(x, rowY, left + panelWidth - 13, rowY + 25, 0x186F6250);
                    if (mouseX >= x && mouseX < left + panelWidth - 13 && mouseY >= rowY && mouseY < rowY + 25) hovered = entry;
                    ItemStack stack = Chemistry.sourceIcon(entry.source());
                    context.drawItem(stack, x + 4, rowY + 4);
                    context.drawText(textRenderer, text("source." + entry.source()), x + 26, rowY + 3, INK, false);
                    String author = text("discovered", entry.researcher(), entry.day()).getString();
                    context.drawText(textRenderer, textRenderer.trimToWidth(author, panelWidth - 58),
                            x + 26, rowY + 14, MUTED, false);
                }
            }
            context.drawText(textRenderer, text("page", page + 1, pages(), entries.size()),
                    left + 70, top + panelHeight - 20, MUTED, false);
        } else {
            context.drawText(textRenderer, text("tab." + TABS[tab]), x + 4, y + 10, INK, false);
            context.drawTextWrapped(textRenderer, text("empty." + TABS[tab]), x + 4, y + 26, panelWidth - 36, MUTED);
        }
        super.render(context, mouseX, mouseY, delta);
        if (hovered != null) {
            context.drawTooltip(textRenderer, List.of(text("source." + hovered.source()),
                    text("desc." + hovered.source())), mouseX, mouseY);
        }
    }

    @Override public boolean shouldPause() { return false; }
}
