package org.arcadia.arc_quest.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ArcQuestConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<HudArtStyle> HUD_ART_STYLE;
    public static final ModConfigSpec.ConfigValue<String> HUD_CUSTOM_STYLE;
    public static final ModConfigSpec.BooleanValue DIALOGUE_AUTO_ADVANCE;
    public static final ModConfigSpec.BooleanValue ENABLE_QUEST_HISTORY_TAB;
    public static final ModConfigSpec.BooleanValue SHOW_QUEST_HISTORY_UNREAD_DOTS;
    public static final ModConfigSpec.BooleanValue SHOW_QUEST_JOURNAL_MARK_ALL_READ_BUTTON;
    public static final ModConfigSpec.BooleanValue SHOW_GUIDE_MARK_ALL_READ_BUTTON;
    public static final ModConfigSpec.BooleanValue SYNC_QUEST_MARKERS_TO_XAERO_MINIMAP;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("appearance");
        HUD_ART_STYLE = builder.comment("Art style for all Arc Quest HUDs and screens. DEFAULT preserves the original appearance; ORE uses pixel bevels; MODERNA uses fantasy metalwork and crystals; CYBERPUNK uses cutouts and luminous accents; WYRMHEART uses gothic engraved metalwork and medallions. All keep existing theme colors and translucent HUD backgrounds. Applies immediately.")
                .defineEnum("hud_art_style", HudArtStyle.DEFAULT);
        HUD_CUSTOM_STYLE = builder.comment("Optional custom HUD style id registered by an external mod (e.g. 'arc_quest_pokemon_style:pokemon_day'). Leave empty to use hud_art_style.")
                .define("hud_custom_style", "");
        builder.pop();
        builder.push("dialogue");
        DIALOGUE_AUTO_ADVANCE = builder
                .comment("Automatically advance dialogue after the configured delay.")
                .define("auto_advance", true);
        builder.pop();
        builder.push("quest_journal");
        ENABLE_QUEST_HISTORY_TAB = builder
                .comment("Whether to show the history tab in the quest journal.")
                .define("enable_history_tab", true);
        SHOW_QUEST_HISTORY_UNREAD_DOTS = builder
                .comment("Whether to show unread red-dot indicators for quest history.")
                .define("show_history_unread_dots", true);
        SHOW_QUEST_JOURNAL_MARK_ALL_READ_BUTTON = builder
                .comment("Whether to show the mark-all-read button in the quest journal.")
                .define("show_journal_mark_all_read_button", false);
        SHOW_GUIDE_MARK_ALL_READ_BUTTON = builder
                .comment("Whether to show the clear-unread button in the guide list.")
                .define("show_guide_mark_all_read_button", false);
        builder.pop();
        builder.push("quest_markers");
        SYNC_QUEST_MARKERS_TO_XAERO_MINIMAP = builder
                .comment("Whether Arc Quest markers are mirrored to Xaero's Minimap as third-party waypoints when installed.")
                .define("sync_to_xaero_minimap", true);
        builder.pop();
        SPEC = builder.build();
    }

    private ArcQuestConfig() {
    }

    public static HudArtStyle hudArtStyle() {
        return SPEC.isLoaded() ? HUD_ART_STYLE.get() : HudArtStyle.DEFAULT;
    }

    public static String customHudStyleId() {
        if (!SPEC.isLoaded()) return "";
        String value = HUD_CUSTOM_STYLE.get();
        return value == null ? "" : value.trim();
    }

    public static boolean isQuestHistoryTabEnabled() {
        return ENABLE_QUEST_HISTORY_TAB.get();
    }

    public static boolean shouldShowQuestHistoryUnreadDots() {
        return SHOW_QUEST_HISTORY_UNREAD_DOTS.get();
    }

    public static boolean shouldShowQuestJournalMarkAllReadButton() {
        return SHOW_QUEST_JOURNAL_MARK_ALL_READ_BUTTON.get();
    }

    public static boolean shouldShowGuideMarkAllReadButton() {
        return SHOW_GUIDE_MARK_ALL_READ_BUTTON.get();
    }

    public static boolean shouldSyncQuestMarkersToXaeroMinimap() {
        return SYNC_QUEST_MARKERS_TO_XAERO_MINIMAP.get();
    }
}
