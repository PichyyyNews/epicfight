package yesman.epicfight.client.gui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import yesman.epicfight.main.EpicFightMod;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public final class CustomHudOverlay {
    private static final ResourceLocation HUD_TEXTURE = EpicFightMod.identifier("textures/gui/hud_bars.png");
    private static final int TEX_SIZE = 128;

    private static final int HUD_X = 10;
    private static final int HUD_Y = 10;

    private static float displayedHealthRatio = 1.0F;
    private static float displayedFoodRatio = 1.0F;

    private CustomHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) || event.getName().equals(VanillaGuiLayers.FOOD_LEVEL)) {
            event.setCanceled(true);
        }
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator()) {
            return;
        }

        Player player = minecraft.player;
        float targetHealthRatio = Mth.clamp(player.getHealth() / Math.max(player.getMaxHealth(), 1.0F), 0.0F, 1.0F);
        float targetFoodRatio = Mth.clamp(player.getFoodData().getFoodLevel() / 20.0F, 0.0F, 1.0F);
        float staminaRatio = 1.0F; // Placeholder full bar

        // Smooth easing animation
        float dt = Math.min(deltaTracker.getGameTimeDeltaTicks(), 2.0F);
        float easeFactor = 1.0F - (float) Math.pow(0.82, dt);
        displayedHealthRatio = Mth.lerp(easeFactor, displayedHealthRatio, targetHealthRatio);
        displayedFoodRatio = Mth.lerp(easeFactor, displayedFoodRatio, targetFoodRatio);

        // 1. Health bar (Heatmap: Green -> Yellow -> Red): 128x12
        int healthY = HUD_Y;
        int healthColor = getHeatmapColor(displayedHealthRatio);
        drawSlantedFillColor(guiGraphics, HUD_X, healthY, 128, 12, displayedHealthRatio, healthColor);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, healthY, 0, 0, 128, 12, TEX_SIZE, TEX_SIZE);

        // 2. Food bar (Brown): 69x7
        int foodY = healthY + 14;
        drawSlantedFillTexture(guiGraphics, HUD_X, foodY, 0, 41, 69, 7, displayedFoodRatio);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, foodY, 0, 31, 69, 7, TEX_SIZE, TEX_SIZE);

        // 3. Stamina bar (Blue/Cyan): 69x7
        int staminaY = foodY + 9;
        drawSlantedFillTexture(guiGraphics, HUD_X, staminaY, 0, 62, 69, 7, staminaRatio);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, staminaY, 0, 52, 69, 7, TEX_SIZE, TEX_SIZE);
    }

    private static void drawSlantedFillColor(GuiGraphics guiGraphics, int x, int y, int width, int height, float ratio, int argb) {
        int targetWidth = Math.round(width * ratio);
        if (targetWidth <= 0) {
            return;
        }
        for (int row = 1; row < height - 1; row++) {
            int maxRowWidth = Math.max(0, width - 1 - row);
            int rowWidth = Math.min(targetWidth, maxRowWidth);
            if (rowWidth > 1) {
                guiGraphics.fill(x + 1, y + row, x + rowWidth, y + row + 1, argb);
            }
        }
    }

    private static void drawSlantedFillTexture(GuiGraphics guiGraphics, int x, int y, int u, int v, int width, int height, float ratio) {
        int targetWidth = Math.round(width * ratio);
        if (targetWidth <= 0) {
            return;
        }
        for (int row = 1; row < height - 1; row++) {
            int maxRowWidth = Math.max(0, width - 1 - row);
            int rowWidth = Math.min(targetWidth, maxRowWidth);
            if (rowWidth > 1) {
                guiGraphics.blit(HUD_TEXTURE, x + 1, y + row, u + 1, v + row, rowWidth - 1, 1, TEX_SIZE, TEX_SIZE);
            }
        }
    }

    private static int getHeatmapColor(float ratio) {
        float t = Mth.clamp(ratio, 0.0F, 1.0F);
        int r, g, b;
        if (t >= 0.5F) {
            // Green (0, 185, 0) -> Yellow (230, 195, 0)
            float local = (t - 0.5F) * 2.0F;
            r = Math.round(Mth.lerp(local, 230, 0));
            g = Math.round(Mth.lerp(local, 195, 185));
            b = 0;
        } else {
            // Red (220, 30, 30) -> Yellow (230, 195, 0)
            float local = t * 2.0F;
            r = Math.round(Mth.lerp(local, 220, 230));
            g = Math.round(Mth.lerp(local, 30, 195));
            b = Math.round(Mth.lerp(local, 30, 0));
        }
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}
