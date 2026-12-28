package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.client.BarWidths;
import com.joshuafonseca.rpghealthbar.client.HudLayer;
import com.joshuafonseca.rpghealthbar.client.HudLayout;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import com.joshuafonseca.rpghealthbar.client.HudPositionMover;
import com.joshuafonseca.rpghealthbar.client.HudRenderer;
import com.joshuafonseca.rpghealthbar.client.HudTextPlacer;
import com.joshuafonseca.rpghealthbar.client.HudValues;
import com.joshuafonseca.rpghealthbar.client.StatusColors;
import com.joshuafonseca.rpghealthbar.client.XpBarRenderer;
import com.joshuafonseca.rpghealthbar.compat.ManaSource;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The HUD as the config screen's settings would draw it, where the player has put it, with sample
 * values: the bars or vanilla icons, a row of air bubbles, the XP bar with its level, the held item's
 * name, and a stand-in for the hotbar, all on a dim rectangle that stands for the player's screen.
 * Drawn every frame from the current settings, so it follows each click.
 */
final class ConfigPreview {
    /** The hotbar's width, which is also the default HUD's. */
    private static final int WIDTH = HudLayout.WIDTH;

    private static final ResourceLocation ARMOR_FULL = ResourceLocation.withDefaultNamespace("hud/armor_full");
    private static final ResourceLocation ARMOR_HALF = ResourceLocation.withDefaultNamespace("hud/armor_half");
    private static final ResourceLocation ARMOR_EMPTY = ResourceLocation.withDefaultNamespace("hud/armor_empty");
    private static final ResourceLocation FOOD_FULL = ResourceLocation.withDefaultNamespace("hud/food_full");
    private static final ResourceLocation FOOD_HALF = ResourceLocation.withDefaultNamespace("hud/food_half");
    private static final ResourceLocation FOOD_EMPTY = ResourceLocation.withDefaultNamespace("hud/food_empty");
    private static final ResourceLocation AIR = ResourceLocation.withDefaultNamespace("hud/air");
    private static final ResourceLocation AIR_BURSTING = ResourceLocation.withDefaultNamespace("hud/air_bursting");
    private static final ResourceLocation HOTBAR = ResourceLocation.withDefaultNamespace("hud/hotbar");
    private static final ResourceLocation HOTBAR_SELECTION = ResourceLocation.withDefaultNamespace("hud/hotbar_selection");
    /** The selected slot's frame, a pixel larger than the hotbar above and to the left of the first slot. */
    private static final int SELECTION_WIDTH = 24;
    private static final int SELECTION_HEIGHT = 23;

    /** The rectangle standing for the screen. */
    private static final int SCREEN_SHADE = 0x60000000;
    private static final int SCREEN_OUTLINE = 0x80FFFFFF;
    private static final int ICON = HudLayout.ICON_ROW_HEIGHT;
    private static final int ICON_SPACING = 8;
    private static final int LEVEL_COLOR = 0x80FF20;
    private static final int NAME_COLOR = 0xFFFFFF;

    /** Health a bit down with some absorption, and mana partly used, so the text and fills show. */
    private static final float HEALTH = 15;
    private static final float ABSORPTION = 4;
    private static final float ARMOR = 12;
    private static final float FOOD = 17;
    private static final int THIRST = 15;
    private static final int THIRST_ICONS_WIDTH = 41;
    private static final int AIR_BUBBLES = 7;
    private static final float XP_PROGRESS_FRACTION = 0.6F;
    private static final String LEVEL = "12";

    private ConfigPreview() {
    }

    /**
     * The width the config screen keeps beside its options: the default HUD's with every upright
     * bar showing. It doesn't follow the settings, so changing them never moves the options.
     */
    static int reservedWidth() {
        int last = ThirstCompat.isAvailable() ? 1 : 0;
        return HudLayer.Frame.uprightLeft(WIDTH, last) + HudLayout.MAIN_BAR_HEIGHT + 1;
    }

    /** The preview's width with nothing beside or past the hotbar, which decides whether there's room for it. */
    static int leastWidth() {
        return WIDTH + 1;
    }

