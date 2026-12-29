package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.client.BarWidths;
import com.joshuafonseca.rpghealthbar.client.HudLayer;
import com.joshuafonseca.rpghealthbar.client.HudLayout;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import com.joshuafonseca.rpghealthbar.client.HudPositionMover;
import com.joshuafonseca.rpghealthbar.client.MountHealthLayer;
import com.joshuafonseca.rpghealthbar.client.XpBarRenderer;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudAnchor;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;

/**
 * The HUD Editor. Drag the whole HUD set, or the pieces picked by clicking one or dragging a box
 * over several, to a new position, then Save (or Esc) or Cancel. In Advanced edit mode, dragging either end of a bar resizes it (the XP bar a cell at
 * a time), and dragging the top of an upright hunger or thirst bar changes its
 * height. In a world the real HUD follows the drag; from the title screen a
 * preview is drawn instead. Mount View shows the HUD as it is while riding, to move mount health.
 */
public class HudEditScreen extends Screen {
    private static final int BUTTON_WIDTH = 70;
    /** Wider, for "Move: Multi-select". */
    private static final int MODE_BUTTON_WIDTH = 96;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int BUTTONS_WIDTH = MODE_BUTTON_WIDTH + (BUTTON_WIDTH + BUTTON_GAP) * 3;
    private static final int VIEW_BUTTON_WIDTH = 100;

    private static final int LINE_HEIGHT = 10;
    /** Title, hint and buttons; moved to whichever half of the screen the HUD isn't in. */
    private static final int CONTROLS_HEIGHT = 68;

    /** A bar's end can be grabbed this far either side of it. */
    private static final int EDGE_MARGIN = 2;
    /** The system's resize cursors by shape, each made the first time it's needed; 0 for one it doesn't have. */
    private static final Map<Integer, Long> CURSORS = new HashMap<>();
    private static final int CONTROLS_MARGIN = 8;
    /** Pieces can be grabbed this far outside their edges, so the thin bars are easy to pick up. */
    private static final int GRAB_MARGIN = 2;
    /** What's being moved, and the pieces picked in Multi-select, are lightened by this translucent white. */
    private static final int GRABBED_HIGHLIGHT = 0x30FFFFFF;
    /** What the cursor would grab is lightened more faintly. */
    private static final int HOVER_HIGHLIGHT = 0x18FFFFFF;
    /** Between the jump bar's tooltip and the mouse, or the screen's edges. */
    private static final int TOOLTIP_GAP = 12;
    /** The box dragged over pieces to pick them. */
    private static final int BOX_FILL = 0x20FFFFFF;
    private static final int BOX_OUTLINE = 0xC0FFFFFF;

    /** What dragging moves: the whole set, or the picked pieces. */
    private enum Mode {
        ALL,
        MULTI;

