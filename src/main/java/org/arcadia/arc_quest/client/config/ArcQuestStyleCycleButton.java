package org.arcadia.arc_quest.client.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.arcadia.arc_quest.client.hud.component.HudRect;
import org.arcadia.arc_quest.client.hud.quest.journal.QuestJournalScreen;
import org.arcadia.arc_quest.client.hud.style.api.HudStyleRegistry;
import org.arcadia.arc_quest.config.ArcQuestConfig;

import java.util.List;

public final class ArcQuestStyleCycleButton {
    public void render(QuestJournalScreen screen, GuiGraphics graphics, int screenWidth,
                       int mouseX, int mouseY, int theme, float opacity) {
        HudRect bounds = bounds(screenWidth);
        if (ArcQuestTopBarButtonRenderer.drawIcon(graphics, ArcQuestTopBarButtonRenderer.Icon.CYCLE_STYLE,
                bounds, bounds.contains(mouseX, mouseY), theme, opacity, true)) {
            screen.requestPointerCursor();
            screen.setHoveredCustomTooltip(List.of(
                    Component.translatable("arc_quest.gui.journal.next_style", HudStyleRegistry.activeDisplayName())));
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button, int screenWidth) {
        if (button != 0 || !bounds(screenWidth).contains(mouseX, mouseY)) return false;
        HudStyleRegistry.cycleActiveStyle();
        ArcQuestConfig.SPEC.save();
        return true;
    }

    private static HudRect bounds(int screenWidth) {
        return ArcQuestTopBarButtonRenderer.iconBounds(
                screenWidth - ArcQuestTopBarButtonRenderer.MARGIN - ArcQuestTopBarButtonRenderer.ICON_WIDTH);
    }
}
