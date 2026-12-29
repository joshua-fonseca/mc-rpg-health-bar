package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.ConfigType;
import com.joshuafonseca.rpghealthbar.config.EditMode;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Opened from Mods → RPG Health Bar → Config. The options are in sections, in a list that scrolls
 * when the window is too small. Changes show on the HUD right away; Save Settings keeps them, and
 * Back to Mods (or Esc) asks whether to keep them.
 */
public class RpgConfigScreen extends Screen {
    private static final int ROW_WIDTH = 310;
    /** Narrower, to the right, when there's room for the preview on the left. */
    private static final int PREVIEW_ROW_WIDTH = 260;
    /** Either side of the rows, inside the list: room for the scrollbar. */
    private static final int LIST_SIDE = 18;
    private static final int PREVIEW_MARGIN = 8;
    /** Between the preview and the list (whose rows have {@link #LIST_SIDE} more inside it). */
    private static final int PREVIEW_GAP = 8;
    /** The preview is left out if the space beside the options is narrower than this share of the hotbar. */
    private static final float MIN_PREVIEW_SCALE = 0.7F;
    /** The most of the height beside the list the preview takes; the description is under it. */
    private static final float PREVIEW_HEIGHT_SHARE = 0.5F;
    /** The widest a description beside the list is wrapped, and the room above it. */
    private static final int DESCRIPTION_MAX_WIDTH = 220;
    private static final int DESCRIPTION_TOP = 8;
    private static final int DESCRIPTION_BOTTOM = 4;
    /** The least height the longest description fits in, shrunk as far as it goes; the buttons only go above it if this is left. */
    private static final int DESCRIPTION_MIN_HEIGHT = 64;
    /** The narrowest the two buttons under the preview get, if the column has that much; otherwise they're as wide as the preview. */
    private static final int SIDE_BUTTONS_MIN_WIDTH = 160;
    private static final int EDGE_SHADOW = 4;
    private static final int BUTTON_HEIGHT = ConfigOptions.BUTTON_HEIGHT;
    /** Three footer buttons fit a window 400 GUI pixels wide. */
    private static final int FOOTER_BUTTON_WIDTH = 120;
    private static final int FOOTER_BUTTON_GAP = 8;
    /** The title above the list and the buttons below it, as in vanilla's option screens. */
    private static final int HEADER_HEIGHT = 32;
    private static final int FOOTER_HEIGHT = 32;
    /** Gap between the title and the preview button beside it. */
    private static final int TITLE_GAP = 8;
    /** The Edit Mode button: room either side of its text, and from the screen's right edge. */
    private static final int EDIT_MODE_PADDING = 8;
    private static final int EDIT_MODE_MARGIN = 8;
    private final Screen parent;
    private final ConfigOptions options;
    @Nullable
    private WideList list;
    /**
     * The column left of the list, holding the preview and the descriptions: its width, or 0 with the
     * preview off or no room for it, when the descriptions are tooltips. Centered at previewX.
     */
    private int sideWidth;
    private int descriptionY;
    /** The height the preview takes, with the space around it, or 0 when it isn't drawn; and that height's middle. */
    private int previewHeight;
    private int previewX;
    private int previewY;
    /**
     * Item Name and HUD Editor, under the preview. Without the preview, or the height for them there,
     * they're null and the list has them as its last section instead.
     */
    @Nullable
    private Button itemNameButton;
    @Nullable
    private Button hudEditorButton;
    /** Top right: Simple or Advanced, with "Edit mode:" to its left. */
    @Nullable
    private CycleButton<EditMode> editModeButton;
    @Nullable
    private PreviewButton previewButton;
    private final Tooltip editModeTooltip = ConfigOptions.tooltip("editMode", "simple", "advanced");

    public RpgConfigScreen(Screen parent) {
        super(Component.translatable("rpghealthbar.config.title"));
        this.parent = parent;
        this.options = new ConfigOptions(this, false, () -> leave(this::openNewType), this::confirmReset);
    }

