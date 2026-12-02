package org.arcadia.arc_quest.client.hud.style.api;

/** Identifies the surface behind a draw call so light and dark styles can adapt ink contrast. */
public enum HudSurfaceTone {
    /** Normal UI panel, card, or field surface owned by the active style. */
    PANEL,
    /** Translucent dark screen backdrop, letterbox bar, or dark modal overlay. */
    DARK,
    /** Saturated theme or accent surface such as an active tab, banner, or badge. */
    ACCENT
}
