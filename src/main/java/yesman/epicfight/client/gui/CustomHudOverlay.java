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
    private static final ResourceLocation XP_BACKGROUND = ResourceLocation.withDefaultNamespace("hud/experience_bar_background");
    private static final ResourceLocation XP_PROGRESS = ResourceLocation.withDefaultNamespace("hud/experience_bar_progress");
    private static final ResourceLocation BAR_BACKGROUND = ResourceLocation.withDefaultNamespace("boss_bar/white_background");
    private static final ResourceLocation BAR_PROGRESS = ResourceLocation.withDefaultNamespace("boss_bar/white_progress");

    private static final ResourceLocation ICON_HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final ResourceLocation ICON_FOOD = ResourceLocation.withDefaultNamespace("hud/food_full");
    private static final ResourceLocation ICON_STAMINA = ResourceLocation.withDefaultNamespace("hud/air");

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

        // 1. Health bar (XP tile + Heatmap + Heart icon)
        int healthY = HUD_Y;
        int healthW = 136;
        int healthH = 9;
        drawIconBox(guiGraphics, HUD_X, healthY, 13, ICON_HEART);
        int barX = HUD_X + 16;
        int healthColor = getHeatmapColor(displayedHealthRatio);
        drawStyledBar(guiGraphics, barX, healthY + 2, healthW, healthH, displayedHealthRatio, healthColor, XP_BACKGROUND, XP_PROGRESS);
        int shownHealth = Math.round(displayedHealthRatio * player.getMaxHealth());
        int maxHealth = Math.round(player.getMaxHealth());
        drawBarText(guiGraphics, minecraft, shownHealth + "/" + maxHealth, barX + healthW / 2, healthY + 3, 0.68F);

        // 2. Food bar (Boss bar tile + Warm Brown + Food icon)
        int foodY = healthY + 16;
        int foodW = 92;
        int foodH = 7;
        drawIconBox(guiGraphics, HUD_X, foodY, 11, ICON_FOOD);
        drawStyledBar(guiGraphics, barX, foodY + 2, foodW, foodH, displayedFoodRatio, 0xFFB87000, BAR_BACKGROUND, BAR_PROGRESS);
        int shownFood = Math.round(displayedFoodRatio * 20.0F);
        drawBarText(guiGraphics, minecraft, shownFood + "/20", barX + foodW / 2, foodY + 3, 0.54F);

        // 3. Stamina bar (Boss bar tile + Cyan + Air/Stamina icon)
        int staminaY = foodY + 14;
        int staminaW = 92;
        int staminaH = 7;
        drawIconBox(guiGraphics, HUD_X, staminaY, 11, ICON_STAMINA);
        drawStyledBar(guiGraphics, barX, staminaY + 2, staminaW, staminaH, staminaRatio, 0xFF00C8F0, BAR_BACKGROUND, BAR_PROGRESS);
    }

    private static void drawIconBox(GuiGraphics guiGraphics, int x, int y, int size, ResourceLocation iconSprite) {
        guiGraphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF0E1015);
        guiGraphics.renderOutline(x, y, size, size, 0xFF555D6E);
        int iconSize = 9;
        int offset = (size - iconSize) / 2;
        guiGraphics.blitSprite(iconSprite, x + offset, y + offset, iconSize, iconSize);
    }

    private static void drawStyledBar(GuiGraphics guiGraphics, int x, int y, int width, int height, float ratio, int argb, ResourceLocation bgSprite, ResourceLocation fgSprite) {
        guiGraphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0xFF0E1015);
        guiGraphics.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xFF555D6E);

        float scaleY = (float) height / SPRITE_H;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0F);
        guiGraphics.pose().scale(1.0F, scaleY, 1.0F);

        guiGraphics.setColor(0.35F, 0.35F, 0.35F, 0.95F);
        guiGraphics.blitSprite(bgSprite, SPRITE_W, SPRITE_H, 0, 0, 0, 0, width, SPRITE_H);

        int fillW = Math.round(width * Mth.clamp(ratio, 0.0F, 1.0F));
        if (fillW > 0) {
            float r = ((argb >> 16) & 0xFF) / 255.0F;
            float g = ((argb >> 8) & 0xFF) / 255.0F;
            float b = (argb & 0xFF) / 255.0F;
            guiGraphics.setColor(r, g, b, 1.0F);
            guiGraphics.blitSprite(fgSprite, SPRITE_W, SPRITE_H, 0, 0, 0, 0, fillW, SPRITE_H);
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
