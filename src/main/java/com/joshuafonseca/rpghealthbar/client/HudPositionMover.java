package com.joshuafonseca.rpghealthbar.client;

import com.joshuafonseca.rpghealthbar.RpgHealthBar;
import com.joshuafonseca.rpghealthbar.compat.ConfluenceCompat;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.AirPosition;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import org.joml.Matrix4f;

/**
 * Places the vanilla HUD elements that belong to the movable set at the same offset as our bars,
 * replacing any shift other mods gave them so the set always stays together.
 */
public final class HudPositionMover {
    /**
     * The vanilla overlays that move, and the piece each moves with. AppleSkin draws on the food
     * icons in the food overlay's Pre and Post, so it moves with them.
     */
    private static final Map<ResourceLocation, HudPiece> MOVED_OVERLAYS = Map.ofEntries(
            Map.entry(VanillaGuiOverlay.ARMOR_LEVEL.id(), HudPiece.ARMOR),
            // Vanilla stacks air and mount health (which replaces food while riding) on the food side.
            Map.entry(VanillaGuiOverlay.FOOD_LEVEL.id(), HudPiece.HUNGER),
            Map.entry(VanillaGuiOverlay.AIR_LEVEL.id(), HudPiece.AIR),
            Map.entry(VanillaGuiOverlay.MOUNT_HEALTH.id(), HudPiece.MOUNT),
            // Confluence's own armor and hunger icons, shown with Armor or Hunger on Default, sit
            // where vanilla's would.
            Map.entry(ConfluenceCompat.ARMOR_LAYER, HudPiece.ARMOR),
            Map.entry(ConfluenceCompat.FOOD_LAYER, HudPiece.HUNGER));

    /**
     * The poses we pushed this frame that we haven't popped. Normally popped in Post, but one outlives
     * its overlay if another mod still has its own pose on top.
     * A pose another mod popped for us stays listed, unused, until the next frame.
     */
    private static final List<PoseStack.Pose> pushed = new ArrayList<>();

    /** Vanilla's rows are 9px icons plus a 1px gap. */
    public static final int ROW_HEIGHT = 10;
    /** Where this frame's air and mount health rows were drawn, for those that took no room above the bars. */
    private static final List<HudPosition.Bounds> drawnRows = new ArrayList<>();
    /** How far this frame's other air and mount health rows raised ForgeGui.rightHeight. */
    private static int stackedRowsHeight;
    /**
     * Where other mods stacked rows of their own on the food side this frame, lowest first, known by
     * ForgeGui.rightHeight growing outside the overlays we place; see {@link #clearOfOtherRows}.
     */
    private static final List<HudPosition.Bounds> otherRows = new ArrayList<>();
    /** ForgeGui.rightHeight when last looked at; what it has grown since is another mod's row. */
    private static int knownRightHeight;
    /** ForgeGui.rightHeight before an air or mount health overlay, or -1; see {@link #onDrawn}. */
    private static int rightHeightBefore = -1;
    /** Where that overlay's rows are drawn, and whether they're where rows above the bars normally stack. */
    private static HudPosition.Bounds rowsArea;
    private static boolean rowsStacked;

    /** ForgeGui.rightHeight before Thirst Was Taken 2's overlay on Default, or -1; see {@link #keepThirstRow}. */
    private static int rightHeightBeforeThirst = -1;

    private HudPositionMover() {
    }

    /**
     * The air and mount health rows drawn this frame anywhere but stacked above the bars, which the
     * held item's name also has to stay clear of.
     */
    public static List<HudPosition.Bounds> drawnRows() {
        return drawnRows;
    }

    /** How much of ForgeGui.rightHeight is air and mount health rows. */
    public static int stackedRowsHeight() {
        return stackedRowsHeight;
    }

    /**
     * Makes room for air or mount health rows drawn at {@code area}. Where the next row stacked on the
     * food side would go, or with {@code stacked}, they raise ForgeGui.rightHeight so it goes above them.
     * Rows drawn elsewhere take no room there, so other mods' rows and the held item's name don't leave
     * a gap for them.
     */
    static void countRows(GuiGraphics graphics, ForgeGui gui, HudPosition.Bounds area, boolean stacked) {
        int right = graphics.guiWidth() / 2 + HudLayout.WIDTH / 2;
        int nextTop = graphics.guiHeight() - gui.rightHeight;
        if (stacked || area.intersects(new HudPosition.Bounds(right - HudLayout.ICON_ROW_WIDTH, nextTop, right, nextTop + HudLayout.ICON_ROW_HEIGHT))) {
            int before = gui.rightHeight;
            gui.rightHeight = Math.max(before, graphics.guiHeight() - area.top() + ROW_HEIGHT);
            stackedRowsHeight += gui.rightHeight - before;
        } else {
            drawnRows.add(area);
        }
    }

