package yesman.epicfight.network.server;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.client.renderer.bbmodel.BbModelVfxClient;
import yesman.epicfight.network.ManagedCustomPacketPayload;

public record SPPlayBbModelVfx(
        String modelPath,
        String animation,
        double x,
        double y,
        double z,
        double yOffset,
        float yaw,
        float scale,
        float durationSec,
        float speed,
        int followEntityId
) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, SPPlayBbModelVfx> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SPPlayBbModelVfx decode(ByteBuf buf) {
            return new SPPlayBbModelVfx(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, SPPlayBbModelVfx v) {
            ByteBufCodecs.STRING_UTF8.encode(buf, v.modelPath);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.animation);
            ByteBufCodecs.DOUBLE.encode(buf, v.x);
            ByteBufCodecs.DOUBLE.encode(buf, v.y);
            ByteBufCodecs.DOUBLE.encode(buf, v.z);
            ByteBufCodecs.DOUBLE.encode(buf, v.yOffset);
            ByteBufCodecs.FLOAT.encode(buf, v.yaw);
            ByteBufCodecs.FLOAT.encode(buf, v.scale);
            ByteBufCodecs.FLOAT.encode(buf, v.durationSec);
            ByteBufCodecs.FLOAT.encode(buf, v.speed);
            ByteBufCodecs.VAR_INT.encode(buf, v.followEntityId);
        }
    };

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.CLIENT_BOUND_PLAY_BBMODEL_VFX;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() ->
                BbModelVfxClient.play(
                        this.modelPath,
                        this.animation,
                        this.x,
                        this.y,
                        this.z,
                        this.yOffset,
                        this.yaw,
                        this.scale,
                        this.durationSec,
                        this.speed,
                        this.followEntityId
                )
        );
    }
}