        Component displayName() {
            return Component.translatable("rpghealthbar.edit.mode." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Over the XP bar's place with XP Bar on Level Only. */
    private static final int NO_XP_BAR_COLOR = 0x60000000;

    private final Screen parent;
    private final List<AbstractButton> buttons = new ArrayList<>();
    private int controlsTop;
    /** Each piece's shift from its default spot; null until the screen size is known in init(). */
    @Nullable
    private HudPosition.Pieces pieces;
    /** The pieces as last moved, resized or reset by the player; null until then. */
    @Nullable
    private Edited edited;
    /** While dragging: the pieces where the drag started. */
    private HudPosition.Pieces grabbedPieces = HudPosition.Pieces.NONE;
    private Mode mode = Mode.ALL;
    private boolean dragging;
    /** Whether the HUD is shown as while riding; null until first opened, then as the player is. */
    @Nullable
    private Boolean mountView;
    /** In {@link Mode#MULTI}, the picked pieces, which dragging one of them or the arrow keys move together. */
    private final Set<HudPiece> selected = EnumSet.noneOf(HudPiece.class);
    /** Whether a box is being dragged from where the mouse was pressed, to pick the pieces it touches. */
    private boolean boxing;
    private double grabX;
    private double grabY;
    /** The bars' sizes being edited, shown on the HUD as they change. */
    @Nullable
    private Map<HudPiece, BarWidths.Size> sizes;
    /** The bar end being dragged, and the bar's width (or height) and box when it was grabbed. */
    @Nullable
    private Edge resizing;
    private int resizeStartWidth;
    private int resizeStartHeight;
    /** How far left the bar's left end had been dragged when it was grabbed. */
    private int resizeStartLeft;
    @Nullable
    private HudPosition.Bounds resizeStartBox;
    /** The resize cursor being shown, or 0 for the normal one. */
    private long shownCursor;

    /**
     * Pieces, the screen size they were placed on, where unmoved air bubbles went then, and the anchor
     * each piece was nearest, so one that's hidden by an option before saving still keeps its spot.
     */
    private record Edited(HudPosition.Pieces pieces, int width, int height, HudPosition.Offset airDefault, Map<HudPiece, HudAnchor> anchors) {
        /** The pieces, with air bubbles that weren't moved where those go now. */
        HudPosition.Pieces with(HudPosition.Offset newAirDefault) {
            return pieces.get(HudPiece.AIR).equals(airDefault) ? pieces.with(HudPiece.AIR, newAirDefault) : pieces;
        }
    }

    /** One end of a resizable bar; for an upright bar, its top, and {@code left} is false. */
    private record Edge(HudPiece piece, boolean left) {
    }

    public HudEditScreen(Screen parent) {
        super(Component.translatable("rpghealthbar.edit.title"));
        this.parent = parent;
    }

    /** Opened in Mount View, or in the normal view even while riding. */
    static HudEditScreen inView(Screen parent, boolean mountView) {
        HudEditScreen screen = new HudEditScreen(parent);
        screen.mountView = mountView;
        return screen;
    }

    @Override
    protected void init() {
        int modeX = this.width / 2 - BUTTONS_WIDTH / 2;
        int x = modeX + MODE_BUTTON_WIDTH + BUTTON_GAP;
        int step = BUTTON_WIDTH + BUTTON_GAP;
        buttons.clear();
        buttons.add(addRenderableWidget(CycleButton.builder(Mode::displayName)
                .withValues(Mode.values())
                .withInitialValue(mode)
                .withTooltip(value -> ConfigOptions.tooltip("moveMode", "all", "multi"))
                .create(modeX, 0, MODE_BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("rpghealthbar.edit.mode"), (button, value) -> {
                    mode = value;
                    selected.clear();
                })));
        buttons.add(addRenderableWidget(Button.builder(Component.translatable("rpghealthbar.edit.save"), button -> save())
                .bounds(x, 0, BUTTON_WIDTH, BUTTON_HEIGHT).build()));
        buttons.add(addRenderableWidget(Button.builder(Component.translatable("rpghealthbar.edit.reset"), button -> reset())
                .bounds(x + step, 0, BUTTON_WIDTH, BUTTON_HEIGHT).build()));
        buttons.add(addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> cancel())
                .bounds(x + step * 2, 0, BUTTON_WIDTH, BUTTON_HEIGHT).build()));

        if (mountView == null) {
            mountView = HudPositionMover.mountShown(this.minecraft);
        }
        HudPosition.setPreviewMounted(mountView);
        buttons.add(addRenderableWidget(Button.builder(viewButtonName(), button -> {
                    mountView = !mountView;
                    HudPosition.setPreviewMounted(mountView);
                    selected.clear();
                    button.setMessage(viewButtonName());
                    placeControls();
                })
                .bounds(this.width / 2 - VIEW_BUTTON_WIDTH / 2, 0, VIEW_BUTTON_WIDTH, BUTTON_HEIGHT).build()));

        if (sizes == null) {
            sizes = new EnumMap<>(BarWidths.saved());
        }
        // Also when coming back from another screen, as leaving this one takes the preview away.
        BarWidths.setPreview(sizes);
        // Also runs when the window is resized, which ends a drag: it was measured on the old size.
        dragging = false;
        boxing = false;
        resizing = null;
        // This also places the controls.
        showSavedOrEdited();
    }

    /** The view the button switches to. */
    private Component viewButtonName() {
        return Component.translatable(mountView ? "rpghealthbar.edit.view.normal" : "rpghealthbar.edit.view.mount");
    }

    /** The pieces the current view shows, where they're drawn: mount health in place of hunger and thirst in Mount View. */
    final Map<HudPiece, HudPosition.Bounds> shownBounds(HudLayer.Frame frame) {
        Map<HudPiece, HudPosition.Bounds> shown = frame.placedBounds();
        // Drawn clear of each other and of other mods' rows, which may not be right at their piece.
        shown.put(HudPiece.MOUNT, HudPositionMover.mountArea(frame, this.height, 1));
        shown.put(HudPiece.AIR, airArea(frame));
        shown.keySet().removeIf(piece -> !showsInView(piece));
        return shown;
    }

    /** Where the air bubbles are drawn: clear of the mount health the view shows, real or a sample. */
    private HudPosition.Bounds airArea(HudLayer.Frame frame) {
        int mountRows = HudPositionMover.mountShown(this.minecraft) ? HudPositionMover.mountRows(this.minecraft) : 1;
        return HudPositionMover.airArea(frame, this.height, mountView ? HudPositionMover.mountArea(frame, this.height, mountRows) : null);
    }

