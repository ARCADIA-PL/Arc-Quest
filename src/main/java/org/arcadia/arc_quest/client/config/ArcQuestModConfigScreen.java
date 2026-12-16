package org.arcadia.arc_quest.client.config;

import org.arcadia.arc_quest.client.hud.style.HudStyleRenderer;
import org.arcadia.arc_quest.client.hud.style.HudDraw;
import org.arcadia.arc_quest.client.hud.style.api.CustomHudStyle;
import org.arcadia.arc_quest.client.hud.style.api.HudStyleRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.arcadia.arc_quest.client.hud.HudAnimUtil;
import org.arcadia.arc_quest.client.hud.StyledTextUtil;
import org.arcadia.arc_quest.client.hud.component.HudRect;
import org.arcadia.arc_quest.client.hud.quest.journal.QuestJournalScreen;
import org.arcadia.arc_quest.client.hud.quest.journal.component.JournalTabStrip;
import org.arcadia.arc_quest.client.hud.quest.toast.QuestToastManager;
import org.arcadia.arc_quest.config.ArcQuestConfig;
import org.arcadia.arc_quest.config.ArcQuestLogConfig;
import org.arcadia.arc_quest.config.ArcQuestTextConfig;
import org.arcadia.arc_quest.config.ArcQuestToastConfig;

import java.util.List;
import java.util.function.Supplier;

/** Arc Quest 全部配置文件的统一客户端管理界面。 */
public final class ArcQuestModConfigScreen extends Screen {
    private static final int PANEL_MAX_WIDTH = 760;
    private static final int PANEL_MAX_HEIGHT = 560;
    private static final int PANEL_MARGIN = 18;
    private static final int HEADER_HEIGHT = 76;
    private static final int FOOTER_HEIGHT = 46;
    private static final int ROW_HEIGHT = 42;
    private static final int ROW_GAP = 4;

    private static final List<Tab> TABS = List.of(
            new Tab("general", "gui.arc_quest.mod_config.tab.general", ArcQuestModConfigScreen::generalSettings),
            new Tab("toast", "gui.arc_quest.mod_config.tab.toast", ArcQuestModConfigScreen::toastSettings),
            new Tab("text", "gui.arc_quest.mod_config.tab.text", ArcQuestModConfigScreen::textSettings),
            new Tab("log", "gui.arc_quest.mod_config.tab.log", ArcQuestModConfigScreen::logSettings)
    );

    private final Screen parent;
    private Tab selectedTab = TABS.get(0);
    private int scrollOffset;

