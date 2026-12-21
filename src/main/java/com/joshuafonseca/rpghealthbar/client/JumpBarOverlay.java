package com.joshuafonseca.rpghealthbar.client;

import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.HudPiece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Vanilla's jump bar, drawn like vanilla's but at the XP piece's position and length. Always replaces
 * the vanilla overlay: a mod that starts a shift as vanilla draws the bar, to undo in a later overlay,
 * would lose it when our own shift around the bar is popped.
 */
public class JumpBarOverlay implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = gui.getMinecraft();
        // Vanilla's conditions, and hidden with F1. Off, vanilla's own jump bar is drawn instead.
        if (!ClientConfig.ENABLED.get() || !XpBarRenderer.jumpBarShown(minecraft) || minecraft.options.hideGui) {
            return;
        }
        gui.setupOverlayRenderState(true, false);
        HudLayer.Frame frame = HudLayer.Frame.current(screenWidth, screenHeight);
        HudPosition.Bounds xp = frame.pieceBounds().get(HudPiece.XP);
        graphics.pose().pushPose();
        HudPosition.moveTo(graphics.pose(), frame.pieceOffset(HudPiece.XP));
        XpBarRenderer.renderJump(graphics, xp.left(), xp.top(), BarWidths.xpCells(), minecraft.player.jumpableVehicle());
        graphics.pose().popPose();
    }
}
