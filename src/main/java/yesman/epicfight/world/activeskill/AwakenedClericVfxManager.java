package yesman.epicfight.world.activeskill;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;
import yesman.epicfight.api.utils.LevelUtil;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPCameraShake;
import yesman.epicfight.network.server.SPPlayBbModelVfx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native NeoForge implementation of all 7 Awakened Cleric skills powered by our
 * real Blockbench (.bbmodel) bone-hierarchy keyframe animator & emissive renderer.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class AwakenedClericVfxManager {
    private static final String BASE = "bbmodels/awakened_cleric/";

    private static final DustColorTransitionOptions HOLY_GOLD = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.99F, 0.91F),
            new Vector3f(1.0F, 0.98F, 0.57F),
            1.15F
    );
    private static final DustColorTransitionOptions HOLY_HEAL = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.97F, 0.76F),
            new Vector3f(0.68F, 1.0F, 0.17F),
            1.0F
    );
    private static final DustColorTransitionOptions HOLY_CYAN = new DustColorTransitionOptions(
            new Vector3f(1.0F, 1.0F, 1.0F),
            new Vector3f(0.58F, 0.92F, 1.0F),
            1.1F
    );

    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static final Map<UUID, Long> INVINCIBLE_UNTIL = new ConcurrentHashMap<>();

    private AwakenedClericVfxManager() {}

    private static final class ScheduledTask {
        int ticksLeft;
        final Runnable action;

        ScheduledTask(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    private static void sendBbVfx(ServerLevel level, String modelFile, String anim, Vec3 pos, double yOffset, float yaw, float scale, float durationSec, float speed, int followEntityId) {
        SPPlayBbModelVfx pkt = new SPPlayBbModelVfx(BASE + modelFile, anim, pos.x, pos.y, pos.z, yOffset, yaw, scale, durationSec, speed, followEntityId);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(pos.x, pos.y, pos.z) <= 64.0D * 64.0D) {
                EpicFightNetworkManager.sendToPlayer(pkt, viewer);
            }
        }
    }

    public static void schedule(int delayTicks, Runnable action) {
        if (delayTicks <= 0) {
            action.run();
            return;
        }
        synchronized (TASKS) {
            TASKS.add(new ScheduledTask(delayTicks, action));
        }
    }

    public static void playSound(ServerLevel level, double x, double y, double z, String name, float volume, float pitch) {
        ResourceLocation id = EpicFightMod.identifier("awakened_cleric." + name);
        level.playSound(null, x, y, z, SoundEvent.createVariableRangeEvent(id), SoundSource.PLAYERS, volume, pitch);
    }

    private static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        return flat.lengthSqr() > 1.0E-4D ? flat.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
    }

    private static void spawnRing(ServerLevel level, Vec3 center, double radius, int points, ParticleOptions particle) {
        for (int i = 0; i < points; i++) {
            double angle = (i / (double) points) * Math.PI * 2.0D;
            double px = center.x + Math.cos(angle) * radius;
            double pz = center.z + Math.sin(angle) * radius;
            level.sendParticles(particle, px, center.y, pz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void healAndBuffAllies(ServerLevel level, ServerPlayer caster, Vec3 center, double radius, float healAmount) {
        AABB box = new AABB(center.x - radius, center.y - 2.0D, center.z - radius, center.x + radius, center.y + 3.0D, center.z + radius);
        for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, box, LivingEntity::isAlive)) {
            ally.heal(healAmount);
            level.sendParticles(HOLY_HEAL, ally.getX(), ally.getY() + 0.9D, ally.getZ(), 10, 0.35D, 0.5D, 0.35D, 0.0D);
        }
    }

    private static void damageEnemies(ServerLevel level, ServerPlayer caster, Vec3 center, double radius, double vRadius, float dmg, double kbUp, int slowTicks) {
        AABB box = new AABB(center.x - radius, center.y - vRadius, center.z - radius, center.x + radius, center.y + vRadius, center.z + radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != caster && e.isAlive())) {
            target.hurt(caster.damageSources().playerAttack(caster), dmg);
            if (slowTicks > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 2, false, false));
            }
            if (kbUp != 0.0D) {
                target.push(0.0D, kbUp, 0.0D);
                target.hurtMarked = true;
            }
        }
    }

    private static void fracture(ServerLevel level, ServerPlayer player, Vec3 pos, double radius) {
        LevelUtil.circleSlamFracture(player, level, pos.subtract(0.0D, 0.5D, 0.0D), radius, true, false, false);
    }

    private static void shake(ServerLevel level, Vec3 pos, double range, float intensity, float durationSec) {
        SPCameraShake.broadcast(level, pos, range, intensity, durationSec);
    }

    // ==================== 7 AWAKENED CLERIC SKILLS (REAL .BBMODEL ANIMATIONS) ====================

    /** 1. Sacred Combo: swing_left -> swing_right -> holy_bash -> holy_ground_smash */
    public static void castSacredCombo(ServerPlayer player, ServerLevel level) {
        // Hit 1: swing_left
        schedule(0, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(0.8D));
            playSound(level, pos.x, pos.y, pos.z, "mace_swing", 0.9F, 1.0F);
            sendBbVfx(level, "sacred_combo_vfx_1.bbmodel", "swing_left", pos, 1.0D, player.getYRot(), 1.0F, 0.55F, 1.25F, -1);
            shake(level, pos, 10.0D, 0.35F, 0.10F);
            damageEnemies(level, player, pos.add(flatLook(player).scale(1.6D)).add(0, 1, 0), 2.6D, 1.9D, 4.0F, 0.08D, 0);
        });
        // Hit 2: swing_right
        schedule(7, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(0.8D));
            playSound(level, pos.x, pos.y, pos.z, "mace_swing", 0.95F, 1.08F);
            sendBbVfx(level, "sacred_combo_vfx_2.bbmodel", "swing_right", pos, 1.0D, player.getYRot(), 1.0F, 0.55F, 1.25F, -1);
            shake(level, pos, 10.0D, 0.42F, 0.10F);
            damageEnemies(level, player, pos.add(flatLook(player).scale(1.6D)).add(0, 1, 0), 2.6D, 1.9D, 5.0F, 0.08D, 0);
        });
        // Hit 3: holy_bash
        schedule(14, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(1.2D));
            playSound(level, pos.x, pos.y, pos.z, "bash", 1.05F, 1.0F);
            sendBbVfx(level, "sacred_combo_vfx_3.bbmodel", "holy_bash", pos, 1.0D, player.getYRot(), 1.0F, 0.65F, 1.2F, -1);
            shake(level, pos, 12.0D, 0.60F, 0.14F);
            damageEnemies(level, player, pos.add(flatLook(player).scale(1.5D)).add(0, 1, 0), 2.8D, 2.0D, 6.0F, 0.14D, 0);
        });
        // Hit 4: holy_ground_smash + heal
        schedule(21, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(1.8D));
            playSound(level, pos.x, pos.y, pos.z, "holy_impact", 1.2F, 1.0F);
            sendBbVfx(level, "sacred_combo_vfx_4.bbmodel", "holy_ground_smash", pos, 0.15D, player.getYRot(), 1.0F, 0.85F, 1.15F, -1);
            fracture(level, player, pos, 2.8D);
            shake(level, pos, 18.0D, 1.25F, 0.24F);
            spawnRing(level, player.position().add(0.0D, 0.25D, 0.0D), 2.8D, 22, HOLY_GOLD);
            damageEnemies(level, player, pos.add(0, 1, 0), 3.2D, 2.2D, 7.0F, 0.25D, 20);
            healAndBuffAllies(level, player, player.position(), 4.2D, 3.0F);
        });
    }

    /** 2. Divine Revelation: divine_revelation_vfx ("on") + forward sacred wave */
    public static void castDivineRevelation(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 start = player.position();
        playSound(level, start.x, start.y, start.z, "holy_wave_x", 1.05F, 1.0F);
        fracture(level, player, start, 2.2D);
        shake(level, start, 16.0D, 0.95F, 0.20F);
        sendBbVfx(level, "divine_revelation_vfx.bbmodel", "on", start, 0.1D, yaw, 1.0F, 1.4F, 1.0F, player.getId());
        sendBbVfx(level, "sacred_combo_vfx_5.bbmodel", "holy_wave", start.add(fwd.scale(2.0D)).add(0, 1.0D, 0), 0.0D, yaw, 1.05F, 1.0F, 1.0F, -1);
        for (int i = 1; i <= 8; i++) {
            final int step = i;
            schedule(i * 2, () -> {
                if (!player.isAlive()) return;
                Vec3 wavePos = start.add(0, 1.1D, 0).add(fwd.scale(step * 1.5D));
                level.sendParticles(HOLY_GOLD, wavePos.x, wavePos.y, wavePos.z, 6, 0.6D, 0.35D, 0.6D, 0.0D);
                damageEnemies(level, player, wavePos, 2.4D, 2.0D, 5.5F, 0.10D, 35);
                healAndBuffAllies(level, player, wavePos, 2.6D, 2.0F);
            });
        }
    }

    /** 3. Orbs of Benediction: orbs_of_benediction_vfx ("loop") following player */
    public static void castOrbsOfBenediction(ServerPlayer player, ServerLevel level) {
        playSound(level, player.getX(), player.getY(), player.getZ(), "orbs", 1.1F, 1.0F);
        shake(level, player.position(), 10.0D, 0.35F, 0.15F);
        sendBbVfx(level, "orbs_of_benediction_vfx.bbmodel", "loop", player.position(), 0.2D, player.getYRot(), 1.15F, 4.0F, 1.0F, player.getId());
        for (int t = 0; t <= 80; t += 20) {
            schedule(t, () -> {
                if (!player.isAlive()) return;
                healAndBuffAllies(level, player, player.position(), 4.5D, 2.5F);
            });
        }
    }

    /** 4. Cruciform Judgement: x_shape_wave -> holy_explosion */
    public static void castCruciformJudgement(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 origin = player.position();
        playSound(level, origin.x, origin.y, origin.z, "holy_summon", 1.1F, 1.05F);
        sendBbVfx(level, "cruciform_judgment_vfx.bbmodel", "x_shape_wave", origin.add(fwd.scale(2.5D)).add(0, 1.0D, 0), 0.0D, yaw, 1.0F, 0.9F, 1.0F, -1);
        schedule(10, () -> {
            if (!player.isAlive()) return;
            Vec3 impact = player.position().add(fwd.scale(6.0D));
            playSound(level, impact.x, impact.y, impact.z, "holy_explosion", 1.35F, 0.95F);
            fracture(level, player, impact, 4.2D);
            shake(level, impact, 26.0D, 1.85F, 0.30F);
            sendBbVfx(level, "cruciform_judgment_vfx.bbmodel", "holy_explosion", impact, 0.2D, yaw, 1.25F, 1.3F, 1.0F, -1);
            spawnRing(level, impact.add(0.0D, 0.25D, 0.0D), 4.2D, 28, HOLY_GOLD);
            damageEnemies(level, player, impact, 4.8D, 3.5D, 12.5F, 0.45D, 40);
        });
    }

    /** 5. Bell of Absolution: bell_spawn -> bell_hit + divine_shield */
    public static void castBellOfAbsolution(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        float yaw = player.getYRot();
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.2F, 0.92F);
        sendBbVfx(level, "bell_of_absolution_vfx.bbmodel", "bell_spawn", c, 0.0D, yaw, 1.1F, 1.0F, 1.0F, -1);
        schedule(12, () -> {
            if (!player.isAlive()) return;
            sendBbVfx(level, "bell_of_absolution_vfx.bbmodel", "bell_hit", c, 0.0D, yaw, 1.1F, 1.6F, 1.0F, -1);
        });
        schedule(2, () -> {
            if (!player.isAlive()) return;
            playSound(level, c.x, c.y, c.z, "orbs", 1.1F, 1.05F);
            spawnRing(level, c.add(0.0D, 0.3D, 0.0D), 3.2D, 26, HOLY_HEAL);
            healAndBuffAllies(level, player, c, 5.5D, 5.0F);
        });
        schedule(14, () -> {
            if (!player.isAlive()) return;
            playSound(level, c.x, c.y, c.z, "holy_impact", 1.15F, 0.95F);
            spawnRing(level, c.add(0.0D, 0.5D, 0.0D), 4.5D, 32, HOLY_CYAN);
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            player.removeEffect(MobEffects.WEAKNESS);
            damageEnemies(level, player, c, 5.0D, 2.5D, 6.0F, 0.0D, 70);
        });
        schedule(26, () -> {
            if (!player.isAlive()) return;
            INVINCIBLE_UNTIL.put(player.getUUID(), level.getGameTime() + 50L);
            playSound(level, c.x, c.y, c.z, "holy_explosion", 1.25F, 1.1F);
            fracture(level, player, c, 3.8D);
            shake(level, c, 22.0D, 1.45F, 0.28F);
            sendBbVfx(level, "bell_of_absolution_vfx_shield.bbmodel", "divine_shield", player.position(), 0.0D, yaw, 1.1F, 2.5F, 1.0F, player.getId());
            spawnRing(level, c.add(0.0D, 0.8D, 0.0D), 5.6D, 38, HOLY_GOLD);
            damageEnemies(level, player, c, 5.8D, 2.8D, 8.5F, 0.35D, 30);
        });
    }

    /** 6. Sanctuary Beam: sanctuary_beam_vfx ("on") */
    public static void castSanctuaryBeam(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 targetCenter = player.position().add(fwd.scale(5.0D));
        playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "stream_loop", 1.25F, 1.0F);
        fracture(level, player, targetCenter, 3.0D);
        shake(level, targetCenter, 20.0D, 1.10F, 0.25F);
        sendBbVfx(level, "sanctuary_beam_vfx.bbmodel", "on", targetCenter, 0.0D, player.getYRot(), 1.0F, 2.5F, 1.0F, -1);
        for (int t = 0; t <= 40; t += 8) {
            schedule(t, () -> {
                if (!player.isAlive()) return;
                playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "holy_impact", 0.85F, 1.1F);
                shake(level, targetCenter, 16.0D, 0.55F, 0.14F);
                spawnRing(level, targetCenter.add(0.0D, 0.3D, 0.0D), 2.5D, 20, HOLY_GOLD);
                damageEnemies(level, player, targetCenter, 3.8D, 5.0D, 4.5F, 0.08D, 20);
                healAndBuffAllies(level, player, targetCenter, 4.2D, 2.0F);
            });
        }
    }

    /** 7. Divine Cathedral: holy_spiritual_cross_spawn -> divine_sigil + holy_wing_spawn */
    public static void castDivineCathedral(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        float yaw = player.getYRot();
        player.setDeltaMovement(0.0D, 0.48D, 0.0D);
        player.hurtMarked = true;
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.4F, 0.82F);
        sendBbVfx(level, "divine_cathedral_vfx.bbmodel", "holy_spiritual_cross_spawn", c, 0.0D, yaw, 1.15F, 1.6F, 1.0F, -1);
        sendBbVfx(level, "divine_cathedral_vfx_wings.bbmodel", "holy_wing_spawn", c, 0.6D, yaw, 1.1F, 3.2F, 1.0F, player.getId());
        schedule(18, () -> {
            if (!player.isAlive()) return;
            sendBbVfx(level, "divine_cathedral_vfx.bbmodel", "divine_sigil", c, 0.0D, yaw, 1.15F, 2.4F, 1.0F, -1);
        });
        for (int w = 1; w <= 5; w++) {
            final int wave = w;
            schedule(w * 8, () -> {
                if (!player.isAlive()) return;
                playSound(level, c.x, c.y, c.z, wave == 5 ? "explosion_big" : "holy_explosion", 1.2F, 0.9F + wave * 0.05F);
                if (wave == 5) {
                    fracture(level, player, c, 5.5D);
                    shake(level, c, 32.0D, 2.30F, 0.42F);
                } else {
                    shake(level, c, 20.0D, 0.70F, 0.16F);
                }
                spawnRing(level, c.add(0.0D, 0.3D + wave * 0.3D, 0.0D), 2.0D + wave * 1.3D, 32, HOLY_GOLD);
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 4.5D, c.z, 18, 3.5D, 1.3D, 3.5D, 0.08D);
                damageEnemies(level, player, c, 7.2D, 4.5D, wave == 5 ? 10.0F : 4.2F, 0.20D, 30);
                healAndBuffAllies(level, player, c, 7.2D, 2.5F);
            });
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        List<Runnable> ready = null;
        synchronized (TASKS) {
            Iterator<ScheduledTask> it = TASKS.iterator();
            while (it.hasNext()) {
                ScheduledTask st = it.next();
                st.ticksLeft--;
                if (st.ticksLeft <= 0) {
                    if (ready == null) ready = new ArrayList<>();
                    ready.add(st.action);
                    it.remove();
                }
            }
        }
        if (ready != null) {
            for (Runnable r : ready) {
                r.run();
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long until = INVINCIBLE_UNTIL.get(player.getUUID());
        if (until != null && player.level().getGameTime() <= until) {
            event.setCanceled(true);
            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0D, player.getZ(), 6, 0.35D, 0.45D, 0.35D, 0.03D);
            }
        }
    }
}