    /** A piece's shift to where it's drawn. */
    private HudPosition.Offset drawnOffset(HudPiece piece) {
        HudLayer.Frame frame = frame();
        HudPosition.Bounds drawn = shownBounds(frame).get(piece);
        HudPosition.Bounds box = frame.pieceBounds().get(piece);
        return new HudPosition.Offset(drawn.left() - box.left(), drawn.top() - box.top());
    }

    private boolean showsInView(HudPiece piece) {
        if (!mountView) {
            // With XP Bar on Hidden there's only its jump bar to move, while it's drawn.
            return piece != HudPiece.MOUNT && !(piece == HudPiece.XP && ClientConfig.xpBar() == XpBarMode.HIDDEN
                    && !XpBarRenderer.jumpBarShown(this.minecraft));
        }
        return piece != HudPiece.HUNGER && piece != HudPiece.HUNGER_VERTICAL && piece != HudPiece.THIRST && piece != HudPiece.THIRST_VERTICAL;
    }

    /**
     * Keeps the controls out of the way: in the half of the screen away from the HUD, or else at
     * the other edge or in the middle, whichever covers the least of the pieces.
     */
    final void placeControls() {
        HudLayer.Frame frame = frame();
        int top = controlsTopMargin();
        int bottom = this.height - CONTROLS_MARGIN - controlsHeight();
        HudPosition.Bounds box = HudPosition.union(shownBounds(frame).values());
        boolean hudInTopHalf = (box.top() + box.bottom()) / 2 < this.height / 2;
        int[] candidates = {hudInTopHalf ? bottom : top, hudInTopHalf ? top : bottom, this.height / 2 - controlsHeight() / 2};
        controlsTop = candidates[0];
        int least = coveredArea(frame, candidates[0]);
        for (int i = 1; i < candidates.length && least > 0; i++) {
            int covered = coveredArea(frame, candidates[i]);
            if (covered < least) {
                least = covered;
                controlsTop = candidates[i];
            }
        }
        // The view button, added last, goes on a row under the others.
        for (int i = 0; i < buttons.size(); i++) {
            int rowsBelow = i == buttons.size() - 1 ? 0 : 1;
            buttons.get(i).setY(controlsTop + controlsHeight() - BUTTON_HEIGHT - rowsBelow * (BUTTON_HEIGHT + BUTTON_GAP));
        }
    }

    /** What there is to drag, which the controls keep clear of. */
    Collection<HudPosition.Bounds> editedBounds(HudLayer.Frame frame) {
        return shownBounds(frame).values();
    }

    /** The room above the controls when they're at the top. */
    int controlsTopMargin() {
        return CONTROLS_MARGIN;
    }

    /** Whether the HUD can be moved. Not while the mod is off, when it isn't shown. */
    boolean canEdit() {
        return true;
    }

    /** Whether the arrow keys move the HUD, instead of going from button to button. */
    boolean arrowsNudge() {
        return true;
    }

    /** Whether something over the HUD is under the cursor, which is used instead of the HUD. */
    boolean covered(double mouseX, double mouseY) {
        return false;
    }

    /** Whether the title screen's stand-in for the HUD has a hotbar. */
    boolean showsHotbar() {
        return false;
    }

    /** With a line more in Advanced mode, on resizing the bars. */
    private static int controlsHeight() {
        return CONTROLS_HEIGHT + (BarWidths.advanced() ? LINE_HEIGHT : 0);
    }

    /** How many pixels of the pieces the title, hint and buttons would cover with their top at {@code y}. */
    private int coveredArea(HudLayer.Frame frame, int y) {
        int halfWidth = Stream.of(".multi", ".resize", ".disabled")
                .mapToInt(hint -> this.font.width(Component.translatable("rpghealthbar.edit.hint" + hint)))
                .reduce(BUTTONS_WIDTH, Math::max) / 2;
        HudPosition.Bounds controls = new HudPosition.Bounds(this.width / 2 - halfWidth, y, this.width / 2 + halfWidth, y + controlsHeight());
        int area = 0;
        for (HudPosition.Bounds box : editedBounds(frame)) {
            int w = Math.min(box.right(), controls.right()) - Math.max(box.left(), controls.left());
            int h = Math.min(box.bottom(), controls.bottom()) - Math.max(box.top(), controls.top());
            if (w > 0 && h > 0) {
                area += w * h;
            }
        }
        return area;
    }

    final HudLayer.Frame frame() {
        return HudLayer.Frame.preview(this.width, this.height);
    }

