package yesman.epicfight.network.server;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;

import java.util.LinkedHashSet;
import java.util.List;

public record SPSkillTreeSync(int skillPoints, List<String> allocatedNodes) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, SPSkillTreeSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SPSkillTreeSync::skillPoints,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
            SPSkillTreeSync::allocatedNodes,
            SPSkillTreeSync::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.CLIENT_BOUND_SKILL_TREE_SYNC;
    }

    public void handle(IPayloadContext context) {
        PlayerSkillTreeData.updateClientData(this.skillPoints, new LinkedHashSet<>(this.allocatedNodes));
    }
}
