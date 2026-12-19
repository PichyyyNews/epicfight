package yesman.epicfight.world.activeskill;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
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
 * Native NeoForge implementation of all 7 Bloodmoon Vampire skills powered by our
 * Blockbench .bbmodel animator & renderer (39 imported blueprints), crimson blood particles,
 * 4 Bloodborne weapon stances (Blades / Grimoire / Needles / Scythe), lifesteal nova,
 * Epic Fight ground fractures, and camera shake.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class BloodmoonVampireVfxManager {
    private static final String BASE = "bbmodels/bloodmoon_vampire/";

    private static final DustColorTransitionOptions BLOOD_DUST = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.0F, 0.0F),      // #FF0000
            new Vector3f(0.20F, 0.0F, 0.0F),     // #330101
            0.85F
    );
    private static final DustColorTransitionOptions BLOOD_BRIGHT = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.18F, 0.25F),
            new Vector3f(0.55F, 0.0F, 0.05F),
            1.1F
    );

    public enum Stance { BLADES, GRIMOIRE, NEEDLES, SCYTHE }

    private static final Map<UUID, Stance> PLAYER_STANCE = new ConcurrentHashMap<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();

    private BloodmoonVampireVfxManager() {}

    private static final class ScheduledTask {
        int ticksLeft;
        final Runnable action;

        ScheduledTask(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    public static Stance getStance(ServerPlayer player) {
        return PLAYER_STANCE.getOrDefault(player.getUUID(), Stance.BLADES);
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

    private static void fracture(ServerLevel level, ServerPlayer player, Vec3 pos, double radius) {
        LevelUtil.circleSlamFracture(player, level, pos.subtract(0.0D, 0.5D, 0.0D), radius, true, false, false);
    }

    private static void shake(ServerLevel level, Vec3 pos, double range, float intensity, float durationSec) {
        SPCameraShake.broadcast(level, pos, range, intensity, durationSec);
    }

    private static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        return flat.lengthSqr() > 1.0E-4D ? flat.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
    }

    private static void spawnRing(ServerLevel level, Vec3 center, double radius, int points, ParticleOptions particle) {
        for (int i = 0; i < points; i++) {
            double a = (i / (double) points) * Math.PI * 2.0D;
            level.sendParticles(particle, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private static float dealDamage(ServerLevel level, ServerPlayer player, Vec3 center, double rH, double rV, float dmg, double kbH, double kbV, boolean lifesteal) {
        AABB box = new AABB(center.x - rH, center.y - rV, center.z - rH, center.x + rH, center.y + rV, center.z + rH);
        float total = 0.0F;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
            if (target.hurt(player.damageSources().playerAttack(player), dmg)) {
                total += dmg;
                level.sendParticles(BLOOD_BRIGHT, target.getX(), target.getY() + 1.0D, target.getZ(), 10, 0.3D, 0.4D, 0.3D, 0.02D);
                if (kbH != 0.0D || kbV != 0.0D) {
                    Vec3 dir = target.position().subtract(player.position());
                    Vec3 flat = new Vec3(dir.x, 0.0D, dir.z);
                    Vec3 n = flat.lengthSqr() > 1.0E-4D ? flat.normalize() : flatLook(player);
                    target.push(n.x * kbH, kbV, n.z * kbH);
                    target.hurtMarked = true;
                }
            }
        }
        if (lifesteal && total > 0.0F) {
            player.heal(Math.min(10.0F, total * 0.25F));
        }
        return total;
    }

    // ==================== 7 BLOODMOON VAMPIRE SKILLS ====================

    /** 1. Bloodbending (Common): Triple rising/falling crimson spiral helix + summons current Bloodborne weapon */
    public static void castBloodbending(ServerPlayer player, ServerLevel level) {
        Stance st = getStance(player);
        String weaponModel = switch (st) {
            case BLADES -> "vfx_bloodborne_dagger.bbmodel";
            case GRIMOIRE -> "vfx_bloodborne_grimoire.bbmodel";
            case NEEDLES -> "vfx_bloodborne_needle.bbmodel";
            case SCYTHE -> "vfx_bloodborne_scythe.bbmodel";
        };
        double oy = switch (st) {
            case BLADES -> 2.4D;
            case NEEDLES -> 3.0D;
            case GRIMOIRE, SCYTHE -> 4.0D;
        };
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.7F, 0.75F);
        sendBbVfx(level, weaponModel, "spawn", player.position(), oy, player.getYRot(), 1.0F, 0.6F, 1.0F, player.getId());
        schedule(10, () -> {
            if (player.isAlive()) {
                sendBbVfx(level, weaponModel, "idle", player.position(), oy, player.getYRot(), 1.0F, 4.0F, 1.0F, player.getId());
            }
        });
        // Exact YAML triple helix (r=0.6, 3 strands offset 120°, rising 0..45t then falling 45..90t)
        for (int t = 0; t < 90; t += 2) {
            final int tick = t;
            schedule(t, () -> {
                if (!player.isAlive()) return;
                double yOff = (tick <= 45) ? (0.2D + tick * 0.03D) : (0.2D + (90 - tick) * 0.03D);
                for (int strand = 0; strand < 3; strand++) {
                    double angle = (tick * 0.14D) + strand * (Math.PI * 2.0D / 3.0D);
                    double px = player.getX() + Math.cos(angle) * 0.6D;
                    double py = player.getY() + yOff;
                    double pz = player.getZ() + Math.sin(angle) * 0.6D;
                    level.sendParticles(BLOOD_DUST, px, py, pz, 2, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            });
        }
        shake(level, player.position(), 10.0D, 0.40F, 0.14F);
    }

    /** 2. Bloodborne Blades (Rare): Switch stance to BLADES + twin diagonal blood slashes */
    public static void castBlades(ServerPlayer player, ServerLevel level) {
        PLAYER_STANCE.put(player.getUUID(), Stance.BLADES);
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        player.setDeltaMovement(fwd.x * 0.75D, 0.08D, fwd.z * 0.75D);
        player.hurtMarked = true;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.8F, 1.4F);
        sendBbVfx(level, "vfx_bloodborne_dagger.bbmodel", "skill1", player.position(), 1.8D, yaw, 1.0F, 0.8F, 1.1F, player.getId());
        sendBbVfx(level, "vfx_bloodmoon_slash_1.bbmodel", "left-right-diag", player.position().add(fwd.scale(0.8D)), 0.3D, yaw, 1.1F, 0.65F, 1.15F, -1);
        sendBbVfx(level, "vfx_bloodmoon_slash_2.bbmodel", "right-left-diag", player.position().add(fwd.scale(0.8D)), 0.3D, yaw, 1.1F, 0.65F, 1.15F, -1);
        shake(level, player.position(), 14.0D, 0.75F, 0.16F);
        dealDamage(level, player, player.position().add(fwd.scale(2.2D)).add(0, 1, 0), 2.8D, 2.0D, 7.5F, 0.35D, 0.12D, true);
    }

    /** 3. Bloodborne Needles (Rare): Switch stance to NEEDLES + piercing needle barrage */
    public static void castNeedles(ServerPlayer player, ServerLevel level) {
        PLAYER_STANCE.put(player.getUUID(), Stance.NEEDLES);
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        sendBbVfx(level, "vfx_bloodborne_needle.bbmodel", "shooting", player.position(), 1.6D, yaw, 1.1F, 1.0F, 1.2F, player.getId());
        for (int i = 1; i <= 5; i++) {
            final int idx = i;
            schedule(i * 3, () -> {
                if (!player.isAlive()) return;
                Vec3 p = player.position().add(fwd.scale(idx * 1.9D));
                level.playSound(null, p.x, p.y, p.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7F, 1.35F + idx * 0.05F);
                sendBbVfx(level, "vfx_blood_impact_1.bbmodel", "skill", p.add(0, 1.0D, 0), 0.0D, yaw, 0.9F, 0.45F, 1.2F, -1);
                level.sendParticles(BLOOD_BRIGHT, p.x, p.y + 1.0D, p.z, 8, 0.25D, 0.25D, 0.25D, 0.02D);
                dealDamage(level, player, p.add(0, 1, 0), 2.2D, 2.0D, 3.8F, 0.10D, 0.0D, true);
                shake(level, p, 12.0D, 0.35F, 0.08F);
            });
        }
    }

    /** 4. Bloodborne Grimoire (Epic): Switch stance to GRIMOIRE + erupting blood spikes (S -> M -> B) */
    public static void castGrimoire(ServerPlayer player, ServerLevel level) {
        PLAYER_STANCE.put(player.getUUID(), Stance.GRIMOIRE);
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 origin = player.position();
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.7F);
        sendBbVfx(level, "vfx_bloodborne_grimoire.bbmodel", "skill", origin, 2.4D, yaw, 1.0F, 1.4F, 1.0F, player.getId());

        schedule(4, () -> {
            Vec3 p = origin.add(fwd.scale(2.5D));
            sendBbVfx(level, "vfx_blood_spike_s.bbmodel", "skill", p, 0.0D, yaw, 1.0F, 0.9F, 1.1F, -1);
            fracture(level, player, p, 1.8D);
            shake(level, p, 16.0D, 0.85F, 0.18F);
            dealDamage(level, player, p.add(0, 1, 0), 2.4D, 2.5D, 6.0F, 0.15D, 0.35D, true);
        });
        schedule(10, () -> {
            Vec3 p = origin.add(fwd.scale(4.6D));
            sendBbVfx(level, "vfx_blood_spike_m.bbmodel", "skill", p, 0.0D, yaw, 1.05F, 1.0F, 1.1F, -1);
            fracture(level, player, p, 2.6D);
            shake(level, p, 20.0D, 1.25F, 0.22F);
            dealDamage(level, player, p.add(0, 1, 0), 3.0D, 3.0D, 8.0F, 0.18D, 0.50D, true);
        });
        schedule(16, () -> {
            Vec3 p = origin.add(fwd.scale(6.8D));
            level.playSound(null, p.x, p.y, p.z, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 0.85F, 0.75F);
            sendBbVfx(level, "vfx_blood_spike_b.bbmodel", "skill", p, 0.0D, yaw, 1.15F, 1.2F, 1.05F, -1);
            sendBbVfx(level, "vfx_blood_rupture_1.bbmodel", "skill", p, 0.0D, yaw, 1.0F, 1.0F, 1.0F, -1);
            fracture(level, player, p, 3.8D);
            shake(level, p, 26.0D, 1.85F, 0.32F);
            dealDamage(level, player, p.add(0, 1.2D, 0), 4.0D, 3.5D, 11.5F, 0.25D, 0.65D, true);
        });
    }

    /** 5. Bloodborne Scythe (Epic): Switch stance to SCYTHE + spinning blood scythe + bigslash1 */
    public static void castScythe(ServerPlayer player, ServerLevel level) {
        PLAYER_STANCE.put(player.getUUID(), Stance.SCYTHE);
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 c = player.position();
        level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1F, 0.55F);
        sendBbVfx(level, "vfx_bloodborne_scythe.bbmodel", "skill1", c, 1.5D, yaw, 1.0F, 1.2F, 1.1F, player.getId());
        sendBbVfx(level, "vfx_bloodborne_scythe_spin.bbmodel", "skill1", c, 0.8D, yaw, 1.1F, 1.2F, 1.15F, player.getId());
        schedule(6, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = player.position().add(fwd.scale(2.0D));
            sendBbVfx(level, "vfx_bloodmoon_slash_3.bbmodel", "bigslash1", hitPos, 0.4D, yaw, 1.2F, 0.75F, 1.1F, -1);
            sendBbVfx(level, "vfx_blood_rupture_2.bbmodel", "skill", hitPos, 0.0D, yaw, 1.0F, 0.9F, 1.0F, -1);
            fracture(level, player, hitPos, 3.4D);
            shake(level, hitPos, 24.0D, 1.65F, 0.28F);
            dealDamage(level, player, hitPos.add(0, 1, 0), 4.4D, 2.5D, 11.5F, 0.65D, 0.22D, true);
        });
    }

    /** 6. Bloodmoon Combo (Legendary): Full 3-hit slash -> thrust -> dash+bigslash2 blood combo */
    public static void castBloodmoonCombo(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();

        // Hit 1: diag slash
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 0.65F);
        sendBbVfx(level, "vfx_bloodmoon_slash_1.bbmodel", "left-right-diag", player.position().add(fwd.scale(0.6D)), 0.3D, yaw, 1.15F, 0.65F, 1.15F, -1);
        shake(level, player.position(), 14.0D, 0.65F, 0.14F);
        dealDamage(level, player, player.position().add(fwd.scale(2.4D)).add(0, 1, 0), 3.0D, 2.0D, 6.0F, 0.25D, 0.08D, true);

        // Hit 2 (8t): thrust
        schedule(8, () -> {
            if (!player.isAlive()) return;
            Vec3 f2 = flatLook(player);
            float y2 = player.getYRot();
            player.setDeltaMovement(f2.x * 0.7D, 0.05D, f2.z * 0.7D);
            player.hurtMarked = true;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.9F, 1.0F);
            sendBbVfx(level, "vfx_bloodmoon_thrust_1.bbmodel", "skill", player.position().add(f2.scale(2.0D)), 1.0D, y2, 1.15F, 0.6F, 1.15F, -1);
            shake(level, player.position(), 16.0D, 0.90F, 0.16F);
            dealDamage(level, player, player.position().add(f2.scale(2.8D)).add(0, 1, 0), 3.0D, 2.0D, 7.5F, 0.45D, 0.12D, true);
        });

        // Hit 3 (16t): dash + bigslash2 + rupture + fracture
        schedule(16, () -> {
            if (!player.isAlive()) return;
            Vec3 f3 = flatLook(player);
            float y3 = player.getYRot();
            Vec3 hitPos = player.position().add(f3.scale(2.6D));
            player.setDeltaMovement(-f3.x * 0.55D, 0.12D, -f3.z * 0.55D);
            player.hurtMarked = true;
            level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.9F, 1.3F);
            level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.9F, 1.2F);
            sendBbVfx(level, "vfx_bloodmoon_dash.bbmodel", "skill", player.position(), 0.2D, y3, 1.1F, 0.7F, 1.1F, -1);
            sendBbVfx(level, "vfx_bloodmoon_slash_4.bbmodel", "bigslash2", hitPos, 0.35D, y3, 1.3F, 0.85F, 1.05F, -1);
            sendBbVfx(level, "vfx_blood_impact_2.bbmodel", "skill", hitPos.add(0, 1.0D, 0), 0.0D, y3, 1.2F, 0.6F, 1.1F, -1);
            fracture(level, player, hitPos, 4.0D);
            shake(level, hitPos, 28.0D, 2.05F, 0.34F);
            dealDamage(level, player, hitPos.add(0, 1, 0), 4.5D, 2.6D, 13.0F, 0.95D, 0.28D, true);
        });
    }

    /** 7. Vampiric Surge (Legendary): Blood transform + meteor + bat swarm + lifesteal spike nova */
    public static void castVampiricSurge(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        float yaw = player.getYRot();
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 0, false, false));
        level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.85F, 0.95F);
        sendBbVfx(level, "vfx_blood_transform.bbmodel", "transform", c, 0.0D, yaw, 1.25F, 1.5F, 1.0F, player.getId());
        sendBbVfx(level, "vfx_blood_meteor.bbmodel", "spawn", c.add(0, 4.5D, 0), 0.0D, yaw, 1.2F, 1.2F, 1.0F, -1);
        for (int b = 0; b < 4; b++) {
            double ang = b * Math.PI * 0.5D;
            Vec3 bp = c.add(Math.cos(ang) * 2.2D, 1.5D, Math.sin(ang) * 2.2D);
            sendBbVfx(level, "vfx_blood_bat.bbmodel", "loop", bp, 0.0D, (float) Math.toDegrees(ang), 1.0F, 2.8F, 1.1F, -1);
        }
        schedule(14, () -> {
            if (!player.isAlive()) return;
            Vec3 ic = player.position();
            level.playSound(null, ic.x, ic.y, ic.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.1F, 0.72F);
            spawnRing(level, ic.add(0, 0.2D, 0), 5.5D, 48, BLOOD_BRIGHT);
            level.sendParticles(ParticleTypes.EXPLOSION, ic.x, ic.y + 0.5D, ic.z, 2, 0.6D, 0.2D, 0.6D, 0.0D);
            sendBbVfx(level, "vfx_blood_rupture_1.bbmodel", "skill", ic, 0.0D, yaw, 1.35F, 1.1F, 1.0F, -1);
            sendBbVfx(level, "vfx_blood_spike_b.bbmodel", "skill", ic.add(2.5D, 0, 0), 0.0D, 0.0F, 1.1F, 1.1F, 1.0F, -1);
            sendBbVfx(level, "vfx_blood_spike_b.bbmodel", "skill", ic.add(-2.5D, 0, 0), 0.0D, 180.0F, 1.1F, 1.1F, 1.0F, -1);
            fracture(level, player, ic, 5.2D);
            shake(level, ic, 32.0D, 2.40F, 0.42F);
            dealDamage(level, player, ic.add(0, 1.2D, 0), 6.0D, 3.5D, 15.0F, 0.85D, 0.40D, true);
        });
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
}