    /**
     * Shows the saved positions, or the player's changes where they'd be on this screen size once
     * saved. Always from the last change itself, so resizing the window or changing a setting back and
     * forth doesn't shift anything. Air bubbles that weren't moved go to their default spot.
     */
    private void showSavedOrEdited() {
        if (edited == null) {
            HudPosition.setPreview(null);
            showPieces(frame().pieces());
            return;
        }
        HudLayer.Frame old = HudLayer.Frame.preview(edited.width(), edited.height());
        HudPosition.Pieces placed = onScreen(edited.with(old.airDefault()), old, edited.width(), edited.height());
        showPieces(HudPosition.resized(placed, edited.width(), edited.height(), old.pieceBounds(), old.airDefault(), edited.anchors(),
                this.width, this.height));
    }

    /** The settings changed while this is open, so pieces may have come, gone or moved by default. */
    final void settingsChanged() {
        showSavedOrEdited();
    }

    /** Whether the mouse is moving, resizing or picking pieces. */
    final boolean isDraggingPieces() {
        return dragging || boxing || resizing != null;
    }

    /** Whether a piece was moved, resized or reset. */
    final boolean piecesEdited() {
        return edited != null;
    }

    /** Forgets the changes and shows the saved positions and sizes, for after those were reset. */
    final void discardEdits() {
        edited = null;
        sizes = null;
        selected.clear();
    }

    /** Moves the pieces, as the player asked. */
    private void setPieces(HudPosition.Pieces requested) {
        setPieces(requested, knownAnchors());
    }

    private void setPieces(HudPosition.Pieces requested, Map<HudPiece, HudAnchor> known) {
        showPieces(requested);
        HudLayer.Frame frame = frame();
        edited = new Edited(pieces, this.width, this.height, frame.airDefault(),
                HudPosition.anchors(pieces, this.width, this.height, frame.pieceBounds(), frame.airDefault(), known));
    }

    /** The anchor each piece had when last moved here, or else when last saved. */
    private Map<HudPiece, HudAnchor> knownAnchors() {
        return edited == null ? HudPosition.savedAnchors() : edited.anchors();
    }

    /** Shows the pieces where they'd be saved, each kept on screen. */
    private void showPieces(HudPosition.Pieces requested) {
        pieces = onScreen(requested, frame(), this.width, this.height);
        HudPosition.setPreview(pieces);
        placeControls();
    }

    /** The pieces, each kept on a screen of the given size. */
    private static HudPosition.Pieces onScreen(HudPosition.Pieces requested, HudLayer.Frame frame, int width, int height) {
        HudPosition.Pieces clamped = requested;
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : frame.pieceBounds().entrySet()) {
            clamped = clamped.with(entry.getKey(), HudPosition.clamp(requested.get(entry.getKey()), width, height, entry.getValue()));
        }
        return clamped;
    }

    /**
     * Moves every piece by the same amount, as far as keeps the ones the view shows on screen; one
     * it doesn't show stops at the screen's edge. A hidden XP bar still next to them counts as
     * shown, so its jump bar keeps its room.
     */
    private void moveAll(HudPosition.Pieces from, HudPosition.Offset delta) {
        Map<HudPiece, HudPosition.Bounds> placed = HudPosition.placed(frame().pieceBounds(), from::get);
        HudPosition.Bounds bounds = HudPosition.union(placed.entrySet().stream()
                .filter(entry -> showsInView(entry.getKey())).map(Map.Entry::getValue).toList());
        HudPosition.Bounds xp = placed.get(HudPiece.XP);
        HudPosition.Bounds reach = xp.grow(HudLayout.ROW_GAP + 1);
        if (!showsInView(HudPiece.XP) && placed.entrySet().stream()
                .anyMatch(entry -> showsInView(entry.getKey()) && entry.getValue().intersects(reach))) {
            bounds = bounds.union(xp);
        }
        setPieces(from.shiftedBy(HudPosition.clamp(delta, this.width, this.height, bounds)));
    }

    /**
     * Moves the picked pieces by the same amount from where they are in {@code from}, as far as
     * keeps all of them on screen, so they never shift against each other.
     */
    private void moveSelected(HudPosition.Pieces from, HudPosition.Offset delta) {
        Map<HudPiece, HudPosition.Bounds> placed = HudPosition.placed(frame().pieceBounds(), from::get);
        placed.keySet().retainAll(selected);
        if (placed.isEmpty()) {
            return;
        }
        HudPosition.Offset moved = HudPosition.clamp(delta, this.width, this.height, HudPosition.union(placed.values()));
        HudPosition.Pieces result = pieces;
        for (HudPiece piece : placed.keySet()) {
            result = result.with(piece, from.get(piece).plus(moved));
        }
        setPieces(result);
    }

