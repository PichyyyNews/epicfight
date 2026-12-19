package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.activeskill.ActiveSkillCatalog;
import yesman.epicfight.world.activeskill.ActiveSkillEvents;
import yesman.epicfight.world.activeskill.PlayerActiveSkillData;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.List;

/**
 * Casts an active skill bound to hotbar slot 0..4 (Q, E, R, T, G) immediately,
 * regardless of equipped weapon, deducting Mana and starting the slot cooldown.
 */
public record CPCastActiveSkill(int slot) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPCastActiveSkill> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CPCastActiveSkill::slot,
            CPCastActiveSkill::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_CAST_ACTIVE_SKILL;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()) return;
            if (this.slot < 0 || this.slot >= ActiveSkillCatalog.SLOT_COUNT) return;

            List<String> slots = PlayerActiveSkillData.getSlots(player);
            String skillId = slots.get(this.slot);
            if (skillId.isEmpty()) return;

            ActiveSkillCatalog.Entry entry = ActiveSkillCatalog.get(skillId);
            if (entry == null || !PlayerActiveSkillData.getUnlocked(player).contains(skillId)) return;

            int[] cds = PlayerActiveSkillData.getServerCooldowns(player.getUUID());
            if (cds[this.slot] > 0) {
                return;
            }

            float mana = PlayerActiveSkillData.getMana(player);
            if (mana < entry.manaCost()) {
                player.sendSystemMessage(Component.literal("Not enough Mana (" + entry.manaCost() + ")").withStyle(ChatFormatting.AQUA), true);
                return;
            }

            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null) return;

            AnimationAccessor<? extends StaticAnimation> anim = entry.animationSupplier().get();
            if (anim == null) return;

            PlayerActiveSkillData.setMana(player, mana - entry.manaCost());
            cds[this.slot] = entry.cooldownTicks();
            patch.playAnimationSynchronized(anim, 0.0F);
            ActiveSkillEvents.sync(player);
        });
    }
}
