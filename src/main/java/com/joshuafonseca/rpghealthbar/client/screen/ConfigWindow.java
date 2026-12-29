package com.joshuafonseca.rpghealthbar.client.screen;

import com.google.common.collect.ImmutableList;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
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
    /** At the right end: down while closed, as the options open under the bar, and up while open. An odd width, so it has a tip. */
    private static final int ARROW_WIDTH = 7;
    private static final int ARROW_HEIGHT = (ARROW_WIDTH + 1) / 2;
    /** Fits the longest option's name beside its button. */
    private static final int ROW_WIDTH = 256;
    /** The same on both sides, as clicks are matched to rows from the list's middle; the scrollbar is in the right one. */
    private static final int LIST_PADDING = 10;
    private static final int SCROLLBAR_GAP = 2;
    private static final int OPEN_WIDTH = LIST_PADDING + ROW_WIDTH + LIST_PADDING;
    /** The most of the screen's height the options take; at least a few rows. */
    private static final float LIST_HEIGHT_SHARE = 0.6F;
    private static final int USUAL_LEAST_LIST_HEIGHT = ConfigOptions.ROW_HEIGHT * 5;
    private static final int MIN_LIST_HEIGHT = ConfigOptions.ROW_HEIGHT * 3;
    /** How far in and out of the open window its right and bottom edges can be grabbed; not onto the scrollbar. */
    private static final int EDGE_INSIDE = 2;
    private static final int EDGE_OUTSIDE = 3;
    /** This near the corner, an edge resizes the window both ways. */
    private static final int CORNER = 10;
    /** From the screen's corner, until it's moved. */
    static final int MARGIN = 4;
    /** Where the closed window ends until it's moved. */
    static final int FIRST_BOTTOM = MARGIN + BAR_HEIGHT;
    /** The mouse can move this far with the bar pressed and still have clicked it. */
    private static final int CLICK_SLACK = 3;

    private static final int BAR_COLOR = 0xF0202020;
    private static final int BAR_HOVER_COLOR = 0xF0404040;
    private static final int BODY_COLOR = 0xF0101010;
    private static final int OUTLINE_COLOR = 0xFF606060;
    private static final int EDGE_HOVER_COLOR = 0xFFFFFFFF;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    /** Unused for this long, in milliseconds, the open window fades over the time after it, to show the HUD behind it. */
    private static final int FADE_DELAY = 2000;
    private static final int FADE_TIME = 500;
    private static final float FADED_OPACITY = 0.5F;
    /** Over the samples and highlights of the HUD Editor, and under tooltips. */
    private static final int DEPTH = 200;

    /** Where it was last dragged to, until the game closes. Kept on screen when shown, so it can be further out. */
    private static int wantedX = MARGIN;
    private static int wantedY = MARGIN;
    /** The size it was last dragged to, likewise. Until then it's as narrow as it gets, and 0 is the usual height. */
    private static int wantedWidth = OPEN_WIDTH;
    private static int wantedListHeight;

    private final int screenWidth;
    private final int screenHeight;
    private final Component title = Component.translatable("rpghealthbar.config.windowTitle");
    private final Bar bar;
    private final Options list;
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
    /** The size while open. */
    private int openWidth;
    private int listHeight;
    /** The edges under the mouse, or being dragged, and the size when the drag started. */
    private Edges edges = Edges.NONE;
    private boolean resizing;
    private int grabWidth;
    private int grabHeight;
    /** The mouse button went down on the window and still is, which keeps the mouse with it, also outside. */
    private boolean held;
    /** Under the mouse, unless that's busy with the HUD. */
    private boolean pointed;
    private long lastUsed = Util.getMillis();
    private float opacity = 1.0F;

    ConfigWindow(Minecraft minecraft, int screenWidth, int screenHeight, boolean open) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.open = open;
        this.bar = new Bar();
        this.list = new Options(minecraft);
        place();
    }

    ConfigOptions.OptionList list() {
        return this.list;
    }

    boolean isOpen() {
        return this.open;
    }

    HudPosition.Bounds bounds() {
        return new HudPosition.Bounds(this.x, this.y, this.x + width(), this.y + BAR_HEIGHT + (this.open ? this.listHeight + 1 : 0));
    }

    private int width() {
        int closed = BAR_PADDING + ICON_WIDTH + ICON_TEXT_GAP + Minecraft.getInstance().font.width(this.title)
                + ICON_TEXT_GAP + ARROW_WIDTH + BAR_PADDING;
        return this.open ? Math.max(this.openWidth, closed) : closed;
    }

    /** Puts the window where it's wanted, or as near as keeps all of it on screen. */
    private void place() {
        this.openWidth = Mth.clamp(wantedWidth, OPEN_WIDTH, Math.max(OPEN_WIDTH, this.screenWidth));
        int usualHeight = Math.max(USUAL_LEAST_LIST_HEIGHT, Math.round(this.screenHeight * LIST_HEIGHT_SHARE));
        this.listHeight = Mth.clamp(wantedListHeight > 0 ? wantedListHeight : usualHeight, MIN_LIST_HEIGHT,
                Math.max(MIN_LIST_HEIGHT, this.screenHeight - BAR_HEIGHT - 2));
        this.x = 0;
        this.y = 0;
        HudPosition.Bounds size = bounds();
        this.x = Mth.clamp(wantedX, 0, Math.max(0, this.screenWidth - size.width()));
        this.y = Mth.clamp(wantedY, 0, Math.max(0, this.screenHeight - size.height()));
        this.bar.setPosition(this.x, this.y);
        this.bar.setWidth(size.width());
        this.list.place(this.x, this.y + BAR_HEIGHT, size.width(), this.listHeight);
    }

    /** Where the mouse is, for the window to react to it; anywhere off screen for not at all. */
    void point(double mouseX, double mouseY) {
        this.pointed = isMouseOver(mouseX, mouseY);
        if (!this.resizing) {
            this.edges = edgesAt(mouseX, mouseY);
        }
    }

    /** Whether the mouse is on an edge that changes the width, or dragging one. */
    boolean resizesWidth() {
        return this.edges.right();
    }

    /** The same for the height. */
    boolean resizesHeight() {
        return this.edges.bottom();
    }

    private Edges edgesAt(double mouseX, double mouseY) {
        HudPosition.Bounds box = bounds();
        // The space around the edges they can be grabbed from, but not beside the bar.
        HudPosition.Bounds reach = new HudPosition.Bounds(box.left(), box.top() + BAR_HEIGHT, box.right() + EDGE_OUTSIDE, box.bottom() + EDGE_OUTSIDE);
        if (!this.open || !reach.contains(mouseX, mouseY)) {
            return Edges.NONE;
        }
        boolean right = mouseX >= box.right() - EDGE_INSIDE;
        boolean bottom = mouseY >= box.bottom() - EDGE_INSIDE;
        return new Edges(right || bottom && mouseX >= box.right() - CORNER, bottom || right && mouseY >= box.bottom() - CORNER);
    }

    private void toggle() {
        this.open = !this.open;
        setFocused(this.bar);
        place();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /**
     * Whether the keyboard is on something in the window. The screen's focus being here isn't enough,
     * as moving or resizing the window gives it that too, and neither is having something focused,
     * as that's remembered after the focus has left.
     */
    boolean usesKeyboard() {
        Screen screen = Minecraft.getInstance().screen;
        return isFocused() && screen != null && screen.getFocused() == this;
    }

    /** Solid while it's used, by the mouse or the keyboard, and closed, when it hides little. */
    private void updateOpacity() {
        long now = Util.getMillis();
        boolean keyboard = usesKeyboard() && Minecraft.getInstance().getLastInputType().isKeyboard();
        if (!this.open || this.pointed || keyboard) {
            this.lastUsed = now;
        }
        float fade = Mth.clamp((now - this.lastUsed - FADE_DELAY) / (float) FADE_TIME, 0.0F, 1.0F);
        this.opacity = Mth.lerp(fade, 1.0F, FADED_OPACITY);
    }

    private int faded(int color) {
        return ConfigOptions.faded(color, this.opacity);
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        updateOpacity();
        HudPosition.Bounds box = bounds();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, DEPTH);
        if (this.open) {
            graphics.fill(box.left(), box.top() + BAR_HEIGHT, box.right(), box.bottom(), faded(BODY_COLOR));
            // Set every frame, as a clicked button drops its tooltip.
            this.list.showTooltips(true);
            this.list.setOpacity(this.opacity);
            this.list.render(graphics, mouseX, mouseY, partialTick);
        }
        this.bar.render(graphics, mouseX, mouseY, partialTick);
        graphics.renderOutline(box.left(), box.top(), box.width(), box.height(), faded(OUTLINE_COLOR));
        if (this.edges.right()) {
            graphics.fill(box.right() - 1, box.top() + BAR_HEIGHT, box.right(), box.bottom(), EDGE_HOVER_COLOR);
        }
        if (this.edges.bottom()) {
            graphics.fill(box.left(), box.bottom() - 1, box.right(), box.bottom(), EDGE_HOVER_COLOR);
        }
        graphics.pose().popPose();
    }

    /** With the space around its edges they can be grabbed from. */
    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.held || bounds().contains(mouseX, mouseY) || !edgesAt(mouseX, mouseY).equals(Edges.NONE);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 0) {
            this.held = true;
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
        Edges grabbed = edgesAt(mouseX, mouseY);
        if (button == 0 && !grabbed.equals(Edges.NONE)) {
            this.resizing = true;
            this.edges = grabbed;
            this.pressX = mouseX;
            this.pressY = mouseY;
            this.grabWidth = width();
            this.grabHeight = this.listHeight;
            // The other corner stays where it's shown.
            wantedX = this.x;
            wantedY = this.y;
            return true;
        }
        super.mouseClicked(mouseX, mouseY, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.resizing) {
            // Only as far as the screen's edges, so the window isn't pushed the other way.
            if (this.edges.right()) {
                wantedWidth = Mth.clamp(this.grabWidth + (int) Math.round(mouseX - this.pressX), OPEN_WIDTH, Math.max(OPEN_WIDTH, this.screenWidth - this.x));
            }
            if (this.edges.bottom()) {
                wantedListHeight = Mth.clamp(this.grabHeight + (int) Math.round(mouseY - this.pressY), MIN_LIST_HEIGHT,
                        Math.max(MIN_LIST_HEIGHT, this.screenHeight - this.y - BAR_HEIGHT - 1));
            }
            place();
            return true;
        }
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

    /** The mouse was let go, anywhere: ends a drag of the bar or an edge, or opens or closes the window if the bar was only clicked. */
    void release() {
        this.held = false;
        this.resizing = false;
        boolean clicked = this.pressed && !this.dragged;
        this.pressed = false;
        if (clicked) {
            toggle();
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.open ? ImmutableList.of(this.bar, this.list) : ImmutableList.of(this.bar);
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

    /** The edges that resize the window. */
    private record Edges(boolean right, boolean bottom) {
        static final Edges NONE = new Edges(false, false);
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
            // It stays focused after a click, which only counts with the keyboard, so hovering still shows.
            boolean lit = isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
            graphics.fill(getX(), getY(), getX() + this.width, getY() + BAR_HEIGHT, faded(lit ? BAR_HOVER_COLOR : BAR_COLOR));
            int iconX = getX() + BAR_PADDING;
            int iconY = getY() + (BAR_HEIGHT - (ICON_LINES - 1) * ICON_LINE_GAP) / 2;
            for (int i = 0; i < ICON_LINES; i++) {
                graphics.fill(iconX, iconY + i * ICON_LINE_GAP, iconX + ICON_WIDTH, iconY + i * ICON_LINE_GAP + 1, faded(TEXT_COLOR));
            }
            Font font = Minecraft.getInstance().font;
            graphics.drawString(font, ConfigWindow.this.title, iconX + ICON_WIDTH + ICON_TEXT_GAP, getY() + (BAR_HEIGHT - 8) / 2, faded(TEXT_COLOR));
            int arrowX = getX() + this.width - BAR_PADDING - ARROW_WIDTH;
            int arrowY = getY() + (BAR_HEIGHT - ARROW_HEIGHT) / 2;
            for (int i = 0; i < ARROW_HEIGHT; i++) {
                int inset = ConfigWindow.this.open ? ARROW_HEIGHT - 1 - i : i;
                graphics.fill(arrowX + inset, arrowY + i, arrowX + ARROW_WIDTH - inset, arrowY + i + 1, faded(TEXT_COLOR));
            }
        }
    }

    /** The options, on the window's own background. */
    private static class Options extends ConfigOptions.OptionList {
        private float opacity = 1.0F;

        Options(Minecraft minecraft) {
            super(minecraft, OPEN_WIDTH, MIN_LIST_HEIGHT, 0, MIN_LIST_HEIGHT);
            setRenderBackground(false);
            setRenderTopAndBottom(false);
        }

        void place(int x, int y, int width, int height) {
            this.width = width;
            this.height = height;
            setLeftPos(x);
            this.y0 = y;
            this.y1 = y + height;
            setScrollAmount(getScrollAmount());
        }

        @Override
        void setOpacity(float opacity) {
            super.setOpacity(opacity);
            this.opacity = opacity;
        }

        /** The scrollbar comes right after the rows, and can only be faded from outside. */
        @Override
        protected void renderList(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.renderList(graphics, mouseX, mouseY, partialTick);
            graphics.setColor(1.0F, 1.0F, 1.0F, this.opacity);
        }

        @Override
        protected void renderDecorations(GuiGraphics graphics, int mouseX, int mouseY) {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        @Override
        public int getRowWidth() {
            return this.width - LIST_PADDING * 2;
        }

        @Override
        public int getRowLeft() {
            return this.x0 + LIST_PADDING;
        }

        @Override
        protected int getScrollbarPosition() {
            return this.x0 + this.width - LIST_PADDING + SCROLLBAR_GAP;
        }
    }
}
