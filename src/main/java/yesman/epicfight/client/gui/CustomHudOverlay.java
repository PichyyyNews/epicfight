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
        float healthRatio = Mth.clamp(player.getHealth() / Math.max(player.getMaxHealth(), 1.0F), 0.0F, 1.0F);
        float foodRatio = Mth.clamp(player.getFoodData().getFoodLevel() / 20.0F, 0.0F, 1.0F);
        float staminaRatio = 1.0F; // Placeholder full bar

        // 1. Health bar (Green): 128x12
        int healthY = HUD_Y;
        guiGraphics.blit(HUD_TEXTURE, HUD_X, healthY, 0, 0, 128, 12, TEX_SIZE, TEX_SIZE);
        int healthFillWidth = Math.round(128 * healthRatio);
        if (healthFillWidth > 0) {
            guiGraphics.blit(HUD_TEXTURE, HUD_X, healthY, 0, 16, healthFillWidth, 12, TEX_SIZE, TEX_SIZE);
        }

        // 2. Food bar (Brown): 69x7
        int foodY = healthY + 14;
        guiGraphics.blit(HUD_TEXTURE, HUD_X, foodY, 0, 31, 69, 7, TEX_SIZE, TEX_SIZE);
        int foodFillWidth = Math.round(69 * foodRatio);
        if (foodFillWidth > 0) {
            guiGraphics.blit(HUD_TEXTURE, HUD_X, foodY, 0, 41, foodFillWidth, 7, TEX_SIZE, TEX_SIZE);
        }

        // 3. Stamina bar (Blue/Cyan): 69x7
        int staminaY = foodY + 9;
        guiGraphics.blit(HUD_TEXTURE, HUD_X, staminaY, 0, 52, 69, 7, TEX_SIZE, TEX_SIZE);
        int staminaFillWidth = Math.round(69 * staminaRatio);
        if (staminaFillWidth > 0) {
            guiGraphics.blit(HUD_TEXTURE, HUD_X, staminaY, 0, 62, staminaFillWidth, 7, TEX_SIZE, TEX_SIZE);
        }
    }
}