    /** Lets go of pieces that are no longer shown: the jump bar, once off the horse, or a mana bar whose mod turned it off. */
    private void dropUnshown() {
        Map<HudPiece, HudPosition.Bounds> shown = shownBounds(frame());
        if (selected.retainAll(shown.keySet()) && selected.isEmpty()) {
            dragging = false;
        }
        if (resizing != null && !shown.containsKey(resizing.piece())) {
            resizing = null;
        }
    }

    /** Puts every piece back above the hotbar, and in Advanced mode each bar back to its preset width. */
    void reset() {
        if (BarWidths.advanced()) {
            sizes.replaceAll((piece, size) -> BarWidths.Size.PRESET);
        }
        // Also resets the pieces that aren't shown.
        setPieces(frame().defaultPieces(), HudPosition.defaultAnchors());
    }

    void save() {
        savePieces();
        close();
    }

    /** The Cancel button: leaves the old positions. */
    void cancel() {
        close();
    }

    /** Writes the positions and sizes. */
    final void savePieces() {
        // Off after another screen was opened from this one, like the unsaved changes prompt.
        BarWidths.setPreview(sizes);
        BarWidths.save(sizes);
        HudLayer.Frame frame = frame();
        HudPosition.save(pieces, this.width, this.height, frame.pieceBounds(), frame.airDefault(), knownAnchors());
        BarWidths.setPreview(null);
    }

    /** Esc saves, like on the Item Name page; only Cancel leaves the old position. */
    @Override
    public void onClose() {
        save();
    }

