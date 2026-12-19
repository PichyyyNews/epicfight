package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.activeskill.ActiveSkillEvents;
import yesman.epicfight.world.activeskill.PlayerActiveSkillData;

public record CPEquipActiveSkill(int slot, String skillId) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPEquipActiveSkill> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CPEquipActiveSkill::slot,
            ByteBufCodecs.STRING_UTF8,
            CPEquipActiveSkill::skillId,
            CPEquipActiveSkill::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_EQUIP_ACTIVE_SKILL;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (PlayerActiveSkillData.equipSkill(player, this.slot, this.skillId)) {
                PlayerActiveSkillData.resetServerSlot(player, this.slot);
                player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.65F, 1.15F);
                ActiveSkillEvents.sync(player);
            }
        });
    }
}
