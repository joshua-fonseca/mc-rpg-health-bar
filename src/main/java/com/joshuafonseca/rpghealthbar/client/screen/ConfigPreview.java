package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.client.BarWidths;
import com.joshuafonseca.rpghealthbar.client.HudLayer;
import com.joshuafonseca.rpghealthbar.client.HudLayout;
import com.joshuafonseca.rpghealthbar.client.HudPosition;
import com.joshuafonseca.rpghealthbar.client.HudPositionMover;
import com.joshuafonseca.rpghealthbar.client.HudRenderer;
import com.joshuafonseca.rpghealthbar.client.HudValues;
import com.joshuafonseca.rpghealthbar.client.StatusColors;
import com.joshuafonseca.rpghealthbar.client.XpBarOverlay;
import com.joshuafonseca.rpghealthbar.client.XpBarRenderer;
import com.joshuafonseca.rpghealthbar.compat.ManaSource;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The HUD as the config screen's settings would draw it, where the player has put it, with sample
 * values: the bars or vanilla icons, a row of air bubbles, the XP bar with its level, and a stand-in
 * for the hotbar. It shows the part of the screen all of that is in, shrunk to fit, or a miniature
 * of the whole screen once that part is too large to read anyway.
 * Drawn every frame from the current settings, so it follows each click.
 */
final class ConfigPreview {
    /** The hotbar's width, which is also the default HUD's. */
    private static final int WIDTH = HudLayout.WIDTH;

    private static final ResourceLocation ICONS = XpBarOverlay.ICONS;
    /** Where vanilla's icons are in {@link #ICONS}: u of each kind, and v of each row. */
    private static final int ARMOR_V = 9;
    private static final int ARMOR_EMPTY_U = 16;
    private static final int ARMOR_HALF_U = 25;
    private static final int ARMOR_FULL_U = 34;
    private static final int FOOD_V = 27;
    private static final int FOOD_EMPTY_U = 16;
    private static final int FOOD_FULL_U = 52;
    private static final int FOOD_HALF_U = 61;
    private static final int AIR_V = 18;
    private static final int AIR_U = 16;
    private static final int AIR_BURSTING_U = 25;
    /** Vanilla's hotbar in {@link #WIDGETS}, with the selected slot's frame in the row under it. */
    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
    private static final int SELECTION_V = 22;
    private static final int SELECTION_WIDTH = 24;
    private static final int SELECTION_HEIGHT = 22;

    /** Shrunk more than this, the preview is of the whole screen, shaded and outlined to show where its edges are. */
    private static final float MIN_CLOSE_UP_SCALE = 0.5F;
    private static final int SCREEN_SHADE = 0x40000000;
    private static final int SCREEN_OUTLINE = 0x80FFFFFF;
    private static final int ICON = HudLayout.ICON_ROW_HEIGHT;
    private static final int ICON_SPACING = 8;

    /** Health a bit down with some absorption, and mana partly used, so the text and fills show. */
    private static final float HEALTH = 15;
    private static final float ABSORPTION = 4;
    private static final float ARMOR = 12;
    private static final float FOOD = 17;
    private static final int THIRST = 15;
    private static final int THIRST_ICONS_WIDTH = 41;
    private static final int AIR_BUBBLES = 7;
    private static final float XP_PROGRESS_FRACTION = 0.6F;
    private static final int LEVEL = 12;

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

