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
    private static final ResourceLocation BAR_BACKGROUND = ResourceLocation.withDefaultNamespace("boss_bar/white_background");
    private static final ResourceLocation BAR_PROGRESS = ResourceLocation.withDefaultNamespace("boss_bar/white_progress");

    private static final int SPRITE_W = 182;
    private static final int SPRITE_H = 5;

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

        // 1. Health bar (Heatmap: Green -> Yellow -> Red)
        int healthY = HUD_Y;
        int healthW = 140;
        int healthH = 8;
        int healthColor = getHeatmapColor(displayedHealthRatio);
        drawMinecraftBar(guiGraphics, HUD_X, healthY, healthW, healthH, displayedHealthRatio, healthColor);
        int shownHealth = Math.round(displayedHealthRatio * player.getMaxHealth());
        int maxHealth = Math.round(player.getMaxHealth());
        drawBarText(guiGraphics, minecraft, shownHealth + "/" + maxHealth, HUD_X + healthW / 2, healthY + 1, 0.65F);

        // 2. Food bar (Warm Brown/Amber)
        int foodY = healthY + 11;
        int foodW = 95;
        int foodH = 6;
        drawMinecraftBar(guiGraphics, HUD_X, foodY, foodW, foodH, displayedFoodRatio, 0xFFB87000);
        int shownFood = Math.round(displayedFoodRatio * 20.0F);
        drawBarText(guiGraphics, minecraft, shownFood + "/20", HUD_X + foodW / 2, foodY + 1, 0.52F);

        // 3. Stamina bar (Cyan/Blue placeholder)
        int staminaY = foodY + 9;
        int staminaW = 95;
        int staminaH = 6;
        drawMinecraftBar(guiGraphics, HUD_X, staminaY, staminaW, staminaH, staminaRatio, 0xFF00C8F0);
    }

    private static void drawMinecraftBar(GuiGraphics guiGraphics, int x, int y, int width, int height, float ratio, int argb) {
        // Clean 2-layer RPG frame around the native 5px-tall Minecraft sprite
        guiGraphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0xFF0E1015);
        guiGraphics.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xFF555D6E);

        float scaleY = (float) height / SPRITE_H;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0F);
        guiGraphics.pose().scale(1.0F, scaleY, 1.0F);

        // Dark background at native 5px height (no vertical tiling)
        guiGraphics.setColor(0.25F, 0.25F, 0.25F, 0.95F);
        guiGraphics.blitSprite(BAR_BACKGROUND, SPRITE_W, SPRITE_H, 0, 0, 0, 0, width, SPRITE_H);

        // Colored progress at native 5px height
        int fillW = Math.round(width * Mth.clamp(ratio, 0.0F, 1.0F));
        if (fillW > 0) {
            float r = ((argb >> 16) & 0xFF) / 255.0F;
            float g = ((argb >> 8) & 0xFF) / 255.0F;
            float b = (argb & 0xFF) / 255.0F;
            guiGraphics.setColor(r, g, b, 1.0F);
            guiGraphics.blitSprite(BAR_PROGRESS, SPRITE_W, SPRITE_H, 0, 0, 0, 0, fillW, SPRITE_H);
        }

        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.pose().popPose();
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
            float local = (t - 0.5F) * 2.0F;
            r = Math.round(Mth.lerp(local, 230, 0));
            g = Math.round(Mth.lerp(local, 200, 200));
            b = 0;
        } else {
            float local = t * 2.0F;
            r = Math.round(Mth.lerp(local, 225, 230));
            g = Math.round(Mth.lerp(local, 35, 200));
            b = Math.round(Mth.lerp(local, 35, 0));
        }
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}
