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
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

public record CPSetSkinTone(String skinToneId) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPSetSkinTone> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            CPSetSkinTone::skinToneId,
            CPSetSkinTone::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_SET_SKIN_TONE;
    }

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            SkinTone tone = SkinTone.byId(this.skinToneId);
            PlayerCharacterData.setSkinTone(serverPlayer, tone);
            EpicFightNetworkManager.sendToAllPlayerTrackingThisEntityWithSelf(
                    new SPSkinToneSync(serverPlayer.getUUID(), tone.getId(), true),
                    serverPlayer
            );
        }
    }
}
