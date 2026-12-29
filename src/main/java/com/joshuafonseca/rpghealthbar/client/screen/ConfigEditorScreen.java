package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.client.HudLayer;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import com.joshuafonseca.rpghealthbar.client.HudTextPlacer;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.ConfigType;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenDirection;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Opened from Mods → RPG Health Bar → Config with Config type on New: the HUD Editor, with the
 * options in a {@link ConfigWindow} over it. The held item's name is shown too, and dragged up or
 * down to set its height. Save keeps the settings and the positions, Cancel puts both back, and Esc
 * asks which if there's anything to save.
 */
public class ConfigEditorScreen extends HudEditScreen {
    private static final int NAME_HOVER = 0x18FFFFFF;
    /** The name's box around its text, as on the Item Name page. */
    private static final int NAME_MARGIN = 2;
    private static final int NAME_HEIGHT = 8;

    private final Screen parent;
    private final ConfigOptions options;
    @Nullable
    private ConfigWindow window;
    /** The Item Name Height being edited. */
    private int nameOffset = ClientConfig.read(ClientConfig.ITEM_NAME_OFFSET);
    private boolean draggingName;
    private double nameGrabY;
    private int nameGrabTop;
    private int nameGrabOffset;
    /** What the settings make of the HUD, to notice when that changes. */
    @Nullable
    private Defaults shownDefaults;
    /** {@link ClientConfig#repairs} as of the options last being shown. */
    private int shownRepairs;
    /** An option changed which others there are, or their values. */
    private boolean refreshNeeded;

    /** The shown pieces at their default spots. */
    private record Defaults(Map<HudPiece, HudPosition.Bounds> pieces, HudPosition.Offset air) {
    }

    public ConfigEditorScreen(Screen parent) {
        super(parent);
        this.parent = parent;
        this.options = new ConfigOptions(this, true, () -> this.refreshNeeded = true, () -> leave(this::openLegacyType), this::confirmReset);
    }

    @Override
    protected void init() {
        // Runs again on resize and when coming back from a prompt.
        double scroll = this.window != null ? this.window.list().getScrollAmount() : 0;
        this.draggingName = false;
        this.window = new ConfigWindow(this.minecraft, this.width, this.height, this.window != null && this.window.isOpen());
        this.shownRepairs = ClientConfig.repairs();
        this.options.addTo(this.window.list(), false);
        this.window.list().setScrollAmount(scroll);
        // First, so it's asked before the buttons under it.
        addWidget(this.window);
        super.init();
        HudTextPlacer.setNameEdited(true);
        this.shownDefaults = defaults();
    }

    @Override
    public void removed() {
        super.removed();
        HudTextPlacer.setNameEdited(false);
    }

    @Override
    public void tick() {
        // An option may be showing a value from before it was written again.
        if (this.shownRepairs != ClientConfig.repairs()) {
            refresh();
        }
    }

    /** Fills the window's rows again. */
    private void refresh() {
        this.shownRepairs = ClientConfig.repairs();
        this.refreshNeeded = false;
        this.window.list().refill(() -> this.options.addTo(this.window.list(), false));
        placeControls();
    }

    private Defaults defaults() {
        HudLayer.Frame frame = frame();
        return new Defaults(frame.pieceBounds(), frame.airDefault());
    }

    /** Below the closed window's first spot, wherever it is now: the controls only move for the HUD. */
    @Override
    int controlsTopMargin() {
        return ConfigWindow.FIRST_BOTTOM + ConfigWindow.MARGIN;
    }

    /** With the item name. */
    @Override
    Collection<HudPosition.Bounds> editedBounds(HudLayer.Frame frame) {
        List<HudPosition.Bounds> edited = new ArrayList<>(super.editedBounds(frame));
        edited.add(nameBox());
        return edited;
    }

    @Override
    boolean canEdit() {
        return ClientConfig.read(ClientConfig.ENABLED);
    }

    @Override
    boolean covered(double mouseX, double mouseY) {
        return this.window.isMouseOver(mouseX, mouseY) || this.draggingName || nameBox().contains(mouseX, mouseY);
    }

    @Override
    boolean showsHotbar() {
        return true;
    }

    /** Where the item name's text starts with the given Item Name Height, above whatever this view shows over the hotbar. */
    private int nameTop(int offset) {
        HudLayer.Frame frame = frame();
        Map<HudPiece, HudPosition.Bounds> shown = shownBounds(frame);
        List<HudPosition.Bounds> rows = shown.entrySet().stream()
                .filter(entry -> entry.getKey() == HudPiece.AIR || entry.getKey() == HudPiece.MOUNT)
                .map(Map.Entry::getValue).toList();
        return HudTextPlacer.sampleNameTop(this.width, this.height, frame, offset, rows);
    }

