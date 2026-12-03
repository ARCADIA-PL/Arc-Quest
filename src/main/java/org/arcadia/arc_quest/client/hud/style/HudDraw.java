package org.arcadia.arc_quest.client.hud.style;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.arcadia.arc_quest.client.hud.style.api.CustomHudStyle;
import org.arcadia.arc_quest.client.hud.style.api.HudStyleRegistry;
import org.arcadia.arc_quest.client.hud.style.api.HudSurfaceTone;
import org.arcadia.arc_quest.config.ArcQuestConfig;
import org.arcadia.arc_quest.config.HudArtStyle;

/** Explicit ArcQ-only drawing boundary. Never intercepts Minecraft, JEI, textures or item passes. */
public final class HudDraw {
    private static final HudSurfaceTone[] TONE_STACK = new HudSurfaceTone[16];
    private static int toneDepth = 0;

    private HudDraw() {}

    public static CustomHudStyle customStyle() { return HudStyleRegistry.activeCustomStyle(); }
    public static boolean isCustomStyled() { return customStyle() != null; }

    public static int screenChromeTheme(int theme) {
        CustomHudStyle custom = customStyle();
        return custom == null ? theme : custom.screenChromeTheme(theme);
    }
    public static boolean isOre() { return !isCustomStyled() && HudStyleRegistry.activeBuiltinStyle() == HudArtStyle.ORE; }
    public static boolean isStyled() { return isCustomStyled() || HudStyleRegistry.activeBuiltinStyle() != HudArtStyle.DEFAULT; }
    public static boolean suppressLegacyChrome() {
        CustomHudStyle custom = customStyle();
        return isOre() || (custom != null && custom.suppressesLegacyChrome());
    }

    public static HudSurfaceTone currentSurfaceTone() {
        return toneDepth > 0 ? TONE_STACK[toneDepth - 1] : HudSurfaceTone.PANEL;
    }

    public static void pushSurfaceTone(HudSurfaceTone tone) {
        if (toneDepth < TONE_STACK.length) {
            TONE_STACK[toneDepth++] = tone == null ? HudSurfaceTone.PANEL : tone;
        }
    }

    public static void popSurfaceTone() {
        if (toneDepth > 0) toneDepth--;
    }

    public static int ink(int color) {
        CustomHudStyle custom = customStyle();
        if (custom != null) return custom.decorationInk(color);
        return isOre() ? OrePalette.decoration(color) : color;
    }
    public static int textInk(int color) {
        CustomHudStyle custom = customStyle();
        if (custom != null) return custom.textInk(color, currentSurfaceTone());
        return isOre() ? OrePalette.text(color) : color;
    }
    public static boolean textShadow(boolean requestedShadow) {
        CustomHudStyle custom = customStyle();
        return custom != null ? custom.textShadow(requestedShadow, currentSurfaceTone()) : requestedShadow;
    }

    /** Uses the existing scroll geometry and draws the Ore skin when selected. */
    public static boolean oreScrollbar(GuiGraphics g, int x, int y, int width, int height,
                                       int thumbY, int thumbHeight, boolean dragging, float alpha, int theme) {
        CustomHudStyle custom = customStyle();
        if (custom != null && custom.scrollbar(g, x, y, width, height, thumbY, thumbHeight, dragging, alpha, theme)) {
            return true;
        }
        if (!isOre()) return false;
        OreUiRenderer.scrollbar(g, x, y, width, height, thumbY - y, thumbHeight, false, dragging, alpha, theme);
        return true;
    }

    public static void surface(GuiGraphics g, int x1, int y1, int x2, int y2, int legacy, float opacity, int theme) {
        if (isStyled()) HudStyleRenderer.panel(g, x1, y1, x2 - x1, y2 - y1, opacity, theme);
        else g.fill(x1, y1, x2, y2, legacy);
    }
    /** Background includes its legacy alpha. Ore uses the animation opacity for its solid material. */
    public static void glassSurface(GuiGraphics g, int x1, int y1, int x2, int y2, int background, float edgeOpacity, int theme) {
        if (isStyled()) HudStyleRenderer.glassPanel(g, x1, y1, x2 - x1, y2 - y1, background, edgeOpacity, theme);
        else g.fill(x1, y1, x2, y2, background);
    }
    public static void glassFrame(GuiGraphics g, int x, int y, int w, int h, int background, int border, float edgeOpacity, int theme) {
        if (isStyled()) HudStyleRenderer.glassPanel(g, x, y, w, h, background, edgeOpacity, theme);
        else org.arcadia.arc_quest.client.hud.HudAnimUtil.drawFrame(g, x, y, w, h, background, border);
    }
    public static void frame(GuiGraphics g, int x, int y, int w, int h, int background, int border, float opacity) {
        if (isStyled()) HudStyleRenderer.panel(g, x, y, w, h, opacity, border);
        else org.arcadia.arc_quest.client.hud.HudAnimUtil.drawFrame(g, x, y, w, h, background, border);
    }

    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, ink(color));
    }
    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int z, int color) {
        g.fill(x1, y1, x2, y2, z, ink(color));
    }
    public static void fillGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int top, int bottom) {
        CustomHudStyle custom = customStyle();
        if (custom != null && custom.fillGradient(g, x1, y1, x2, y2, top, bottom)) return;
        if (!isOre()) { g.fillGradient(x1, y1, x2, y2, top, bottom); return; }
        // Ore trim uses discrete bands instead of the default glow.
        int mid = y1 + (y2 - y1) / 2;
        if (mid > y1 && (top >>> 24) != 0) g.fill(x1, y1, x2, mid, OrePalette.neutral(top));
        if (y2 > mid && (bottom >>> 24) != 0) g.fill(x1, mid, x2, y2, OrePalette.neutral(bottom));
    }
    public static void renderOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.renderOutline(x, y, w, h, ink(color));
    }
    public static int drawString(GuiGraphics g, Font font, String text, int x, int y, int color, boolean shadow) {
        return g.drawString(font, text, x, y, textInk(color), textShadow(shadow));
    }
    public static int drawString(GuiGraphics g, Font font, String text, float x, float y, int color, boolean shadow) {
        return g.drawString(font, text, x, y, textInk(color), textShadow(shadow));
    }
    public static int drawString(GuiGraphics g, Font font, Component text, int x, int y, int color, boolean shadow) {
        return g.drawString(font, text, x, y, textInk(color), textShadow(shadow));
    }
    public static int drawString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        return g.drawString(font, text, x, y, textInk(color), textShadow(shadow));
    }
    public static int drawString(GuiGraphics g, Font font, String text, int x, int y, int color) {
        return drawString(g, font, text, x, y, color, true);
    }
    public static int drawString(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        return drawString(g, font, text, x, y, color, true);
    }
    public static int drawString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color) {
        return drawString(g, font, text, x, y, color, true);
    }
    public static void drawCenteredString(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, textInk(color), textShadow(true));
    }
    public static void drawCenteredString(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        FormattedCharSequence seq = text.getVisualOrderText();
        g.drawString(font, seq, x - font.width(seq) / 2, y, textInk(color), textShadow(true));
    }
    public static void drawCenteredString(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, textInk(color), textShadow(true));
    }
}
