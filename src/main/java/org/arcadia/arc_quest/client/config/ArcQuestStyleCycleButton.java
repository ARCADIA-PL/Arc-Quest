package org.arcadia.arc_quest.client.config;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.arcadia.arc_quest.client.hud.HudAnimUtil;
import org.arcadia.arc_quest.client.hud.StyledTextUtil;
import org.arcadia.arc_quest.client.hud.component.HudRect;
import org.arcadia.arc_quest.client.hud.quest.journal.QuestJournalScreen;
import org.arcadia.arc_quest.client.hud.quest.journal.component.JournalTabStrip;
import org.arcadia.arc_quest.client.hud.style.HudDraw;
import org.arcadia.arc_quest.client.hud.style.HudStyleRenderer;
import org.arcadia.arc_quest.client.hud.style.api.HudStyleRegistry;
import org.arcadia.arc_quest.config.ArcQuestConfig;

import java.util.List;

public final class ArcQuestStyleCycleButton {
    private static final int MAX_WIDTH = 150;
    private static final int TEXT_PADDING = 8;
    private static final int MENU_PADDING = 4;
    private static final int ROW_HEIGHT = 20;
    private boolean expanded;
    private int firstRow;

    public boolean isExpanded() {
        if (expanded && HudStyleRegistry.selectableStyleIds().size() <= 2) close();
        return expanded;
    }

    public boolean close() {
        boolean wasExpanded = expanded;
        expanded = false;
        return wasExpanded;
    }

    public void render(QuestJournalScreen screen, GuiGraphics graphics, Font font, int screenWidth, int screenHeight,
                       int mouseX, int mouseY, int theme, float opacity) {
        int alpha = ArcQuestTopBarButtonRenderer.fade(0xFFFFFFFF, opacity) >>> 24;
        if (alpha <= 8) return;
        List<ResourceLocation> styles = HudStyleRegistry.selectableStyleIds();
        if (styles.size() <= 2) close();
        ResourceLocation active = HudStyleRegistry.activeStyleId();
        Component currentStyle = HudStyleRegistry.displayName(active);
        HudRect button = buttonBounds(font, screenWidth, styles);
        boolean hovered = button.contains(mouseX, mouseY);
        ArcQuestTopBarButtonRenderer.drawControlFace(graphics, button, hovered || expanded, alpha, theme);
        drawLabel(graphics, font, button, label(currentStyle), true, hovered || expanded, alpha, theme);
        if (expanded) {
            renderMenu(screen, graphics, font, menuRows(button, screenHeight, styles.size()), styles, active,
                    mouseX, mouseY, theme);
        }
        if (hovered && styles.size() > 1) {
            screen.requestPointerCursor();
            if (!expanded) {
                String key = styles.size() == 2 ? "arc_quest.gui.journal.next_style" : "arc_quest.gui.journal.choose_style";
                screen.setHoveredCustomTooltip(List.of(Component.translatable(key, currentStyle)));
            }
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton, Font font, int screenWidth, int screenHeight) {
        List<ResourceLocation> styles = HudStyleRegistry.selectableStyleIds();
        if (styles.size() <= 2) close();
        HudRect button = buttonBounds(font, screenWidth, styles);
        HudRect rows = menuRows(button, screenHeight, styles.size());
        if (expanded) {
            if (mouseButton == 0 && rows.contains(mouseX, mouseY)) {
                int row = (int) (mouseY - rows.y()) / ROW_HEIGHT;
                HudStyleRegistry.setActiveStyle(styles.get(firstVisibleRow(rows, styles.size()) + row));
                ArcQuestConfig.SPEC.save();
            }
            close();
            return true;
        }
        if (mouseButton != 0 || styles.size() < 2 || !button.contains(mouseX, mouseY)) return false;
        if (styles.size() == 2) {
            HudStyleRegistry.cycleActiveStyle();
            ArcQuestConfig.SPEC.save();
        } else {
            expanded = true;
            firstRow = Math.max(0, styles.indexOf(HudStyleRegistry.activeStyleId()) - rows.height() / ROW_HEIGHT + 1);
        }
        return true;
    }

    public boolean mouseScrolled(double delta, Font font, int screenWidth, int screenHeight) {
        if (!isExpanded()) return false;
        List<ResourceLocation> styles = HudStyleRegistry.selectableStyleIds();
        HudRect rows = menuRows(buttonBounds(font, screenWidth, styles), screenHeight, styles.size());
        if (delta != 0) {
            firstRow = Mth.clamp(firstVisibleRow(rows, styles.size()) + (delta > 0 ? -1 : 1),
                    0, styles.size() - rows.height() / ROW_HEIGHT);
        }
        return true;
    }

    private void renderMenu(QuestJournalScreen screen, GuiGraphics graphics, Font font, HudRect rows,
                            List<ResourceLocation> styles, ResourceLocation active, int mouseX, int mouseY, int theme) {
        int frameX = rows.x() - MENU_PADDING;
        int frameY = rows.y() - MENU_PADDING;
        int frameWidth = rows.width() + 2 * MENU_PADDING;
        int frameHeight = rows.height() + 2 * MENU_PADDING;
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        if (HudDraw.isStyled()) {
            HudStyleRenderer.panel(graphics, frameX, frameY, frameWidth, frameHeight, 1f, theme);
        } else {
            HudAnimUtil.drawFrame(graphics, frameX, frameY, frameWidth, frameHeight, 0xFF181E29, 0xFF637189);
        }
        int start = firstVisibleRow(rows, styles.size());
        for (int row = 0; row < rows.height() / ROW_HEIGHT; row++) {
            ResourceLocation style = styles.get(start + row);
            HudRect bounds = new HudRect(rows.x(), rows.y() + row * ROW_HEIGHT, rows.width(), ROW_HEIGHT);
            boolean selected = style.equals(active);
            boolean hovered = bounds.contains(mouseX, mouseY);
            JournalTabStrip.drawTabFace(graphics, bounds, selected, hovered, 255, theme);
            if (!HudDraw.isStyled() && hovered) {
                graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom() - 2, 0x28FFFFFF);
            }
            drawLabel(graphics, font, bounds, HudStyleRegistry.displayName(style), selected, hovered, 255, theme);
            if (hovered) screen.requestPointerCursor();
        }
        graphics.flush();
        graphics.pose().popPose();
    }