    /** Called as the GUI starts drawing. */
    public static void newFrame() {
        drawnRows.clear();
        stackedRowsHeight = 0;
        forgetOtherRows();
        pushed.clear();
        rightHeightBefore = -1;
        rightHeightBeforeThirst = -1;
    }

    /** Called once our bars have set where rows stack from: anything stacked before that is beneath them. */
    static void forgetOtherRows() {
        otherRows.clear();
        knownRightHeight = rightHeight();
    }

    private static int rightHeight() {
        return Minecraft.getInstance().gui instanceof ForgeGui gui ? gui.rightHeight : 0;
    }

    /** Remembers where another mod drew, if ForgeGui.rightHeight grew since last looked at. */
    private static void noteOtherRows(GuiGraphics graphics) {
        int before = knownRightHeight;
        knownRightHeight = rightHeight();
        if (knownRightHeight > before) {
            int right = graphics.guiWidth() / 2 + HudLayout.WIDTH / 2;
            int firstTop = graphics.guiHeight() - before;
            // Rows drawn in the Pre or Post of an overlay we shifted, like the food, moved along with it.
            Matrix4f pose = graphics.pose().last().pose();
            otherRows.add(new HudPosition.Bounds(right - HudLayout.ICON_ROW_WIDTH, Math.min(firstTop, graphics.guiHeight() - knownRightHeight + ROW_HEIGHT),
                    right, firstTop + HudLayout.ICON_ROW_HEIGHT).offset(new HudPosition.Offset(Math.round(pose.m30()), Math.round(pose.m31()))));
        }
    }

    /** Whether we account for the rows an overlay draws: those we place, or draw ourselves. */
    private static boolean placesRows(ResourceLocation overlay) {
        return MOVED_OVERLAYS.containsKey(overlay) || overlay.getNamespace().equals(RpgHealthBar.MODID)
                || (overlay.equals(ThirstCompat.LAYER) && ThirstCompat.isAvailable());
    }

    /**
     * Whether the player put the air bubbles or mount health somewhere on their own, rather than
     * leaving them or moving them with the set. In the set, they've moved as far as some bar has,
     * whichever others were moved on their own.
     */
    public static boolean movedAlone(HudLayer.Frame frame, HudPiece piece) {
        HudPosition.Offset offset = piece == HudPiece.AIR ? frame.pieceOffset(piece).minus(frame.airDefault()) : frame.pieceOffset(piece);
        return !offset.equals(HudPosition.Offset.ZERO) && frame.pieceBounds().keySet().stream()
                .noneMatch(bar -> bar != HudPiece.AIR && bar != HudPiece.MOUNT && frame.pieceOffset(bar).equals(offset));
    }

    /**
     * Moves air or mount health rows still at their spot in the set above any other mod's rows drawn
     * there, as vanilla would stack them. Ones the player moved themselves stay where they were put.
     */
    private static HudPosition.Bounds clearOfOtherRows(HudLayer.Frame frame, HudPiece piece, HudPosition.Bounds area) {
        // Without a world nothing was drawn: these are left over from the last one.
        if (Minecraft.getInstance().level == null || movedAlone(frame, piece)) {
            return area;
        }
        HudPosition.Bounds clear = area;
        for (HudPosition.Bounds row : otherRows) {
            if (clear.intersects(row)) {
                int gap = ROW_HEIGHT - HudLayout.ICON_ROW_HEIGHT;
                clear = clear.offset(new HudPosition.Offset(0, row.top() - gap - clear.bottom()));
            }
        }
        return clear.top() >= 0 ? clear : area;
    }

