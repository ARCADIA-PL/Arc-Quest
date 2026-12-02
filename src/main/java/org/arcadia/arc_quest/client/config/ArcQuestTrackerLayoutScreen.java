package org.arcadia.arc_quest.client.config;

import org.arcadia.arc_quest.client.hud.style.HudStyleRenderer;
import org.arcadia.arc_quest.client.hud.style.HudDraw;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.arcadia.arc_quest.client.hud.HudAnimUtil;
import org.arcadia.arc_quest.client.hud.StyledTextUtil;
import org.arcadia.arc_quest.client.hud.quest.tracker.QuestTrackerPanel;
import org.arcadia.arc_quest.client.hud.quest.tracker.TrackerLayout;
import org.arcadia.arc_quest.client.hud.quest.tracker.TrackerStyle;
import org.arcadia.arc_quest.config.ArcQuestTrackerConfig;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.util.List;

/** Full-screen tracker preview. Only the explicit Save action persists the draft. */
public final class ArcQuestTrackerLayoutScreen extends Screen {
    private static final int MARGIN = 8;
    private static final int HANDLE_SIZE = 16;
    private static final double SCALE_STEP = 0.05;

    private final Screen parent;
    private final int themeColor;
    private final QuestTrackerPanel preview = new QuestTrackerPanel();
    private TrackerLayout.Settings draft;
    private TrackerStyle draftStyle;
    private boolean draftEnabled;
    private TrackerLayout.Frame frame;
    private Gesture gesture = Gesture.NONE;
    private TrackerLayout.Settings dragSettings;
    private TrackerLayout.Frame dragFrame;
    private double dragMouseX;
    private double dragMouseY;
    private Rect toolbar;
    private List<FormattedCharSequence> hintLines = List.of();
    private List<FormattedCharSequence> styleDescriptionLines = List.of();
    private final Button[] styleButtons = new Button[TrackerStyle.values().length];
    private int toolbarTextY;
    private int lastToolbarWidth = -1;
    private int lastToolbarHeight = -1;
    private TrackerStyle lastToolbarStyle;
    private String lastToolbarLanguage;
    private Button scaleButton;
    private Button visibilityButton;
    private Button reset;
    private Button cancel;
    private Button save;

    public ArcQuestTrackerLayoutScreen(Screen parent) {
        this(parent, 0x56C8FF);
    }

    public ArcQuestTrackerLayoutScreen(Screen parent, int themeColor) {
        super(Component.translatable("gui.arc_quest.tracker_layout.title"));
        this.parent = parent;
        this.themeColor = themeColor & 0xFFFFFF;
        this.draft = ArcQuestTrackerConfig.layout();
        this.draftStyle = ArcQuestTrackerConfig.style();
        this.draftEnabled = ArcQuestTrackerConfig.enabled();
    }

    /** Current unsaved layout, also useful to integrations inspecting the editor. */
    public TrackerLayout.Settings draftLayout() {
        return draft;
    }

    public TrackerStyle draftStyle() {
        return draftStyle;
    }

    public boolean draftEnabled() {
        return draftEnabled;
    }

    /** Screen-space preview bounds; available after the screen has initialized. */
    public TrackerLayout.Frame previewBounds() {
        return frame;
    }

