package org.arcadia.arc_quest.client.hud.quest.journal;

import org.arcadia.arc_quest.client.hud.style.HudDraw;
import org.arcadia.arc_quest.client.hud.style.HudStyleRenderer;
import org.arcadia.arc_quest.client.hud.style.OreUiRenderer;


import org.arcadia.arc_quest.client.hud.HudText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.arcadia.arc_quest.client.hud.HudAnimUtil;
import org.arcadia.arc_quest.client.hud.HudRenderUtil;
import org.arcadia.arc_quest.client.hud.GroupExpansionStatePersistence;
import org.arcadia.arc_quest.client.hud.QuestHudOverlay;
import org.arcadia.arc_quest.client.hud.StyledTextUtil;
import org.arcadia.arc_quest.client.hud.component.HudRect;
import org.arcadia.arc_quest.client.hud.component.HudCursorManager;
import org.arcadia.arc_quest.config.ArcQuestConfig;
import org.arcadia.arc_quest.client.hud.quest.QuestIconRenderer;
import org.arcadia.arc_quest.client.hud.quest.journal.component.JournalButtonRenderer;
import org.arcadia.arc_quest.client.hud.quest.journal.component.JournalScrollbar;
import org.arcadia.arc_quest.client.hud.quest.journal.component.JournalUnreadBadgeRenderer;
import org.arcadia.arc_quest.client.hud.quest.journal.history.QuestChangeNotificationManager;
import org.arcadia.arc_quest.quest.api.IconPosition;
import org.arcadia.arc_quest.quest.api.QuestCategory;
import org.arcadia.arc_quest.quest.api.QuestGroupDefinition;
import org.arcadia.arc_quest.quest.network.ClientQuestCache;
import org.arcadia.arc_quest.quest.registry.QuestGroupRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JournalListPanel {
    private static final int ORE_TASK_PANEL_LEFT = 8;
    private static final int ORE_TASK_PANEL_RIGHT = 10;
    private static final int ORE_TASK_CARD_HEIGHT = JournalConstants.ENTRY_HEIGHT - JournalConstants.ENTRY_GAP;
    private static final int ORE_TASK_ROW_TOP = OreUiRenderer.cardTextTop(ORE_TASK_CARD_HEIGHT);
    private static final int ORE_TASK_ROW_BOTTOM = JournalConstants.ENTRY_HEIGHT - OreUiRenderer.cardTextBottom(ORE_TASK_CARD_HEIGHT);
    private static final int MARK_ALL_READ_FOOTER_HEIGHT = 26;
    private static final int MARK_ALL_READ_BUTTON_HEIGHT = 17;

    private final QuestJournalScreen screen;
    private final JournalGroupEntryRenderer groupRenderer;
    private final Map<String, TextCache> textCache = new HashMap<>();
    private Language textLanguage;
    private final Map<ResourceLocation, Boolean> groupExpanded = new HashMap<>();
    private final Map<ResourceLocation, Float> groupExpansion = new HashMap<>();
    private final Map<ResourceLocation, JournalListLayout.GroupDefinition> explicitGroupDefinitions = new HashMap<>();
    private final Map<ResourceLocation, JournalListLayout.GroupDefinition> categoryGroupDefinitions = new HashMap<>();
    private List<JournalListLayout.Row> rows = List.of();
    private float selectedSlide = -1f;
    private float selectionPulse;

    void animateSelection() {
        selectionPulse = 1f;
    }
    private float[] entryHoverAnim = new float[0];
    private double scrollOffset;
    private double targetScroll;
    private final JournalScrollbar scrollbar = new JournalScrollbar();

    public JournalListPanel(QuestJournalScreen screen) {
        this.screen = screen;
        this.groupRenderer = new JournalGroupEntryRenderer(screen);
    }

    public void resetState() {
        rebuildRows();
        selectedSlide = getSelectedRowTop();
        selectionPulse = 0f;
        scrollToSelected();
    }

    public void refreshEntries() {
        rebuildRows();
        float selectedTop = getSelectedRowTop();
        if (selectedSlide < 0f || selectedTop < 0f) selectedSlide = selectedTop;
    }

    private void rebuildRows() {
        rows = JournalListLayout.build(screen.getCurrentEntries(), this::resolveJournalGroup);
        for (JournalListLayout.Row row : rows) {
            if (row instanceof JournalListLayout.GroupRow groupRow) {
                ResourceLocation groupId = groupRow.group().id();
                groupExpansion.putIfAbsent(groupId, isGroupExpanded(groupId) ? 1f : 0f);
            }
        }
        entryHoverAnim = new float[rows.size()];
        textCache.clear();
    }

    private JournalListLayout.GroupDefinition resolveJournalGroup(JournalTypes.QuestListEntry entry) {
        QuestGroupDefinition explicitGroup = QuestGroupRegistry.getGroupForQuest(entry.questId());
        if (explicitGroup != null) {
            return explicitGroupDefinitions.computeIfAbsent(
                    explicitGroup.getId(),
                    ignored -> JournalListLayout.GroupDefinition.explicit(explicitGroup)
            );
        }

        if (entry.def() == null || entry.def().getCategory() == null) return null;
        QuestCategory category = entry.def().getCategory();
        return categoryGroupDefinitions.computeIfAbsent(
                category.getId(),
                ignored -> JournalListLayout.GroupDefinition.category(category)
        );
    }

    int groupTheme(JournalTypes.QuestListEntry entry, int fallback) {
        var group = resolveJournalGroup(entry);
        return group == null || group.themeColor() == 0xFFFFFFFF ? fallback : group.themeColor();
    }

    private boolean isGroupExpanded(ResourceLocation groupId) {
        return groupExpanded.computeIfAbsent(groupId,
                ignored -> GroupExpansionStatePersistence.getInstance()
                        .isExpanded(GroupExpansionStatePersistence.JOURNAL_SCOPE, groupId));
    }

    private void updateGroupAnimations(float deltaTime) {
        for (JournalListLayout.Row row : rows) {
            if (!(row instanceof JournalListLayout.GroupRow groupRow)) continue;
            ResourceLocation groupId = groupRow.group().id();
            float current = groupExpansion.getOrDefault(groupId, 1f);
            float target = isGroupExpanded(groupId) ? 1f : 0f;
            groupExpansion.put(groupId, HudAnimUtil.step(current, target, 4.5f, deltaTime));
        }
    }

    private float getExpansion(JournalListLayout.QuestRow row) {
        if (!row.grouped()) return 1f;
        return HudAnimUtil.smoothStep(groupExpansion.getOrDefault(row.groupId(), 1f));
    }

    private float getRowHeight(JournalListLayout.Row row) {
        if (row instanceof JournalListLayout.GroupRow) return JournalConstants.ENTRY_HEIGHT;
        JournalListLayout.QuestRow questRow = (JournalListLayout.QuestRow) row;
        return JournalConstants.ENTRY_HEIGHT * getExpansion(questRow);
    }

    private float getRowTop(int targetIndex) {
        float top = 0f;
        for (int index = 0; index < targetIndex && index < rows.size(); index++) {
            top += getRowHeight(rows.get(index));
        }
        return top;
    }

    private int getSelectedRowIndex() {
        int selectedQuestIndex = screen.getSelectedIndex();
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            if (rows.get(rowIndex) instanceof JournalListLayout.QuestRow questRow
                    && questRow.questIndex() == selectedQuestIndex
                    && getRowHeight(questRow) > 1f) {
                return rowIndex;
            }
        }
        return -1;
    }

    private float getSelectedRowTop() {
        int selectedRowIndex = getSelectedRowIndex();
        return selectedRowIndex >= 0 ? getRowTop(selectedRowIndex) : -1f;
    }

    private int getContentHeight() {
        float height = 0f;
        for (JournalListLayout.Row row : rows) height += getRowHeight(row);
        return (int) Math.ceil(height);
    }

    private void scrollToSelected() {
        float selectedTop = getSelectedRowTop();
        if (selectedTop < 0f) {
            targetScroll = 0;
            scrollOffset = 0;
            return;
        }
        targetScroll = Math.max(0, selectedTop - JournalConstants.ENTRY_HEIGHT);
        scrollOffset = targetScroll;
    }

    public void render(GuiGraphics graphics, int x, int y, int width, int height,
                       int mouseX, int mouseY, int theme, float deltaTime) {
        updateGroupAnimations(deltaTime);
        int listHeight = contentViewportHeight(height);
        clampScroll(listHeight);
        scrollOffset += Math.abs(targetScroll - scrollOffset) > 0.5
                ? (targetScroll - scrollOffset) * Math.min(1.0, deltaTime * 14.0)
                : targetScroll - scrollOffset;

        screen.enableScissor(graphics, x, y, x + width - 6, y + listHeight);
        float effectiveAlpha = screen.getEffectiveAlpha();
        int selectedRowIndex = getSelectedRowIndex();
        float selectedTop = getSelectedRowTop();

        boolean ore = HudDraw.isOre();
        float selectionFlash = selectionPulse * .035f;
        selectionPulse = HudAnimUtil.step(selectionPulse, 0f, 8f, deltaTime);
        if (ore) selectedSlide = selectedTop;
        if (!ore && selectedRowIndex >= 0 && selectedTop >= 0f) {
            if (selectedSlide < 0f) selectedSlide = selectedTop;
            selectedSlide = HudAnimUtil.lerp(selectedSlide, selectedTop, 0.25f, deltaTime);
            JournalListLayout.QuestRow selectedRow = (JournalListLayout.QuestRow) rows.get(selectedRowIndex);
            float selectedHeight = getRowHeight(selectedRow);
            int highlightY = (int) (y + 2 - scrollOffset + selectedSlide);
            int entryTheme = theme;
            if (selectedRow.entry().def() != null) {
                int definitionTheme = selectedRow.entry().def().getThemeColor();
                if (definitionTheme != 0xFFFFFFFF) entryTheme = definitionTheme;
            }
            if (HudDraw.isStyled()) HudStyleRenderer.card(graphics, x + 2, highlightY, width - 10,
                    Math.max(1, (int) selectedHeight - 2), true, false, effectiveAlpha, entryTheme);
            else HudDraw.fill(graphics, x + 2, highlightY, x + width - 8,
                    highlightY + Math.max(1, (int) selectedHeight - 2),
                    HudAnimUtil.withAlpha(0xFFFFFF, (int) (0x44 * effectiveAlpha)));
            if (!HudDraw.suppressLegacyChrome()) {
                HudRenderUtil.drawCyberneticEdge(graphics, x + 2, highlightY,
                        Math.max(1, (int) selectedHeight - 2), entryTheme,
                        (int) (0xFF * effectiveAlpha));
            }
        }

        if (ore) renderOreTaskPanels(graphics, x, y, width, listHeight, effectiveAlpha, theme,
                selectedRowIndex, .15f + selectionFlash, mouseX, mouseY, deltaTime);

        float rowTop = 0f;
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            JournalListLayout.Row row = rows.get(rowIndex);
            float rowHeight = getRowHeight(row);
            int entryY = (int) (y + 2 - scrollOffset + rowTop);
            rowTop += rowHeight;
            if (!isRowVisible(entryY, rowHeight, y, listHeight)) {
                if (rowIndex < entryHoverAnim.length) entryHoverAnim[rowIndex] = 0f;
                continue;
            }

            float hover = ore && row instanceof JournalListLayout.QuestRow
                    ? HudAnimUtil.easeOutCubic(entryHoverAnim[rowIndex])
                    : updateRowHover(rowIndex, x, y, width, listHeight, entryY, rowHeight,
                            mouseX, mouseY, effectiveAlpha, deltaTime);

            if (row instanceof JournalListLayout.GroupRow groupRow) {
                ResourceLocation groupId = groupRow.group().id();
                groupRenderer.render(graphics, groupRow, x, entryY, width, theme,
                        groupExpansion.getOrDefault(groupId, 1f), hover, effectiveAlpha);
            } else if (row instanceof JournalListLayout.QuestRow questRow) {
                boolean selected = rowIndex == selectedRowIndex;
                if (!ore && !selected && hover > .01f) {
                    int rowTheme = questTheme(questRow, theme);
                    var custom = HudDraw.customStyle();
                    int rowH = Math.max(1, (int) rowHeight - 2);
                    if (custom == null || !custom.listRowHover(graphics, x + 2, entryY, width - 10, rowH,
                            hover, effectiveAlpha * getExpansion(questRow), rowTheme)) {
                        HudDraw.fill(graphics, x + 2, entryY, x + width - 8,
                                entryY + rowH,
                                HudAnimUtil.withAlpha(HudDraw.isStyled() ? rowTheme : 0xFFFFFF,
                                        (int) (hover * (HudDraw.isStyled() ? 0x38 : 0x22) * effectiveAlpha * getExpansion(questRow))));
                    }
                }
                renderQuestRow(graphics, questRow, selected, x, entryY, width, rowHeight, hover, effectiveAlpha);
            }
        }
        screen.disableScissor(graphics);

        int contentHeight = getContentHeight();
        scrollbar.render(graphics, scrollbarTrack(x, y, width, listHeight), contentHeight,
                scrollOffset, screen.getEffectiveAlpha(), 0xFFFFFF);
        scrollbar.requestPointer(mouseX, mouseY, scrollbarTrack(x, y, width, height),
                6, contentHeight, scrollOffset);
        renderMarkAllRead(graphics, x, y, width, height, mouseX, mouseY, theme, effectiveAlpha);
    }

    private void renderOreTaskPanels(GuiGraphics graphics, int x, int y, int width, int viewportHeight,
                                     float alpha, int theme, int selectedRowIndex, float selectionLight,
                                     int mouseX, int mouseY, float deltaTime) {
        float top = 0f;
        for (int index = 0; index < rows.size();) {
            var row = rows.get(index);
            if (row instanceof JournalListLayout.GroupRow) {
                top += getRowHeight(row);
                index++;
                continue;
            }

            var first = (JournalListLayout.QuestRow) row;
            List<OreUiRenderer.TaskHighlight> highlights = List.of();
            double originY = y + 2 - scrollOffset;
            float bottom = top;
            do {
                float rowHeight = getRowHeight(rows.get(index));
                int rowY = (int) (originY + bottom);
                bottom += rowHeight;
                if (isRowVisible(rowY, rowHeight, y, viewportHeight)) {
                    float hover = updateRowHover(index, x, y, width, viewportHeight, rowY, rowHeight,
                            mouseX, mouseY, alpha, deltaTime);
                    float light = index == selectedRowIndex ? selectionLight : .075f * hover;
                    if (light > .00075f) {
                        if (highlights.isEmpty()) highlights = new ArrayList<>();
                        highlights.add(new OreUiRenderer.TaskHighlight(rowY, (int) (originY + bottom), light));
                    }
                }
                index++;
            } while (index < rows.size() && rows.get(index) instanceof JournalListLayout.QuestRow);

            int panelY = (int) (originY + top);
            int panelBottom = (int) (originY + bottom) - JournalConstants.ENTRY_GAP;
            if (panelBottom - panelY >= 4 && panelBottom > y && panelY < y + viewportHeight) {
                OreUiRenderer.journalTaskPanel(graphics, x + ORE_TASK_PANEL_LEFT, panelY,
                        width - ORE_TASK_PANEL_LEFT - ORE_TASK_PANEL_RIGHT, panelBottom - panelY,
                        alpha * getExpansion(first), groupTheme(first.entry(), theme), highlights);
            }
            top = bottom;
        }
    }

    private static boolean isRowVisible(int rowY, float rowHeight, int viewportY, int viewportHeight) {
        return rowHeight >= .5f && rowY + rowHeight >= viewportY && rowY <= viewportY + viewportHeight;
    }

    private float updateRowHover(int index, int x, int y, int width, int viewportHeight, int rowY,
                                 float rowHeight, int mouseX, int mouseY, float alpha, float dt) {
        boolean hovered = mouseX >= x && mouseX <= x + width - 8
                && mouseY >= rowY && mouseY <= rowY + rowHeight
                && mouseY >= y && mouseY <= y + viewportHeight;
        HudCursorManager.requestPointer(hovered && alpha > .05f);
        entryHoverAnim[index] = HudAnimUtil.step(entryHoverAnim[index], hovered ? 1f : 0f, 8f, dt);
        return HudAnimUtil.easeOutCubic(entryHoverAnim[index]);
    }

    private static int questTheme(JournalListLayout.QuestRow row, int fallback) {
        var definition = row.entry().def();
        return definition == null || definition.getThemeColor() == 0xFFFFFFFF ? fallback : definition.getThemeColor();
    }

    private void renderQuestRow(GuiGraphics graphics, JournalListLayout.QuestRow row,
                                boolean selected, int x, int y, int width, float rowHeight,
                                float hover, float effectiveAlpha) {
        float expansion = getExpansion(row);
        float rowAlpha = effectiveAlpha * expansion;
        if (rowAlpha <= 0.03f) return;

        JournalTypes.QuestListEntry entry = row.entry();
        int baseGray = (int) (0xAA + 0x55 * hover);
        int nameColor = selected
                ? HudAnimUtil.withAlpha(0xFFFFFF, (int) (255 * rowAlpha))
                : HudAnimUtil.withAlpha((baseGray << 16) | (baseGray << 8) | baseGray,
                (int) (255 * rowAlpha));

        boolean ore = HudDraw.isOre();
        int indent = row.grouped() ? 16 : ore ? 10 : 0;
        int textOffsetX = 10 + indent;
        int iconX = x + 10 + indent;

        float faceTop = ore ? ORE_TASK_ROW_TOP : 0;
        float faceBottom = ore ? rowHeight - ORE_TASK_ROW_BOTTOM : rowHeight;
        if (faceBottom <= faceTop) return;
        float faceCenter = (faceTop + faceBottom) / 2;

        if (entry.def() != null && (!ore || faceBottom - faceTop >= 12)) {
            entry.def().getVisualConfig().getIcon(IconPosition.QUEST_LIST).ifPresent(icon ->
                    QuestIconRenderer.renderIcon(graphics, icon, iconX,
                            y + Math.max(0, Math.round(faceCenter - 6)), 12, 12, rowAlpha));
            if (entry.def().getVisualConfig().getIcon(IconPosition.QUEST_LIST).isPresent()) {
                textOffsetX += 16;
            }
        }

        int maxDrawWidth = Math.max(1, width - textOffsetX - (ore ? 29 : 24));
        TextCache cachedText = getTextCache("quest:" + entry.questId(), entry.displayName());
        boolean collection = entry.def() != null && entry.def().isCollectionQuest();
        var textLayout = QuestListRowTextLayout.measure(faceTop, faceBottom, screen.getFont().lineHeight,
                maxDrawWidth, collection);
        FormattedCharSequence displayName = cachedText.width > textLayout.titleWidth()
                ? fitText(cachedText, textLayout.titleWidth(), 1f)
                : cachedText.displayName;
        float finalScale = textLayout.titleScale();
        float slideX = row.grouped() && !ore ? (1f - expansion) * -8f : 0f;

        graphics.pose().pushPose();
        float textY = y + textLayout.titleY();
        graphics.pose().translate(x + textOffsetX + slideX, textY, 0);
        graphics.pose().scale(finalScale, finalScale, 1f);
        HudDraw.drawString(graphics, screen.getFont(), displayName, 0, 0, nameColor, false);
        graphics.pose().popPose();

        if (textLayout.progress()) {
            int done = ClientQuestCache.INSTANCE.getCollectionCompletedEntryCount(entry.questId());
            int total = ClientQuestCache.INSTANCE.getCollectionTotalEntryCount(entry.questId());
            graphics.pose().pushPose();
            graphics.pose().translate(x + textOffsetX + slideX, y + textLayout.progressY(), 0);
            graphics.pose().scale(textLayout.progressScale(), textLayout.progressScale(), 1f);
            var progressText = StyledTextUtil.fitSingleLine(screen.getFont(),
                    HudText.of("collection.progress", done, total), textLayout.progressWidth());
            HudDraw.drawString(graphics, screen.getFont(), progressText, 0, 0,
                    HudAnimUtil.withAlpha(0xAAAAAA, (int) (255 * rowAlpha)), false);
            graphics.pose().popPose();
        }

        String trackedQuestId = QuestHudOverlay.INSTANCE.getTrackedQuestId();
        if (ClientQuestCache.INSTANCE.hasUnreadCollectionUpdates(entry.questId())
                || QuestChangeNotificationManager.INSTANCE.hasUnread(entry.questId())
                && !entry.questId().equals(trackedQuestId)) {
            JournalUnreadBadgeRenderer.draw(graphics, x + width - (ore ? 23 : 18),
                    y + Math.max(1, (int) faceCenter), (int) (255 * rowAlpha));
        }
    }

    private void renderMarkAllRead(GuiGraphics graphics, int x, int y, int width, int height,
                                   int mouseX, int mouseY, int theme, float effectiveAlpha) {
        if (!ArcQuestConfig.shouldShowQuestJournalMarkAllReadButton()
                || !QuestChangeNotificationManager.INSTANCE.hasAnyUnread()) return;
        HudRect bounds = markAllReadBounds(x, y, width, height);
        boolean hovered = bounds.contains(mouseX, mouseY);
        if (hovered) screen.requestPointerCursor();
        int footerTop = y + contentViewportHeight(height);
        HudDraw.fill(graphics, x + 3, footerTop, x + width - 3, footerTop + 1,
                HudAnimUtil.withAlpha(theme, (int) (150 * effectiveAlpha)));
        JournalButtonRenderer.drawCyberButton(graphics, screen.getFont(), bounds,
                Component.translatable("gui.arc_quest.mark_all_read").getString(),
                theme, hovered ? 1f : 0f, true, effectiveAlpha);
    }

    private int contentViewportHeight(int height) {
        return Math.max(1, height - (ArcQuestConfig.shouldShowQuestJournalMarkAllReadButton()
                && QuestChangeNotificationManager.INSTANCE.hasAnyUnread()
                ? MARK_ALL_READ_FOOTER_HEIGHT : 0));
    }

    private HudRect markAllReadBounds(int x, int y, int width, int height) {
        return new HudRect(x + 4, y + height - MARK_ALL_READ_BUTTON_HEIGHT - 4,
                Math.max(1, width - 8), MARK_ALL_READ_BUTTON_HEIGHT);
    }

    private TextCache getTextCache(String key, Component displayName) {
        if (textLanguage != Language.getInstance()) {
            textLanguage = Language.getInstance();
            textCache.clear();
        }
        TextCache existing = textCache.get(key);
        if (existing != null && !existing.component.equals(displayName)) textCache.remove(key);
        return textCache.computeIfAbsent(key, ignored -> {
            TextCache cache = new TextCache();
            cache.component = displayName;
            cache.displayName = displayName.getVisualOrderText();
            cache.width = screen.getFont().width(displayName);
            return cache;
        });
    }

    private FormattedCharSequence fitText(TextCache cachedText, int maxDrawWidth, float scale) {
        if (cachedText.lastMaxWidth != maxDrawWidth || cachedText.lastScale != scale) {
            int allowedWidth = (int) (maxDrawWidth / scale);
            cachedText.lastDrawName = StyledTextUtil.fitSingleLine(
                    screen.getFont(), cachedText.component, allowedWidth);
            cachedText.lastMaxWidth = maxDrawWidth;
            cachedText.lastScale = scale;
        }
        return cachedText.lastDrawName;
    }

    public void clampScroll(int listHeight) {
        targetScroll = Math.max(0, Math.min(targetScroll, Math.max(0, getContentHeight() - listHeight)));
    }

    public boolean mouseClicked(double mouseX, double mouseY, int x, int y, int width, int height) {
        int contentHeight = getContentHeight();
        if (ArcQuestConfig.shouldShowQuestJournalMarkAllReadButton()
                && QuestChangeNotificationManager.INSTANCE.hasAnyUnread()
                && markAllReadBounds(x, y, width, height).contains(mouseX, mouseY)) {
            QuestChangeNotificationManager.INSTANCE.markAllRead();
            screen.playClick();
            return true;
        }
        int listHeight = contentViewportHeight(height);
        JournalScrollbar.ScrollInteraction scrollInteraction = scrollbar.mouseClicked(
                mouseX, mouseY, scrollbarTrack(x, y, width, listHeight), 6, contentHeight, scrollOffset);
        if (scrollInteraction.consumed()) {
            targetScroll = scrollInteraction.scrollOffset();
            return true;
        }

        if (mouseX < x || mouseX > x + width - 6 || mouseY < y || mouseY > y + listHeight) return false;

        double relativeY = mouseY - y + scrollOffset;
        float rowTop = 0f;
        for (JournalListLayout.Row row : rows) {
            float rowHeight = getRowHeight(row);
            if (rowHeight >= 1f && relativeY >= rowTop && relativeY < rowTop + rowHeight) {
                if (row instanceof JournalListLayout.GroupRow groupRow) {
                    ResourceLocation groupId = groupRow.group().id();
                    boolean expanded = !isGroupExpanded(groupId);
                    groupExpanded.put(groupId, expanded);
                    GroupExpansionStatePersistence.getInstance().setExpanded(
                            GroupExpansionStatePersistence.JOURNAL_SCOPE, groupId, expanded);
                    clampScroll(listHeight);
                    screen.playClick();
                } else if (row instanceof JournalListLayout.QuestRow questRow && rowHeight > 4f) {
                    screen.onEntrySelected(questRow.questIndex());
                }
                return true;
            }
            rowTop += rowHeight;
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int y, int height) {
        int listHeight = contentViewportHeight(height);
        JournalScrollbar.ScrollInteraction interaction = scrollbar.mouseDragged(mouseY,
                new HudRect(0, y + 2, 4, Math.max(1, listHeight - 4)), getContentHeight(), targetScroll);
        if (interaction.consumed()) targetScroll = interaction.scrollOffset();
        return interaction.consumed();
    }

    public boolean mouseReleased(int button) {
        return scrollbar.mouseReleased(button);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta,
                                 int x, int y, int width, int height) {
        int listHeight = contentViewportHeight(height);
        if (mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + listHeight) {
            targetScroll -= delta * JournalConstants.ENTRY_HEIGHT;
            clampScroll(listHeight);
            return true;
        }
        return false;
    }

    private HudRect scrollbarTrack(int x, int y, int width, int height) {
        return new HudRect(x + width - 6, y + 2, 4, Math.max(1, height - 4));
    }

    private static class TextCache {
        Component component;
        FormattedCharSequence displayName;
        int width;
        FormattedCharSequence lastDrawName;
        int lastMaxWidth = Integer.MIN_VALUE;
        float lastScale = -1f;
    }
}