    /**
     * Undoes shifts earlier overlays left behind, once no other mod's pose is on top of them. Registered
     * at the highest priority, also for cancelled overlays, to run before mods push for the next one.
     */
    public static void settle(RenderGuiOverlayEvent.Pre event) {
        pop(event.getGuiGraphics());
        noteOtherRows(event.getGuiGraphics());
        rightHeightBefore = -1;
        rightHeightBeforeThirst = -1;
    }

    /** Called once the GUI has drawn, to pop a pose of ours that was still under another mod's. */
    public static void endFrame(GuiGraphics graphics) {
        pop(graphics);
    }

    private static void push(GuiGraphics graphics) {
        graphics.pose().pushPose();
        pushed.add(graphics.pose().last());
    }

    /** Pops our poses off the top. Never another mod's, and not again if a mod already removed ours. */
    private static void pop(GuiGraphics graphics) {
        while (!pushed.isEmpty() && pushed.remove(graphics.pose().last())) {
            graphics.pose().popPose();
        }
    }

    /** Air and mount health, placed in {@link #onLastPre}; the rest of the moved overlays are shifted in {@link #onPre}. */
    private static boolean isRows(@Nullable HudPiece piece) {
        return piece == HudPiece.AIR || piece == HudPiece.MOUNT;
    }