    private static void drawLabel(GuiGraphics graphics, Font font, HudRect bounds, Component label,
                                  boolean selected, boolean hovered, int alpha, int theme) {
        var custom = HudDraw.customStyle();
        int color = custom == null ? HudDraw.textInk((alpha << 24) | 0xFFFFFF)
                : custom.tabTextColor(selected, hovered, alpha, theme);
        boolean shadow = custom != null && custom.tabTextShadow(selected, hovered, theme);
        var fitted = StyledTextUtil.fitSingleLine(font, label, bounds.width() - 2 * TEXT_PADDING);
        graphics.drawString(font, fitted, bounds.x() + (bounds.width() - font.width(fitted)) / 2,
                JournalTabStrip.contentTop(bounds, font.lineHeight, false), color, shadow);
    }

    private int firstVisibleRow(HudRect rows, int styleCount) {
        return Mth.clamp(firstRow, 0, styleCount - rows.height() / ROW_HEIGHT);
    }

    private static Component label(Component style) {
        return Component.translatable("arc_quest.gui.journal.style_label", style);
    }

    private static HudRect buttonBounds(Font font, int screenWidth, List<ResourceLocation> styles) {
        int width = ArcQuestTopBarButtonRenderer.ICON_WIDTH;
        for (ResourceLocation style : styles) {
            width = Math.max(width, font.width(label(HudStyleRegistry.displayName(style))) + 2 * TEXT_PADDING);
        }
        width = Math.min(MAX_WIDTH, width);
        return ArcQuestTopBarButtonRenderer.controlBounds(screenWidth - ArcQuestTopBarButtonRenderer.MARGIN - width, width);
    }

    private static HudRect menuRows(HudRect button, int screenHeight, int styleCount) {
        int top = button.bottom() + 3 + MENU_PADDING;
        int visible = Math.min(styleCount, Math.max(0, (screenHeight - top - MENU_PADDING) / ROW_HEIGHT));
        return new HudRect(button.x() + MENU_PADDING, top, button.width() - 2 * MENU_PADDING, visible * ROW_HEIGHT);
    }
}