    @Override
    protected void init() {
        // Rebuilt on resize and when coming back from Item Name or the HUD Editor (which can
        // change the Compatibility notes); keep the scroll position.
        double scroll = this.list != null ? this.list.getScrollAmount() : 0;
        // The preview and the hovered option's description go left of the list. The list is placed
        // as if centered together with a column of a set width, so it stays put whatever the
        // settings and the screen's shape.
        int contentHeight = this.height - HEADER_HEIGHT - FOOTER_HEIGHT;
        int listWidth = PREVIEW_ROW_WIDTH + LIST_SIDE * 2;
        int room = this.width - listWidth - PREVIEW_GAP - PREVIEW_MARGIN * 2;
        int reserved = Math.min(room, ConfigPreview.reservedWidth());
        this.previewHeight = 0;
        this.itemNameButton = null;
        this.hudEditorButton = null;
        if (ClientConfig.SHOW_PREVIEW.get() && room >= ConfigPreview.leastWidth() * MIN_PREVIEW_SCALE) {
            int left = (this.width - reserved - PREVIEW_GAP - listWidth) / 2;
            int listX = left + reserved + PREVIEW_GAP;
            // In the middle of the space beside the rows, not up against them.
            this.previewX = (listX + LIST_SIDE) / 2;
            this.sideWidth = listX + LIST_SIDE - PREVIEW_MARGIN * 2;
            // As tall as the screen is when shrunk to the column's width, if there's room for that.
            this.previewHeight = Math.min(Math.round(contentHeight * PREVIEW_HEIGHT_SHARE), this.sideWidth * this.height / this.width + PREVIEW_MARGIN);
            this.previewY = HEADER_HEIGHT + this.previewHeight / 2;
            int underPreview = HEADER_HEIGHT + this.previewHeight;
            this.descriptionY = underPreview + BUTTON_HEIGHT + DESCRIPTION_TOP;
            if (descriptionRoom() >= DESCRIPTION_MIN_HEIGHT) {
                this.itemNameButton = this.options.itemNameButton();
                this.hudEditorButton = this.options.hudEditorButton();
                placeSideButtons(underPreview);
            } else {
                this.descriptionY = underPreview + DESCRIPTION_TOP;
            }
            this.list = new WideList(this.minecraft, listWidth, this.height, HEADER_HEIGHT, this.height - FOOTER_HEIGHT, PREVIEW_ROW_WIDTH);
            this.list.setLeftPos(listX);
        } else {
            this.sideWidth = 0;
            this.list = new WideList(this.minecraft, this.width, this.height, HEADER_HEIGHT, this.height - FOOTER_HEIGHT, ROW_WIDTH);
        }
        this.options.addTo(this.list, this.itemNameButton == null);
        addWidget(this.list);
        int footerY = this.height - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2;
        int footerLeft = this.width / 2 - FOOTER_BUTTON_WIDTH * 3 / 2 - FOOTER_BUTTON_GAP;
        addRenderableWidget(Button.builder(Component.translatable("rpghealthbar.config.back"), button -> onClose())
                .bounds(footerLeft, footerY, FOOTER_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("rpghealthbar.config.save"), button -> save())
                .bounds(footerLeft + FOOTER_BUTTON_WIDTH + FOOTER_BUTTON_GAP, footerY, FOOTER_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("rpghealthbar.config.reset"), button -> confirmReset())
                .bounds(footerLeft + (FOOTER_BUTTON_WIDTH + FOOTER_BUTTON_GAP) * 2, footerY, FOOTER_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        this.previewButton = addRenderableWidget(new PreviewButton(button -> {
            ClientConfig.set(ClientConfig.SHOW_PREVIEW, !ClientConfig.read(ClientConfig.SHOW_PREVIEW));
            rebuildWidgets();
        }));
        this.previewButton.setPosition(this.width / 2 + this.font.width(this.title) / 2 + TITLE_GAP, (HEADER_HEIGHT - BUTTON_HEIGHT) / 2);
        this.list.setScrollAmount(scroll);
        int editModeWidth = EDIT_MODE_PADDING * 2 + Math.max(this.font.width(EditMode.SIMPLE.displayName()), this.font.width(EditMode.ADVANCED.displayName()));
        this.editModeButton = addRenderableWidget(CycleButton.builder(EditMode::displayName)
                .withValues(EditMode.values())
                .withInitialValue(ClientConfig.EDIT_MODE.get())
                .displayOnlyValue()
                .create(this.width - EDIT_MODE_MARGIN - editModeWidth, (HEADER_HEIGHT - BUTTON_HEIGHT) / 2, editModeWidth, BUTTON_HEIGHT,
                        Component.translatable("rpghealthbar.config.editMode"), (button, value) -> {
                            // The width rows change between presets and Edit in HUD Editor buttons.
                            ClientConfig.set(ClientConfig.EDIT_MODE, value);
                            rebuildWidgets();
                        }));
        if (this.itemNameButton != null && this.hudEditorButton != null) {
            addRenderableWidget(this.itemNameButton);
            addRenderableWidget(this.hudEditorButton);
        }
    }

    /** Item Name and HUD Editor side by side at {@code y}, as wide as the preview above them. */
    private void placeSideButtons(int y) {
        int preview = ConfigPreview.width(this.width, this.height, this.sideWidth, this.previewHeight - PREVIEW_MARGIN);
        int width = Math.min(this.sideWidth, Mth.clamp(preview, SIDE_BUTTONS_MIN_WIDTH, ROW_WIDTH));
        int each = (width - ConfigOptions.BUTTON_GAP) / 2;
        int left = this.previewX - width / 2;
        this.itemNameButton.setWidth(each);
        this.itemNameButton.setPosition(left, y);
        this.hudEditorButton.setWidth(each);
        this.hudEditorButton.setPosition(left + width - each, y);
    }

    /** The height left for a description, down to the footer. */
    private int descriptionRoom() {
        return this.height - FOOTER_HEIGHT - DESCRIPTION_BOTTOM - this.descriptionY;
    }

    /** Shows the settings as they are now. Rebuilding drops the focus, so the option that had it gets it back. */
    private void refresh() {
        ConfigOptions.OptionList.Spot focused = getFocused() == this.list ? this.list.focusedSpot() : null;
        rebuildWidgets();
        if (focused != null) {
            this.list.focus(focused);
            setFocused(this.list);
        }
    }

    /** Every button's tooltip comes through here on its way to being drawn. */
    @Override
    public void setTooltipForNextRenderPass(Tooltip tooltip, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(tooltip, Tooltips.onScreen(this, tooltip, positioner), override);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.list != null && this.options.outdated(this.list)) {
            refresh();
        }
        renderBackground(graphics);
        boolean side = this.sideWidth > 0;
        // Set every frame: a clicked button drops its tooltip.
        if (this.list != null) {
            this.list.showTooltips(!side);
        }
        if (this.editModeButton != null) {
            this.editModeButton.setTooltip(side ? null : this.editModeTooltip);
        }
        if (this.previewButton != null) {
            this.previewButton.setTooltip(side ? null : this.previewButton.tooltip);
        }
        // The list draws only its rows; its background and the header and footer span the whole
        // width, around the preview too.
        int top = HEADER_HEIGHT;
        int bottom = this.height - FOOTER_HEIGHT;
        graphics.setColor(0.125F, 0.125F, 0.125F, 1.0F);
        graphics.blit(BACKGROUND_LOCATION, 0, top, this.width, bottom + (int) this.list.getScrollAmount(), this.width, bottom - top, 32, 32);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        this.list.render(graphics, mouseX, mouseY, partialTick);
        graphics.setColor(0.25F, 0.25F, 0.25F, 1.0F);
        graphics.blit(BACKGROUND_LOCATION, 0, 0, 0, 0, this.width, top, 32, 32);
        graphics.blit(BACKGROUND_LOCATION, 0, bottom, 0, bottom, this.width, this.height - bottom, 32, 32);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.fillGradient(RenderType.guiOverlay(), 0, top, this.width, top + EDGE_SHADOW, 0xFF000000, 0, 0);
        graphics.fillGradient(RenderType.guiOverlay(), 0, bottom - EDGE_SHADOW, this.width, bottom, 0, 0xFF000000, 0);
        if (this.editModeButton != null && this.previewButton != null) {
            // Left out on a narrow window, where it would run into the title.
            Component label = Component.translatable("rpghealthbar.config.editMode").append(":");
            int labelX = this.editModeButton.getX() - TITLE_GAP / 2 - this.font.width(label);
            if (labelX >= this.previewButton.getX() + this.previewButton.getWidth() + TITLE_GAP) {
                graphics.drawString(this.font, label, labelX, this.editModeButton.getY() + (BUTTON_HEIGHT - 8) / 2, ConfigOptions.LABEL_COLOR);
            }
        }
        if (this.previewHeight > 0) {
            ConfigPreview.draw(graphics, this.font, this.previewX, this.previewY, this.sideWidth,
                    this.previewHeight - PREVIEW_MARGIN);
        }
        graphics.drawCenteredString(this.font, this.title, this.width / 2, (HEADER_HEIGHT - 8) / 2, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (side) {
            drawDescription(graphics, mouseX, mouseY);
        }
    }

    /**
     * What the option under the mouse, or reached with the keyboard, does, under the preview and its buttons.
     * Anywhere on an option's row counts.
     */
    private void drawDescription(GuiGraphics graphics, int mouseX, int mouseY) {
        Component text = buttonDescription(mouseX, mouseY);
        if (text == null && this.list != null) {
            text = this.list.description(mouseX, mouseY);
        }
        if (text == null) {
            return;
        }
        int width = Math.min(this.sideWidth, DESCRIPTION_MAX_WIDTH);
        int room = descriptionRoom();
        // Shrunk until it fits above the footer.
        float scale = 1.0F;
        List<FormattedCharSequence> lines = this.font.split(text, width);
        while (lines.size() * this.font.lineHeight * scale > room && scale > 0.5F) {
            scale -= 0.05F;
            lines = this.font.split(text, (int) (width / scale));
        }
        graphics.pose().pushPose();
        graphics.pose().translate(this.previewX - width / 2, this.descriptionY, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(this.font, lines.get(i), 0, i * this.font.lineHeight, ConfigOptions.LABEL_COLOR);
        }
        graphics.pose().popPose();
    }

    /** The description of a button outside the list, under the mouse or focused, or null. */
    @Nullable
    private Component buttonDescription(int mouseX, int mouseY) {
        if (isPointedAt(this.previewButton, mouseX, mouseY)) {
            return Component.translatable("rpghealthbar.config.preview.tooltip." + (ClientConfig.SHOW_PREVIEW.get() ? "on" : "off"));
        }
        if (isPointedAt(this.editModeButton, mouseX, mouseY)) {
            return ConfigOptions.description("editMode", "simple", "advanced");
        }
        if (isPointedAt(this.itemNameButton, mouseX, mouseY)) {
            return ConfigOptions.description("itemName");
        }
        if (isPointedAt(this.hudEditorButton, mouseX, mouseY)) {
            return ConfigOptions.hudEditorTooltip();
        }
        return null;
    }

    /** Whether {@code widget} is under the mouse, or reached with the keyboard. */
    private boolean isPointedAt(@Nullable AbstractWidget widget, int mouseX, int mouseY) {
        return widget != null
                && (widget.isMouseOver(mouseX, mouseY) || this.minecraft.getLastInputType().isKeyboard() && getFocused() == widget);
    }

    /** Keeps the changes. */
    private void save() {
        this.minecraft.setScreen(this.parent);
    }

    /**
     * Back to Mods and Esc. With unsaved changes, asks whether to keep them: Yes saves, No puts
     * back the settings as they were when the screen opened, and Esc stays on this screen.
     */
    @Override
    public void onClose() {
        leave(() -> this.minecraft.setScreen(this.parent));
    }

    /** Runs {@code next}, which opens another screen, after asking about unsaved changes. */
    private void leave(Runnable next) {
        if (!this.options.changed()) {
            next.run();
            return;
        }
        ConfigOptions.askToSave(this, next, () -> {
            this.options.restore();
            next.run();
        });
    }

    /** Config type set to New: the window over the HUD Editor. */
    private void openNewType() {
        ClientConfig.set(ClientConfig.CONFIG_TYPE, ConfigType.NEW);
        this.minecraft.setScreen(new ConfigEditorScreen(this.parent));
    }

    /** Reset to Defaults: asks first, and shows the reset options from the top. */
    private void confirmReset() {
        this.options.confirmReset(() -> {
            if (this.list != null) {
                this.list.setScrollAmount(0);
            }
        });
    }

    /**
     * Beside the title: shows or hides the preview. An eye, in the style of vanilla's Blindness
     * icon, with a red slash over it while the preview is off.
     */
    private static class PreviewButton extends Button {
        /** The eye, one character a pixel: outline, white, shade, iris, pupil, highlight; '.' is clear. */
        private static final String[] EYE = {
                "......LLLLLL......",
                "....LLEEEEEELL....",
                "...LEEEKHHKEEEL...",
                "..LEEEKHHHHKEEEL..",
                ".LEEEEHHJHHHEEEEL.",
                ".LDEEEHHHHHHEEEDL.",
                "..LDEEKHHHHKEEDL..",
                "...LDDDKHHKDDDL...",
                "....LLDDDDDDLL....",
                "......LLLLLL......",
        };
        private static final int ICON_SIZE = 18;
        private static final int SLASH_COLOR = 0xFFFF0606;
        private static final int SLASH_SHADOW = 0xFFC80404;
        private static final int SLASH_INSET = 3;

        private final Tooltip tooltip;

        PreviewButton(OnPress onPress) {
            super(0, 0, BUTTON_HEIGHT, BUTTON_HEIGHT, Component.empty(), onPress, DEFAULT_NARRATION);
            // The screen is rebuilt on each click, so this button always starts with the current setting.
            String state = ClientConfig.SHOW_PREVIEW.get() ? "on" : "off";
            setMessage(Component.translatable("rpghealthbar.config.preview." + state));
            this.tooltip = Tooltip.create(Component.translatable("rpghealthbar.config.preview.tooltip." + state));
        }

        /** The icon in place of the text. */
        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            int x = getX() + (this.width - ICON_SIZE) / 2;
            int y = getY() + (this.height - ICON_SIZE) / 2;
            int eyeTop = y + (ICON_SIZE - EYE.length) / 2;
            for (int row = 0; row < EYE.length; row++) {
                for (int column = 0; column < ICON_SIZE; column++) {
                    int pixel = eyeColor(EYE[row].charAt(column));
                    if (pixel != 0) {
                        graphics.fill(x + column, eyeTop + row, x + column + 1, eyeTop + row + 1, pixel);
                    }
                }
            }
            if (!ClientConfig.SHOW_PREVIEW.get()) {
                // Top left to bottom right, two pixels wide with a darker edge.
                for (int i = SLASH_INSET; i < ICON_SIZE - SLASH_INSET; i++) {
                    graphics.fill(x + i, y + i, x + i + 1, y + i + 1, SLASH_COLOR);
                    graphics.fill(x + i + 1, y + i, x + i + 2, y + i + 1, SLASH_SHADOW);
                }
            }
        }

        private static int eyeColor(char pixel) {
            return switch (pixel) {
                case 'L' -> 0xFF121C29;
                case 'E' -> 0xFFFFFFFF;
                case 'D' -> 0xFF9ABBB7;
                case 'K' -> 0xFF506B68;
                case 'H' -> 0xFF212121;
                case 'J' -> 0xFFE7E7E7;
                default -> 0;
            };
        }
    }

    private static class WideList extends ConfigOptions.OptionList {
        private final int rowWidth;

        WideList(Minecraft minecraft, int width, int height, int top, int bottom, int rowWidth) {
            super(minecraft, width, height, top, bottom);
            this.rowWidth = rowWidth;
            // Drawn by the screen, across the whole width.
            setRenderBackground(false);
            setRenderTopAndBottom(false);
        }

        @Override
        public int getRowWidth() {
            return this.rowWidth;
        }

        @Override
        protected int getScrollbarPosition() {
            return this.x0 + this.width / 2 + this.rowWidth / 2 + 10;
        }
    }
}
