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
    private static final int TEX_SIZE = 1024;
    private static final float SCALE = 0.15F;

    private static final int HUD_X = 8;
    private static final int HUD_Y = 8;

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

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(HUD_X, HUD_Y, 0.0F);
        guiGraphics.pose().scale(SCALE, SCALE, 1.0F);

        // 1. Health bar (Frame: 0,6, 1024x113 | Inner hole: x=150..975, y=35..88)
        int healthY = 0;
        guiGraphics.fill(150, healthY + 35, 975, healthY + 88, 0xFF282828);
        int healthFillW = Math.round((975 - 150) * displayedHealthRatio);
        if (healthFillW > 0) {
            drawGradientRect(guiGraphics, 150, healthY + 35, 150 + healthFillW, healthY + 88, getHeatmapColor(displayedHealthRatio));
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 0.55F);
            guiGraphics.blit(HUD_TEXTURE, 150, healthY + 35, 150, 150, healthFillW, 53, TEX_SIZE, TEX_SIZE);
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        guiGraphics.blit(HUD_TEXTURE, 0, healthY + 6, 0, 6, 1024, 113, TEX_SIZE, TEX_SIZE);

        // 2. Food bar (Frame: 0,245, 553x69 | Fill: 0,323, 550x57)
        int foodY = 128;
        guiGraphics.fill(85, foodY + 16, 535, foodY + 54, 0xFF282828);
        int foodFillW = Math.round((535 - 85) * displayedFoodRatio);
        if (foodFillW > 0) {
            guiGraphics.blit(HUD_TEXTURE, 85, foodY + 6, 85, 323, foodFillW, 57, TEX_SIZE, TEX_SIZE);
        }
        guiGraphics.blit(HUD_TEXTURE, 0, foodY, 0, 245, 553, 69, TEX_SIZE, TEX_SIZE);

        // 3. Stamina bar (Frame: 0,411, 553x72 | Fill: 0,499, 548x49)
        int staminaY = 205;
        guiGraphics.fill(85, staminaY + 18, 535, staminaY + 54, 0xFF282828);
        int staminaFillW = Math.round((535 - 85) * staminaRatio);
        if (staminaFillW > 0) {
            guiGraphics.blit(HUD_TEXTURE, 85, staminaY + 12, 85, 499, staminaFillW, 49, TEX_SIZE, TEX_SIZE);
        }
        guiGraphics.blit(HUD_TEXTURE, 0, staminaY, 0, 411, 553, 72, TEX_SIZE, TEX_SIZE);

        guiGraphics.pose().popPose();

        // 4. Crisp animated 20/20 numbers
        int shownHealth = Math.round(displayedHealthRatio * player.getMaxHealth());
        int maxHealth = Math.round(player.getMaxHealth());
        drawBarText(guiGraphics, minecraft, shownHealth + "/" + maxHealth, HUD_X + Math.round(562 * SCALE), HUD_Y + Math.round(45 * SCALE), 0.7F);

        int shownFood = Math.round(displayedFoodRatio * 20.0F);
        drawBarText(guiGraphics, minecraft, shownFood + "/20", HUD_X + Math.round(310 * SCALE), HUD_Y + Math.round(145 * SCALE), 0.55F);
    }

    private static void drawBarText(GuiGraphics guiGraphics, Minecraft minecraft, String text, int centerX, int y, float scale) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, y, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = minecraft.font.width(text);
        guiGraphics.drawString(minecraft.font, text, -textWidth / 2, 0, 0xFFFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    private static void drawGradientRect(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, int baseArgb) {
        int baseR = (baseArgb >> 16) & 0xFF;
        int baseG = (baseArgb >> 8) & 0xFF;
        int baseB = baseArgb & 0xFF;
        int topColor = (0xFF << 24)
                | (Mth.clamp(Math.round(baseR * 1.25F), 0, 255) << 16)
                | (Mth.clamp(Math.round(baseG * 1.25F), 0, 255) << 8)
                | Mth.clamp(Math.round(baseB * 1.25F), 0, 255);
        int bottomColor = (0xFF << 24)
                | (Mth.clamp(Math.round(baseR * 0.65F), 0, 255) << 16)
                | (Mth.clamp(Math.round(baseG * 0.65F), 0, 255) << 8)
                | Mth.clamp(Math.round(baseB * 0.65F), 0, 255);
        guiGraphics.fillGradient(x1, y1, x2, y2, topColor, bottomColor);
    }

    private static int getHeatmapColor(float ratio) {
        float t = Mth.clamp(ratio, 0.0F, 1.0F);
        int r, g, b;
        if (t >= 0.5F) {
            float local = (t - 0.5F) * 2.0F;
            r = Math.round(Mth.lerp(local, 230, 0));
            g = Math.round(Mth.lerp(local, 195, 185));
            b = 0;
        } else {
            float local = t * 2.0F;
            r = Math.round(Mth.lerp(local, 220, 230));
            g = Math.round(Mth.lerp(local, 30, 195));
            b = Math.round(Mth.lerp(local, 30, 0));
        }
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}
