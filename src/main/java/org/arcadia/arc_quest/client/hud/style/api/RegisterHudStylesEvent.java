package org.arcadia.arc_quest.client.hud.style.api;

import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/** Client MOD bus event posted once during client setup to register external HUD styles. */
public final class RegisterHudStylesEvent extends Event implements IModBusEvent {
    public void register(CustomHudStyle style) {
        HudStyleRegistry.register(style);
    }
}
