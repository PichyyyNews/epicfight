package yesman.epicfight.client.gui.screen;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPSetSkinTone;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.character.EyeColor;
import yesman.epicfight.world.character.FaceStyle;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class CharacterCreationScreen extends Screen {
    private static final int PANEL_W = 390;
    private static final int PANEL_H = 264;
    private static final int CELL_SIZE = 34;
    private static final int CELL_GAP = 6;

    private SkinTone selectedTone = SkinTone.NORMAL;
    private FaceStyle selectedFace = FaceStyle.SHARP_EYES;
    private EyeColor selectedEyeColor = EyeColor.BLACK;
    private final Map<SkinTone, RemotePlayer> tonePreviewEntities = new EnumMap<>(SkinTone.class);
    private RemotePlayer largePreviewEntity;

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
            this.selectedFace = PlayerCharacterData.getClientFaceStyle(mc.player.getUUID());
            this.selectedEyeColor = PlayerCharacterData.getClientEyeColor(mc.player.getUUID());
        }

        if (mc != null && mc.level != null) {
            this.tonePreviewEntities.clear();
            for (SkinTone tone : SkinTone.values()) {
                UUID previewUuid = UUID.nameUUIDFromBytes(("epicfight_preview_" + tone.getId()).getBytes());
                RemotePlayer dummy = new RemotePlayer(mc.level, new GameProfile(previewUuid, ""));
                dummy.setCustomNameVisible(false);
                PlayerCharacterData.updateClient(previewUuid, tone, this.selectedFace, this.selectedEyeColor, true, false);
                this.tonePreviewEntities.put(tone, dummy);
            }

            UUID largeUuid = UUID.nameUUIDFromBytes("epicfight_preview_large".getBytes());
            this.largePreviewEntity = new RemotePlayer(mc.level, new GameProfile(largeUuid, ""));
            this.largePreviewEntity.setCustomNameVisible(false);
            PlayerCharacterData.updateClient(largeUuid, this.selectedTone, this.selectedFace, this.selectedEyeColor, true, false);
        }

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Face selector button
        this.addRenderableWidget(Button.builder(
                Component.literal("Face: " + this.selectedFace.getDisplayName()),
                btn -> {
                    this.selectedFace = this.selectedFace.next();
                    btn.setMessage(Component.literal("Face: " + this.selectedFace.getDisplayName()));
                    this.syncPreviewAppearances();
                }
        ).bounds(left + PANEL_W - 195, top + PANEL_H - 82, 175, 20).build());

        // Eye Color selector button
        this.addRenderableWidget(Button.builder(
                Component.literal("Eye Color: " + this.selectedEyeColor.getDisplayName()),
                btn -> {
                    this.selectedEyeColor = this.selectedEyeColor.next();
                    btn.setMessage(Component.literal("Eye Color: " + this.selectedEyeColor.getDisplayName()));
                    this.syncPreviewAppearances();
                }
        ).bounds(left + PANEL_W - 195, top + PANEL_H - 58, 175, 20).build());

        // Confirm button
        this.addRenderableWidget(Button.builder(Component.literal("Confirm"), btn -> {
            if (this.minecraft != null && this.minecraft.player != null) {
                PlayerCharacterData.updateClient(this.minecraft.player.getUUID(), this.selectedTone, this.selectedFace, this.selectedEyeColor, true, true);
                EpicFightNetworkManager.sendToServer(new CPSetSkinTone(this.selectedTone.getId(), this.selectedFace.getId(), this.selectedEyeColor.getId()));
            }
            this.onClose();
        }).bounds(left + PANEL_W - 195, top + PANEL_H - 32, 175, 22).build());
    }

    private void syncPreviewAppearances() {
        for (SkinTone tone : SkinTone.values()) {
            UUID previewUuid = UUID.nameUUIDFromBytes(("epicfight_preview_" + tone.getId()).getBytes());
            PlayerCharacterData.updateClient(previewUuid, tone, this.selectedFace, this.selectedEyeColor, true, false);
        }
        if (this.largePreviewEntity != null) {
            PlayerCharacterData.updateClient(this.largePreviewEntity.getUUID(), this.selectedTone, this.selectedFace, this.selectedEyeColor, true, false);
        }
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (this.width - PANEL_W) / 2;
            int top = (this.height - PANEL_H) / 2;
            int gridX = left + 20;
            int gridY = top + 34;

            SkinTone[] tones = SkinTone.values();
            for (int i = 0; i < tones.length; i++) {
                int col = i % 2;
                int row = i / 2;
                int boxLeft = gridX + col * (CELL_SIZE + CELL_GAP);
                int boxTop = gridY + row * (CELL_SIZE + CELL_GAP);
                if (mouseX >= boxLeft && mouseX <= boxLeft + CELL_SIZE && mouseY >= boxTop && mouseY <= boxTop + CELL_SIZE) {
                    this.selectedTone = tones[i];
                    this.syncPreviewAppearances();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(guiGraphics);

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Minecraft-style Panel
        guiGraphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xCC101010);
        guiGraphics.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF8B8B8B);
        guiGraphics.drawCenteredString(this.font, "Character Customization", left + PANEL_W / 2, top + 12, 0xFFFFFFFF);

        // 2x5 Clickable 3D Display Entity Grid
        int gridX = left + 20;
        int gridY = top + 34;
        SkinTone hoveredTone = null;
        SkinTone[] tones = SkinTone.values();

        for (int i = 0; i < tones.length; i++) {
            SkinTone tone = tones[i];
            int col = i % 2;
            int row = i / 2;
            int boxLeft = gridX + col * (CELL_SIZE + CELL_GAP);
            int boxTop = gridY + row * (CELL_SIZE + CELL_GAP);
            int boxRight = boxLeft + CELL_SIZE;
            int boxBottom = boxTop + CELL_SIZE;

            boolean isHovered = mouseX >= boxLeft && mouseX <= boxRight && mouseY >= boxTop && mouseY <= boxBottom;
            if (isHovered) {
                hoveredTone = tone;
            }

            int borderColor = (tone == this.selectedTone) ? 0xFFE6C200 : (isHovered ? 0xFFFFFFFF : 0xFF4A4A4A);
            int bgColor = (tone == this.selectedTone) ? 0xFF1A1E28 : 0xFF0A0A0A;
            guiGraphics.fill(boxLeft, boxTop, boxRight, boxBottom, bgColor);
            guiGraphics.renderOutline(boxLeft, boxTop, CELL_SIZE, CELL_SIZE, borderColor);

            RemotePlayer dummy = this.tonePreviewEntities.get(tone);
            if (dummy != null) {
                PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(dummy, PlayerPatch.class);
                if (patch != null) {
                    patch.setModelYRot(180.0F, false);
                    patch.setYRotO(180.0F);
                }
                InventoryScreen.renderEntityInInventoryFollowsMouse(
                        guiGraphics, boxLeft, boxTop, boxRight, boxBottom,
                        15, 0.0625F, (boxLeft + boxRight) / 2.0F, (boxTop + boxBottom) / 2.0F, dummy
                );
            }
        }

        // Large 3D Entity Preview box on the right
        int previewLeft = left + PANEL_W - 195;
        int previewTop = top + 34;
        int previewRight = left + PANEL_W - 20;
        int previewBottom = top + PANEL_H - 90;
        guiGraphics.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF0C0E14);
        guiGraphics.renderOutline(previewLeft, previewTop, previewRight - previewLeft, previewBottom - previewTop, 0xFF555D6E);
        guiGraphics.drawCenteredString(this.font, this.selectedTone.getDisplayName(), (previewLeft + previewRight) / 2, previewTop + 8, 0xFFE6C200);

        if (this.largePreviewEntity != null) {
            float centerX = (previewLeft + previewRight) / 2.0F;
            float f = (float) Math.atan((centerX - mouseX) / 40.0F);
            float bodyRot = 180.0F + f * 25.0F;
            PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(this.largePreviewEntity, PlayerPatch.class);
            if (patch != null) {
                patch.setModelYRot(bodyRot, false);
                patch.setYRotO(bodyRot);
            }
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    guiGraphics,
                    previewLeft,
                    previewTop,
                    previewRight,
                    previewBottom,
                    50,
                    0.0625F,
                    (float) mouseX,
                    (float) mouseY,
                    this.largePreviewEntity
            );
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (hoveredTone != null) {
            guiGraphics.renderTooltip(this.font, Component.literal(hoveredTone.getDisplayName()), mouseX, mouseY);
        }
    }
}
