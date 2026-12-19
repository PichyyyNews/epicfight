package yesman.epicfight.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.main.EpicFightMod;

/**
 * Shared dark-espresso RPG container theme sliced directly from the user's
 * resource pack UI sheet so custom screens match vanilla containers seamlessly.
 */
public final class RpgGuiTheme {
    public static final ResourceLocation PANEL_TEX = EpicFightMod.identifier("textures/gui/rpg_panel.png");
    public static final ResourceLocation SLOT_TEX = EpicFightMod.identifier("textures/gui/rpg_slot.png");
    public static final ResourceLocation CLOSE_TEX = EpicFightMod.identifier("textures/gui/rpg_close.png");

    private static final int PANEL_TEX_SIZE = 32;
    private static final int PANEL_BORDER = 4;
    private static final int SLOT_TEX_SIZE = 18;
    private static final int CLOSE_TEX_SIZE = 18;

    private RpgGuiTheme() {
    }

    /**
     * Draws a crisp 9-sliced beveled RPG panel without stretching its corner borders.
     */
    public static void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
        if (w < PANEL_BORDER * 2 || h < PANEL_BORDER * 2) {
            g.blit(PANEL_TEX, x, y, w, h, 0, 0, PANEL_TEX_SIZE, PANEL_TEX_SIZE, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
            return;
        }
        int b = PANEL_BORDER;
        int innerW = w - b * 2;
        int innerH = h - b * 2;
        int srcInner = PANEL_TEX_SIZE - b * 2;

        // 4 Corners
        g.blit(PANEL_TEX, x, y, b, b, 0, 0, b, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x + w - b, y, b, b, PANEL_TEX_SIZE - b, 0, b, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x, y + h - b, b, b, 0, PANEL_TEX_SIZE - b, b, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x + w - b, y + h - b, b, b, PANEL_TEX_SIZE - b, PANEL_TEX_SIZE - b, b, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);

        // 4 Edges
        g.blit(PANEL_TEX, x + b, y, innerW, b, b, 0, srcInner, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x + b, y + h - b, innerW, b, b, PANEL_TEX_SIZE - b, srcInner, b, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x, y + b, b, innerH, 0, b, b, srcInner, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
        g.blit(PANEL_TEX, x + w - b, y + b, b, innerH, PANEL_TEX_SIZE - b, b, b, srcInner, PANEL_TEX_SIZE, PANEL_TEX_SIZE);

        // Center fill
        g.blit(PANEL_TEX, x + b, y + b, innerW, innerH, b, b, srcInner, srcInner, PANEL_TEX_SIZE, PANEL_TEX_SIZE);
    }

    /**
     * Draws a recessed RPG item slot from the sliced resource pack sheet.
     */
    public static void drawSlot(GuiGraphics g, int x, int y, int size) {
        drawSlot(g, x, y, size, size);
    }

    /**
     * Draws a crisp 9-sliced recessed RPG slot box at any width/height without stretching borders.
     */
    public static void drawSlot(GuiGraphics g, int x, int y, int w, int h) {
        int b = 2;
        if (w < b * 2 || h < b * 2) {
            g.blit(SLOT_TEX, x, y, w, h, 0, 0, SLOT_TEX_SIZE, SLOT_TEX_SIZE, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
            return;
        }
        int innerW = w - b * 2;
        int innerH = h - b * 2;
        int srcInner = SLOT_TEX_SIZE - b * 2;

        g.blit(SLOT_TEX, x, y, b, b, 0, 0, b, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x + w - b, y, b, b, SLOT_TEX_SIZE - b, 0, b, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x, y + h - b, b, b, 0, SLOT_TEX_SIZE - b, b, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x + w - b, y + h - b, b, b, SLOT_TEX_SIZE - b, SLOT_TEX_SIZE - b, b, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);

        g.blit(SLOT_TEX, x + b, y, innerW, b, b, 0, srcInner, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x + b, y + h - b, innerW, b, b, SLOT_TEX_SIZE - b, srcInner, b, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x, y + b, b, innerH, 0, b, b, srcInner, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
        g.blit(SLOT_TEX, x + w - b, y + b, b, innerH, SLOT_TEX_SIZE - b, b, b, srcInner, SLOT_TEX_SIZE, SLOT_TEX_SIZE);

        g.blit(SLOT_TEX, x + b, y + b, innerW, innerH, b, b, srcInner, srcInner, SLOT_TEX_SIZE, SLOT_TEX_SIZE);
    }

    /**
     * Draws the recessed close 'X' button icon from the sliced resource pack sheet.
     */
    public static void drawCloseIcon(GuiGraphics g, int x, int y, int size) {
        g.blit(CLOSE_TEX, x, y, size, size, 0, 0, CLOSE_TEX_SIZE, CLOSE_TEX_SIZE, CLOSE_TEX_SIZE, CLOSE_TEX_SIZE);
    }
}
