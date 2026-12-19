package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.network.server.SPSkillTreeSync;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Allocates a batch of pending Passive Skill Tree nodes in one atomic confirmation.
 */
public record CPAllocateSkillNodes(List<String> nodeIds) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPAllocateSkillNodes> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(512)),
            CPAllocateSkillNodes::nodeIds,
            CPAllocateSkillNodes::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_ALLOCATE_SKILL_NODES;
    }

    public void handle(IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        Set<String> remaining = new LinkedHashSet<>(this.nodeIds);
        int applied = 0;
        boolean progress = true;
        while (progress && !remaining.isEmpty()) {
            progress = false;
            var it = remaining.iterator();
            while (it.hasNext()) {
                String id = it.next();
                if (PlayerSkillTreeData.allocateNode(serverPlayer, id)) {
                    it.remove();
                    applied++;
                    progress = true;
                }
            }
        }
        if (applied > 0) {
            serverPlayer.level().playSound(
                    null,
                    serverPlayer.blockPosition(),
                    SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS,
                    0.75F,
                    1.15F
            );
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