    @Override
    protected void init() {
        gesture = Gesture.NONE;
        for (TrackerStyle style : TrackerStyle.values()) {
            styleButtons[style.ordinal()] = addRenderableWidget(new EditorButton(
                    Component.translatable(style.translationKey()), button -> {
                draftStyle = style;
                resolveFrame();
            }, style));
        }
        scaleButton = addRenderableWidget(new EditorButton(
                scaleButtonMessage(300),
                button -> openScaleSlider(),
                Component.translatable("gui.arc_quest.tracker_layout.scale_title")));
        visibilityButton = addRenderableWidget(new EditorButton(
                visibilityButtonMessage(),
                button -> {
                    draftEnabled = !draftEnabled;
                    button.setMessage(visibilityButtonMessage());
                },
                () -> draftEnabled));
        reset = addRenderableWidget(new EditorButton(
                Component.translatable("gui.arc_quest.tracker_layout.reset"), button -> {
            draft = TrackerLayout.DEFAULT;
            draftStyle = TrackerStyle.CLASSIC;
            draftEnabled = true;
            visibilityButton.setMessage(visibilityButtonMessage());
            resolveFrame();
        }));
        cancel = addRenderableWidget(new EditorButton(CommonComponents.GUI_CANCEL, button -> onClose()));
        save = addRenderableWidget(new EditorButton(
                Component.translatable("gui.arc_quest.tracker_layout.save"), button -> {
            ArcQuestTrackerConfig.save(draft, draftStyle, draftEnabled);
            onClose();
        }));
        resolveFrame();
        layoutToolbar();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the game HUD visible, so position can be judged against the hotbar
        // and other overlays. Rendering the parent would cover that reference.
        if (minecraft == null || minecraft.level == null) {
            HudDraw.fill(graphics, 0, 0, width, height, 0xFF101720);
        }
        frame = preview.renderPreview(graphics, width, height, partialTick, draft, draftStyle);
        graphics.flush();
        // Item and text batches may leave a foreground depth value. The editing
        // chrome starts a separate depth pass, like the existing text-size modal.
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        try {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            RenderSystem.depthMask(depthWrite);
        }
        if (gesture == Gesture.NONE) layoutToolbar();
        renderSelection(graphics, mouseX, mouseY);
        renderToolbar(graphics);
        scaleButton.setMessage(scaleButtonMessage(toolbar.width()));
        visibilityButton.setMessage(visibilityButtonMessage());
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    private void renderSelection(GuiGraphics graphics, int mouseX, int mouseY) {
        if (frame == null) return;
        int left = (int) Math.floor(frame.x());
        int top = (int) Math.floor(frame.y());
        int right = (int) Math.ceil(frame.x() + frame.width());
        int bottom = (int) Math.ceil(frame.y() + frame.height());
        boolean hovered = (toolbar == null || !toolbar.contains(mouseX, mouseY))
                && (previewContains(mouseX, mouseY) || resizeHandle().contains(mouseX, mouseY));
        int color = withAlpha(themeColor, hovered || gesture != Gesture.NONE ? 245 : 145);
        HudDraw.fill(graphics, left - 1, top - 1, right + 1, top, color);
        HudDraw.fill(graphics, left - 1, bottom, right + 1, bottom + 1, color);
        HudDraw.fill(graphics, left - 1, top, left, bottom, color);
        HudDraw.fill(graphics, right, top, right + 1, bottom, color);
        int handleColor = gesture == Gesture.RESIZE || resizeHandle().contains(mouseX, mouseY)
                ? 0xFFFFFFFF : withAlpha(themeColor, 255);
        HudDraw.fill(graphics, right - 7, bottom - 2, right + 1, bottom + 1, handleColor);
        HudDraw.fill(graphics, right - 2, bottom - 7, right + 1, bottom + 1, handleColor);
        HudDraw.fill(graphics, right - 7, bottom - 6, right - 4, bottom - 4, handleColor);
        if (!draftEnabled) {
            HudDraw.fill(graphics, left, top, right, bottom, 0x7A0B1018);
            Component hiddenLabel = Component.translatable("gui.arc_quest.tracker_layout.hidden_badge");
            int badgeW = Math.min(Math.max(24, right - left - 8), font.width(hiddenLabel) + 12);
            int badgeH = font.lineHeight + 6;
            int badgeX = left + ((right - left) - badgeW) / 2;
            int badgeY = top + ((bottom - top) - badgeH) / 2;
            HudDraw.fill(graphics, badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, 0xD8141922);
            HudDraw.drawCenteredString(graphics, font,
                    StyledTextUtil.fitSingleLine(font, hiddenLabel, Math.max(1, badgeW - 6)),
                    badgeX + badgeW / 2, badgeY + 3, 0xFFE2EAF4);
        }
    }

    private void renderToolbar(GuiGraphics graphics) {
        if (HudDraw.isStyled()) {
            HudDraw.surface(graphics, toolbar.x(), toolbar.y(), toolbar.right(), toolbar.bottom(),
                    0xF2141922, 1f, themeColor);
            if (!HudDraw.suppressLegacyChrome()) {
                HudDraw.fill(graphics, toolbar.x(), toolbar.y(), toolbar.right(), toolbar.y() + 2,
                        withAlpha(themeColor, 255));
            }
        } else {
            HudAnimUtil.drawFrame(graphics, toolbar.x(), toolbar.y(), toolbar.width(), toolbar.height(),
                    0xF2141922, withAlpha(themeColor, 210));
            HudDraw.fill(graphics, toolbar.x(), toolbar.y(), toolbar.right(), toolbar.y() + 2,
                    withAlpha(themeColor, 255));
        }
        // The title is clipped on very narrow windows; actions always stay inside.
        Component toolbarTitle = toolbar.width() < 230
                ? Component.translatable("gui.arc_quest.tracker_layout.short_title") : title;
        int scaleReserve = scaleButtonWidth(toolbar.width()) + 24;
        HudDraw.drawString(graphics, font, font.plainSubstrByWidth(toolbarTitle.getString(), Math.max(1, toolbar.width() - scaleReserve)),
                toolbar.x() + 10, toolbar.y() + 13, 0xFFF4F8FF, false);
        int textY = toolbar.y() + 84;
        for (FormattedCharSequence line : styleDescriptionLines) {
            HudDraw.drawString(graphics, font, line, toolbar.x() + 10, textY, withAlpha(themeColor, 230), false);
            textY += font.lineHeight + 2;
        }
        textY = toolbar.y() + toolbarTextY;
        for (FormattedCharSequence line : hintLines) {
            HudDraw.drawString(graphics, font, line, toolbar.x() + 10, textY, 0xFFB5C1D0, false);
            textY += font.lineHeight + 2;
        }
    }

    private void layoutToolbar() {
        int toolbarWidth = Math.max(1, Math.min(300, width - MARGIN * 2));
        if (frame != null) {
            int sideSpace = (int) Math.floor(Math.max(frame.x(), width - frame.right()) - MARGIN - 4);
            int verticalSpace = (int) Math.floor(Math.max(frame.y(), height - frame.bottom()) - MARGIN - 4);
            int ordinaryHeight = 120 + (styleDescriptionLines.size() + hintLines.size()) * (font.lineHeight + 2);
            // Prefer a narrower side dock over covering the tracker on small GUI viewports.
            if (sideSpace >= 148 && (sideSpace >= 224 || verticalSpace < ordinaryHeight)) {
                toolbarWidth = Math.min(toolbarWidth, sideSpace);
            }
        }
        String language = minecraft == null ? "" : minecraft.getLanguageManager().getSelected();
        if (lastToolbarWidth != toolbarWidth || lastToolbarHeight != height
                || lastToolbarStyle != draftStyle || !language.equals(lastToolbarLanguage)) {
            int lineHeight = font.lineHeight + 2;
            int lineBudget = Math.max(0, (height - MARGIN * 2 - 118) / lineHeight);
            List<FormattedCharSequence> descriptions = font.split(
                    Component.translatable(draftStyle.descriptionKey()), Math.max(1, toolbarWidth - 20));
            styleDescriptionLines = descriptions.subList(0, Math.min(descriptions.size(), Math.min(2, lineBudget)));
            List<FormattedCharSequence> allHints = font.split(
                    Component.translatable("gui.arc_quest.tracker_layout.hint"), Math.max(1, toolbarWidth - 20));
            hintLines = allHints.subList(0, Math.min(allHints.size(), Math.max(0, lineBudget - styleDescriptionLines.size())));
            toolbarTextY = 86 + styleDescriptionLines.size() * lineHeight;
            lastToolbarWidth = toolbarWidth;
            lastToolbarHeight = height;
            lastToolbarStyle = draftStyle;
            lastToolbarLanguage = language;
        }
        int toolbarHeight = 120 + (styleDescriptionLines.size() + hintLines.size()) * (font.lineHeight + 2);
        int left = Math.min(MARGIN, Math.max(0, width - toolbarWidth));
        int right = Math.max(0, width - MARGIN - toolbarWidth);
        int top = Math.min(MARGIN, Math.max(0, height - toolbarHeight));
        int bottom = Math.max(0, height - MARGIN - toolbarHeight);
        // Prefer bottom-left, then whichever corner obstructs the preview least.
        Rect[] candidates = {new Rect(left, bottom, toolbarWidth, toolbarHeight),
                new Rect(left, top, toolbarWidth, toolbarHeight),
                new Rect(right, bottom, toolbarWidth, toolbarHeight),
                new Rect(right, top, toolbarWidth, toolbarHeight)};
        toolbar = candidates[0];
        for (Rect candidate : candidates) {
            if (overlap(candidate) < overlap(toolbar)) toolbar = candidate;
        }
        int scaleW = scaleButtonWidth(toolbar.width());
        position(scaleButton, toolbar.right() - 10 - scaleW, toolbar.y() + 8, scaleW, 20);
        int styleWidth = Math.max(1, (toolbar.width() - 28) / 3);
        for (int i = 0; i < styleButtons.length; i++) {
            position(styleButtons[i], toolbar.x() + 10 + i * (styleWidth + 4), toolbar.y() + 34, styleWidth, 20);
        }
        position(visibilityButton, toolbar.x() + 10, toolbar.y() + 58, Math.max(1, toolbar.width() - 20), 20);
        int buttonWidth = Math.max(1, (toolbar.width() - 32) / 3);
        int buttonY = toolbar.bottom() - 30;
        position(reset, toolbar.x() + 10, buttonY, buttonWidth, 20);
        position(cancel, toolbar.x() + 16 + buttonWidth, buttonY, buttonWidth, 20);
        position(save, toolbar.right() - 10 - buttonWidth, buttonY, buttonWidth, 20);
    }

    private double overlap(Rect rectangle) {
        if (frame == null) return 0;
        double width = Math.max(0, Math.min(rectangle.right(), frame.x() + frame.width() + 8)
                - Math.max(rectangle.x(), frame.x() - 8));
        double height = Math.max(0, Math.min(rectangle.bottom(), frame.y() + frame.height() + 8)
                - Math.max(rectangle.y(), frame.y() - 8));
        return width * height;
    }

    private static void position(Button button, int x, int y, int width, int height) {
        button.setX(x);
        button.setY(y);
        button.setWidth(width);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0 || toolbar != null && toolbar.contains(mouseX, mouseY)) return false;
        if (frame == null) return false;
        if (resizeHandle().contains(mouseX, mouseY)) gesture = Gesture.RESIZE;
        else if (previewContains(mouseX, mouseY)) gesture = Gesture.MOVE;
        else return false;
        dragMouseX = mouseX;
        dragMouseY = mouseY;
        dragFrame = frame;
        dragSettings = draft;
        setFocused(null);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button != 0 || gesture == Gesture.NONE) {
            return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        }
        double dx = mouseX - dragMouseX;
        double dy = mouseY - dragMouseY;
        if (gesture == Gesture.MOVE) {
            draft = TrackerLayout.moveTo(dragSettings, width, height, guiScale(), dragFrame.contentHeight(),
                    dragFrame.x() + dx, dragFrame.y() + dy);
        } else {
            double ratio = 1 + (dx * dragFrame.width() + dy * dragFrame.height())
                    / Math.max(1, dragFrame.width() * dragFrame.width() + dragFrame.height() * dragFrame.height());
            TrackerLayout.Settings resized = new TrackerLayout.Settings(dragSettings.x(), dragSettings.y(),
                    dragSettings.scale() * ratio);
            draft = TrackerLayout.moveTo(resized, width, height, guiScale(), dragFrame.contentHeight(),
                    dragFrame.x(), dragFrame.y());
        }
        resolveFrame();
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && gesture != Gesture.NONE) {
            gesture = Gesture.NONE;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && gesture == Gesture.NONE && previewContains(mouseX, mouseY)
                && (toolbar == null || !toolbar.contains(mouseX, mouseY))) {
            changeScale(draft.scale() + Math.signum(scrollY) * SCALE_STEP);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (gesture == Gesture.NONE && frame != null) {
            double step = hasShiftDown() ? 10 : 1;
            double dx = keyCode == GLFW.GLFW_KEY_LEFT ? -step : keyCode == GLFW.GLFW_KEY_RIGHT ? step : 0;
            double dy = keyCode == GLFW.GLFW_KEY_UP ? -step : keyCode == GLFW.GLFW_KEY_DOWN ? step : 0;
            if (dx != 0 || dy != 0) {
                draft = TrackerLayout.moveTo(draft, width, height, guiScale(), frame.contentHeight(),
                        frame.x() + dx, frame.y() + dy);
                resolveFrame();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void changeScale(double scale) {
        if (frame == null) return;
        TrackerLayout.Settings resized = new TrackerLayout.Settings(draft.x(), draft.y(), scale);
        draft = TrackerLayout.moveTo(resized, width, height, guiScale(), frame.contentHeight(),
                frame.x(), frame.y());
        resolveFrame();
    }

    private void openScaleSlider() {
        if (minecraft == null) return;
        minecraft.setScreen(ArcQuestTextConfigScreen.forScale(
                this,
                Component.translatable("gui.arc_quest.tracker_layout.scale_title"),
                Component.translatable("gui.arc_quest.tracker_layout.scale_label"),
                TrackerLayout.MIN_SCALE,
                TrackerLayout.MAX_SCALE,
                TrackerLayout.DEFAULT.scale(),
                themeColor,
                () -> draft.scale(),
                this::changeScale,
                () -> {}
        ));
    }

    private int scaleButtonWidth(int toolbarWidth) {
        return toolbarWidth >= 210 ? 78 : 54;
    }

    private Component scaleButtonMessage(int toolbarWidth) {
        long pct = Math.round(draft.scale() * 100);
        return toolbarWidth >= 210
                ? Component.translatable("gui.arc_quest.tracker_layout.scale_button", pct)
                : Component.translatable("gui.arc_quest.mod_config.scale_value", pct);
    }

    private Component visibilityButtonMessage() {
        return Component.translatable(draftEnabled
                ? "gui.arc_quest.tracker_layout.visibility.shown"
                : "gui.arc_quest.tracker_layout.visibility.hidden");
    }

    private void resolveFrame() {
        int contentHeight = frame == null ? 90 : frame.contentHeight();
        frame = TrackerLayout.resolve(width, height, guiScale(), contentHeight, draft, 0);
    }

    private double guiScale() {
        return minecraft == null ? 1 : minecraft.getWindow().getGuiScale();
    }

    private boolean previewContains(double mouseX, double mouseY) {
        return frame != null && mouseX >= frame.x() - 2 && mouseX < frame.x() + frame.width() + 2
                && mouseY >= frame.y() - 2 && mouseY < frame.y() + frame.height() + 2;
    }

    private Rect resizeHandle() {
        int x = (int) Math.round(frame.x() + frame.width()) - HANDLE_SIZE / 2;
        int y = (int) Math.round(frame.y() + frame.height()) - HANDLE_SIZE / 2;
        return new Rect(Math.max(0, Math.min(width - HANDLE_SIZE, x)),
                Math.max(0, Math.min(height - HANDLE_SIZE, y)), HANDLE_SIZE, HANDLE_SIZE);
    }

    @Override
    public void onClose() {
        gesture = Gesture.NONE;
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    private enum Gesture { NONE, MOVE, RESIZE }

    private record Rect(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
    }

    private final class EditorButton extends Button {
        private TrackerStyle representedStyle;
        private java.util.function.BooleanSupplier selectedSupplier;

        private EditorButton(Component text, OnPress action) {
            this(text, action, text);
        }

        private EditorButton(Component text, OnPress action, TrackerStyle style) {
            this(text, action, Component.translatable(style.descriptionKey()));
            representedStyle = style;
        }

        private EditorButton(Component text, OnPress action, java.util.function.BooleanSupplier selectedSupplier) {
            this(text, action, text);
            this.selectedSupplier = selectedSupplier;
        }

        private EditorButton(Component text, OnPress action, Component narration) {
            super(0, 0, 20, 20, text, action, supplier -> narration.copy());
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int accent = active ? themeColor : 0x6A7888;
            boolean hovered = active && isHoveredOrFocused();
            boolean selected = (representedStyle != null && draftStyle == representedStyle)
                    || (selectedSupplier != null && selectedSupplier.getAsBoolean());
            if (HudDraw.isStyled()) {
                HudStyleRenderer.labeledButton(graphics, font, getMessage(), getX(), getY(), getWidth(), getHeight(),
                        selected ? HudStyleRenderer.Action.PRIMARY : HudStyleRenderer.Action.SECONDARY, hovered, active, 1f, accent);
                return;
            }
            HudAnimUtil.drawFrame(graphics, getX(), getY(), getWidth(), getHeight(),
                    selected ? 0xFF203F52 : hovered ? 0xFF263648 : 0xFF161E28,
                    withAlpha(hovered ? 0xFFFFFF : accent, selected || hovered ? 225 : 145));
            HudDraw.fill(graphics, getX(), getY(), getX() + 2, getY() + getHeight(), withAlpha(accent, 220));
            if (selected) HudDraw.fill(graphics, getX() + 3, getY() + getHeight() - 2,
                    getX() + getWidth() - 2, getY() + getHeight() - 1, withAlpha(accent, 255));
            HudDraw.drawCenteredString(graphics, font, StyledTextUtil.fitSingleLine(font, getMessage(), Math.max(1, getWidth() - 6)), getX() + getWidth() / 2,
                    getY() + (getHeight() - font.lineHeight) / 2 + 1,
                    active ? 0xFFF4F8FF : 0xFF7E8A98);
        }
    }
}
