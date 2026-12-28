package com.joshuafonseca.rpghealthbar;

import com.joshuafonseca.rpghealthbar.client.BarWidths;
import com.joshuafonseca.rpghealthbar.client.HudLayer;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import com.joshuafonseca.rpghealthbar.client.XpBarRenderer;
import com.joshuafonseca.rpghealthbar.client.HudPositionMover;
import com.joshuafonseca.rpghealthbar.client.HudTextPlacer;
import com.joshuafonseca.rpghealthbar.client.MountHealthLayer;
import com.joshuafonseca.rpghealthbar.client.screen.ConfigScreens;
import com.joshuafonseca.rpghealthbar.compat.AppleSkinCompat;
import com.joshuafonseca.rpghealthbar.compat.ConfluenceCompat;
import com.joshuafonseca.rpghealthbar.compat.ManaSource;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HalfBarMode;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.slf4j.Logger;

// Client-only mod: this entry point is never loaded on a dedicated server.
@Mod(value = RpgHealthBar.MODID, dist = Dist.CLIENT)
public class RpgHealthBar {
    public static final String MODID = "rpghealthbar";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceLocation HUD_LAYER = ResourceLocation.fromNamespaceAndPath(MODID, "hud");
    public static final ResourceLocation MOUNT_LAYER = ResourceLocation.fromNamespaceAndPath(MODID, "mount_health");

