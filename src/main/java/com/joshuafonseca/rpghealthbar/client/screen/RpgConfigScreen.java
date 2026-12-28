package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.ConfigType;
import com.joshuafonseca.rpghealthbar.config.EditMode;
import java.util.List;
import javax.annotation.Nullable;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Opened from Mods → RPG Health Bar → Config with Config type on Legacy. The options are in sections, in a list that scrolls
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
    private static final ResourceLocation MENU_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_MENU_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    private static final int BUTTON_HEIGHT = ConfigOptions.BUTTON_HEIGHT;
    /** Three footer buttons fit a window 400 GUI pixels wide. */
    private static final int FOOTER_BUTTON_WIDTH = 120;
    /** Gap between the title and the preview button beside it. */
    private static final int TITLE_GAP = 8;
    /** The Edit Mode button: room either side of its text, and from the screen's right edge. */
    private static final int EDIT_MODE_PADDING = 8;
    private static final int EDIT_MODE_MARGIN = 8;
    private final Screen parent;
    private final ConfigOptions options;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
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
     * they're hidden and the list has them as its last section instead.
     */
    @Nullable
    private Button itemNameButton;
    @Nullable
    private Button hudEditorButton;
    private boolean buttonsUnderPreview;
    @Nullable
    private PreviewButton previewButton;
    private final Tooltip editModeTooltip = ConfigOptions.tooltip("editMode", "simple", "advanced");
    /** Top right: Simple or Advanced, with "Edit mode:" to its left. */
    @Nullable
    private CycleButton<EditMode> editModeButton;
    /** The row width the open notes were wrapped to. */
    private int notesRowWidth;

    /** {@link ClientConfig#repairs} as of the options last being shown. */
    private int shownRepairs = ClientConfig.repairs();

    public RpgConfigScreen(Screen parent) {
        super(Component.translatable("rpghealthbar.config.title"));
        this.parent = parent;
        this.options = new ConfigOptions(this, false, this::refresh, () -> leave(this::openNewType), this::confirmReset);
    }

    @Override
    protected void init() {
        // Built once: on resize only repositionElements runs. Coming back from Item Name, HUD Editor
        // or the unsaved changes prompt, added() refills the rows and keeps the scroll position.
        this.layout.addTitleHeader(this.title, this.font);
        this.list = this.layout.addToContents(new WideList(this.minecraft, this.width, this.layout));
        this.options.addTo(this.list, !this.buttonsUnderPreview);
        this.notesRowWidth = this.list.getRowWidth();
        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.back"), button -> onClose()).width(FOOTER_BUTTON_WIDTH).build());
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.save"), button -> save()).width(FOOTER_BUTTON_WIDTH).build());
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.reset"), button -> confirmReset()).width(FOOTER_BUTTON_WIDTH).build());
        this.layout.visitWidgets(this::addRenderableWidget);
        this.previewButton = addRenderableWidget(new PreviewButton(button -> {
            ClientConfig.set(ClientConfig.SHOW_PREVIEW, !ClientConfig.read(ClientConfig.SHOW_PREVIEW));
            repositionElements();
        }));
        int editModeWidth = EDIT_MODE_PADDING * 2 + Math.max(this.font.width(EditMode.SIMPLE.displayName()), this.font.width(EditMode.ADVANCED.displayName()));
        this.editModeButton = addRenderableWidget(CycleButton.builder(EditMode::displayName)
                .withValues(EditMode.values())
                .withInitialValue(ClientConfig.read(ClientConfig.EDIT_MODE))
                .displayOnlyValue()
                .create(0, 0, editModeWidth, BUTTON_HEIGHT, Component.translatable("rpghealthbar.config.editMode"), (button, value) -> {
                    // The width rows change between presets and Edit in HUD Editor buttons.
                    ClientConfig.set(ClientConfig.EDIT_MODE, value);
                    refresh();
                }));
        this.itemNameButton = addRenderableWidget(this.options.itemNameButton());
        this.hudEditorButton = addRenderableWidget(this.options.hudEditorButton());
        repositionElements();
    }

    /**
     * Coming back from the HUD Editor and the like: the Compatibility notes may have changed (see
     * CompatNotes).
     */
    @Override
    public void added() {
        super.added();
        refresh();
    }

    @Override
    public void tick() {
        // An option may be showing a value from before it was written again.
        if (this.shownRepairs != ClientConfig.repairs()) {
            refresh();
        }
    }

    /** Fills the rows again, keeping the scroll position. */
    private void refresh() {
        this.shownRepairs = ClientConfig.repairs();
        if (this.list != null) {
            double scroll = this.list.getScrollAmount();
            rebuildOptions();
            repositionElements();
            this.list.setScrollAmount(scroll);
        }
    }

    /** Adds the rows again, showing the settings' current values. */
    private void rebuildOptions() {
        if (this.list != null) {
            this.list.clear();
            this.options.addTo(this.list, !this.buttonsUnderPreview);
            this.notesRowWidth = this.list.getRowWidth();
        }
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.list == null || this.previewButton == null || this.itemNameButton == null || this.hudEditorButton == null) {
            return;
        }
        this.previewButton.setPosition(this.width / 2 + this.font.width(this.title) / 2 + TITLE_GAP,
                (this.layout.getHeaderHeight() - BUTTON_HEIGHT) / 2);
        this.previewButton.update();
        if (this.editModeButton != null) {
            this.editModeButton.setPosition(this.width - EDIT_MODE_MARGIN - this.editModeButton.getWidth(), (this.layout.getHeaderHeight() - BUTTON_HEIGHT) / 2);
        }
        // The preview and the hovered option's description go left of the list. The list is placed
        // as if centered together with a column of a set width, so it stays put whatever the
        // settings and the screen's shape.
        int listWidth = PREVIEW_ROW_WIDTH + LIST_SIDE * 2;
        int room = this.width - listWidth - PREVIEW_GAP - PREVIEW_MARGIN * 2;
        int reserved = Math.min(room, ConfigPreview.reservedWidth());
        this.list.screenWidth = this.width;
        this.previewHeight = 0;
        boolean buttonsUnderPreview = false;
        if (ClientConfig.read(ClientConfig.SHOW_PREVIEW) && room >= ConfigPreview.leastWidth() * MIN_PREVIEW_SCALE) {
            int left = (this.width - reserved - PREVIEW_GAP - listWidth) / 2;
            int listX = left + reserved + PREVIEW_GAP;
            // In the middle of the space beside the rows, not up against them.
            this.previewX = (listX + LIST_SIDE) / 2;
            this.sideWidth = listX + LIST_SIDE - PREVIEW_MARGIN * 2;
            // As tall as the screen is when shrunk to the column's width, if there's room for that.
            this.previewHeight = Math.min(Math.round(this.layout.getContentHeight() * PREVIEW_HEIGHT_SHARE), this.sideWidth * this.height / this.width + PREVIEW_MARGIN);
            this.previewY = this.layout.getHeaderHeight() + this.previewHeight / 2;
            int underPreview = this.layout.getHeaderHeight() + this.previewHeight;
            this.descriptionY = underPreview + BUTTON_HEIGHT + DESCRIPTION_TOP;
            buttonsUnderPreview = descriptionRoom() >= DESCRIPTION_MIN_HEIGHT;
            if (buttonsUnderPreview) {
                placeSideButtons(underPreview);
            } else {
                this.descriptionY = underPreview + DESCRIPTION_TOP;
            }
            this.list.rowWidth = PREVIEW_ROW_WIDTH;
            this.list.updateSizeAndPosition(listWidth, this.layout.getContentHeight(), this.layout.getHeaderHeight());
            this.list.setX(listX);
        } else {
            this.sideWidth = 0;
            this.list.rowWidth = ROW_WIDTH;
            this.list.updateSize(this.width, this.layout);
        }
        this.itemNameButton.visible = buttonsUnderPreview;
        this.hudEditorButton.visible = buttonsUnderPreview;
        boolean buttonsMoved = buttonsUnderPreview != this.buttonsUnderPreview;
        this.buttonsUnderPreview = buttonsUnderPreview;
        // The notes are wrapped to the row width, which changes with the preview, and the list has
        // the two buttons when they aren't under it.
        if (buttonsMoved || this.options.notesOpen() && this.list.getRowWidth() != this.notesRowWidth) {
            double scroll = this.list.getScrollAmount();
            rebuildOptions();
            this.list.setScrollAmount(scroll);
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
        return this.height - this.layout.getFooterHeight() - DESCRIPTION_BOTTOM - this.descriptionY;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean side = this.sideWidth > 0;
        // Set every frame: a clicked button drops its tooltip, and the column comes and goes.
        if (this.list != null) {
            this.list.showTooltips(!side);
        }
        if (this.editModeButton != null) {
            this.editModeButton.setTooltip(side ? null : this.editModeTooltip);
        }
        if (this.previewButton != null) {
            this.previewButton.setTooltip(side ? null : this.previewButton.tooltip);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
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
            return Component.translatable("rpghealthbar.config.preview.tooltip." + (ClientConfig.read(ClientConfig.SHOW_PREVIEW) ? "on" : "off"));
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
        return widget != null && widget.visible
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
            if (this.editModeButton != null) {
                this.editModeButton.setValue(ClientConfig.read(ClientConfig.EDIT_MODE));
            }
            rebuildOptions();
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

        private Tooltip tooltip;

        PreviewButton(OnPress onPress) {
            super(0, 0, BUTTON_HEIGHT, BUTTON_HEIGHT, Component.empty(), onPress, DEFAULT_NARRATION);
            update();
        }

        /** Matches the label, read by narration, and the tooltip to the setting. */
        void update() {
            String state = ClientConfig.read(ClientConfig.SHOW_PREVIEW) ? "on" : "off";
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
            if (!ClientConfig.read(ClientConfig.SHOW_PREVIEW)) {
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

    /**
     * The options. With the preview shown it covers only the right of the screen, but its
     * background and the lines above and below it still span the whole width, around the preview too.
     */
    private static class WideList extends ConfigOptions.OptionList {
        private int rowWidth = ROW_WIDTH;
        private int screenWidth;

        WideList(Minecraft minecraft, int width, HeaderAndFooterLayout layout) {
            super(minecraft, width, layout.getContentHeight(), layout.getHeaderHeight());
            this.screenWidth = width;
        }

        @Override
        protected void renderListBackground(GuiGraphics graphics) {
            RenderSystem.enableBlend();
            ResourceLocation texture = this.minecraft.level == null ? MENU_LIST_BACKGROUND : INWORLD_MENU_LIST_BACKGROUND;
            graphics.blit(texture, 0, getY(), this.screenWidth, getBottom() + (int) getScrollAmount(), this.screenWidth, getHeight(), 32, 32);
            RenderSystem.disableBlend();
        }

        @Override
        protected void renderListSeparators(GuiGraphics graphics) {
            RenderSystem.enableBlend();
            ResourceLocation header = this.minecraft.level == null ? Screen.HEADER_SEPARATOR : Screen.INWORLD_HEADER_SEPARATOR;
            ResourceLocation footer = this.minecraft.level == null ? Screen.FOOTER_SEPARATOR : Screen.INWORLD_FOOTER_SEPARATOR;
            graphics.blit(header, 0, getY() - 2, 0, 0, this.screenWidth, 2, 32, 2);
            graphics.blit(footer, 0, getBottom(), 0, 0, this.screenWidth, 2, 32, 2);
            RenderSystem.disableBlend();
        }

        @Override
        public int getRowWidth() {
            return this.rowWidth;
        }
    }
}
