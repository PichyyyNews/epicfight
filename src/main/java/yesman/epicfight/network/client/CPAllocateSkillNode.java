package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.network.server.SPSkillTreeSync;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;

import java.util.ArrayList;

public record CPAllocateSkillNode(String nodeId) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPAllocateSkillNode> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            CPAllocateSkillNode::nodeId,
            CPAllocateSkillNode::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_ALLOCATE_SKILL_NODE;
    }

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            if (PlayerSkillTreeData.allocateNode(serverPlayer, this.nodeId)) {
                EpicFightNetworkManager.sendToPlayer(
                        new SPSkillTreeSync(
                                PlayerSkillTreeData.getSkillPoints(serverPlayer),
                                new ArrayList<>(PlayerSkillTreeData.getAllocatedNodes(serverPlayer))
                        ),
                        serverPlayer
                );
            }
        }
    }
}
