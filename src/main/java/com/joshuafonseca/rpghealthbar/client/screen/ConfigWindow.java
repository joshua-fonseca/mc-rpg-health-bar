package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.client.HudPosition;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * The window with the options over the HUD Editor: a thin bar with a menu icon and a title. Clicking
 * the bar shows or hides the options under it, and dragging it moves the window. Everything in the
 * window takes the mouse, so the HUD under it isn't grabbed.
 */
final class ConfigWindow extends AbstractContainerEventHandler implements NarratableEntry {
    private static final int BAR_HEIGHT = 16;
    private static final int BAR_PADDING = 5;
    /** The menu icon's three lines. */
    private static final int ICON_WIDTH = 9;
    private static final int ICON_LINES = 3;
    private static final int ICON_LINE_GAP = 3;
    private static final int ICON_TEXT_GAP = 6;
    /** Fits the longest option's name beside its button. */
    private static final int ROW_WIDTH = 256;
    /** The same on both sides, as clicks are matched to rows from the list's middle; the scrollbar is in the right one. */
    private static final int LIST_PADDING = 10;
    private static final int SCROLLBAR_GAP = 2;
    private static final int OPEN_WIDTH = LIST_PADDING + ROW_WIDTH + LIST_PADDING;
    /** The most of the screen's height the options take; at least a few rows. */
    private static final float LIST_HEIGHT_SHARE = 0.6F;
    private static final int MIN_LIST_HEIGHT = ConfigOptions.ROW_HEIGHT * 5;
    /** From the screen's corner, until it's moved. */
    private static final int MARGIN = 4;
    /** The mouse can move this far with the bar pressed and still have clicked it. */
    private static final int CLICK_SLACK = 3;

    private static final int BAR_COLOR = 0xF0202020;
    private static final int BAR_HOVER_COLOR = 0xF0383838;
    private static final int BODY_COLOR = 0xF0101010;
    private static final int OUTLINE_COLOR = 0xFF606060;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    /** Over the samples and highlights of the HUD Editor, and under tooltips. */
    private static final int DEPTH = 200;

    /** Where it was last dragged to, until the game closes. Kept on screen when shown, so it can be further out. */
    private static int wantedX = MARGIN;
    private static int wantedY = MARGIN;

    private final int screenWidth;
    private final int screenHeight;
    private final Component title = Component.translatable("rpghealthbar.config.windowTitle");
    private final Bar bar;
    private final Options list;
    /** After it's moved, opened or closed. */
    private final Runnable moved;
    private boolean open;
    private int x;
    private int y;
    /** While the bar is pressed: where, from the window's corner, and whether it's been dragged since. */
    private boolean pressed;
    private boolean dragged;
    private double pressX;
    private double pressY;
    private int grabX;
    private int grabY;