    /** How much a screen of this size is shrunk to fit {@code maxWidth} by {@code maxHeight}. */
    private static float scale(int screenWidth, int screenHeight, int maxWidth, int maxHeight) {
        return Math.min((float) maxWidth / screenWidth, (float) maxHeight / screenHeight);
    }

    /** The width {@link #draw} takes with the same limits, for lining up what's under it. */
    static int width(int screenWidth, int screenHeight, int maxWidth, int maxHeight) {
        return Math.round(screenWidth * scale(screenWidth, screenHeight, maxWidth, maxHeight));
    }

    /**
     * Draws the preview centered on {@code (centerX, centerY)}: the screen, shrunk to fit
     * {@code maxWidth} by {@code maxHeight}; nothing while the mod is off.
     */
    static void draw(GuiGraphics graphics, Font font, int centerX, int centerY, int maxWidth, int maxHeight) {
        if (!ClientConfig.ENABLED.get()) {
            return;
        }
        // The real screen's size, which the positions depend on.
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int hotbarLeft = screenWidth / 2 - WIDTH / 2;
        HudLayer.Frame frame = HudLayer.Frame.preview(screenWidth, screenHeight);
        float scale = scale(screenWidth, screenHeight, maxWidth, maxHeight);
        int width = width(screenWidth, screenHeight, maxWidth, maxHeight);
        int height = Math.round(screenHeight * scale);
        int left = centerX - width / 2;
        int top = centerY - height / 2;
        graphics.fill(left, top, left + width, top + height, SCREEN_SHADE);
        graphics.renderOutline(left - 1, top - 1, width + 2, height + 2, SCREEN_OUTLINE);
        // A bar made longer than this screen is cut off at its edge, like on the real one.
        graphics.enableScissor(left, top, left + width, top + height);
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);

        // The empty hotbar with its first slot selected, so the HUD is seen where it sits around it.
        graphics.blitSprite(HOTBAR, hotbarLeft, screenHeight - HudLayout.HOTBAR_HEIGHT, HudLayout.WIDTH, HudLayout.HOTBAR_HEIGHT);
        graphics.blitSprite(HOTBAR_SELECTION, hotbarLeft - 1, screenHeight - SELECTION_HEIGHT, SELECTION_WIDTH, SELECTION_HEIGHT);

        HudValues values = new HudValues(HEALTH, 20, ABSORPTION, ARMOR, FOOD, 0, null, ManaSource.placeholders(60),
                new ThirstCompat.Thirst(THIRST, 0, 20), StatusColors.HEALTH, StatusColors.HUNGER, StatusColors.THIRST, false);
        HudRenderer.render(graphics, font, frame, values, false, frame.pieces(), false);

        if (frame.vanillaArmor()) {
            drawArmorIcons(graphics, frame.placed(HudPiece.ARMOR), ARMOR);
        }
        drawFood(graphics, frame);
        HudPosition.Bounds air = frame.placed(HudPiece.AIR);
        drawAir(graphics, air.right(), air.top());

        XpBarMode xpBar = ClientConfig.xpBar();
        if (xpBar == XpBarMode.SHOWN) {
            HudPosition.Bounds xp = frame.placed(HudPiece.XP);
            XpBarRenderer.drawXp(graphics, xp.left(), xp.top(), BarWidths.xpCells(), XP_PROGRESS_FRACTION);
        }
        if (xpBar != XpBarMode.HIDDEN) {
            drawLevel(graphics, font, frame.placed(HudPiece.XP), LEVEL);
        }
        graphics.drawCenteredString(font, Component.translatable("rpghealthbar.itemName.sample"), screenWidth / 2,
                HudTextPlacer.sampleNameTop(screenWidth, screenHeight, frame, ClientConfig.ITEM_NAME_OFFSET.get(), List.of(air)), NAME_COLOR);
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    /** A level number where the mod draws it on the XP bar at {@code xp}, outlined like vanilla's. */
    static void drawLevel(GuiGraphics graphics, Font font, HudPosition.Bounds xp, String level) {
        int x = HudPositionMover.levelX(xp, font.width(level));
        int y = xp.top() - 1;
        graphics.drawString(font, level, x + 1, y, 0, false);
        graphics.drawString(font, level, x - 1, y, 0, false);
        graphics.drawString(font, level, x, y + 1, 0, false);
        graphics.drawString(font, level, x, y - 1, 0, false);
        graphics.drawString(font, level, x, y, LEVEL_COLOR, false);
    }

