package com.joshuafonseca.rpghealthbar.client;

import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Where the held item's name and the action bar message go: just above whatever of the HUD is stacked
 * over the hotbar, and otherwise where vanilla puts them, moved by the Item Name Height setting.
 * <p>
 * Vanilla's spot is above the rows stacked over the hotbar (ForgeGui.leftHeight and ForgeGui.rightHeight), and
 * never lower than a fixed height. Mods that draw above the hotbar keep the name clear of their
 * drawing that way: by reserving rows (e.g. extra hotbars), by relying on the fixed height (e.g. a
 * second hotbar), or by moving the name up themselves. Such a move is applied from vanilla's spot,
 * and the text is placed absolutely, so the two moves don't add up.
 */
public final class HudTextPlacer {
    /**
     * A piece whose bottom is closer than this above the current top leaves no room for the item
     * name (9px plus a 1px gap) below it, so it counts as stacked.
     */
    private static final int TEXT_ROOM = 10;
    /** The action bar sits this much higher than the item name, as in vanilla. */
    private static final int OVERLAY_ABOVE_NAME = 9;
    /** Vanilla's lowest positions, measured from the bottom of the screen. */
    private static final int VANILLA_NAME_MIN = 59;
    private static final int VANILLA_OVERLAY_MIN = 68;
    /** Vanilla draws the item name this much lower when the player can't be hurt (creative). */
    private static final int VANILLA_NAME_CREATIVE_DROP = 14;

    /** While the HUD Editor shows the item name itself, to be dragged. */
    private static boolean nameEdited;

    private HudTextPlacer() {
    }

    public static void setNameEdited(boolean edited) {
        nameEdited = edited;
    }

    /** Whether the game's own item name is left out, as the HUD Editor shows one in its place. */
    public static boolean isNameEdited() {
        return nameEdited;
    }

    /** How much other mods raised the item name this frame; the action bar is kept clear of the same space. */
    private static int nameRaise;

    /**
     * How far to move the item name down (positive) or up from where vanilla would draw it.
     *
     * @param raise how far other mods already moved it up
     */
    public static int itemNameShift(int screenWidth, int screenHeight, HudLayer.Frame frame, int raise) {
        nameRaise = raise;
        View view = View.current();
        return nameTop(screenWidth, screenHeight, frame, raise, ClientConfig.ITEM_NAME_OFFSET.get(), view, HudPositionMover.drawnRows())
                - view.vanillaNameTop(screenHeight);
    }

    /**
     * How far to move the action bar message from where vanilla would draw it.
     *
     * @param raise how far other mods already moved it up
     */
    public static int overlayShift(int screenWidth, int screenHeight, HudLayer.Frame frame, int raise) {
        View view = View.current();
        int vanillaTop = screenHeight - Math.max(view.rowsHeight() + OVERLAY_ABOVE_NAME, VANILLA_OVERLAY_MIN);
        return nameTop(screenWidth, screenHeight, frame, Math.max(raise, nameRaise), ClientConfig.ITEM_NAME_OFFSET.get(), view,
                HudPositionMover.drawnRows()) - OVERLAY_ABOVE_NAME - vanillaTop;
    }

    /** Vanilla's yShift: the taller of the two stacks of rows above the hotbar. */
    private static int rowsHeight() {
        return rowsHeight(0);
    }

    /** The same, without {@code rightRows} of the food side's height. */
    private static int rowsHeight(int rightRows) {
        if (!(Minecraft.getInstance().gui instanceof ForgeGui gui)) {
            return 0;
        }
        return Math.max(gui.leftHeight, gui.rightHeight - rightRows);
    }

    /**
     * What the item name's position depends on, besides the HUD's layout.
     *
     * @param barsShown  whether the bars are drawn
     * @param xpRowShown whether the XP piece's row is drawn: the XP bar or the level without it, or the
     *                   jump meter while riding
     * @param creative   whether vanilla would draw the name lower, as in creative
     * @param rowsHeight vanilla's yShift: the taller of the two stacks of rows above the hotbar
     */
    private record View(boolean barsShown, boolean xpRowShown, boolean creative, int rowsHeight) {
        static View current() {
            Minecraft minecraft = Minecraft.getInstance();
            boolean xpRowShown = XpBarRenderer.xpBarShown(minecraft) || XpBarRenderer.levelShown(minecraft)
                    || XpBarRenderer.jumpBarShown(minecraft);
            boolean creative = minecraft.gameMode != null && !minecraft.gameMode.canHurtPlayer();
            return new View(HudLayer.isVisible(minecraft), xpRowShown, creative, HudTextPlacer.rowsHeight());
        }