    ConfigWindow(Minecraft minecraft, int screenWidth, int screenHeight, boolean open, Runnable moved) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.moved = moved;
        this.open = open;
        this.bar = new Bar();
        int height = Mth.clamp(Math.round(screenHeight * LIST_HEIGHT_SHARE), MIN_LIST_HEIGHT, Math.max(MIN_LIST_HEIGHT, screenHeight - BAR_HEIGHT - 2));
        this.list = new Options(minecraft, height);
        place();
    }

    ConfigOptions.OptionList list() {
        return this.list;
    }

    boolean isOpen() {
        return this.open;
    }

    HudPosition.Bounds bounds() {
        return new HudPosition.Bounds(this.x, this.y, this.x + width(), this.y + BAR_HEIGHT + (this.open ? this.list.getHeight() + 1 : 0));
    }

    private int width() {
        int closed = BAR_PADDING + ICON_WIDTH + ICON_TEXT_GAP + Minecraft.getInstance().font.width(this.title) + BAR_PADDING;
        return this.open ? Math.max(OPEN_WIDTH, closed) : closed;
    }

    /** Puts the window where it's wanted, or as near as keeps all of it on screen. */
    private void place() {
        this.x = 0;
        this.y = 0;
        HudPosition.Bounds size = bounds();
        this.x = Mth.clamp(wantedX, 0, Math.max(0, this.screenWidth - size.width()));
        this.y = Mth.clamp(wantedY, 0, Math.max(0, this.screenHeight - size.height()));
        this.bar.setPosition(this.x, this.y);
        this.bar.setWidth(size.width());
        this.list.place(this.x, this.y + BAR_HEIGHT);
    }

    private void toggle() {
        this.open = !this.open;
        setFocused(this.bar);
        place();
        this.moved.run();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        HudPosition.Bounds box = bounds();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, DEPTH);
        if (this.open) {
            graphics.fill(box.left(), box.top() + BAR_HEIGHT, box.right(), box.bottom(), BODY_COLOR);
            // Set every frame, as a clicked button drops its tooltip.
            this.list.showTooltips(true);
            this.list.render(graphics, mouseX, mouseY, partialTick);
        }
        this.bar.render(graphics, mouseX, mouseY, partialTick);
        graphics.renderOutline(box.left(), box.top(), box.width(), box.height(), OUTLINE_COLOR);
        graphics.pose().popPose();
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return bounds().contains(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (mouseY < this.y + BAR_HEIGHT) {
            if (button == 0) {
                this.pressed = true;
                this.dragged = false;
                this.pressX = mouseX;
                this.pressY = mouseY;
                this.grabX = this.x;
                this.grabY = this.y;
            }
            return true;
        }
        super.mouseClicked(mouseX, mouseY, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.pressed) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        if (Math.abs(mouseX - this.pressX) > CLICK_SLACK || Math.abs(mouseY - this.pressY) > CLICK_SLACK) {
            this.dragged = true;
        }
        if (this.dragged) {
            wantedX = this.grabX + (int) Math.round(mouseX - this.pressX);
            wantedY = this.grabY + (int) Math.round(mouseY - this.pressY);
            place();
            // Not further out than it's shown, so the next drag starts from there.
            wantedX = this.x;
            wantedY = this.y;
        }
        return true;
    }

    /** The mouse was let go, anywhere: ends a drag of the bar, or opens or closes the window if it was only clicked. */
    void release() {
        if (!this.pressed) {
            return;
        }
        this.pressed = false;
        if (this.dragged) {
            this.moved.run();
        } else {
            toggle();
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.open ? List.of(this.bar, this.list) : List.of(this.bar);
    }

    @Override
    public NarrationPriority narrationPriority() {
        return isFocused() ? NarrationPriority.FOCUSED : NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
        if (getFocused() == this.list) {
            this.list.updateNarration(output);
        } else {
            this.bar.updateNarration(output);
        }
    }

    /** The bar. The mouse is handled by the window, which tells a click from a drag; the keyboard presses it like any button. */
    private class Bar extends Button {
        Bar() {
            super(0, 0, 0, BAR_HEIGHT, Component.empty(), button -> toggle(), DEFAULT_NARRATION);
        }

        @Override
        public Component getMessage() {
            return Component.translatable("rpghealthbar.config.window." + (ConfigWindow.this.open ? "open" : "closed"));
        }

        /** The window plays it, once it knows it was a click. */
        @Override
        public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager) {
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + this.width, getY() + BAR_HEIGHT, isHoveredOrFocused() ? BAR_HOVER_COLOR : BAR_COLOR);
            int iconX = getX() + BAR_PADDING;
            int iconY = getY() + (BAR_HEIGHT - (ICON_LINES - 1) * ICON_LINE_GAP) / 2;
            for (int i = 0; i < ICON_LINES; i++) {
                graphics.fill(iconX, iconY + i * ICON_LINE_GAP, iconX + ICON_WIDTH, iconY + i * ICON_LINE_GAP + 1, TEXT_COLOR);
            }
            Font font = Minecraft.getInstance().font;
            graphics.drawString(font, ConfigWindow.this.title, iconX + ICON_WIDTH + ICON_TEXT_GAP, getY() + (BAR_HEIGHT - 8) / 2, TEXT_COLOR);
        }
    }

    /** The options, on the window's own background. */
    private static class Options extends ConfigOptions.OptionList {
        Options(Minecraft minecraft, int height) {
            super(minecraft, OPEN_WIDTH, height, 0);
        }

        void place(int x, int y) {
            setX(x);
            setY(y);
        }

        @Override
        protected void renderListBackground(GuiGraphics graphics) {
        }

        @Override
        protected void renderListSeparators(GuiGraphics graphics) {
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }

        @Override
        public int getRowLeft() {
            return getX() + LIST_PADDING;
        }

        @Override
        protected int getScrollbarPosition() {
            return getX() + LIST_PADDING + ROW_WIDTH + SCROLLBAR_GAP;
        }
    }
}