    private HudPosition.Bounds nameBox() {
        int nameWidth = this.font.width(ItemNameScreen.heldName(this.minecraft));
        int left = (this.width - nameWidth) / 2;
        int top = nameTop(this.nameOffset);
        return new HudPosition.Bounds(left - NAME_MARGIN, top - NAME_MARGIN, left + nameWidth + NAME_MARGIN, top + NAME_HEIGHT + NAME_MARGIN);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Not while an option is still handling its click, which then focuses its row.
        if (this.refreshNeeded) {
            refresh();
        }
        // Checked here rather than on each click, as an option can also change after it's been set.
        Defaults defaults = defaults();
        if (!defaults.equals(this.shownDefaults)) {
            settingsChanged();
            this.shownDefaults = defaults();
        }
        boolean overWindow = this.window.isMouseOver(mouseX, mouseY);
        // What's under the window doesn't react to the mouse, but a box being dragged goes on under it.
        boolean hidden = overWindow && !isDraggingPieces();
        super.render(graphics, hidden ? -1 : mouseX, hidden ? -1 : mouseY, partialTick);
        if (canEdit()) {
            Component name = ItemNameScreen.heldName(this.minecraft);
            HudPosition.Bounds box = nameBox();
            boolean hovered = !overWindow && box.contains(mouseX, mouseY) && !isDraggingPieces();
            if (this.draggingName || hovered) {
                graphics.fill(box.left(), box.top(), box.right(), box.bottom(), this.draggingName ? ItemNameScreen.NAME_HIGHLIGHT : NAME_HOVER);
            }
            if (hovered && !this.draggingName) {
                setTooltipForNextRenderPass(Component.translatable("rpghealthbar.edit.hint.itemName"));
            }
            graphics.drawString(this.font, name, box.left() + NAME_MARGIN, box.top() + NAME_MARGIN, 0xFFFFFF);
        }
        this.window.render(graphics, mouseX, mouseY, partialTick);
    }

    /** While the window's options are being used, the arrow keys go through those. */
    @Override
    boolean arrowsNudge() {
        return !(this.window.isOpen() && getFocused() == this.window);
    }

    /** The arrow keys don't leave the window, as out there they move the HUD. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        ScreenDirection direction = switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> ScreenDirection.UP;
            case GLFW.GLFW_KEY_DOWN -> ScreenDirection.DOWN;
            case GLFW.GLFW_KEY_LEFT -> ScreenDirection.LEFT;
            case GLFW.GLFW_KEY_RIGHT -> ScreenDirection.RIGHT;
            default -> null;
        };
        if (direction == null || arrowsNudge()) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        ComponentPath next = this.window.nextFocusPath(new FocusNavigationEvent.ArrowNavigation(direction));
        if (next != null) {
            changeFocus(ComponentPath.path(this, next));
        }
        return true;
    }

    /** Unlike the plain HUD Editor, as the options are read here too. */
    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (getFocused() == this.window && !this.window.isMouseOver(mouseX, mouseY)) {
            // Back to the HUD, and so are the arrow keys.
            ComponentPath focused = getCurrentFocusPath();
            if (focused != null) {
                focused.applyFocus(false);
            }
            // Also when none of its options had the focus, as after using the scrollbar.
            setFocused(null);
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && canEdit() && getChildAt(mouseX, mouseY).isEmpty() && nameBox().contains(mouseX, mouseY)) {
            this.draggingName = true;
            this.nameGrabY = mouseY;
            this.nameGrabTop = nameTop(this.nameOffset);
            this.nameGrabOffset = this.nameOffset;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingName) {
            this.nameOffset = nearestOffset(this.nameGrabTop + (int) Math.round(mouseY - this.nameGrabY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /**
     * The Item Name Height that puts the name nearest {@code top}. The name stops above the HUD and the
     * hotbar, so many heights look the same; of those, the nearest to where the drag started.
     */
    private int nearestOffset(int top) {
        int nearest = this.nameGrabOffset;
        int least = Math.abs(nameTop(nearest) - top);
        for (int offset = ClientConfig.ITEM_NAME_OFFSET_MIN; offset <= ClientConfig.ITEM_NAME_OFFSET_MAX; offset++) {
            int distance = Math.abs(nameTop(offset) - top);
            if (distance < least || distance == least && Math.abs(offset - this.nameGrabOffset) < Math.abs(nearest - this.nameGrabOffset)) {
                least = distance;
                nearest = offset;
            }
        }
        return nearest;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingName) {
            this.draggingName = false;
            placeControls();
        }
        this.window.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Whether there's anything to save. */
    private boolean changed() {
        return piecesEdited() || this.nameOffset != ClientConfig.read(ClientConfig.ITEM_NAME_OFFSET) || this.options.changed();
    }

    /** Writes what isn't yet; the settings are written as they're changed. */
    private void store() {
        // Left alone if nothing was moved, as saving would turn positions from an older version into new ones.
        if (piecesEdited()) {
            savePieces();
        }
        if (this.nameOffset != ClientConfig.read(ClientConfig.ITEM_NAME_OFFSET)) {
            ClientConfig.set(ClientConfig.ITEM_NAME_OFFSET, this.nameOffset);
        }
    }

    @Override
    void save() {
        store();
        this.minecraft.setScreen(this.parent);
    }

    @Override
    void cancel() {
        this.options.restore();
        this.minecraft.setScreen(this.parent);
    }

    @Override
    void reset() {
        this.nameOffset = 0;
        super.reset();
    }

    @Override
    public void onClose() {
        leave(() -> this.minecraft.setScreen(this.parent));
    }

    /** Runs {@code next}, which opens another screen, after asking about unsaved changes. */
    private void leave(Runnable next) {
        if (!changed()) {
            next.run();
            return;
        }
        ConfigOptions.askToSave(this, () -> {
            store();
            next.run();
        }, () -> {
            this.options.restore();
            next.run();
        });
    }

    /** Config type set to Legacy: the screen of options. */
    private void openLegacyType() {
        ClientConfig.set(ClientConfig.CONFIG_TYPE, ConfigType.LEGACY);
        this.minecraft.setScreen(new RpgConfigScreen(this.parent));
    }

    private void confirmReset() {
        this.options.confirmReset(() -> {
            discardEdits();
            this.nameOffset = ClientConfig.ITEM_NAME_OFFSET.getDefault();
        });
    }
}
