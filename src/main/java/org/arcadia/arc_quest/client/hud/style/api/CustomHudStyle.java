package org.arcadia.arc_quest.client.hud.style.api;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.arcadia.arc_quest.client.hud.HudAnimUtil;
import org.arcadia.arc_quest.client.hud.StyledTextUtil;
import org.arcadia.arc_quest.client.hud.style.HudArrowRenderer;
import org.arcadia.arc_quest.client.hud.style.HudStylePalette;
import org.arcadia.arc_quest.client.hud.style.HudStyleRenderer;

/**
 * Extension point allowing external client mods to register complete Arc Quest UI/HUD styles.
 * Implement the core primitives and optionally override semantic hooks for dialogue, tabs,
 * scrollbars, toasts, splash banners, and arrows.
 */
public interface CustomHudStyle {
    ResourceLocation id();

    default Component displayName() {
        return Component.translatable("gui." + id().getNamespace() + ".hud_style." + id().getPath());
    }

    /** Transforms neutral decorative colors drawn through HudDraw. */
    default int decorationInk(int argb) {
        return argb;
    }

    /** Transforms text colors drawn through HudDraw according to the active surface tone. */
    default int textInk(int argb, HudSurfaceTone tone) {
        return argb;
    }

    /** Controls whether text drawn through HudDraw renders a drop shadow on the given surface tone. */
    default boolean textShadow(boolean requestedShadow, HudSurfaceTone tone) {
        return requestedShadow;
    }

    /** When true, call sites skip legacy 1px square fast-frames over styled rounded surfaces. */
    default boolean suppressesLegacyChrome() {
        return false;
    }

    /** Accent for the quest journal's outer panels and navigation controls. */
    default int journalChromeTheme(int theme) {
        return screenChromeTheme(theme);
    }

    /** Accent for shared screen surfaces and navigation controls. */
    default int screenChromeTheme(int theme) {
        return theme;
    }