    private void close() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void removed() {
        HudPosition.setPreview(null);
        HudPosition.setPreviewMounted(null);
        BarWidths.setPreview(null);
        setCursor(0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // In a world, keep the HUD visible and unblurred so the real bars can be seen moving.
        if (this.minecraft.level == null) {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    /** Every button's tooltip comes through here on its way to being drawn. */
    @Override
    public void setTooltipForNextRenderPass(Tooltip tooltip, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(tooltip, Tooltips.onScreen(this, tooltip, positioner), override);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        dropUnshown();
        HudLayer.Frame frame = frame();

        graphics.drawCenteredString(this.font, this.title, this.width / 2, controlsTop, 0xFFFFFF);
        if (!canEdit()) {
            showResizeCursor(null);
            drawHint(graphics, ".disabled", 1);
            return;
        }
        HudPreview.drawIfHidden(graphics, this.minecraft, frame, showsHotbar(), mountView);
        drawSamples(graphics, frame);

        boolean covered = covered(mouseX, mouseY);
        Edge hoveredEdge = !covered && resizing == null && !dragging && !boxing && getChildAt(mouseX, mouseY).isEmpty() ? edgeAt(mouseX, mouseY) : null;
        showResizeCursor(resizing != null ? resizing : hoveredEdge);
        highlight(graphics, frame, selected, GRABBED_HIGHLIGHT);
        Set<HudPiece> all = EnumSet.allOf(HudPiece.class);
        if (resizing != null) {
            highlightUnselected(graphics, frame, resizing.piece(), GRABBED_HIGHLIGHT);
        } else if (hoveredEdge != null) {
            highlightUnselected(graphics, frame, hoveredEdge.piece(), HOVER_HIGHLIGHT);
            explainJumpBar(hoveredEdge.piece());
        } else if (mode == Mode.ALL) {
            if (dragging) {
                highlight(graphics, frame, all, GRABBED_HIGHLIGHT);
            } else if (!covered && HudPosition.union(shownBounds(frame).values()).contains(mouseX, mouseY)) {
                highlight(graphics, frame, all, HOVER_HIGHLIGHT);
            }
        } else if (boxing) {
            HudPosition.Bounds box = selectionBox(mouseX, mouseY);
            graphics.fill(box.left(), box.top(), box.right(), box.bottom(), BOX_FILL);
            graphics.renderOutline(box.left(), box.top(), box.width(), box.height(), BOX_OUTLINE);
        } else if (!dragging && !covered) {
            HudPiece hovered = pieceAt(mouseX, mouseY);
            if (hovered != null) {
                highlightUnselected(graphics, frame, hovered, HOVER_HIGHLIGHT);
                if (getChildAt(mouseX, mouseY).isEmpty()) {
                    explainJumpBar(hovered);
                }
            }
        }

        drawHint(graphics, mode == Mode.ALL ? "" : ".multi", 1);
        if (BarWidths.advanced()) {
            drawHint(graphics, ".resize", 2);
        }
    }

    /**
     * A tooltip for the jump bar, about to be moved or resized on its own, as the XP bar isn't there
     * to be seen going with it. It's above the mouse, or under it without room, to leave the bar in sight.
     */
    private void explainJumpBar(HudPiece piece) {
        if (piece == HudPiece.XP && (mountView || XpBarRenderer.jumpBarShown(this.minecraft))) {
            setTooltipForNextRenderPass(Tooltip.splitTooltip(this.minecraft, Component.translatable("rpghealthbar.edit.hint.jumpBar")),
                    (screenWidth, screenHeight, mouseX, mouseY, width, height) -> {
                        int above = mouseY - height - TOOLTIP_GAP;
                        return new Vector2i(Mth.clamp(mouseX - width / 2, TOOLTIP_GAP, Math.max(TOOLTIP_GAP, screenWidth - width - TOOLTIP_GAP)),
                                above >= TOOLTIP_GAP ? above : mouseY + TOOLTIP_GAP);
                    }, true);
        }
    }

    /** Draws a hint, centered on the given line under the title. */
    private void drawHint(GuiGraphics graphics, String name, int line) {
        graphics.drawCenteredString(this.font, Component.translatable("rpghealthbar.edit.hint" + name), this.width / 2,
                controlsTop + LINE_HEIGHT * line, 0xFFFFFF);
    }

    /** Sample icons for what the view shows but the game isn't drawing. */
    private void drawSamples(GuiGraphics graphics, HudLayer.Frame frame) {
        // Not in creative, with F1, or from the title screen.
        boolean hudShown = HudLayer.isVisible(this.minecraft);
        boolean mountShown = HudPositionMover.mountShown(this.minecraft);
        if (mountView) {
            if (!XpBarRenderer.jumpBarShown(this.minecraft)) {
                HudPosition.Bounds xp = frame.placed(HudPiece.XP);
                XpBarRenderer.drawEmptyJump(graphics, xp.left(), xp.top(), BarWidths.xpCells());
            }
            if (!mountShown) {
                HudPosition.Bounds mount = HudPositionMover.mountArea(frame, this.height, 1);
                // A full row of hearts.
                MountHealthLayer.drawHearts(graphics, mount.right(), mount.top(), 10, 20);
            }
        } else {
            // Riding, the game draws no hunger or thirst icons either.
            if (frame.vanillaHunger() && (!hudShown || mountShown)) {
                ConfigPreview.drawHungerIcons(graphics, frame.placed(HudPiece.HUNGER));
            }
            if (frame.thirst() == ThirstMode.VANILLA && !(hudShown && ThirstCompat.isShown(this.minecraft.player))) {
                ConfigPreview.drawThirstIcons(graphics, frame.placed(HudPiece.THIRST));
            }
            // From the title screen, HudPreview draws it.
            if (ClientConfig.xpBar() == XpBarMode.SHOWN && this.minecraft.level != null && !XpBarRenderer.xpBarShown(this.minecraft)
                    && !XpBarRenderer.jumpBarShown(this.minecraft)) {
                ConfigPreview.drawSampleXp(graphics, this.font, frame.placed(HudPiece.XP));
            }
            if (ClientConfig.xpBar() == XpBarMode.LEVEL_ONLY && !XpBarRenderer.jumpBarShown(this.minecraft)) {
                // A shade where the bar would be, to grab it and drag its ends by, and the level over it.
                HudPosition.Bounds xp = frame.placed(HudPiece.XP);
                graphics.fill(xp.left(), xp.top(), xp.right(), xp.bottom(), NO_XP_BAR_COLOR);
                if (XpBarRenderer.levelShown(this.minecraft)) {
                    ConfigPreview.drawLevel(graphics, this.font, xp, String.valueOf(this.minecraft.player.experienceLevel));
                } else {
                    ConfigPreview.drawSampleLevel(graphics, this.font, xp);
                }
            }
        }
        // Without armor no icons are drawn, which would leave nothing to see or aim at.
        boolean armorDrawn = hudShown && this.minecraft.player.getArmorValue() > 0;
        if (frame.vanillaArmor() && !armorDrawn) {
            ConfigPreview.drawArmorIcons(graphics, frame.placed(HudPiece.ARMOR), 0);
        }
        if (!HudPositionMover.airShown(this.minecraft)) {
            HudPosition.Bounds air = airArea(frame);
            ConfigPreview.drawAir(graphics, air.right(), air.top());
        }
    }

    /** Shows the resize cursor for the bar end, left-right or up-down, or the normal one for null. */
    private void showResizeCursor(@Nullable Edge edge) {
        boolean upright = edge != null && edge.piece().isUpright();
        showResizeCursor(edge != null && !upright, upright);
    }

    /** Shows the cursor for resizing something's width, height or both, or the normal one for neither. */
    void showResizeCursor(boolean width, boolean height) {
        long cursor = width && height ? cursor(GLFW.GLFW_RESIZE_NWSE_CURSOR) : 0;
        if (cursor == 0 && width) {
            // Also for both, on systems without a diagonal one.
            cursor = cursor(GLFW.GLFW_HRESIZE_CURSOR);
        } else if (cursor == 0 && height) {
            cursor = cursor(GLFW.GLFW_VRESIZE_CURSOR);
        }
        setCursor(cursor);
    }

    private static long cursor(int shape) {
        return CURSORS.computeIfAbsent(shape, GLFW::glfwCreateStandardCursor);
    }

    private void setCursor(long cursor) {
        if (cursor != shownCursor) {
            GLFW.glfwSetCursor(this.minecraft.getWindow().getWindow(), cursor);
            shownCursor = cursor;
        }
    }

    /** In Advanced mode, the end of a resizable bar under the cursor; the nearest, as ends can be close together. */
    @Nullable
    private Edge edgeAt(double mouseX, double mouseY) {
        if (!BarWidths.advanced()) {
            return null;
        }
        Edge nearest = null;
        double least = Double.MAX_VALUE;
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : shownBounds(frame()).entrySet()) {
            HudPiece piece = entry.getKey();
            HudPosition.Bounds box = entry.getValue();
            if (!BarWidths.resizable(piece)) {
                continue;
            }
            // How far the cursor is from the end, and how far past the bar's sides.
            boolean left = !piece.isUpright() && Math.abs(mouseX - box.left()) < Math.abs(mouseX - box.right());
            double toEnd;
            double aside;
            if (piece.isUpright()) {
                if (mouseX < box.left() || mouseX >= box.right()) {
                    continue;
                }
                toEnd = Math.abs(mouseY - box.top());
                aside = 0;
            } else {
                toEnd = Math.abs(mouseX - (left ? box.left() : box.right()));
                aside = Math.max(0, Math.max(box.top() - mouseY, mouseY - box.bottom()));
            }
            if (toEnd <= EDGE_MARGIN && aside <= EDGE_MARGIN && toEnd + aside < least) {
                least = toEnd + aside;
                nearest = new Edge(piece, left);
            }
        }
        return nearest;
    }

    /**
     * Resizes the grabbed bar to follow the cursor: the dragged end moves, the other stays put. Kept
     * between its smallest and the screen's edge; the XP bar snaps to whole cells.
     */
    private void resize(double mouseX, double mouseY) {
        HudPiece piece = resizing.piece();
        if (piece.isUpright()) {
            // Its bottom stays put.
            int height = Mth.clamp(resizeStartHeight - (int) Math.round(mouseY - grabY),
                    BarWidths.MIN_HEIGHT, Math.max(BarWidths.MIN_HEIGHT, resizeStartBox.bottom()));
            sizes.put(piece, new BarWidths.Size(height, 0));
            setPieces(pieces);
            return;
        }
        int moved = (int) Math.round(mouseX - grabX);
        int wanted = resizeStartWidth + (resizing.left() ? -moved : moved);
        int room = resizing.left() ? resizeStartBox.right() : this.width - resizeStartBox.left();
        int width;
        int stored;
        if (piece == HudPiece.XP) {
            int cells = Mth.clamp(Math.round((wanted - BarWidths.xpWidth(0)) / (float) BarWidths.XP_CELL_WIDTH),
                    BarWidths.MIN_XP_CELLS, Math.max(BarWidths.MIN_XP_CELLS, (room - BarWidths.xpWidth(0)) / BarWidths.XP_CELL_WIDTH));
            width = BarWidths.xpWidth(cells);
            stored = cells;
        } else {
            width = Mth.clamp(wanted, BarWidths.MIN_WIDTH, Math.max(BarWidths.MIN_WIDTH, room));
            stored = width;
        }
        // Dragging the left end moves the bar's start, keeping its right end where it was. That's
        // kept with the size rather than the position, so the preset width (Simple mode) is back
        // where it was.
        int left = resizing.left() ? resizeStartLeft + width - resizeStartWidth : resizeStartLeft;
        sizes.put(piece, new BarWidths.Size(stored, left));
        setPieces(pieces);
    }

    /** The box from where the mouse was pressed to where it is, at least a pixel each way. */
    private HudPosition.Bounds selectionBox(double mouseX, double mouseY) {
        return new HudPosition.Bounds(Mth.floor(Math.min(grabX, mouseX)), Mth.floor(Math.min(grabY, mouseY)),
                Mth.floor(Math.max(grabX, mouseX)) + 1, Mth.floor(Math.max(grabY, mouseY)) + 1);
    }

    /** Lightens a piece, unless it's picked and so already is. */
    private void highlightUnselected(GuiGraphics graphics, HudLayer.Frame frame, HudPiece piece, int color) {
        if (!selected.contains(piece)) {
            highlight(graphics, frame, Set.of(piece), color);
        }
    }

    /**
     * Lightens pieces exactly over their own pixels, so it doesn't get in the way of lining
     * things up.
     */
    private void highlight(GuiGraphics graphics, HudLayer.Frame frame, Set<HudPiece> only, int color) {
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : shownBounds(frame).entrySet()) {
            if (only.contains(entry.getKey())) {
                HudPosition.Bounds box = entry.getValue();
                graphics.fill(box.left(), box.top(), box.right(), box.bottom(), color);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !canEdit()) {
            return false;
        }
        dropUnshown();
        Edge edge = edgeAt(mouseX, mouseY);
        if (edge != null) {
            HudLayer.Frame frame = frame();
            resizing = edge;
            resizeStartBox = frame.placed(edge.piece());
            resizeStartWidth = resizeStartBox.width();
            resizeStartHeight = resizeStartBox.height();
            resizeStartLeft = BarWidths.left(edge.piece());
            grabX = mouseX;
            grabY = mouseY;
            return true;
        }
        if (mode == Mode.ALL) {
            if (HudPosition.union(shownBounds(frame()).values()).contains(mouseX, mouseY)) {
                dragging = true;
                grabbedPieces = pieces;
                grabX = mouseX;
                grabY = mouseY;
                return true;
            }
            return false;
        }
        grabX = mouseX;
        grabY = mouseY;
        HudPiece piece = pieceAt(mouseX, mouseY);
        if (piece == null) {
            // On its own, a click on nothing lets go of the picked pieces.
            selected.clear();
            boxing = true;
            return true;
        }
        if (!selected.contains(piece)) {
            selected.clear();
            selected.add(piece);
        }
        dragging = true;
        grabbedPieces = pieces;
        for (HudPiece picked : selected) {
            grabbedPieces = grabbedPieces.with(picked, drawnOffset(picked));
        }
        return true;
    }

    /** The piece under the cursor; one it's right on wins over one it's just next to. */
    @Nullable
    private HudPiece pieceAt(double mouseX, double mouseY) {
        HudLayer.Frame frame = frame();
        HudPiece near = null;
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : shownBounds(frame).entrySet()) {
            HudPosition.Bounds bounds = entry.getValue();
            if (bounds.contains(mouseX, mouseY)) {
                return entry.getKey();
            }
            if (near == null && bounds.grow(GRAB_MARGIN).contains(mouseX, mouseY)) {
                near = entry.getKey();
            }
        }
        return near;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        dropUnshown();
        if (resizing != null) {
            resize(mouseX, mouseY);
            return true;
        }
        if (dragging) {
            HudPosition.Offset moved = new HudPosition.Offset((int) Math.round(mouseX - grabX), (int) Math.round(mouseY - grabY));
            if (mode == Mode.ALL) {
                moveAll(grabbedPieces, moved);
            } else {
                moveSelected(grabbedPieces, moved);
            }
            return true;
        }
        if (boxing) {
            HudPosition.Bounds box = selectionBox(mouseX, mouseY);
            selected.clear();
            shownBounds(frame()).forEach((piece, bounds) -> {
                if (bounds.intersects(box)) {
                    selected.add(piece);
                }
            });
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        boxing = false;
        resizing = null;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Arrow keys nudge the set (or the picked pieces) by 1 pixel, or 10 while holding Shift. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int step = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
        int dx = switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT -> -step;
            case GLFW.GLFW_KEY_RIGHT -> step;
            default -> 0;
        };
        int dy = switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> -step;
            case GLFW.GLFW_KEY_DOWN -> step;
            default -> 0;
        };
        if ((dx != 0 || dy != 0) && canEdit() && arrowsNudge()) {
            dropUnshown();
            HudPosition.Offset nudge = new HudPosition.Offset(dx, dy);
            if (mode == Mode.ALL) {
                moveAll(pieces, nudge);
            } else {
                // A piece not moved on its own may be drawn clear of others' rows; it's nudged from there.
                HudPosition.Pieces from = pieces;
                for (HudPiece piece : selected) {
                    if (!HudPositionMover.movedAlone(frame(), piece)) {
                        from = from.with(piece, drawnOffset(piece));
                    }
                }
                moveSelected(from, nudge);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
