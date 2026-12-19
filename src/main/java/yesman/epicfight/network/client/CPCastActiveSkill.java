package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.registry.entries.EpicFightSynchedAnimationVariableKeys;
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

            // Special instant-cast handling for skills that originally required holding/charging/falling
            switch (entry.id()) {
                case "steel_whirlwind" -> {
                    // Instant full-charge whirl without holding
                    patch.getAnimator().getVariables().put(EpicFightSynchedAnimationVariableKeys.CHARGING_TICKS.get(), anim, 30);
                    patch.playAnimationSynchronized(anim, 0.0F);
                }
                case "meteor_slam" -> {
                    // Instant ground slam right in front of the player (no high-altitude fall required!)
                    Vec3 look = player.getLookAngle();
                    player.fallDistance = 0.0F;
                    player.setDeltaMovement(look.x * 0.25D, 0.22D, look.z * 0.25D);
                    player.hurtMarked = true;
                    patch.playAnimationSynchronized(anim, 0.0F);

                    if (player.level() instanceof ServerLevel sl) {
                        double impactX = player.getX() + look.x * 1.6D;
                        double impactY = player.getY() + 0.1D;
                        double impactZ = player.getZ() + look.z * 1.6D;
                        sl.sendParticles(ParticleTypes.EXPLOSION, impactX, impactY, impactZ, 2, 0.4D, 0.1D, 0.4D, 0.0D);
                        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, impactX, impactY, impactZ, 12, 1.1D, 0.2D, 1.1D, 0.04D);
                        sl.playSound(null, impactX, impactY, impactZ, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.85F, 0.85F);

                        AABB area = new AABB(impactX - 3.5D, impactY - 1.5D, impactZ - 3.5D, impactX + 3.5D, impactY + 2.5D, impactZ + 3.5D);
                        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
                            target.hurt(player.damageSources().playerAttack(player), 6.0F);
                            Vec3 push = target.position().subtract(impactX, impactY, impactZ).normalize();
                            target.push(push.x * 0.65D, 0.35D, push.z * 0.65D);
                            target.hurtMarked = true;
                        }
                    }
                }
                case "demolition_leap" -> {
                    Vec3 look = player.getLookAngle();
                    player.setDeltaMovement(look.x * 0.55D, 0.62D, look.z * 0.55D);
                    player.hurtMarked = true;
                    patch.playAnimationSynchronized(anim, 0.0F);
                }
                default -> patch.playAnimationSynchronized(anim, 0.0F);
            }

            ActiveSkillEvents.sync(player);
        });
    }
}