    /**
     * Draws the preview centered on {@code (centerX, centerY)}, at full size or shrunk to fit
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
        HudPosition.Bounds area = area(frame, hotbarLeft, screenHeight);
        float scale = fit(area, maxWidth, maxHeight);
        if (scale < MIN_CLOSE_UP_SCALE) {
            area = new HudPosition.Bounds(0, 0, screenWidth, screenHeight);
            scale = fit(area, maxWidth, maxHeight);
            int left = centerX - Math.round(screenWidth * scale / 2);
            int top = centerY - Math.round(screenHeight * scale / 2);
            int width = Math.round(screenWidth * scale);
            int height = Math.round(screenHeight * scale);
            graphics.fill(left, top, left + width, top + height, SCREEN_SHADE);
            graphics.renderOutline(left - 1, top - 1, width + 2, height + 2, SCREEN_OUTLINE);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        graphics.pose().scale(scale, scale, 1);
        // Whole pixels: on a half pixel, the vanilla icons pick up the texture rows beside them.
        graphics.pose().translate(-((area.left() + area.right()) / 2), -((area.top() + area.bottom()) / 2), 0);

        // The empty hotbar with its first slot selected, so the HUD is seen where it sits around it.
        graphics.blit(WIDGETS, hotbarLeft, screenHeight - HudLayout.HOTBAR_HEIGHT, 0, 0, HudLayout.WIDTH, HudLayout.HOTBAR_HEIGHT);
        // As in vanilla, the frame sits a pixel above and to the left of the first slot.
        graphics.blit(WIDGETS, hotbarLeft - 1, screenHeight - HudLayout.HOTBAR_HEIGHT - 1, 0, SELECTION_V, SELECTION_WIDTH, SELECTION_HEIGHT);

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
            drawSampleLevel(graphics, font, frame.placed(HudPiece.XP));
        }
        graphics.pose().popPose();
    }

    /** Full size, or as much smaller as {@code area} needs to fit. */
    private static float fit(HudPosition.Bounds area, int maxWidth, int maxHeight) {
        return Math.min(1.0F, Math.min((float) maxWidth / area.width(), (float) maxHeight / area.height()));
    }

    /** A partly filled XP bar at {@code xp}, with the sample level on it. */
    static void drawSampleXp(GuiGraphics graphics, Font font, HudPosition.Bounds xp) {
        XpBarRenderer.drawXp(graphics, xp.left(), xp.top(), BarWidths.xpCells(), XP_PROGRESS_FRACTION);
        drawSampleLevel(graphics, font, xp);
    }

    /** The sample level on the XP bar at {@code xp}. */
    static void drawSampleLevel(GuiGraphics graphics, Font font, HudPosition.Bounds xp) {
        XpBarOverlay.drawLevel(graphics, font, xp, LEVEL);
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
            graphics.blit(ICONS, x, box.top(), FOOD_EMPTY_U, FOOD_V, ICON, ICON);
            if (points <= FOOD) {
                graphics.blit(ICONS, x, box.top(), points < FOOD ? FOOD_FULL_U : FOOD_HALF_U, FOOD_V, ICON, ICON);
            }
        }
    }

    /** Sample armor icons filling {@code box}, showing {@code armorPoints}. */
    static void drawArmorIcons(GuiGraphics graphics, HudPosition.Bounds box, float armorPoints) {
        for (int i = 0; i < 10; i++) {
            int points = i * 2 + 1;
            int u = points < armorPoints ? ARMOR_FULL_U : points == armorPoints ? ARMOR_HALF_U : ARMOR_EMPTY_U;
            graphics.blit(ICONS, box.left() + i * ICON_SPACING, box.top(), u, ARMOR_V, ICON, ICON);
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
            graphics.blit(ICONS, right - i * ICON_SPACING - ICON, top, i == AIR_BUBBLES - 1 ? AIR_BURSTING_U : AIR_U, AIR_V, ICON, ICON);
        }
    }

    /** The box around everything in the preview: the hotbar and each piece it shows, where it's been put. */
    private static HudPosition.Bounds area(HudLayer.Frame frame, int hotbarLeft, int screenHeight) {
        HudPosition.Bounds area = new HudPosition.Bounds(hotbarLeft - 1, screenHeight - HudLayout.HOTBAR_HEIGHT - 1, hotbarLeft + WIDTH, screenHeight);
        for (Map.Entry<HudPiece, HudPosition.Bounds> entry : frame.placedBounds().entrySet()) {
            HudPiece piece = entry.getKey();
            if (piece != HudPiece.MOUNT && !(piece == HudPiece.XP && ClientConfig.xpBar() == XpBarMode.HIDDEN)) {
                area = area.union(entry.getValue());
            }
        }
        return area;
    }
}
