package yesman.epicfight.network.server;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.character.EyeColor;
import yesman.epicfight.world.character.FaceStyle;
import yesman.epicfight.world.character.HairStyle;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

import java.util.UUID;

public record SPSkinToneSync(UUID playerUuid, String skinToneId, String faceStyleId, String eyeColorId, String hairStyleId, boolean customized) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, SPSkinToneSync> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            SPSkinToneSync::playerUuid,
            ByteBufCodecs.STRING_UTF8,
            SPSkinToneSync::skinToneId,
            ByteBufCodecs.STRING_UTF8,
            SPSkinToneSync::faceStyleId,
            ByteBufCodecs.STRING_UTF8,
            SPSkinToneSync::eyeColorId,
            ByteBufCodecs.STRING_UTF8,
            SPSkinToneSync::hairStyleId,
            ByteBufCodecs.BOOL,
            SPSkinToneSync::customized,
            SPSkinToneSync::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.CLIENT_BOUND_SKIN_TONE_SYNC;
    }

    public void handle(IPayloadContext context) {
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = context.player() != null && context.player().getUUID().equals(this.playerUuid);
        PlayerCharacterData.updateClient(
                this.playerUuid,
                SkinTone.byId(this.skinToneId),
                FaceStyle.byId(this.faceStyleId),
                EyeColor.byId(this.eyeColorId),
                HairStyle.byId(this.hairStyleId),
                this.customized,
                isLocal
        );
        if (isLocal && !this.customized && mc.screen == null) {
            mc.setScreen(new yesman.epicfight.client.gui.screen.CharacterCreationScreen());
        }
    }
}
