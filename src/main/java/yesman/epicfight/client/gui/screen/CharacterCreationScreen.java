package yesman.epicfight.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPSetSkinTone;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class CharacterCreationScreen extends Screen {
    private SkinTone selectedTone = SkinTone.NORMAL;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && !PlayerCharacterData.isClientCustomized()) {
            mc.setScreen(new CharacterCreationScreen());
        }
    }

    public CharacterCreationScreen() {
        super(Component.literal("Character Customization"));
    }

    @Override
    protected void init() {
        super.init();
        Minecraft mc = this.minecraft;
        if (mc != null && mc.player != null) {
            this.selectedTone = PlayerCharacterData.getClientSkinTone(mc.player.getUUID());
        }

        int panelW = 360;
        int panelH = 230;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        SkinTone[] tones = SkinTone.values();
        int btnX = left + 20;
        int btnY = top + 40;
        for (int i = 0; i < tones.length; i++) {
            SkinTone tone = tones[i];
            this.addRenderableWidget(Button.builder(Component.literal(tone.getDisplayName()), btn -> {
                this.selectedTone = tone;
                if (this.minecraft != null && this.minecraft.player != null) {
                    PlayerCharacterData.updateClient(this.minecraft.player.getUUID(), tone, false, true);
                }
            }).bounds(btnX, btnY + i * 22, 130, 18).build());
        }

        // Confirm button
        this.addRenderableWidget(Button.builder(Component.literal("ตกลง (Confirm)"), btn -> {
            if (this.minecraft != null && this.minecraft.player != null) {
                PlayerCharacterData.updateClient(this.minecraft.player.getUUID(), this.selectedTone, true, true);
                EpicFightNetworkManager.sendToServer(new CPSetSkinTone(this.selectedTone.getId()));
            }
            this.onClose();
        }).bounds(left + panelW - 150, top + panelH - 32, 130, 22).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return PlayerCharacterData.isClientCustomized();
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0xCC090B10);

        int panelW = 360;
        int panelH = 230;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // RPG Panel
        guiGraphics.fill(left, top, left + panelW, top + panelH, 0xEE141822);
        guiGraphics.renderOutline(left, top, panelW, panelH, 0xFF555D6E);
        guiGraphics.drawCenteredString(this.font, "สร้างตัวละคร - เลือกสีผิว (Skin Tone)", left + panelW / 2, top + 12, 0xFFE6C200);

        // 3D Entity Preview box
        int previewLeft = left + 175;
        int previewTop = top + 36;
        int previewRight = left + panelW - 20;
        int previewBottom = top + panelH - 42;
        guiGraphics.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF0C0E14);
        guiGraphics.renderOutline(previewLeft, previewTop, previewRight - previewLeft, previewBottom - previewTop, 0xFF3A404D);

        if (this.minecraft != null && this.minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    guiGraphics,
                    previewLeft,
                    previewTop,
                    previewRight,
                    previewBottom,
                    58,
                    0.0625F,
                    mouseX,
                    mouseY,
                    this.minecraft.player
            );
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}