    /** A partly filled XP bar at {@code xp}, with the sample level on it. */
    static void drawSampleXp(GuiGraphics graphics, Font font, HudPosition.Bounds xp) {
        XpBarRenderer.drawXp(graphics, xp.left(), xp.top(), BarWidths.xpCells(), XP_PROGRESS_FRACTION);
        drawSampleLevel(graphics, font, xp);
    }

    /** The sample level on the XP bar at {@code xp}. */
    static void drawSampleLevel(GuiGraphics graphics, Font font, HudPosition.Bounds xp) {
        drawLevel(graphics, font, xp, LEVEL);
    }

    /** Sample hunger and thirst icons where the pieces are on Default. */
    private static void drawFood(GuiGraphics graphics, HudLayer.Frame frame) {
        if (frame.vanillaHunger()) {
            drawHungerIcons(graphics, frame.placed(HudPiece.HUNGER));
        }
        if (frame.thirst() == ThirstMode.VANILLA) {
            drawThirstIcons(graphics, frame.placed(HudPiece.THIRST));
        }
    }

    /** Sample hunger icons filling {@code box}. */
    static void drawHungerIcons(GuiGraphics graphics, HudPosition.Bounds box) {
        for (int i = 0; i < 10; i++) {
            int points = i * 2 + 1;
            int x = box.right() - i * ICON_SPACING - ICON;
            // An empty container, then the food over it, as vanilla draws them.
            graphics.blitSprite(FOOD_EMPTY, x, box.top(), ICON, ICON);
            if (points <= FOOD) {
                graphics.blitSprite(points < FOOD ? FOOD_FULL : FOOD_HALF, x, box.top(), ICON, ICON);
            }
        }
    }

    /** Sample armor icons filling {@code box}, showing {@code armorPoints}. */
    static void drawArmorIcons(GuiGraphics graphics, HudPosition.Bounds box, float armorPoints) {
        for (int i = 0; i < 10; i++) {
            int points = i * 2 + 1;
            ResourceLocation sprite = points < armorPoints ? ARMOR_FULL : points == armorPoints ? ARMOR_HALF : ARMOR_EMPTY;
            graphics.blitSprite(sprite, box.left() + i * ICON_SPACING, box.top(), ICON, ICON);
        }
    }

    /** Sample thirst droplets filling {@code box}. */
    static void drawThirstIcons(GuiGraphics graphics, HudPosition.Bounds box) {
        for (int i = 0; i < 10; i++) {
            int points = i * 2 + 1;
            int x = box.right() - i * ICON_SPACING - ICON;
            // The mod's strip: the empty droplet, then fills over it, half at 16 and full at 32.
            graphics.blit(ThirstCompat.ICONS, x, box.top(), 0, 0, ICON, ICON, THIRST_ICONS_WIDTH, ICON);
            if (points <= THIRST) {
                graphics.blit(ThirstCompat.ICONS, x, box.top(), points < THIRST ? 32 : 16, 0, ICON, ICON, THIRST_ICONS_WIDTH, ICON);
            }
        }
    }

    /** Sample air bubbles in a row ending at {@code right}. */
    static void drawAir(GuiGraphics graphics, int right, int top) {
        // Right-aligned like the hunger icons, the last one bursting.
        for (int i = 0; i < AIR_BUBBLES; i++) {
            graphics.blitSprite(i == AIR_BUBBLES - 1 ? AIR_BURSTING : AIR, right - i * ICON_SPACING - ICON, top, ICON, ICON);
        }
    }
}
