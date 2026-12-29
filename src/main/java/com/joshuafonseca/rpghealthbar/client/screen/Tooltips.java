package com.joshuafonseca.rpghealthbar.client.screen;

import javax.annotation.Nullable;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.util.Mth;
import org.joml.Vector2i;
import org.joml.Vector2ic;

/**
 * Keeps the config screens' tooltips on the screen. The game puts a button's under it, or without
 * room there above it, where a tall one on a short screen runs off the top.
 */
final class Tooltips {
    /** Between a tooltip's text and the screen's edges or the button beside it; its frame takes some of that. */
    private static final int GAP = 6;

    private Tooltips() {
    }

    /** Places the tooltip as {@code usual} does, or beside its button if it would be cut off there, so the button's value stays in sight. */
    static ClientTooltipPositioner onScreen(Screen screen, Tooltip tooltip, ClientTooltipPositioner usual) {
        return (screenWidth, screenHeight, mouseX, mouseY, width, height) -> {
            Vector2ic at = usual.positionTooltip(screenWidth, screenHeight, mouseX, mouseY, width, height);
            AbstractWidget button = owner(screen, tooltip);
            // The usual places keep a pixel or two less from the edges, which is fine.
            if (button == null || at.y() >= GAP / 2 && at.y() + height + GAP / 2 <= screenHeight) {
                return at;
            }
            int right = button.getX() + button.getWidth() + GAP;
            int left = button.getX() - GAP - width;
            int x = right + width + GAP <= screenWidth ? right : left >= GAP ? left : at.x();
            return new Vector2i(x, Mth.clamp(button.getY(), GAP, Math.max(GAP, screenHeight - height - GAP)));
        };
    }

    /** The button with that tooltip, in {@code from} or anything it holds. */
    @Nullable
    private static AbstractWidget owner(GuiEventListener from, Tooltip tooltip) {
        if (from instanceof AbstractWidget widget && widget.getTooltip() == tooltip) {
            return widget;
        }
        if (from instanceof ContainerEventHandler container) {
            for (GuiEventListener child : container.children()) {
                AbstractWidget found = owner(child, tooltip);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
