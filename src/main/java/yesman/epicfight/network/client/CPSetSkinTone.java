package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.network.server.SPSkinToneSync;
import yesman.epicfight.world.character.EyeColor;
import yesman.epicfight.world.character.FaceStyle;
import yesman.epicfight.world.character.HairColor;
import yesman.epicfight.world.character.HairStyle;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

public record CPSetSkinTone(String skinToneId, String faceStyleId, String eyeColorId, String hairStyleId, String hairColorId) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPSetSkinTone> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::skinToneId,
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::faceStyleId,
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::eyeColorId,
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::hairStyleId,
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::hairColorId,
            CPSetSkinTone::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_SET_SKIN_TONE;
    }

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            SkinTone tone = SkinTone.byId(this.skinToneId);
            FaceStyle face = FaceStyle.byId(this.faceStyleId);
            EyeColor eyeColor = EyeColor.byId(this.eyeColorId);
            HairStyle hair = HairStyle.byId(this.hairStyleId);
            HairColor hairColor = HairColor.byId(this.hairColorId);
            PlayerCharacterData.setAppearance(serverPlayer, tone, face, eyeColor, hair, hairColor);
            EpicFightNetworkManager.sendToAllPlayerTrackingThisEntityWithSelf(
                    new SPSkinToneSync(serverPlayer.getUUID(), tone.getId(), face.getId(), eyeColor.getId(), hair.getId(), hairColor.getId(), true),
                    serverPlayer
            );
        }
    }
}
