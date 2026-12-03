package org.arcadia.arc_quest.client.hud.style.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModLoader;
import org.arcadia.arc_quest.Arc_Quest;
import org.arcadia.arc_quest.config.ArcQuestConfig;
import org.arcadia.arc_quest.config.HudArtStyle;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** Client registry for built-in and mod-contributed Arc Quest HUD art styles. */
public final class HudStyleRegistry {
    private static final Map<ResourceLocation, CustomHudStyle> CUSTOM_STYLES = new LinkedHashMap<>();
    private static final List<Predicate<ResourceLocation>> STYLE_FILTERS = new CopyOnWriteArrayList<>();
    private static boolean initialized;
    private static boolean frozen;

    private HudStyleRegistry() {
    }

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        ModLoader.postEvent(new RegisterHudStylesEvent());
        frozen = true;
    }

    public static void register(CustomHudStyle style) {
        Objects.requireNonNull(style, "style");
        ResourceLocation id = Objects.requireNonNull(style.id(), "style.id()");
        if (frozen) {
            throw new IllegalStateException("HUD style registration has already closed: " + id);
        }
        if (parseBuiltin(id) != null) {
            throw new IllegalArgumentException("HUD style id conflicts with built-in style: " + id);
        }
        if (CUSTOM_STYLES.putIfAbsent(id, style) != null) {
            throw new IllegalArgumentException("Duplicate HUD style id: " + id);
        }
    }

    /**
     * Registers a dynamic visibility filter controlling which HUD style IDs are selectable in config.
     * Filters are evaluated live; if all styles would be excluded, all registered styles remain available.
     */
    public static void registerStyleFilter(Predicate<ResourceLocation> filter) {
        Objects.requireNonNull(filter, "filter");
        if (!STYLE_FILTERS.contains(filter)) {
            STYLE_FILTERS.add(filter);
        }
    }

    public static void unregisterStyleFilter(Predicate<ResourceLocation> filter) {
        if (filter != null) {
            STYLE_FILTERS.remove(filter);
        }
    }

    public static ResourceLocation builtinId(HudArtStyle style) {
        return ResourceLocation.fromNamespaceAndPath(Arc_Quest.MOD_ID, style.name().toLowerCase(Locale.ROOT));
    }

    @Nullable
    public static HudArtStyle parseBuiltin(@Nullable ResourceLocation id) {
        if (id == null || !Arc_Quest.MOD_ID.equals(id.getNamespace())) return null;
        for (HudArtStyle style : HudArtStyle.values()) {
            if (style.name().toLowerCase(Locale.ROOT).equals(id.getPath())) {
                return style;
            }
        }
        return null;
    }

    @Nullable
    public static CustomHudStyle get(@Nullable ResourceLocation id) {
        return id == null ? null : CUSTOM_STYLES.get(id);
    }

    @Nullable
    public static CustomHudStyle get(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) return null;
        ResourceLocation id = ResourceLocation.tryParse(rawId.trim());
        return id == null ? null : CUSTOM_STYLES.get(id);
    }

    public static Collection<CustomHudStyle> allCustom() {
        return Collections.unmodifiableCollection(CUSTOM_STYLES.values());
    }

    public static List<ResourceLocation> allStyleIds() {
        List<ResourceLocation> ids = new ArrayList<>(HudArtStyle.values().length + CUSTOM_STYLES.size());
        for (HudArtStyle style : HudArtStyle.values()) {
            ids.add(builtinId(style));
        }
        ids.addAll(CUSTOM_STYLES.keySet());
        return Collections.unmodifiableList(ids);
    }

    /** Returns the style IDs currently visible and selectable after applying registered filters. */
    public static List<ResourceLocation> selectableStyleIds() {
        List<ResourceLocation> all = allStyleIds();
        if (STYLE_FILTERS.isEmpty()) return all;
        List<ResourceLocation> filtered = new ArrayList<>(all.size());
        for (ResourceLocation id : all) {
            boolean allowed = true;
            for (Predicate<ResourceLocation> filter : STYLE_FILTERS) {
                if (!filter.test(id)) {
                    allowed = false;
                    break;
                }
            }
            if (allowed) {
                filtered.add(id);
            }
        }
        return filtered.isEmpty() ? all : Collections.unmodifiableList(filtered);
    }

    private static ResourceLocation configuredStyleId() {
        CustomHudStyle custom = get(ArcQuestConfig.customHudStyleId());
        return custom != null ? custom.id() : builtinId(ArcQuestConfig.hudArtStyle());
    }

    @Nullable
    public static CustomHudStyle activeCustomStyle() {
        return get(activeStyleId());
    }

    public static HudArtStyle activeBuiltinStyle() {
        HudArtStyle builtin = parseBuiltin(activeStyleId());
        return builtin != null ? builtin : HudArtStyle.DEFAULT;
    }

    public static ResourceLocation activeStyleId() {
        List<ResourceLocation> selectable = selectableStyleIds();
        ResourceLocation configured = configuredStyleId();
        return selectable.contains(configured) ? configured : selectable.get(0);
    }

    public static Component activeDisplayName() {
        return displayName(activeStyleId());
    }

    public static Component displayName(ResourceLocation id) {
        CustomHudStyle custom = get(id);
        if (custom != null) return custom.displayName();
        HudArtStyle builtin = parseBuiltin(id);
        return Component.translatable((builtin != null ? builtin : HudArtStyle.DEFAULT).translationKey());
    }

    public static void setActiveStyle(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        HudArtStyle builtin = parseBuiltin(id);
        if (builtin != null) {
            ArcQuestConfig.HUD_CUSTOM_STYLE.set("");
            ArcQuestConfig.HUD_ART_STYLE.set(builtin);
            return;
        }
        if (!CUSTOM_STYLES.containsKey(id)) {
            throw new IllegalArgumentException("Unknown HUD style id: " + id);
        }
        ArcQuestConfig.HUD_CUSTOM_STYLE.set(id.toString());
    }

    public static ResourceLocation cycleActiveStyle() {
        List<ResourceLocation> ids = selectableStyleIds();
        ResourceLocation current = activeStyleId();
        int index = ids.indexOf(current);
        ResourceLocation next = ids.get(index < 0 ? 0 : (index + 1) % ids.size());
        setActiveStyle(next);
        return next;
    }

    public static void resetActiveStyle() {
        ResourceLocation defaultId = builtinId(ArcQuestConfig.HUD_ART_STYLE.getDefault());
        List<ResourceLocation> selectable = selectableStyleIds();
        if (selectable.contains(defaultId)) {
            ArcQuestConfig.HUD_CUSTOM_STYLE.set("");
            ArcQuestConfig.HUD_ART_STYLE.set(ArcQuestConfig.HUD_ART_STYLE.getDefault());
        } else {
            setActiveStyle(selectable.get(0));
        }
    }
}