    /** Registered at high priority, after replaced overlays are cancelled and before other mods draw on them. */
    public static void onPre(RenderGuiOverlayEvent.Pre event) {
        pop(event.getGuiGraphics());
        ResourceLocation id = event.getOverlay().id();
        if (id.equals(ThirstCompat.LAYER) && ThirstCompat.isAvailable() && ClientConfig.ENABLED.get()) {
            if (Minecraft.getInstance().gui instanceof ForgeGui gui) {
                moveThirstIcons(event.getGuiGraphics(), gui);
            }
            return;
        }
        HudPiece piece = MOVED_OVERLAYS.get(id);
        if (piece == null || isRows(piece) || !ClientConfig.ENABLED.get()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        HudLayer.Frame frame = HudLayer.Frame.current(graphics.guiWidth(), graphics.guiHeight());
        push(graphics);
        HudPosition.moveTo(graphics.pose(), frame.pieceOffset(piece));
    }

    /**
     * Thirst Was Taken 2's droplets (Default): from where it stacks them above hunger to the thirst
     * piece. Its overlay only runs this far on Default; otherwise it's hidden.
     */
    private static void moveThirstIcons(GuiGraphics graphics, ForgeGui gui) {
        HudLayer.Frame frame = HudLayer.Frame.current(graphics.guiWidth(), graphics.guiHeight());
        if (frame.thirst() != ThirstMode.VANILLA) {
            return;
        }
        rightHeightBeforeThirst = gui.rightHeight;
        int stackedTop = graphics.guiHeight() - rightHeightBeforeThirst;
        push(graphics);
        HudPosition.moveTo(graphics.pose(), frame.pieceOffset(HudPiece.THIRST)
                .plus(new HudPosition.Offset(0, frame.layout().thirstY() - stackedTop)));
    }

    /**
     * With a thirst row in the layout, starts the rows stacked above hunger (air bubbles, other
     * mods') above it, however far {@code rightHeight} had got before Thirst Was Taken 2's overlay.
     * Without a thirst row (thirst not shown, as while riding a living entity), or with the bars
     * hidden (creative, spectator), the rows are left where they are.
     */
    public static void keepThirstRow(GuiGraphics graphics, ForgeGui gui, int rightHeight) {
        HudLayer.Frame frame = HudLayer.Frame.current(graphics.guiWidth(), graphics.guiHeight());
        if (frame.pieceBounds().containsKey(HudPiece.THIRST) && HudLayer.isVisible(Minecraft.getInstance())) {
            gui.rightHeight = Math.max(rightHeight, HudLayer.vanillaRowsStart(graphics.guiHeight(), frame));
            // Our row, not another mod's.
            knownRightHeight = gui.rightHeight;
        }
    }

    /**
     * Moves the air bubbles' or mount health's rows from where vanilla stacks them above hunger to
     * their piece. Vanilla draws the first row lowest and any more above it.
     */
    private static void placeRows(GuiGraphics graphics, ForgeGui gui, HudLayer.Frame frame, HudPiece piece) {
        int mountRows = mountRows(Minecraft.getInstance());
        HudPosition.Bounds area;
        if (piece == HudPiece.MOUNT) {
            area = mountArea(frame, graphics.guiHeight(), Math.max(1, mountRows));
        } else {
            // Mount health is only in the way if it's drawn, which the HUD Editor's normal view doesn't.
            boolean mountDrawn = mountRows > 0 && !Boolean.FALSE.equals(HudPosition.previewMounted());
            area = airArea(frame, graphics.guiHeight(), mountDrawn ? mountArea(frame, graphics.guiHeight(), mountRows) : null);
        }
        int vanillaFirstRow = graphics.guiHeight() - gui.rightHeight;
        int firstRow = area.bottom() - HudLayout.ICON_ROW_HEIGHT;
        // The pose is already shifted by the piece's offset.
        graphics.pose().translate(0, firstRow - frame.pieceOffset(piece).y() - vanillaFirstRow, 0);
        rightHeightBefore = gui.rightHeight;
        rowsArea = area;
        // At their default spot above the bars, other mods' rows stack on top of them.
        rowsStacked = ClientConfig.AIR_POSITION.get() == AirPosition.ABOVE && frame.pieceOffset(piece).equals(HudPosition.Offset.ZERO);
    }

    /**
     * Where {@code rows} rows of mount health are drawn: from the mount piece upward, or downward with
     * Air Bubbles/Mount HP on Below, and moved back on screen if they'd reach past its edge or, until
     * the piece is moved on its own, above other mods' rows.
     */
    public static HudPosition.Bounds mountArea(HudLayer.Frame frame, int screenHeight, int rows) {
        HudPosition.Bounds first = frame.placed(HudPiece.MOUNT);
        int extra = (rows - 1) * ROW_HEIGHT;
        int top = ClientConfig.AIR_POSITION.get() == AirPosition.BELOW ? first.top() : first.top() - extra;
        int height = first.height() + extra;
        top = Math.max(0, Math.min(top, screenHeight - height));
        return clearOfOtherRows(frame, HudPiece.MOUNT, new HudPosition.Bounds(first.left(), top, first.right(), top + height));
    }

    /**
     * Where the air bubbles are drawn: at their piece, or past mount health's rows if those are in the
     * way, above them or, with Air Bubbles/Mount HP on Below, under them. Until the piece is moved on
     * its own, also above other mods' rows.
     *
     * @param mount where mount health's rows are drawn, or null if they aren't
     */
    public static HudPosition.Bounds airArea(HudLayer.Frame frame, int screenHeight, @Nullable HudPosition.Bounds mount) {
        HudPosition.Bounds air = clearOfOtherRows(frame, HudPiece.AIR, frame.placed(HudPiece.AIR));
        if (mount == null || !air.intersects(mount)) {
            return air;
        }
        int gap = ROW_HEIGHT - air.height();
        int above = mount.top() - ROW_HEIGHT;
        int below = mount.bottom() + gap;
        boolean down = ClientConfig.AIR_POSITION.get() == AirPosition.BELOW;
        // The other way if there's no room.
        int top = down ? (below + air.height() <= screenHeight ? below : above) : (above >= 0 ? above : below);
        HudPosition.Bounds area = new HudPosition.Bounds(air.left(), top, air.right(), top + air.height());
        return top < air.top() ? clearOfOtherRows(frame, HudPiece.AIR, area) : area;
    }

    /** How many rows of mount health the player's mount has; 0 without a mount whose health is shown. */
    public static int mountRows(Minecraft minecraft) {
        LivingEntity mount = minecraft.player == null ? null : mountWithHealth(minecraft.player);
        return mount == null ? 0 : vehicleRows(mount);
    }

    /** Whether the game is drawing air bubbles right now. */
    public static boolean airShown(Minecraft minecraft) {
        return HudLayer.isVisible(minecraft) && minecraft.getCameraEntity() instanceof Player player
                && (player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply());
    }

    /** Whether the game is drawing mount health right now. */
    public static boolean mountShown(Minecraft minecraft) {
        return HudLayer.isVisible(minecraft) && minecraft.getCameraEntity() instanceof Player player && mountWithHealth(player) != null;
    }

    /**
     * The mount the player rides, if vanilla shows its health in hunger's place (the food overlay
     * checks showVehicleHealth); null otherwise.
     */
    @Nullable
    public static LivingEntity mountWithHealth(Player player) {
        return player.getVehicle() instanceof LivingEntity vehicle && vehicle.showVehicleHealth() ? vehicle : null;
    }

    /** Hearts of mount health vanilla draws, up to 30 (as in ForgeGui.renderHealthMount). */
    static int vehicleHearts(LivingEntity mount) {
        return Math.min((int) (mount.getMaxHealth() + 0.5F) / 2, 30);
    }

    /** Rows of mount health vanilla draws: 10 hearts a row. */
    static int vehicleRows(LivingEntity mount) {
        return Math.max(1, (vehicleHearts(mount) + 9) / 10);
    }

    /**
     * Places the item name, the action bar, and the air and mount health rows. Registered at the lowest
     * priority, so it sees every move other mods give the text in Pre, and every row they draw or
     * reserve above the hotbar.
     */
    public static void onLastPre(RenderGuiOverlayEvent.Pre event) {
        GuiGraphics graphics = event.getGuiGraphics();
        noteOtherRows(graphics);
        ResourceLocation id = event.getOverlay().id();
        HudPiece piece = MOVED_OVERLAYS.get(id);
        boolean itemName = id.equals(VanillaGuiOverlay.ITEM_NAME.id());
        boolean text = itemName || id.equals(VanillaGuiOverlay.RECORD_OVERLAY.id());
        if (!text && !isRows(piece) || !ClientConfig.ENABLED.get()) {
            return;
        }
        // Not before the check above: other overlays are already shifted by now.
        pop(graphics);
        HudLayer.Frame frame = HudLayer.Frame.current(graphics.guiWidth(), graphics.guiHeight());
        if (!text) {
            push(graphics);
            HudPosition.moveTo(graphics.pose(), frame.pieceOffset(piece));
            if (Minecraft.getInstance().gui instanceof ForgeGui gui) {
                placeRows(graphics, gui, frame, piece);
            }
            return;
        }
        // Placed vertically from scratch: an upward move another mod gave the text is applied from
        // vanilla's spot, and replaced. Horizontal moves are kept.
        float foreignY = graphics.pose().last().pose().m31();
        int raise = Math.max(0, Math.round(-foreignY));
        int shift = itemName
                ? HudTextPlacer.itemNameShift(graphics.guiWidth(), graphics.guiHeight(), frame, raise)
                : HudTextPlacer.overlayShift(graphics.guiWidth(), graphics.guiHeight(), frame, raise);
        push(graphics);
        graphics.pose().translate(0, shift - foreignY, 0);
    }

    /** A mod cancelled the overlay after we shifted it; Forge won't send Post, so undo it here. */
    public static void onCancelled(RenderGuiOverlayEvent.Pre event) {
        if (event.isCanceled()) {
            // A mod may have drawn its own row instead.
            noteOtherRows(event.getGuiGraphics());
            pop(event.getGuiGraphics());
            rightHeightBefore = -1;
            rightHeightBeforeThirst = -1;
        }
    }

    /**
     * Registered at the highest priority, before other mods stack rows of their own in Post: counts the
     * rows the overlay drew, and undoes the shift of air and mount health.
     */
    public static void onDrawn(RenderGuiOverlayEvent.Post event) {
        GuiGraphics graphics = event.getGuiGraphics();
        if (!placesRows(event.getOverlay().id())) {
            noteOtherRows(graphics);
        }
        if (Minecraft.getInstance().gui instanceof ForgeGui gui) {
            if (rightHeightBefore >= 0) {
                boolean drawn = gui.rightHeight != rightHeightBefore;
                gui.rightHeight = rightHeightBefore;
                if (drawn) {
                    countRows(graphics, gui, rowsArea, rowsStacked);
                }
            }
            if (rightHeightBeforeThirst >= 0) {
                keepThirstRow(graphics, gui, rightHeightBeforeThirst);
            }
        }
        rightHeightBefore = -1;
        rightHeightBeforeThirst = -1;
        knownRightHeight = rightHeight();
        if (isRows(MOVED_OVERLAYS.get(event.getOverlay().id()))) {
            pop(graphics);
        }
    }

    /** Registered at the lowest priority, so mods drawing on the overlay in Post are shifted too. */
    public static void onPost(RenderGuiOverlayEvent.Post event) {
        noteOtherRows(event.getGuiGraphics());
        pop(event.getGuiGraphics());
    }
}