    public ArcQuestModConfigScreen(Screen parent) {
        super(Component.translatable("gui.arc_quest.mod_config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        HudDraw.fill(graphics, 0, 0, width, height, 0xC00A0D12);
        renderPanel(graphics, mouseX, mouseY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        int panelX = panelX();
        int panelY = panelY();
        int panelRight = panelRight();
        int panelBottom = panelBottom();
        int themeColor = themeColor();
        HudDraw.surface(graphics, panelX, panelY, panelRight, panelBottom, 0xF0141922, 1f, themeColor);
        if (!HudDraw.suppressLegacyChrome()) {
            HudDraw.fill(graphics, panelX, panelY, panelRight, panelY + 2,
                    withAlpha(themeColor, 255));
        }
        int dividerInset = HudDraw.suppressLegacyChrome() ? 4 : 0;
        HudDraw.fill(graphics, panelX + dividerInset, panelY + HEADER_HEIGHT, panelRight - dividerInset, panelY + HEADER_HEIGHT + 1, 0x803A4657);
        HudDraw.fill(graphics, panelX + dividerInset, panelBottom - FOOTER_HEIGHT, panelRight - dividerInset, panelBottom - FOOTER_HEIGHT + 1, 0x803A4657);
        HudDraw.drawString(graphics, font, title, panelX + 14, panelY + 13, 0xFFF4F8FF, false);
        HudDraw.drawString(graphics, font, Component.translatable(selectedTab.descriptionKey()),
                panelX + 14, panelY + 29, 0xFF9AA6B2, false);

        int tabWidth = tabWidth();
        for (int index = 0; index < TABS.size(); index++) {
            Tab tab = TABS.get(index);
            int tx = tabX(index), ty = tabY(), tw = tabWidth - 4, th = 20;
            CustomHudStyle custom = HudDraw.customStyle();
            if (custom != null) {
                boolean active = tab == selectedTab;
                boolean hovered = contains(mouseX, mouseY, tx, ty, tw, th);
                HudRect bounds = new HudRect(tx, ty, tw, th);
                JournalTabStrip.drawTabFace(graphics, bounds, active, hovered, 255, themeColor);
                Component label = Component.translatable(tab.titleKey());
                var visible = StyledTextUtil.fitSingleLine(font, label, Math.max(1, tw - 12));
                boolean shadow = custom.tabTextShadow(active, hovered, themeColor);
                graphics.drawString(font, visible, tx + (tw - font.width(visible)) / 2,
                        JournalTabStrip.contentTop(bounds, font.lineHeight, shadow),
                        custom.tabTextColor(active, hovered, 255, themeColor), shadow);
            } else {
                renderButton(graphics, tx, ty, tw, th,
                        Component.translatable(tab.titleKey()), mouseX, mouseY,
                        themeColor, tab == selectedTab);
            }
        }

        int listLeft = listLeft();
        int listRight = listRight();
        int listTop = contentTop();
        int listBottom = contentBottom();
        graphics.enableScissor(listLeft, listTop, listRight, listBottom);
        List<Setting> settings = selectedTab.settings();
        for (int index = 0; index < settings.size(); index++) {
            int rowY = listTop + index * (ROW_HEIGHT + ROW_GAP) - scrollOffset;
            if (rowY + ROW_HEIGHT < listTop || rowY > listBottom) continue;
            Setting setting = settings.get(index);
            CustomHudStyle custom = HudDraw.customStyle();
            int rowAccent = HudDraw.screenChromeTheme(setting.accentColor());
            boolean rowHovered = mouseX >= listLeft && mouseX <= listRight && mouseY >= rowY && mouseY <= rowY + ROW_HEIGHT;
            if (custom != null && custom.configRow(graphics, listLeft, rowY, listRight - listLeft, ROW_HEIGHT, rowHovered, 1f, rowAccent)) {
                // Drawn by custom style.
            } else if (HudDraw.isOre()) {
                HudDraw.surface(graphics, listLeft, rowY, listRight, rowY + ROW_HEIGHT, 0xAA202A36, 1f, rowAccent);
            } else {
                HudDraw.fill(graphics, listLeft, rowY, listRight, rowY + ROW_HEIGHT, 0xAA202A36);
                HudDraw.fill(graphics, listLeft, rowY, listLeft + 2, rowY + ROW_HEIGHT, 0xFF000000 | rowAccent);
            }
            int labelWidth = valueButtonX() - (valueButtonWidth(setting) - 62) - listLeft - 20;
            HudDraw.drawString(graphics, font, StyledTextUtil.fitSingleLine(font, setting.title(), labelWidth), listLeft + 12, rowY + 8, 0xFFF4F8FF, false);
            HudDraw.drawString(graphics, font, StyledTextUtil.fitSingleLine(font, setting.description(), labelWidth), listLeft + 12, rowY + 23, 0xFF9AA6B2, false);
            renderButton(graphics, valueButtonX() - (valueButtonWidth(setting) - 62), rowY + 10, valueButtonWidth(setting), 20,
                    setting.valueText(), mouseX, mouseY,
                    rowAccent, false);
        }
        graphics.disableScissor();

        if (maxScroll() > 0) {
            int trackTop = listTop;
            int trackBottom = listBottom;
            int trackHeight = trackBottom - trackTop;
            int thumbHeight = Math.max(24, trackHeight * visibleRows() / Math.max(1, settings.size()));
            int thumbY = trackTop + (trackHeight - thumbHeight) * scrollOffset / maxScroll();
            if (!HudDraw.oreScrollbar(graphics, listRight + 3, trackTop, 6, trackHeight,
                    thumbY, thumbHeight, false, 1f, themeColor)) {
                HudDraw.fill(graphics, listRight + 5, trackTop, listRight + 7, trackBottom, 0x553A4657);
                HudDraw.fill(graphics, listRight + 5, thumbY, listRight + 7, thumbY + thumbHeight, withAlpha(themeColor, 255));
            }
        }

        renderButton(graphics, resetX(), footerButtonY(), footerButtonWidth(), 20,
                Component.translatable("gui.arc_quest.mod_config.reset"),
                mouseX, mouseY, themeColor, false);
        renderButton(graphics, doneX(), footerButtonY(), footerButtonWidth(), 20,
                CommonComponents.GUI_DONE, mouseX, mouseY, themeColor, false);
    }

    private void renderButton(GuiGraphics graphics, int x, int y, int buttonWidth,
                              int buttonHeight, Component text, int mouseX, int mouseY,
                              int accentColor, boolean selected) {
        boolean hovered = contains(mouseX, mouseY, x, y, buttonWidth, buttonHeight);
        if (HudDraw.isStyled()) {
            HudStyleRenderer.labeledButton(graphics, font, text, x, y, buttonWidth, buttonHeight,
                    selected || text.equals(CommonComponents.GUI_DONE) ? HudStyleRenderer.Action.PRIMARY : HudStyleRenderer.Action.SECONDARY,
                    hovered, true, 1f, accentColor);
            return;
        }
        int background = selected ? withAlpha(accentColor, 72)
                : hovered ? 0xE0222D3A : 0xD0161E28;
        int border = withAlpha(hovered ? 0xFFFFFF : accentColor,
                hovered ? 225 : selected ? 220 : 145);
        HudAnimUtil.drawFrame(graphics, x, y, buttonWidth, buttonHeight,
                background, border);
        HudDraw.fill(graphics, x, y, x + 2, y + buttonHeight,
                withAlpha(accentColor, selected ? 255 : 220));
        HudDraw.drawCenteredString(graphics, font, text, x + buttonWidth / 2,
                y + (buttonHeight - font.lineHeight) / 2 + 1,
                hovered || selected ? 0xFFFFFFFF : 0xFFE7EEF7);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        int tabWidth = tabWidth();
        for (int index = 0; index < TABS.size(); index++) {
            if (!contains(mouseX, mouseY, tabX(index), tabY(), tabWidth - 4, 20)) continue;
            selectedTab = TABS.get(index);
            scrollOffset = 0;
            playClick();
            return true;
        }

        List<Setting> settings = selectedTab.settings();
        for (int index = 0; index < settings.size(); index++) {
            int rowY = contentTop() + index * (ROW_HEIGHT + ROW_GAP) - scrollOffset;
            if (rowY < contentTop() || rowY + ROW_HEIGHT > contentBottom()) continue;
            int valueWidth = valueButtonWidth(settings.get(index));
            if (!contains(mouseX, mouseY, valueButtonX() - (valueWidth - 62), rowY + 10, valueWidth, 20)) continue;
            settings.get(index).activate(this);
            playClick();
            return true;
        }

        if (contains(mouseX, mouseY, resetX(), footerButtonY(), footerButtonWidth(), 20)) {
            settings.forEach(Setting::reset);
            saveAll();
            playClick();
            return true;
        }
        if (contains(mouseX, mouseY, doneX(), footerButtonY(), footerButtonWidth(), 20)) {
            playClick();
            closeToParent();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= listLeft() && mouseX <= listRight()
                && mouseY >= contentTop() && mouseY <= contentBottom()) {
            scrollOffset = Mth.clamp(scrollOffset - (int) (scrollY * (ROW_HEIGHT + ROW_GAP)), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        saveAll();
        closeToParent();
    }

    @Override
    public boolean isPauseScreen() { return true; }

    private void closeToParent() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    private void saveAll() {
        ArcQuestConfig.SPEC.save();
        ArcQuestToastConfig.SPEC.save();
        ArcQuestTextConfig.save();
        ArcQuestLogConfig.SPEC.save();
        QuestToastManager.refreshConfiguration();
    }

    private int panelWidth() { return Math.min(PANEL_MAX_WIDTH, Math.max(320, width - PANEL_MARGIN * 2)); }
    private int panelHeight() { return Math.min(PANEL_MAX_HEIGHT, Math.max(260, height - PANEL_MARGIN * 2)); }
    private int panelX() { return (width - panelWidth()) / 2; }
    private int panelY() { return (height - panelHeight()) / 2; }
    private int panelRight() { return panelX() + panelWidth(); }
    private int panelBottom() { return panelY() + panelHeight(); }
    private int tabWidth() { return Math.max(70, (panelWidth() - 28) / TABS.size()); }
    private int tabX(int index) { return panelX() + 14 + index * tabWidth(); }
    private int tabY() { return panelY() + 42; }
    private int listLeft() { return panelX() + 14; }
    private int listRight() { return panelRight() - 18; }
    private int valueButtonX() { return listRight() - 76; }
    private int valueButtonWidth(Setting setting) { return setting instanceof ArtStyleSetting ? 116 : 62; }
    private int contentTop() { return panelY() + HEADER_HEIGHT + 8; }
    private int contentBottom() { return panelBottom() - FOOTER_HEIGHT - 8; }
    private int footerButtonWidth() { return Math.min(150, (panelWidth() - 36) / 2); }
    private int footerButtonY() { return panelBottom() - 34; }
    private int resetX() { return panelX() + 12; }
    private int doneX() { return panelRight() - footerButtonWidth() - 12; }
    private int visibleRows() { return Math.max(1, (contentBottom() - contentTop()) / (ROW_HEIGHT + ROW_GAP)); }
    private int maxScroll() {
        return Math.max(0, selectedTab.settings().size() * (ROW_HEIGHT + ROW_GAP)
                - visibleRows() * (ROW_HEIGHT + ROW_GAP));
    }

    int themeColor() {
        int accent = parent instanceof QuestJournalScreen journal
                ? journal.getThemeColor()
                : 0x56C8FF;
        return HudDraw.screenChromeTheme(accent);
    }

    private static boolean contains(double mouseX, double mouseY,
                                    int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width
                && mouseY >= y && mouseY < y + height;
    }

    private static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static List<Setting> generalSettings() {
        return List.of(
                new ArtStyleSetting(),
                new TrackerLayoutSetting(),
                bool("gui.arc_quest.mod_config.general.dialogue_auto_advance", ArcQuestConfig.DIALOGUE_AUTO_ADVANCE, 0x56C8FF),
                bool("gui.arc_quest.mod_config.general.history_tab", ArcQuestConfig.ENABLE_QUEST_HISTORY_TAB, 0x56C8FF),
                bool("gui.arc_quest.mod_config.general.history_unread_dots", ArcQuestConfig.SHOW_QUEST_HISTORY_UNREAD_DOTS, 0x56C8FF),
                bool("gui.arc_quest.mod_config.general.journal_mark_all_read", ArcQuestConfig.SHOW_QUEST_JOURNAL_MARK_ALL_READ_BUTTON, 0x56C8FF),
                bool("gui.arc_quest.mod_config.general.guide_mark_all_read", ArcQuestConfig.SHOW_GUIDE_MARK_ALL_READ_BUTTON, 0x56C8FF),
                bool("gui.arc_quest.mod_config.general.xaero_markers", ArcQuestConfig.SYNC_QUEST_MARKERS_TO_XAERO_MINIMAP, 0x56C8FF)
        );
    }

    private static List<Setting> toastSettings() {
        return List.of(
                toast("quest_accepted", ArcQuestToastConfig.QUEST_ACCEPTED), toast("quest_completed", ArcQuestToastConfig.QUEST_COMPLETED),
                toast("quest_failed", ArcQuestToastConfig.QUEST_FAILED), toast("phase_advanced", ArcQuestToastConfig.PHASE_ADVANCED),
                toast("objective_complete", ArcQuestToastConfig.OBJECTIVE_COMPLETE), toast("collection_entry_discovered", ArcQuestToastConfig.COLLECTION_ENTRY_DISCOVERED),
                toast("collection_entry_completed", ArcQuestToastConfig.COLLECTION_ENTRY_COMPLETED), toast("collection_reward_unlocked", ArcQuestToastConfig.COLLECTION_REWARD_UNLOCKED),
                toast("collection_reward_claimed", ArcQuestToastConfig.COLLECTION_REWARD_CLAIMED),
                toast("phase_switched", ArcQuestToastConfig.PHASE_SWITCHED), toast("phase_completed", ArcQuestToastConfig.PHASE_COMPLETED),
                toast("phase_pending_confirm", ArcQuestToastConfig.PHASE_PENDING_CONFIRM), toast("branch_choice", ArcQuestToastConfig.BRANCH_CHOICE)
        );
    }

    private static List<Setting> textSettings() {
        return List.of(
                scale("gui.arc_quest.text_config.dialogue", ArcQuestTextTarget.DIALOGUE, ArcQuestTextConfig.DIALOGUE_SCALE),
                scale("gui.arc_quest.text_config.journal", ArcQuestTextTarget.JOURNAL, ArcQuestTextConfig.JOURNAL_SCALE),
                scale("gui.arc_quest.text_config.guide", ArcQuestTextTarget.GUIDE, ArcQuestTextConfig.GUIDE_SCALE),
                scale("gui.arc_quest.text_config.shop", ArcQuestTextTarget.SHOP, ArcQuestTextConfig.SHOP_SCALE)
        );
    }

    private static List<Setting> logSettings() {
        return List.of(
                log("core", ArcQuestLogConfig.CORE), log("quest", ArcQuestLogConfig.QUEST), log("quest_progress", ArcQuestLogConfig.QUEST_PROGRESS),
                log("quest_network", ArcQuestLogConfig.QUEST_NETWORK), log("quest_reload", ArcQuestLogConfig.QUEST_RELOAD), log("dialogue", ArcQuestLogConfig.DIALOGUE),
                log("dialogue_network", ArcQuestLogConfig.DIALOGUE_NETWORK), log("guide", ArcQuestLogConfig.GUIDE), log("trade", ArcQuestLogConfig.TRADE),
                log("gacha", ArcQuestLogConfig.GACHA), log("npc", ArcQuestLogConfig.NPC), log("marker", ArcQuestLogConfig.MARKER),
                log("hud", ArcQuestLogConfig.HUD), log("render", ArcQuestLogConfig.RENDER), log("command", ArcQuestLogConfig.COMMAND),
                log("compat", ArcQuestLogConfig.COMPAT), log("data", ArcQuestLogConfig.DATA), log("api", ArcQuestLogConfig.API),
                log("persistence", ArcQuestLogConfig.PERSISTENCE), log("websocket", ArcQuestLogConfig.WEBSOCKET)
        );
    }

    private static Setting bool(String key, ModConfigSpec.BooleanValue value, int accent) {
        return new BooleanSetting(key, key + ".description", value, accent);
    }

    private static Setting toast(String key, ModConfigSpec.BooleanValue value) {
        String prefix = "gui.arc_quest.toast_config.option." + key;
        return new BooleanSetting(prefix, prefix + ".description", value, 0x69C7FF);
    }

    private static Setting log(String key, ModConfigSpec.BooleanValue value) {
        String prefix = "gui.arc_quest.mod_config.log." + key;
        return new BooleanSetting(prefix, prefix + ".description", value, 0xB48CFF);
    }

    private static Setting scale(String titleKey, ArcQuestTextTarget target, ModConfigSpec.DoubleValue value) {
        return new TextScaleSetting(titleKey, titleKey + ".description", target, value, 0xFFCC66);
    }

    private interface Setting {
        Component title();
        Component description();
        Component valueText();
        int accentColor();
        void toggle();
        void reset();
        default void activate(ArcQuestModConfigScreen screen) {
            toggle();
            screen.saveAll();
        }
    }

    private static final class ArtStyleSetting implements Setting {
        @Override public Component title() { return Component.translatable("gui.arc_quest.mod_config.general.hud_style"); }
        @Override public Component description() { return Component.translatable("gui.arc_quest.mod_config.general.hud_style.description"); }
        @Override public Component valueText() { return HudStyleRegistry.activeDisplayName(); }
        @Override public int accentColor() { return 0x56C8FF; }
        @Override public void toggle() { HudStyleRegistry.cycleActiveStyle(); }
        @Override public void reset() { HudStyleRegistry.resetActiveStyle(); }
    }

    /** An action row belongs in the scrollable list, not the crowded footer. */
    private static final class TrackerLayoutSetting implements Setting {
        @Override public Component title() { return Component.translatable("gui.arc_quest.mod_config.general.tracker_layout"); }
        @Override public Component description() { return Component.translatable("gui.arc_quest.mod_config.general.tracker_layout.description"); }
        @Override public Component valueText() { return Component.translatable("gui.arc_quest.tracker_layout.edit"); }
        @Override public int accentColor() { return 0x56C8FF; }
        @Override public void toggle() { }
        @Override public void reset() { }
        @Override public void activate(ArcQuestModConfigScreen screen) {
            if (screen.minecraft != null) {
                screen.minecraft.setScreen(new ArcQuestTrackerLayoutScreen(screen, screen.themeColor()));
            }
        }
    }

    private static final class BooleanSetting implements Setting {
        private final String titleKey;
        private final String descriptionKey;
        private final ModConfigSpec.BooleanValue value;
        private final int accentColor;

        private BooleanSetting(String titleKey, String descriptionKey, ModConfigSpec.BooleanValue value, int accentColor) {
            this.titleKey = titleKey;
            this.descriptionKey = descriptionKey;
            this.value = value;
            this.accentColor = accentColor;
        }

        @Override public Component title() { return Component.translatable(titleKey); }
        @Override public Component description() { return Component.translatable(descriptionKey); }
        @Override public Component valueText() { return Component.translatable(value.get() ? "gui.arc_quest.mod_config.on" : "gui.arc_quest.mod_config.off"); }
        @Override public int accentColor() { return accentColor; }
        @Override public void toggle() { value.set(!value.get()); }
        @Override public void reset() { value.set(value.getDefault()); }
    }

    private static final class TextScaleSetting implements Setting {
        private final String titleKey;
        private final String descriptionKey;
        private final ArcQuestTextTarget target;
        private final ModConfigSpec.DoubleValue value;
        private final int accentColor;

        private TextScaleSetting(String titleKey, String descriptionKey, ArcQuestTextTarget target,
                                 ModConfigSpec.DoubleValue value, int accentColor) {
            this.titleKey = titleKey;
            this.descriptionKey = descriptionKey;
            this.target = target;
            this.value = value;
            this.accentColor = accentColor;
        }

        @Override public Component title() { return Component.translatable(titleKey); }
        @Override public Component description() { return Component.translatable(descriptionKey); }
        @Override public Component valueText() { return Component.translatable("gui.arc_quest.mod_config.scale_value", Math.round(value.get() * 100)); }
        @Override public int accentColor() { return accentColor; }
        @Override public void toggle() { }
        @Override public void reset() { value.set(value.getDefault()); }
        @Override public void activate(ArcQuestModConfigScreen screen) {
            if (screen.minecraft != null) {
                screen.minecraft.setScreen(new ArcQuestTextConfigScreen(screen, target));
            }
        }
    }

    private static final class Tab {
        private final String id;
        private final String titleKey;
        private final Supplier<List<Setting>> settingsSupplier;

        private Tab(String id, String titleKey, Supplier<List<Setting>> settingsSupplier) {
            this.id = id;
            this.titleKey = titleKey;
            this.settingsSupplier = settingsSupplier;
        }

        private String titleKey() { return titleKey; }
        private String descriptionKey() { return "gui.arc_quest.mod_config.tab." + id + ".description"; }
        private List<Setting> settings() { return settingsSupplier.get(); }
    }
}
