package yesman.epicfight.client.gui.screen;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPSetSkinTone;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class CharacterCreationScreen extends Screen {
    private SkinTone selectedTone = SkinTone.NORMAL;
    private final Map<SkinTone, RemotePlayer> previewEntities = new EnumMap<>(SkinTone.class);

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

        if (mc != null && mc.level != null) {
            this.previewEntities.clear();
            for (SkinTone tone : SkinTone.values()) {
                UUID previewUuid = UUID.nameUUIDFromBytes(("epicfight_preview_" + tone.getId()).getBytes());
                RemotePlayer dummy = new RemotePlayer(mc.level, new GameProfile(previewUuid, ""));
                dummy.setCustomNameVisible(false);
                PlayerCharacterData.updateClient(previewUuid, tone, true, false);
                this.previewEntities.put(tone, dummy);
            }
        }

        int panelW = 400;
        int panelH = 240;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        SkinTone[] tones = SkinTone.values();
        int btnX = left + 44;
        int btnY = top + 36;
        for (int i = 0; i < tones.length; i++) {
            SkinTone tone = tones[i];
            this.addRenderableWidget(Button.builder(Component.literal(tone.getDisplayName()), btn -> {
                this.selectedTone = tone;
            }).bounds(btnX, btnY + i * 26, 120, 20).build());
        }

        // Confirm button
        this.addRenderableWidget(Button.builder(Component.literal("Confirm"), btn -> {
            if (this.minecraft != null && this.minecraft.player != null) {
                PlayerCharacterData.updateClient(this.minecraft.player.getUUID(), this.selectedTone, true, true);
                EpicFightNetworkManager.sendToServer(new CPSetSkinTone(this.selectedTone.getId()));
            }
            this.onClose();
        }).bounds(left + panelW - 160, top + panelH - 32, 140, 22).build());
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
        this.renderMenuBackground(guiGraphics);

        int panelW = 400;
        int panelH = 240;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Minecraft-style Panel
        guiGraphics.fill(left, top, left + panelW, top + panelH, 0xCC101010);
        guiGraphics.renderOutline(left, top, panelW, panelH, 0xFF8B8B8B);
        guiGraphics.drawCenteredString(this.font, "Character Customization - Skin Tone", left + panelW / 2, top + 12, 0xFFFFFFFF);

        // Mini 3D Display Entity per Skin Tone
        SkinTone[] tones = SkinTone.values();
        for (int i = 0; i < tones.length; i++) {
            SkinTone tone = tones[i];
            int boxLeft = left + 16;
            int boxTop = top + 34 + i * 26;
            int boxRight = boxLeft + 24;
            int boxBottom = boxTop + 24;
            int borderColor = (tone == this.selectedTone) ? 0xFFE6C200 : 0xFF4A4A4A;
            guiGraphics.fill(boxLeft, boxTop, boxRight, boxBottom, 0xFF0A0A0A);
            guiGraphics.renderOutline(boxLeft, boxTop, 24, 24, borderColor);

            RemotePlayer dummy = this.previewEntities.get(tone);
            if (dummy != null) {
                InventoryScreen.renderEntityInInventoryFollowsMouse(
                        guiGraphics, boxLeft, boxTop, boxRight, boxBottom,
                        11, 0.0625F, (boxLeft + boxRight) / 2.0F, (boxTop + boxBottom) / 2.0F, dummy
                );
            }
        }

        // Large 3D Entity Preview box on the right
        int previewLeft = left + 185;
        int previewTop = top + 34;
        int previewRight = left + panelW - 20;
        int previewBottom = top + panelH - 42;
        guiGraphics.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF0C0E14);
        guiGraphics.renderOutline(previewLeft, previewTop, previewRight - previewLeft, previewBottom - previewTop, 0xFF555D6E);

        RemotePlayer selectedDummy = this.previewEntities.get(this.selectedTone);
        if (selectedDummy != null) {
            float centerX = (previewLeft + previewRight) / 2.0F;
            float centerY = (previewTop + previewBottom) / 2.0F;
            float f = (float) Math.atan((centerX - mouseX) / 40.0F);
            float f1 = (float) Math.atan((centerY - mouseY) / 40.0F);
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf cam = new Quaternionf().rotateX(f1 * 20.0F * ((float) Math.PI / 180.0F));
            pose.mul(cam);

            selectedDummy.yBodyRot = 180.0F + f * 35.0F;
            selectedDummy.yBodyRotO = selectedDummy.yBodyRot;
            selectedDummy.setYRot(180.0F + f * 45.0F);
            selectedDummy.yRotO = selectedDummy.getYRot();
            selectedDummy.setXRot(-f1 * 20.0F);
            selectedDummy.xRotO = selectedDummy.getXRot();
            selectedDummy.yHeadRot = selectedDummy.getYRot();
            selectedDummy.yHeadRotO = selectedDummy.yHeadRot;

            InventoryScreen.renderEntityInInventory(
                    guiGraphics,
                    centerX,
                    previewBottom - 16.0F,
                    62.0F,
                    new Vector3f(0.0F, selectedDummy.getBbHeight() / 2.0F + 0.0625F, 0.0F),
                    pose,
                    cam,
                    selectedDummy
            );
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}
