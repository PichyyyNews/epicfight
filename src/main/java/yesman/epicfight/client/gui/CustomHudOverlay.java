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

        // 1. Health bar (Heatmap: Green -> Yellow -> Red with vertical gradient): 128x12
        int healthY = HUD_Y;
        int healthColor = getHeatmapColor(displayedHealthRatio);
        drawSlantedGradientFill(guiGraphics, HUD_X, healthY, 9, 128, 12, 1.0F, 0xFF282828);
        drawSlantedGradientFill(guiGraphics, HUD_X, healthY, 9, 128, 12, displayedHealthRatio, healthColor);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, healthY, 0, 0, 128, 12, TEX_SIZE, TEX_SIZE);
        int shownHealth = Math.round(displayedHealthRatio * player.getMaxHealth());
        int maxHealth = Math.round(player.getMaxHealth());
        drawBarText(guiGraphics, minecraft, shownHealth + "/" + maxHealth, HUD_X + 68, healthY + 3, 0.7F);

        // 2. Food bar (Warm Brown/Amber with vertical gradient): 69x7
        int foodY = healthY + 14;
        drawSlantedGradientFill(guiGraphics, HUD_X, foodY, 3, 69, 7, 1.0F, 0xFF282828);
        drawSlantedGradientFill(guiGraphics, HUD_X, foodY, 3, 69, 7, displayedFoodRatio, 0xFF9E6200);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, foodY, 0, 31, 69, 7, TEX_SIZE, TEX_SIZE);
        int shownFood = Math.round(displayedFoodRatio * 20.0F);
        drawBarText(guiGraphics, minecraft, shownFood + "/20", HUD_X + 35, foodY + 1, 0.55F);

        // 3. Stamina bar (Cyan/Blue with vertical gradient): 69x7
        int staminaY = foodY + 9;
        drawSlantedGradientFill(guiGraphics, HUD_X, staminaY, 3, 69, 7, 1.0F, 0xFF282828);
        drawSlantedGradientFill(guiGraphics, HUD_X, staminaY, 3, 69, 7, staminaRatio, 0xFF00C8F0);
        guiGraphics.blit(HUD_TEXTURE, HUD_X, staminaY, 0, 52, 69, 7, TEX_SIZE, TEX_SIZE);
    }

    private static void drawSlantedGradientFill(GuiGraphics guiGraphics, int x, int y, int leftInset, int width, int height, float ratio, int baseArgb) {
        int fillableWidth = Math.max(0, width - leftInset);
        int targetEnd = leftInset + Math.round(fillableWidth * ratio);
        if (targetEnd <= leftInset) {
            return;
        }

        int baseR = (baseArgb >> 16) & 0xFF;
        int baseG = (baseArgb >> 8) & 0xFF;
        int baseB = baseArgb & 0xFF;

        int innerRows = Math.max(1, height - 2);
        for (int row = 1; row < height - 1; row++) {
            float v = (float) (row - 1) / Math.max(1, innerRows - 1);
            // Top is brighter (+25%), bottom is richer (-25%)
            float shade = Mth.lerp(v, 1.25F, 0.72F);
            int r = Mth.clamp(Math.round(baseR * shade), 0, 255);
            int g = Mth.clamp(Math.round(baseG * shade), 0, 255);
            int b = Mth.clamp(Math.round(baseB * shade), 0, 255);
            int rowColor = (0xFF << 24) | (r << 16) | (g << 8) | b;

            int maxRowWidth = Math.min(width - 1, Math.max(0, width - row + 3));
            int rowEnd = Math.min(targetEnd, maxRowWidth);
            if (rowEnd > leftInset) {
                guiGraphics.fill(x + leftInset, y + row, x + rowEnd, y + row + 1, rowColor);
            }
        }
    }

    private static void drawBarText(GuiGraphics guiGraphics, Minecraft minecraft, String text, int centerX, int y, float scale) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, y, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = minecraft.font.width(text);
        guiGraphics.drawString(minecraft.font, text, -textWidth / 2, 0, 0xFFFFFFFF, true);
        guiGraphics.pose().popPose();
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
