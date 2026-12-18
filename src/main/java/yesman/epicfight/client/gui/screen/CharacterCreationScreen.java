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
import yesman.epicfight.world.character.FacialHairStyle;
import yesman.epicfight.world.character.HairColor;
import yesman.epicfight.world.character.HairStyle;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class CharacterCreationScreen extends Screen {
    private static final int PANEL_W = 420;
    private static final int PANEL_H = 262;
    private static final int CELL_SIZE = 28;
    private static final int CELL_GAP = 5;
    private static final int SWATCH_W = 18;
    private static final int SWATCH_H = 14;
    private static final int SWATCH_GAP = 3;

    private SkinTone selectedTone = SkinTone.NORMAL;
    private FaceStyle selectedFace = FaceStyle.FACE_01;
    private HairStyle selectedHair = HairStyle.MORNING;
    private HairColor selectedHairColor = HairColor.NATURAL;
    private FacialHairStyle selectedFacialHair = FacialHairStyle.NONE;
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
            this.selectedHair = PlayerCharacterData.getClientHairStyle(mc.player.getUUID());
            this.selectedHairColor = PlayerCharacterData.getClientHairColor(mc.player.getUUID());
            this.selectedFacialHair = PlayerCharacterData.getClientFacialHairStyle(mc.player.getUUID());
        }

        if (mc != null && mc.level != null) {
            this.tonePreviewEntities.clear();
            for (SkinTone tone : SkinTone.values()) {
                UUID previewUuid = UUID.nameUUIDFromBytes(("epicfight_preview_" + tone.getId()).getBytes());
                RemotePlayer dummy = new RemotePlayer(mc.level, new GameProfile(previewUuid, ""));
                dummy.setCustomNameVisible(false);
                PlayerCharacterData.updateClient(previewUuid, tone, this.selectedFace, EyeColor.BLACK, this.selectedHair, this.selectedHairColor, this.selectedFacialHair, true, false);
                this.tonePreviewEntities.put(tone, dummy);
            }

            UUID largeUuid = UUID.nameUUIDFromBytes("epicfight_preview_large".getBytes());
            this.largePreviewEntity = new RemotePlayer(mc.level, new GameProfile(largeUuid, ""));
            this.largePreviewEntity.setCustomNameVisible(false);
            PlayerCharacterData.updateClient(largeUuid, this.selectedTone, this.selectedFace, EyeColor.BLACK, this.selectedHair, this.selectedHairColor, this.selectedFacialHair, true, false);
        }

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int centerX = left + PANEL_W / 2;

        // Confirm button at bottom
        this.addRenderableWidget(Button.builder(Component.literal("Confirm"), btn -> {
            if (this.minecraft != null && this.minecraft.player != null) {
                PlayerCharacterData.updateClient(this.minecraft.player.getUUID(), this.selectedTone, this.selectedFace, EyeColor.BLACK, this.selectedHair, this.selectedHairColor, this.selectedFacialHair, true, true);
                EpicFightNetworkManager.sendToServer(new CPSetSkinTone(this.selectedTone.getId(), this.selectedFace.getId(), EyeColor.BLACK.getId(), this.selectedHair.getId(), this.selectedHairColor.getId(), this.selectedFacialHair.getId()));
            }
            this.onClose();
        }).bounds(centerX - 60, top + PANEL_H - 26, 120, 20).build());
    }

    private void syncPreviewAppearances() {
        for (SkinTone tone : SkinTone.values()) {
            UUID previewUuid = UUID.nameUUIDFromBytes(("epicfight_preview_" + tone.getId()).getBytes());
            PlayerCharacterData.updateClient(previewUuid, tone, this.selectedFace, EyeColor.BLACK, this.selectedHair, this.selectedHairColor, this.selectedFacialHair, true, false);
        }
        if (this.largePreviewEntity != null) {
            PlayerCharacterData.updateClient(this.largePreviewEntity.getUUID(), this.selectedTone, this.selectedFace, EyeColor.BLACK, this.selectedHair, this.selectedHairColor, this.selectedFacialHair, true, false);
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
            int centerX = left + PANEL_W / 2;

            // 3-column selector row: Face | Hair | Beard
            int selectorY = top + 122;
            // Face (left column)
            if (hitArrow(mouseX, mouseY, centerX - 198, selectorY)) {
                this.selectedFace = this.selectedFace.prev();
                this.syncPreviewAppearances();
                return true;
            }
            if (hitArrow(mouseX, mouseY, centerX - 88, selectorY)) {
                this.selectedFace = this.selectedFace.next();
                this.syncPreviewAppearances();
                return true;
            }
            // Hair (center column)
            if (hitArrow(mouseX, mouseY, centerX - 64, selectorY)) {
                this.selectedHair = this.selectedHair.prev();
                this.syncPreviewAppearances();
                return true;
            }
            if (hitArrow(mouseX, mouseY, centerX + 46, selectorY)) {
                this.selectedHair = this.selectedHair.next();
                this.syncPreviewAppearances();
                return true;
            }
            // Beard / Facial Hair (right column)
            if (hitArrow(mouseX, mouseY, centerX + 70, selectorY)) {
                this.selectedFacialHair = this.selectedFacialHair.prev();
                this.syncPreviewAppearances();
                return true;
            }
            if (hitArrow(mouseX, mouseY, centerX + 180, selectorY)) {
                this.selectedFacialHair = this.selectedFacialHair.next();
                this.syncPreviewAppearances();
                return true;
            }

            // Hair Color Swatches (applies to both Hair & Beard)
            HairColor[] colors = HairColor.values();
            int swatchTotalW = colors.length * SWATCH_W + (colors.length - 1) * SWATCH_GAP;
            int swatchStartX = centerX - swatchTotalW / 2;
            int swatchY = top + 146;
            for (int i = 0; i < colors.length; i++) {
                int sx = swatchStartX + i * (SWATCH_W + SWATCH_GAP);
                if (mouseX >= sx && mouseX <= sx + SWATCH_W && mouseY >= swatchY && mouseY <= swatchY + SWATCH_H) {
                    this.selectedHairColor = colors[i];
                    this.syncPreviewAppearances();
                    return true;
                }
            }

            // Skin Tone 2x5 Grid
            int gridW = 5 * CELL_SIZE + 4 * CELL_GAP;
            int gridX = centerX - gridW / 2;
            int gridY = top + 168;
            SkinTone[] tones = SkinTone.values();
            for (int i = 0; i < tones.length; i++) {
                int col = i % 5;
                int row = i / 5;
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
        int centerX = left + PANEL_W / 2;

        // Minecraft-style Panel
        guiGraphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xCC101010);
        guiGraphics.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF8B8B8B);
        guiGraphics.drawCenteredString(this.font, "Character Customization", centerX, top + 8, 0xFFFFFFFF);

        // Center Large 3D Entity Preview
        int previewW = 128;
        int previewLeft = centerX - previewW / 2;
        int previewTop = top + 22;
        int previewRight = centerX + previewW / 2;
        int previewBottom = top + 116;
        guiGraphics.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF0C0E14);
        guiGraphics.renderOutline(previewLeft, previewTop, previewW, previewBottom - previewTop, 0xFF555D6E);

        if (this.largePreviewEntity != null) {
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
                    38,
                    0.0625F,
                    (float) mouseX,
                    (float) mouseY,
                    this.largePreviewEntity
            );
        }

        // 3-column selector row: Face | Hair | Beard
        int selectorY = top + 122;
        int labelY = top + 128;

        drawArrowButton(guiGraphics, centerX - 198, selectorY, "<", mouseX, mouseY);
        drawArrowButton(guiGraphics, centerX - 88, selectorY, ">", mouseX, mouseY);
        String faceLabel = this.selectedFace.getDisplayName() + " (" + (this.selectedFace.getIndex() + 1) + "/" + FaceStyle.count() + ")";
        drawScaledCenteredString(guiGraphics, faceLabel, centerX - 134, labelY, 0xFFE6C200, 0.65F);

        drawArrowButton(guiGraphics, centerX - 64, selectorY, "<", mouseX, mouseY);
        drawArrowButton(guiGraphics, centerX + 46, selectorY, ">", mouseX, mouseY);
        String hairLabel = this.selectedHair.getDisplayName() + " (" + (this.selectedHair.getIndex() + 1) + "/" + HairStyle.count() + ")";
        drawScaledCenteredString(guiGraphics, hairLabel, centerX, labelY, 0xFF74C0FC, 0.70F);

        drawArrowButton(guiGraphics, centerX + 70, selectorY, "<", mouseX, mouseY);
        drawArrowButton(guiGraphics, centerX + 180, selectorY, ">", mouseX, mouseY);
        String beardLabel = this.selectedFacialHair.getDisplayName() + " (" + (this.selectedFacialHair.getIndex() + 1) + "/" + FacialHairStyle.count() + ")";
        drawScaledCenteredString(guiGraphics, beardLabel, centerX + 134, labelY, 0xFFFFA94D, 0.70F);

        // Hair Color Swatch Bar
        HairColor[] colors = HairColor.values();
        int swatchTotalW = colors.length * SWATCH_W + (colors.length - 1) * SWATCH_GAP;
        int swatchStartX = centerX - swatchTotalW / 2;
        int swatchY = top + 146;
        HairColor hoveredColor = null;
        for (int i = 0; i < colors.length; i++) {
            HairColor c = colors[i];
            int sx = swatchStartX + i * (SWATCH_W + SWATCH_GAP);
            boolean isHovered = mouseX >= sx && mouseX <= sx + SWATCH_W && mouseY >= swatchY && mouseY <= swatchY + SWATCH_H;
            if (isHovered) {
                hoveredColor = c;
            }
            guiGraphics.fill(sx, swatchY, sx + SWATCH_W, swatchY + SWATCH_H, c.getArgb());
            int border = (c == this.selectedHairColor) ? 0xFFE6C200 : (isHovered ? 0xFFFFFFFF : 0xFF3A3F4B);
            guiGraphics.renderOutline(sx, swatchY, SWATCH_W, SWATCH_H, border);
        }

        // Bottom 2 rows x 5 cols Skin Tone Grid
        int gridW = 5 * CELL_SIZE + 4 * CELL_GAP;
        int gridX = centerX - gridW / 2;
        int gridY = top + 168;
        SkinTone hoveredTone = null;
        SkinTone[] tones = SkinTone.values();

        for (int i = 0; i < tones.length; i++) {
            SkinTone tone = tones[i];
            int col = i % 5;
            int row = i / 5;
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
                        12, 0.0625F, (boxLeft + boxRight) / 2.0F, (boxTop + boxBottom) / 2.0F, dummy
                );
            }
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (hoveredTone != null) {
            guiGraphics.renderTooltip(this.font, Component.literal(hoveredTone.getDisplayName()), mouseX, mouseY);
        } else if (hoveredColor != null) {
            guiGraphics.renderTooltip(this.font, Component.literal("Hair/Beard Color: " + hoveredColor.getDisplayName()), mouseX, mouseY);
        }
    }

    private static boolean hitArrow(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX <= x + 18 && mouseY >= y && mouseY <= y + 18;
    }

    private void drawArrowButton(GuiGraphics guiGraphics, int x, int y, String symbol, int mouseX, int mouseY) {
        boolean hovered = hitArrow(mouseX, mouseY, x, y);
        guiGraphics.fill(x, y, x + 18, y + 18, hovered ? 0xFF2D3444 : 0xFF1A1E28);
        guiGraphics.renderOutline(x, y, 18, 18, hovered ? 0xFFE6C200 : 0xFF555D6E);
        guiGraphics.drawCenteredString(this.font, symbol, x + 9, y + 5, hovered ? 0xFFE6C200 : 0xFFFFFFFF);
    }

    private void drawScaledCenteredString(GuiGraphics guiGraphics, String text, int centerX, int y, int color, float scale) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, y, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int w = this.font.width(text);
        guiGraphics.drawString(this.font, text, -w / 2, 0, color, true);
        guiGraphics.pose().popPose();
    }
}