        /** Where vanilla draws the item name's top edge. */
        int vanillaNameTop(int screenHeight) {
            int top = screenHeight - Math.max(this.rowsHeight, VANILLA_NAME_MIN);
            return this.creative ? top + VANILLA_NAME_CREATIVE_DROP : top;
        }
    }

    /**
     * Where the item name would go with the given Item Name Height, for the setting's preview: as it
     * is now in survival, or else as for a survival player with only our rows reserved.
     */
    public static int previewNameTop(int screenWidth, int screenHeight, HudLayer.Frame frame, int offset) {
        return nameTop(screenWidth, screenHeight, frame, 0, offset, previewView(screenHeight, frame), HudPositionMover.drawnRows());
    }

    /**
     * Where the item name goes among a sample HUD, which always shows the bars, the XP bar or level,
     * and {@code rows} of air bubbles or mount health, whatever the player's state.
     *
     * @param offset the Item Name Height
     */
    public static int sampleNameTop(int screenWidth, int screenHeight, HudLayer.Frame frame, int offset,
                                    List<HudPosition.Bounds> rows) {
        int rowsHeight = HudLayer.vanillaRowsStart(screenHeight, frame);
        if (HudLayer.isVisible(Minecraft.getInstance())) {
            // Other mods' rows count, but not the player's own air bubbles and mount health.
            rowsHeight = Math.max(rowsHeight, rowsHeight(HudPositionMover.stackedRowsHeight()));
        }
        View view = new View(true, ClientConfig.xpBar() != XpBarMode.HIDDEN, false, rowsHeight);
        return nameTop(screenWidth, screenHeight, frame, 0, offset, view, rows);
    }

    /** The Item Name Height that puts the name right above the hotbar, for the preview's tips. */
    public static int previewAboveHotbarOffset(int screenHeight, HudLayer.Frame frame) {
        return previewView(screenHeight, frame).vanillaNameTop(screenHeight) + TEXT_ROOM - (screenHeight - HudLayout.HOTBAR_HEIGHT);
    }

    private static View previewView(int screenHeight, HudLayer.Frame frame) {
        return HudLayer.isVisible(Minecraft.getInstance()) ? View.current()
                : new View(true, ClientConfig.xpBar() != XpBarMode.HIDDEN, false,
                        HudLayer.vanillaRowsStart(screenHeight, frame));
    }

    /**
     * The item name's top edge: vanilla's spot moved by other mods and the Item Name Height setting,
     * or 1px above the HUD pieces stacked over the hotbar if they reach higher.
     *
     * @param raise  how far other mods moved the name up
     * @param offset the Item Name Height setting
     * @param rows   the rows of air bubbles and mount health drawn
     */
    private static int nameTop(int screenWidth, int screenHeight, HudLayer.Frame frame, int raise, int offset, View view,
                               List<HudPosition.Bounds> rows) {
        int hotbarLeft = screenWidth / 2 - HudLayout.WIDTH / 2;
        int hotbarRight = hotbarLeft + HudLayout.WIDTH;
        boolean barsShown = view.barsShown();
        boolean xpRowShown = view.xpRowShown();
        int vanillaTop = view.vanillaNameTop(screenHeight) - raise - offset;
        // Measured as the bottom of the space the name needs; never inside the hotbar.
        int top = Math.min(vanillaTop + TEXT_ROOM, screenHeight - HudLayout.HOTBAR_HEIGHT);
        boolean stacked = false;
        boolean grew = true;
        List<HudPosition.Bounds> boxes = new ArrayList<>();
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : frame.placedBounds().entrySet()) {
            // Air and mount health only take room where their rows are drawn, below.
            boolean inRows = entry.getKey() == HudPiece.AIR || entry.getKey() == HudPiece.MOUNT;
            if (!inRows && (entry.getKey() == HudPiece.XP ? xpRowShown : barsShown)) {
                boxes.add(entry.getValue());
            }
        }
        if (barsShown) {
            boxes.addAll(rows);
        }
        while (grew) {
            grew = false;
            for (HudPosition.Bounds box : boxes) {
                boolean overHotbar = box.right() > hotbarLeft && box.left() < hotbarRight;
                if (overHotbar && box.top() < top && box.bottom() > top - TEXT_ROOM) {
                    top = box.top();
                    stacked = true;
                    grew = true;
                }
            }
        }
        if (stacked && barsShown) {
            // Rows vanilla and other mods stacked above the bars (air bubbles, mount health, ...).
            top -= Math.max(0, view.rowsHeight() - HudLayer.vanillaRowsStart(screenHeight, frame));
        }
        return top - TEXT_ROOM;
    }
}