    public RpgHealthBar(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // Mods → RPG Health Bar → Config, also reachable from the pause menu's Mods button.
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> ConfigScreens.create(parent));
        modEventBus.addListener(RpgHealthBar::registerGuiLayers);
        // The HUD's layout and position are worked out once per frame, then shared by our layer and
        // the vanilla ones that move with it.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, (RenderGuiEvent.Pre event) -> {
            HudLayer.Frame.clearCurrent();
            HudPositionMover.newFrame();
        });
        // Before anything else touches a layer: undo a shift of ours the last one left behind.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, HudPositionMover::settle);
        // Highest priority: hide replaced layers before other mods' Pre listeners run, so a mod that
        // pushes the pose in Pre (and pops in Post) never pushes for a layer that won't render.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RpgHealthBar::hideVanillaLayers);
        // Lowest priority: only shift a layer if nothing else cancelled it.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HudPositionMover::onPre);
        // Highest priority: ours was pushed last, so it's popped first, before mods that pop whatever is
        // on top in Post, like Double Hotbar. What a mod draws in Post is therefore not shifted.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, HudPositionMover::onPost);
        // A reload of the config file can undo a change made just after another; see ClientConfig.
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientConfig.settle());
        NeoForge.EVENT_BUS.addListener((GameShuttingDownEvent event) -> ClientConfig.repairUndone());
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        // Directly after the hearts, so vanilla layers drawn later (armor, food, air, mount health)
        // see the leftHeight/rightHeight we reserve and stack above our bars.
        event.registerAbove(VanillaGuiLayers.PLAYER_HEALTH, HUD_LAYER, new HudLayer());
        // Where vanilla's mount health is, before the air bubbles.
        event.registerAbove(VanillaGuiLayers.VEHICLE_HEALTH, MOUNT_LAYER, new MountHealthLayer());
    }

    private static boolean ridingWithMountHealth() {
        Player player = Minecraft.getInstance().player;
        return ClientConfig.ENABLED.get() && player != null && HudPositionMover.mountWithHealth(player) != null;
    }

    /** What the HUD Editor's view leaves out: mount health in its normal view, hunger and thirst in its mount view. */
    private static boolean hiddenByEditorView(ResourceLocation name) {
        Boolean mounted = HudPosition.previewMounted();
        if (mounted == null) {
            return false;
        }
        if (!mounted) {
            return name.equals(VanillaGuiLayers.VEHICLE_HEALTH);
        }
        return name.equals(VanillaGuiLayers.FOOD_LEVEL) || name.equals(ConfluenceCompat.FOOD_LAYER) || AppleSkinCompat.isHungerOverlay(name)
                || name.equals(ThirstCompat.LAYER);
    }

    private static void hideVanillaLayers(RenderGuiLayerEvent.Pre event) {
        ResourceLocation name = event.getName();
        // Confluence's own displays replace these vanilla ones, and Confluence hides them later, at
        // normal priority. Hidden here first, even with the mod off (it doesn't change what shows),
        // so mods that shift them in Pre and back in Post, like Double Hotbar, never shift them
        // without shifting back: the leftover shift would move everything drawn after, menus included.
        if ((name.equals(VanillaGuiLayers.PLAYER_HEALTH) && ConfluenceCompat.showsOwnHealth())
                || (name.equals(VanillaGuiLayers.ARMOR_LEVEL) && ConfluenceCompat.showsOwnArmor())
                || (name.equals(VanillaGuiLayers.FOOD_LEVEL) && ConfluenceCompat.showsOwnFood())) {
            event.setCanceled(true);
            return;
        }
        if (!ClientConfig.ENABLED.get()) {
            return;
        }
        if (name.equals(VanillaGuiLayers.SELECTED_ITEM_NAME) && HudTextPlacer.isNameEdited()) {
            event.setCanceled(true);
            return;
        }
        // Thirst Was Taken 2's droplets show only on Default; the thirst row still counts for the
        // rows stacked above it.
        if (name.equals(ThirstCompat.LAYER) && ThirstCompat.isAvailable() && ClientConfig.THIRST_MODE.get() != ThirstMode.VANILLA) {
            event.setCanceled(true);
            HudPositionMover.keepThirstRow(event.getGuiGraphics(), Minecraft.getInstance().gui.rightHeight);
            return;
        }
        // Armor and hunger on Default leave whatever the game shows: the vanilla icons, or a mod's
        // display that replaces them, like Confluence's. Otherwise ours replaces both.
        boolean armorReplaced = ClientConfig.ARMOR_MODE.get() != HalfBarMode.VANILLA;
        boolean hungerReplaced = ClientConfig.HUNGER_MODE.get() != HalfBarMode.VANILLA;
        boolean mountView = Boolean.TRUE.equals(HudPosition.previewMounted());
        if ((name.equals(VanillaGuiLayers.EXPERIENCE_BAR) && (mountView || ClientConfig.xpBar() != XpBarMode.SHOWN))
                || (name.equals(VanillaGuiLayers.EXPERIENCE_LEVEL) && (mountView || ClientConfig.xpBar() == XpBarMode.HIDDEN))) {
            // XP Bar set to Level Only or Hidden, or the HUD Editor's mount view, which has the jump
            // bar in its place as on a horse; the jump bar still shows while riding.
            event.setCanceled(true);
            return;
        }
        if ((name.equals(VanillaGuiLayers.EXPERIENCE_BAR) || name.equals(VanillaGuiLayers.JUMP_METER)) && BarWidths.customXp()) {
            // Not vanilla's length: drawn here instead, at its place in the set.
            drawXpBar(event.getGuiGraphics(), name.equals(VanillaGuiLayers.JUMP_METER));
            event.setCanceled(true);
            return;
        }
        if (name.equals(VanillaGuiLayers.PLAYER_HEALTH)
                || name.equals(ConfluenceCompat.HEALTH_LAYER)
                || (name.equals(ConfluenceCompat.ARMOR_LAYER) && armorReplaced)
                // Confluence draws its hunger while riding too, where vanilla shows mount health instead.
                || (name.equals(ConfluenceCompat.FOOD_LAYER) && (hungerReplaced || ridingWithMountHealth()))
                // The mana mods' own displays, which our bars replace.
                || ManaSource.hidesAnyOwnDisplay(name)
                // Its heart previews would draw over our bars.
                || name.equals(AppleSkinCompat.HEALTH_RESTORED_LAYER)
                // Its hunger overlays only fit the vanilla icons, which aren't there while riding
                // either, and mount health may be elsewhere.
                || (AppleSkinCompat.isHungerOverlay(name) && (hungerReplaced || ridingWithMountHealth()))
                || (name.equals(VanillaGuiLayers.ARMOR_LEVEL) && armorReplaced)
                || (name.equals(VanillaGuiLayers.FOOD_LEVEL) && hungerReplaced)
                // Its rows only stack upward; ours, drawn instead, stack downward.
                || (name.equals(VanillaGuiLayers.VEHICLE_HEALTH) && MountHealthLayer.replacesVanilla())
                || hiddenByEditorView(name)) {
            event.setCanceled(true);
        }
    }

    /** The XP bar, or the jump bar while riding, with the cells set in the HUD Editor; shown when vanilla's would be. */
    private static void drawXpBar(GuiGraphics graphics, boolean jump) {
        Minecraft minecraft = Minecraft.getInstance();
        // Layer events also fire with the HUD hidden (F1), which these check for.
        if (!(jump ? XpBarRenderer.jumpBarShown(minecraft) : XpBarRenderer.xpBarShown(minecraft))) {
            return;
        }
        HudLayer.Frame frame = HudLayer.Frame.current(graphics.guiWidth(), graphics.guiHeight());
        HudPosition.Bounds xp = frame.pieceBounds().get(HudPiece.XP);
        graphics.pose().pushPose();
        HudPosition.moveTo(graphics.pose(), frame.pieceOffset(HudPiece.XP));
        if (jump) {
            XpBarRenderer.renderJump(graphics, xp.left(), xp.top(), BarWidths.xpCells(), minecraft.player.jumpableVehicle());
        } else {
            XpBarRenderer.renderXp(graphics, xp.left(), xp.top(), BarWidths.xpCells());
        }
        graphics.pose().popPose();
    }
}