    /** Optional override for HudDraw.fillGradient; return true if handled. */
    default boolean fillGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int top, int bottom) {
        return false;
    }

    void panel(GuiGraphics g, int x, int y, int w, int h, float alpha, int theme);

    void glassPanel(GuiGraphics g, int x, int y, int w, int h, int background, float alpha, int theme);

    default void glassAccentPanel(GuiGraphics g, int x, int y, int w, int h, int background, float alpha, int theme) {
        glassPanel(g, x, y, w, h, background, alpha, theme);
        if (w > 16 && h > 12) {
            g.fill(x + 4, y + 6, x + 5, y + h - 6, HudStylePalette.argb(theme, alpha * 0.8f));
        }
    }

    void outline(GuiGraphics g, int x, int y, int w, int h, float alpha, int theme);

    void card(GuiGraphics g, int x, int y, int w, int h, boolean selected, boolean hovered, float alpha, int theme);

    void field(GuiGraphics g, int x, int y, int w, int h, boolean focused, float alpha, int theme);

    /** Draws a button face and returns any downward press offset in GUI pixels. */
    int button(GuiGraphics g, int x, int y, int w, int h, HudStyleRenderer.Action action,
               boolean hovered, boolean enabled, boolean pressed, float alpha, int theme);

    default int buttonTextColor(HudStyleRenderer.Action action, boolean enabled, float alpha, int theme) {
        return HudStylePalette.argb(enabled ? 0xFFFFFF : 0xA5A5A5, alpha);
    }

    default boolean buttonTextShadow(HudStyleRenderer.Action action, boolean enabled) {
        return false;
    }

    default boolean buttonTextShadow(HudStyleRenderer.Action action, boolean enabled, int theme) {
        return buttonTextShadow(action, enabled);
    }

    default void labeledButton(GuiGraphics g, Font font, Component text, int x, int y, int w, int h,
                               HudStyleRenderer.Action action, boolean hovered, boolean enabled,
                               boolean pressed, float alpha, int theme) {
        if (w <= 0 || h <= 0 || HudStylePalette.unit(alpha) <= 3f / 255f) return;
        int offset = button(g, x, y, w, h, action, hovered, enabled, pressed, alpha, theme);
        var visible = StyledTextUtil.fitSingleLine(font, text, Math.max(1, w - 12));
        g.drawString(font, visible, x + (w - font.width(visible)) / 2,
                y + (h - font.lineHeight) / 2 + offset,
                buttonTextColor(action, enabled, alpha, theme),
                buttonTextShadow(action, enabled, theme));
    }

    void progress(GuiGraphics g, int x, int y, int w, int h, float fraction, float alpha, int theme);

    void marker(GuiGraphics g, int accent, float tier, boolean pointer);

    /**
     * Transforms the base ARGB color of a quest waypoint's name and distance, including
     * the off-screen distance label. Preserve the input alpha to retain marker fading.
     * The black outline and any explicit rich-text colors are drawn independently.
     */
    default int questMarkerTextInk(int argb) {
        return argb;
    }

    /** Optional custom scrollbar skin; return true if handled. */
    default boolean scrollbar(GuiGraphics g, int x, int y, int w, int h,
                              int thumbY, int thumbHeight, boolean dragging, float alpha, int theme) {
        return false;
    }

    /** Optional custom tab face for JournalTabStrip and GuideCategoryTabs; return true if handled. */
    default boolean tabFace(GuiGraphics g, int x, int y, int w, int h,
                            boolean active, boolean hovered, float alpha, int theme) {
        return false;
    }

    default int tabTextColor(boolean active, boolean hovered, int alpha, int theme) {
        return active ? HudAnimUtil.withAlpha(0xFFFFFF, alpha)
                : hovered ? HudAnimUtil.withAlpha(0xDDDDDD, alpha)
                : HudAnimUtil.withAlpha(0x888888, alpha);
    }

    default boolean tabTextShadow(boolean active, boolean hovered) {
        return true;
    }

    default boolean tabTextShadow(boolean active, boolean hovered, int theme) {
        return tabTextShadow(active, hovered);
    }

    /** Optional custom directional arrow; return true if handled. */
    default boolean arrow(GuiGraphics g, int x, int y, HudArrowRenderer.Direction direction, int color) {
        return false;
    }

    /** Optional override for left vertical accent bars (HudRenderUtil.drawCyberneticEdge); return true if handled. */
    default boolean accentBar(GuiGraphics g, int x, int y, int height, float alpha, int theme) {
        return false;
    }

    /** Optional custom dialogue main box; return true if handled. */
    default boolean dialogueBox(GuiGraphics g, int x, int y, int w, int h, float alpha, int theme) {
        return false;
    }

    /** Left inset for dialogue body text, used for both positioning and wrapping. */
    default int dialogueBodyLeftInset() {
        return 12;
    }

    /** Vertical inset from the top of the dialogue box to the first line of body text. */
    default int dialogueBodyTopInset(boolean hasSpeaker) {
        return hasSpeaker ? 38 : 20;
    }

    /** Optional custom dialogue speaker nameplate; return true if handled. */
    default boolean dialogueSpeaker(GuiGraphics g, Font font, Component speaker,
                                    int boxX, int boxY, int textBaseX, int speakerY, float alpha, int theme) {
        return false;
    }

    /** Optional custom dialogue choice button (draws background + indicator + label); return true if handled. */
    default boolean dialogueChoice(GuiGraphics g, Font font, FormattedCharSequence text,
                                   int x, int y, int w, int h,
                                   boolean hovered, boolean selected, boolean enabled,
                                   float hoverEase, float alpha, int theme) {
        return false;
    }

    /** Optional custom dialogue continue triangle/indicator; return true if handled. */
    default boolean dialogueContinueIndicator(GuiGraphics g, int x, int y, float timeSec, float alpha) {
        return false;
    }

    default boolean dialogueContinueIndicator(GuiGraphics g, int x, int y, int boxX, int boxY, int boxW, int boxH,
                                              float timeSec, float alpha) {
        return dialogueContinueIndicator(g, x, y, timeSec, alpha);
    }

    /** Optional custom left-center toast card surface; return true if handled. */
    default boolean toastPanel(GuiGraphics g, int x, int y, int w, int h, float alpha, int theme) {
        return false;
    }

    /** Optional horizontal pixel reserve on the right edge of toast text for custom style badges. */
    default int toastRightReserve() {
        return 0;
    }

    /** Optional custom center quest splash banner surface; return true if handled. */
    default boolean splashCard(GuiGraphics g, int w, int h, float alpha, int theme) {
        return false;
    }

    /** Optional custom mod config row card; return true if handled. */
    default boolean configRow(GuiGraphics g, int x, int y, int w, int h, boolean hovered, float alpha, int theme) {
        return false;
    }

    /** Optional custom hover backdrop for non-selected list rows; return true if handled. */
    default boolean listRowHover(GuiGraphics g, int x, int y, int w, int h, float hover, float alpha, int theme) {
        return false;
    }
}
