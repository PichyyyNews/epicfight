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
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native NeoForge implementation of all 7 Awakened Cleric skills using the pack's
 * 16 imported .ogg sounds, holy golden/white/emerald geometric particles,
 * healing/cleanse/invincibility mechanics, and Epic Fight animations.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class AwakenedClericVfxManager {
    private static final DustColorTransitionOptions HOLY_GOLD = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.99F, 0.91F), // #fffdea
            new Vector3f(1.0F, 0.98F, 0.57F), // #fffb93
            1.15F
    );
    private static final DustColorTransitionOptions HOLY_HEAL = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.97F, 0.76F), // #fff9c3
            new Vector3f(0.68F, 1.0F, 0.17F), // #aeff2b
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

    private static void spawnCross(ServerLevel level, Vec3 center, double armLen, double height, ParticleOptions particle) {
        int steps = 10;
        for (int i = -steps; i <= steps; i++) {
            double t = (i / (double) steps) * armLen;
            level.sendParticles(particle, center.x + t, center.y + height * 0.6D, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(particle, center.x, center.y + height * 0.6D, center.z + t, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        int vSteps = 12;
        for (int i = 0; i <= vSteps; i++) {
            double py = center.y + (i / (double) vSteps) * height;
            level.sendParticles(particle, center.x, py, center.z, 2, 0.08D, 0.0D, 0.08D, 0.0D);
        }
    }

    private static void healAndBuffAllies(ServerLevel level, ServerPlayer caster, Vec3 center, double radius, float healAmount) {
        AABB box = new AABB(center.x - radius, center.y - 2.0D, center.z - radius, center.x + radius, center.y + 3.0D, center.z + radius);
        for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, box, LivingEntity::isAlive)) {
            ally.heal(healAmount);
            level.sendParticles(HOLY_HEAL, ally.getX(), ally.getY() + 0.9D, ally.getZ(), 12, 0.35D, 0.55D, 0.35D, 0.0D);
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

    // ==================== 7 AWAKENED CLERIC SKILLS ====================

    /** 1. Sacred Combo (Common): 3 fast golden mace/sword sweeps + 4th holy healing burst */
    public static void castSacredCombo(ServerPlayer player, ServerLevel level) {
        int[] hits = { 0, 6, 12 };
        for (int i = 0; i < hits.length; i++) {
            final int idx = i;
            schedule(hits[i], () -> {
                if (!player.isAlive()) return;
                Vec3 fwd = flatLook(player);
                Vec3 pos = player.position().add(fwd.scale(2.2D)).add(0.0D, 1.1D, 0.0D);
                playSound(level, player.getX(), player.getY(), player.getZ(), "mace_swing", 0.9F, 0.95F + idx * 0.1F);
                spawnRing(level, pos, 1.8D, 16, HOLY_GOLD);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 6, 0.45D, 0.2D, 0.45D, 0.02D);
                damageEnemies(level, player, pos, 2.5D, 1.8D, 4.0F + idx, 0.08D, 0);
            });
        }
        // 4th finisher burst + heal self
        schedule(19, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(2.4D)).add(0.0D, 0.3D, 0.0D);
            playSound(level, pos.x, pos.y, pos.z, "holy_impact", 1.1F, 1.0F);
            spawnRing(level, pos, 2.8D, 24, HOLY_GOLD);
            damageEnemies(level, player, pos.add(0.0D, 1.0D, 0.0D), 3.0D, 2.0D, 6.5F, 0.22D, 20);
            healAndBuffAllies(level, player, player.position(), 4.0D, 3.0F);
        });
    }

    /** 2. Divine Revelation (Rare): Radiant expanding ring + forward holy wave piercing enemies & healing allies */
    public static void castDivineRevelation(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 start = player.position().add(0.0D, 1.1D, 0.0D);
        playSound(level, start.x, start.y, start.z, "holy_wave_x", 1.0F, 1.0F);
        spawnRing(level, player.position().add(0.0D, 0.15D, 0.0D), 2.0D, 28, HOLY_GOLD);
        for (int i = 1; i <= 8; i++) {
            final int step = i;
            schedule(i * 2, () -> {
                if (!player.isAlive()) return;
                Vec3 wavePos = start.add(fwd.scale(step * 1.6D));
                level.sendParticles(HOLY_GOLD, wavePos.x, wavePos.y, wavePos.z, 12, 0.8D, 0.55D, 0.8D, 0.0D);
                level.sendParticles(ParticleTypes.END_ROD, wavePos.x, wavePos.y, wavePos.z, 5, 0.45D, 0.35D, 0.45D, 0.02D);
                damageEnemies(level, player, wavePos, 2.4D, 2.0D, 5.5F, 0.10D, 35);
                healAndBuffAllies(level, player, wavePos, 2.6D, 2.0F);
            });
        }
    }

    /** 3. Orbs of Benediction (Rare): 3 orbiting golden healing orbs restoring HP for 4 seconds */
    public static void castOrbsOfBenediction(ServerPlayer player, ServerLevel level) {
        playSound(level, player.getX(), player.getY(), player.getZ(), "orbs", 1.0F, 1.0F);
        for (int t = 0; t <= 80; t += 4) {
            final int tick = t;
            schedule(t, () -> {
                if (!player.isAlive()) return;
                for (int o = 0; o < 3; o++) {
                    double angle = (tick * 0.16D) + (o * Math.PI * 2.0D / 3.0D);
                    double ox = player.getX() + Math.cos(angle) * 1.9D;
                    double oy = player.getY() + 1.15D + Math.sin(tick * 0.12D + o) * 0.25D;
                    double oz = player.getZ() + Math.sin(angle) * 1.9D;
                    level.sendParticles(HOLY_HEAL, ox, oy, oz, 3, 0.12D, 0.12D, 0.12D, 0.0D);
                    level.sendParticles(ParticleTypes.END_ROD, ox, oy, oz, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                }
                if (tick % 20 == 0) {
                    healAndBuffAllies(level, player, player.position(), 4.5D, 2.5F);
                }
            });
        }
    }

    /** 4. Cruciform Judgement (Epic): Fires a blazing cross projectile that erupts in a giant golden cross */
    public static void castCruciformJudgement(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 origin = player.position().add(0.0D, 1.2D, 0.0D);
        playSound(level, origin.x, origin.y, origin.z, "holy_summon", 1.05F, 1.05F);
        for (int s = 1; s <= 5; s++) {
            final int step = s;
            schedule(s * 2, () -> {
                if (!player.isAlive()) return;
                Vec3 p = origin.add(fwd.scale(step * 1.5D));
                level.sendParticles(HOLY_GOLD, p.x, p.y, p.z, 10, 0.3D, 0.3D, 0.3D, 0.0D);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 4, 0.2D, 0.2D, 0.2D, 0.01D);
            });
        }
        schedule(12, () -> {
            if (!player.isAlive()) return;
            Vec3 impact = player.position().add(fwd.scale(7.5D));
            playSound(level, impact.x, impact.y, impact.z, "holy_explosion", 1.35F, 0.95F);
            spawnCross(level, impact, 4.5D, 7.0D, HOLY_GOLD);
            spawnRing(level, impact.add(0.0D, 0.25D, 0.0D), 4.0D, 32, HOLY_GOLD);
            level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y + 1.5D, impact.z, 25, 1.5D, 1.8D, 1.5D, 0.08D);
            damageEnemies(level, player, impact, 4.8D, 3.5D, 12.5F, 0.45D, 40);
        });
    }

    /** 5. Bell of Absolution (Epic): 3 expanding sacred rings — Heal, Cleanse+Slow, Brief Invincibility */
    public static void castBellOfAbsolution(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.2F, 0.92F);
        // Ring 1: Heal
        schedule(2, () -> {
            if (!player.isAlive()) return;
            playSound(level, c.x, c.y, c.z, "orbs", 1.1F, 1.05F);
            spawnRing(level, c.add(0.0D, 0.3D, 0.0D), 3.2D, 30, HOLY_HEAL);
            healAndBuffAllies(level, player, c, 5.5D, 5.0F);
        });
        // Ring 2: Cleanse debuffs + Slow nearby enemies
        schedule(14, () -> {
            if (!player.isAlive()) return;
            playSound(level, c.x, c.y, c.z, "holy_impact", 1.15F, 0.95F);
            spawnRing(level, c.add(0.0D, 0.5D, 0.0D), 4.5D, 36, HOLY_CYAN);
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            player.removeEffect(MobEffects.WEAKNESS);
            damageEnemies(level, player, c, 5.0D, 2.5D, 6.0F, 0.0D, 70);
        });
        // Ring 3: Brief Invincibility + golden shockwave
        schedule(26, () -> {
            if (!player.isAlive()) return;
            INVINCIBLE_UNTIL.put(player.getUUID(), level.getGameTime() + 50L); // 2.5s sacred shield
            playSound(level, c.x, c.y, c.z, "holy_explosion", 1.25F, 1.1F);
            spawnRing(level, c.add(0.0D, 0.8D, 0.0D), 5.6D, 42, HOLY_GOLD);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1.2D, c.z, 24, 1.8D, 1.0D, 1.8D, 0.06D);
            damageEnemies(level, player, c, 5.8D, 2.8D, 8.5F, 0.35D, 30);
        });
    }

    /** 6. Sanctuary Beam (Legendary): Towering holy light beam forward scorching enemies & healing allies */
    public static void castSanctuaryBeam(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 targetCenter = player.position().add(fwd.scale(5.0D));
        playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "stream_loop", 1.25F, 1.0F);
        for (int t = 0; t <= 40; t += 4) {
            final int tick = t;
            schedule(t, () -> {
                if (!player.isAlive()) return;
                for (int y = 0; y <= 10; y++) {
                    double py = targetCenter.y + y * 0.9D;
                    spawnRing(level, new Vec3(targetCenter.x, py, targetCenter.z), 1.3D, 10, HOLY_GOLD);
                }
                if (tick % 8 == 0) {
                    playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "holy_impact", 0.85F, 1.1F);
                    damageEnemies(level, player, targetCenter, 3.8D, 5.0D, 4.5F, 0.08D, 20);
                    healAndBuffAllies(level, player, targetCenter, 4.2D, 2.0F);
                }
            });
        }
    }

    /** 7. Divine Cathedral (Legendary): Ascends slightly, summons radiant sky cross & rains golden judgement */
    public static void castDivineCathedral(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        player.setDeltaMovement(0.0D, 0.48D, 0.0D);
        player.hurtMarked = true;
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.4F, 0.82F);
        spawnRing(level, c.add(0.0D, 0.2D, 0.0D), 6.5D, 48, HOLY_GOLD);
        spawnCross(level, c.add(0.0D, 3.5D, 0.0D), 6.0D, 9.0D, HOLY_GOLD);

        for (int w = 1; w <= 5; w++) {
            final int wave = w;
            schedule(w * 8, () -> {
                if (!player.isAlive()) return;
                playSound(level, c.x, c.y, c.z, wave == 5 ? "explosion_big" : "holy_explosion", 1.2F, 0.9F + wave * 0.05F);
                spawnRing(level, c.add(0.0D, 0.3D + wave * 0.3D, 0.0D), 2.0D + wave * 1.3D, 36, HOLY_GOLD);
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 4.5D, c.z, 26, 4.0D, 1.5D, 4.0D, 0.10D);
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
