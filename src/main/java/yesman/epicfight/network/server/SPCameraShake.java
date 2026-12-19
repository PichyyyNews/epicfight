package yesman.epicfight.network.server;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.client.gui.CameraShakeClient;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.ManagedCustomPacketPayload;

public record SPCameraShake(float intensity, float durationSec) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, SPCameraShake> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            SPCameraShake::intensity,
            ByteBufCodecs.FLOAT,
            SPCameraShake::durationSec,
            SPCameraShake::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.CLIENT_BOUND_CAMERA_SHAKE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> CameraShakeClient.trigger(this.intensity, this.durationSec));
    }

    public static void broadcast(ServerLevel level, Vec3 center, double radius, float intensity, float durationSec) {
        double r2 = radius * radius;
        for (ServerPlayer p : level.players()) {
            double d2 = p.distanceToSqr(center.x, center.y, center.z);
            if (d2 <= r2) {
                float falloff = 1.0F - (float) (Math.sqrt(d2) / radius) * 0.65F;
                EpicFightNetworkManager.sendToPlayer(new SPCameraShake(intensity * falloff, durationSec), p);
            }
        }
    }
}
