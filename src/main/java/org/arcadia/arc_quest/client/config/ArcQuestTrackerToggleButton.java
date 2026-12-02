package org.arcadia.arc_quest.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.arcadia.arc_quest.client.hud.quest.journal.QuestJournalScreen;
import org.arcadia.arc_quest.config.ArcQuestTrackerConfig;

/** Opens the quest tracker layout & visibility settings editor from the journal top bar. */
public final class ArcQuestTrackerToggleButton {
    public void renderAt(QuestJournalScreen screen, GuiGraphics graphics, int x,
                         int mouseX, int mouseY, int theme, float opacity) {
        boolean enabled = ArcQuestTrackerConfig.enabled();
        Component tooltip = Component.translatable("arc_quest.gui.journal.tracker_settings");
        ArcQuestTopBarButtonRenderer.renderJournalIcon(screen, graphics, ArcQuestTopBarButtonRenderer.Icon.TRACKER,
                tooltip, x, mouseX, mouseY, theme, opacity, enabled);
    }

    public boolean mouseClickedAt(double mouseX, double mouseY, int button, int x) {
        Minecraft mc = Minecraft.getInstance();
        return mouseClickedAt(mc.screen, mouseX, mouseY, button, x);
    }

    public boolean mouseClickedAt(Screen parent, double mouseX, double mouseY, int button, int x) {
        if (button != 0 || !ArcQuestTopBarButtonRenderer.iconBounds(x).contains(mouseX, mouseY)) return false;
        Minecraft mc = parent != null && parent.getMinecraft() != null ? parent.getMinecraft() : Minecraft.getInstance();
        int theme = parent instanceof QuestJournalScreen journal ? journal.getThemeColor() : 0x56C8FF;
        mc.setScreen(new ArcQuestTrackerLayoutScreen(parent, theme));
        return true;
    }
}
