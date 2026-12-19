package yesman.epicfight.world.activeskill;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.registry.entries.EpicFightItems;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native NeoForge implementation of all 7 Awakened Cleric skills using real converted 3D .bbmodel
 * ItemDisplay VFX (fullbright, scaled to world size), 16 imported .ogg sounds, holy particles,
 * healing/cleanse/invincibility mechanics, and Epic Fight animations.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class AwakenedClericVfxManager {
    // Exact custom_model_data IDs matching assets/epicfight/models/item/awakened_cleric_vfx.json
    private static final int CMD_BELL = 1;
    private static final int CMD_BELL_SHIELD = 2;
    private static final int CMD_CRUCIFORM = 3;
    private static final int CMD_CATHEDRAL = 4;
    private static final int CMD_CATHEDRAL_WINGS = 5;
    private static final int CMD_DIVINE_REV = 6;
    private static final int CMD_ORBS = 7;
    private static final int[] CMD_SACRED_COMBO = { 8, 9, 10, 11, 12, 13, 14, 15 };
    private static final int CMD_SANCTUARY_BEAM = 16;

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

    private static final List<ActiveModel> MODELS = new ArrayList<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static final Map<UUID, Long> INVINCIBLE_UNTIL = new ConcurrentHashMap<>();

    private AwakenedClericVfxManager() {}

    private static final class ActiveModel {
        final Display.ItemDisplay entity;
        final int[] frames;
        final int ticksPerFrame;
        final int lifetimeTicks;
        final float spinDegPerTick;
        float yaw;
        int tick = 0;

        ActiveModel(Display.ItemDisplay entity, float yaw, int[] frames, int ticksPerFrame, int lifetimeTicks, float spinDegPerTick) {
            this.entity = entity;
            this.yaw = yaw;
            this.frames = frames;
            this.ticksPerFrame = Math.max(1, ticksPerFrame);
            this.lifetimeTicks = lifetimeTicks;
            this.spinDegPerTick = spinDegPerTick;
        }

        boolean step() {
            if (this.entity.isRemoved() || !this.entity.isAlive()) {
                return true;
            }
            this.tick++;
            if (this.tick >= this.lifetimeTicks) {
                this.entity.discard();
                return true;
            }
            if (this.spinDegPerTick != 0.0F) {
                this.yaw += this.spinDegPerTick;
                this.entity.setYRot(this.yaw);
            }
            if (this.frames.length > 1 && this.tick % this.ticksPerFrame == 0) {
                int fIdx = Math.min(this.frames.length - 1, this.tick / this.ticksPerFrame);
                this.entity.getSlot(0).set(makeVfxStack(this.frames[fIdx]));
            }
            return false;
        }
    }

    private static final class ScheduledTask {
        int ticksLeft;
        final Runnable action;

        ScheduledTask(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    private static ItemStack makeVfxStack(int cmd) {
        ItemStack stack = new ItemStack(EpicFightItems.AWAKENED_CLERIC_VFX.get());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(cmd));
        return stack;
    }

    private static Display.ItemDisplay spawnModel(ServerLevel level, Vec3 pos, float yaw, float scale, int[] frames, int ticksPerFrame, int lifetimeTicks, float spinDegPerTick) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) return null;

        CompoundTag nbt = new CompoundTag();
        nbt.putString("item_display", "fixed");
        nbt.putFloat("view_range", 3.0F);
        CompoundTag bright = new CompoundTag();
        bright.putInt("block", 15);
        bright.putInt("sky", 15);
        nbt.put("brightness", bright);
        CompoundTag transform = new CompoundTag();
        ListTag zero = new ListTag();
        zero.add(FloatTag.valueOf(0.0F));
        zero.add(FloatTag.valueOf(0.0F));
        zero.add(FloatTag.valueOf(0.0F));
        transform.put("translation", zero);
        ListTag identity = new ListTag();
        identity.add(FloatTag.valueOf(0.0F));
        identity.add(FloatTag.valueOf(0.0F));
        identity.add(FloatTag.valueOf(0.0F));
        identity.add(FloatTag.valueOf(1.0F));
        transform.put("left_rotation", identity);
        transform.put("right_rotation", identity.copy());
        ListTag scl = new ListTag();
        scl.add(FloatTag.valueOf(scale));
        scl.add(FloatTag.valueOf(scale));
        scl.add(FloatTag.valueOf(scale));
        transform.put("scale", scl);
        nbt.put("transformation", transform);
        display.load(nbt);

        display.setPos(pos.x, pos.y, pos.z);
        display.setYRot(yaw);
        display.setXRot(0.0F);
        display.getSlot(0).set(makeVfxStack(frames[0]));
        display.setNoGravity(true);
        display.setInvulnerable(true);
        level.addFreshEntity(display);

        synchronized (MODELS) {
            MODELS.add(new ActiveModel(display, yaw, frames, ticksPerFrame, lifetimeTicks, spinDegPerTick));
        }
        return display;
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

    // ==================== 7 AWAKENED CLERIC SKILLS (with real 3D models) ====================

    public static void castSacredCombo(ServerPlayer player, ServerLevel level) {
        int[] hits = { 0, 7, 14 };
        for (int i = 0; i < hits.length; i++) {
            final int idx = i;
            schedule(hits[i], () -> {
                if (!player.isAlive()) return;
                Vec3 fwd = flatLook(player);
                Vec3 pos = player.position().add(fwd.scale(2.1D)).add(0.0D, 1.3D, 0.0D);
                playSound(level, player.getX(), player.getY(), player.getZ(), "mace_swing", 0.9F, 0.95F + idx * 0.1F);
                spawnModel(level, pos, player.getYRot() + 180.0F, 1.7F, CMD_SACRED_COMBO, 1, 10, 0.0F);
                damageEnemies(level, player, pos, 2.6D, 1.9D, 4.0F + idx, 0.08D, 0);
            });
        }
        schedule(21, () -> {
            if (!player.isAlive()) return;
            Vec3 pos = player.position().add(flatLook(player).scale(2.4D)).add(0.0D, 1.1D, 0.0D);
            playSound(level, pos.x, pos.y, pos.z, "holy_impact", 1.15F, 1.0F);
            spawnModel(level, pos, player.getYRot() + 180.0F, 2.1F, CMD_SACRED_COMBO, 1, 12, 0.0F);
            spawnRing(level, player.position().add(0.0D, 0.3D, 0.0D), 2.8D, 22, HOLY_GOLD);
            damageEnemies(level, player, pos, 3.0D, 2.0D, 6.5F, 0.22D, 20);
            healAndBuffAllies(level, player, player.position(), 4.0D, 3.0F);
        });
    }

    public static void castDivineRevelation(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 start = player.position().add(0.0D, 1.25D, 0.0D);
        playSound(level, start.x, start.y, start.z, "holy_wave_x", 1.05F, 1.0F);
        Display.ItemDisplay wave = spawnModel(level, start.add(fwd.scale(1.5D)), yaw, 2.0F, new int[]{ CMD_DIVINE_REV }, 1, 20, 0.0F);
        spawnRing(level, player.position().add(0.0D, 0.2D, 0.0D), 2.0D, 24, HOLY_GOLD);
        for (int i = 1; i <= 8; i++) {
            final int step = i;
            schedule(i * 2, () -> {
                if (!player.isAlive()) return;
                Vec3 wavePos = start.add(fwd.scale(1.5D + step * 1.45D));
                if (wave != null && wave.isAlive()) {
                    wave.setPos(wavePos.x, wavePos.y, wavePos.z);
                }
                level.sendParticles(HOLY_GOLD, wavePos.x, wavePos.y, wavePos.z, 8, 0.7D, 0.45D, 0.7D, 0.0D);
                damageEnemies(level, player, wavePos, 2.4D, 2.0D, 5.5F, 0.10D, 35);
                healAndBuffAllies(level, player, wavePos, 2.6D, 2.0F);
            });
        }
    }

    public static void castOrbsOfBenediction(ServerPlayer player, ServerLevel level) {
        playSound(level, player.getX(), player.getY(), player.getZ(), "orbs", 1.05F, 1.0F);
        Display.ItemDisplay orbs = spawnModel(level, player.position().add(0.0D, 1.4D, 0.0D), player.getYRot(), 1.6F, new int[]{ CMD_ORBS }, 1, 80, 9.0F);
        for (int t = 0; t <= 80; t += 4) {
            final int tick = t;
            schedule(t, () -> {
                if (!player.isAlive()) return;
                if (orbs != null && orbs.isAlive()) {
                    orbs.setPos(player.getX(), player.getY() + 1.4D + Math.sin(tick * 0.12D) * 0.18D, player.getZ());
                }
                level.sendParticles(HOLY_HEAL, player.getX(), player.getY() + 1.1D, player.getZ(), 4, 1.1D, 0.3D, 1.1D, 0.0D);
                if (tick % 20 == 0) {
                    healAndBuffAllies(level, player, player.position(), 4.5D, 2.5F);
                }
            });
        }
    }

    public static void castCruciformJudgement(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        Vec3 origin = player.position().add(0.0D, 1.5D, 0.0D);
        playSound(level, origin.x, origin.y, origin.z, "holy_summon", 1.05F, 1.05F);
        Display.ItemDisplay cross = spawnModel(level, origin.add(fwd.scale(1.6D)), yaw, 2.6F, new int[]{ CMD_CRUCIFORM }, 1, 34, 4.0F);
        for (int s = 1; s <= 5; s++) {
            final int step = s;
            schedule(s * 2, () -> {
                if (!player.isAlive()) return;
                Vec3 p = origin.add(fwd.scale(1.6D + step * 1.25D));
                if (cross != null && cross.isAlive()) {
                    cross.setPos(p.x, p.y, p.z);
                }
                level.sendParticles(HOLY_GOLD, p.x, p.y, p.z, 8, 0.35D, 0.35D, 0.35D, 0.0D);
            });
        }
        schedule(12, () -> {
            if (!player.isAlive()) return;
            Vec3 impact = player.position().add(fwd.scale(7.5D));
            playSound(level, impact.x, impact.y, impact.z, "holy_explosion", 1.35F, 0.95F);
            spawnRing(level, impact.add(0.0D, 0.25D, 0.0D), 4.2D, 32, HOLY_GOLD);
            level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y + 1.5D, impact.z, 22, 1.5D, 1.6D, 1.5D, 0.08D);
            damageEnemies(level, player, impact, 4.8D, 3.5D, 12.5F, 0.45D, 40);
        });
    }

    public static void castBellOfAbsolution(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        float yaw = player.getYRot();
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.2F, 0.92F);
        spawnModel(level, c.add(0.0D, 3.6D, 0.0D), yaw, 2.2F, new int[]{ CMD_BELL }, 1, 56, 3.0F);
        schedule(2, () -> {
            if (!player.isAlive()) return;
            playSound(level, c.x, c.y, c.z, "orbs", 1.1F, 1.05F);
            spawnRing(level, c.add(0.0D, 0.3D, 0.0D), 3.2D, 30, HOLY_HEAL);
            healAndBuffAllies(level, player, c, 5.5D, 5.0F);
        });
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
        schedule(26, () -> {
            if (!player.isAlive()) return;
            INVINCIBLE_UNTIL.put(player.getUUID(), level.getGameTime() + 50L);
            playSound(level, c.x, c.y, c.z, "holy_explosion", 1.25F, 1.1F);
            Display.ItemDisplay shield = spawnModel(level, player.position().add(0.0D, 1.1D, 0.0D), yaw, 1.8F, new int[]{ CMD_BELL_SHIELD }, 1, 50, 6.0F);
            for (int t = 2; t <= 48; t += 2) {
                schedule(t, () -> {
                    if (shield != null && shield.isAlive() && player.isAlive()) {
                        shield.setPos(player.getX(), player.getY() + 1.1D, player.getZ());
                    }
                });
            }
            spawnRing(level, c.add(0.0D, 0.8D, 0.0D), 5.6D, 42, HOLY_GOLD);
            damageEnemies(level, player, c, 5.8D, 2.8D, 8.5F, 0.35D, 30);
        });
    }

    public static void castSanctuaryBeam(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 targetCenter = player.position().add(fwd.scale(5.0D));
        playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "stream_loop", 1.25F, 1.0F);
        spawnModel(level, targetCenter.add(0.0D, 4.5D, 0.0D), player.getYRot(), 3.6F, new int[]{ CMD_SANCTUARY_BEAM }, 1, 46, 5.0F);
        for (int t = 0; t <= 40; t += 8) {
            schedule(t, () -> {
                if (!player.isAlive()) return;
                playSound(level, targetCenter.x, targetCenter.y, targetCenter.z, "holy_impact", 0.85F, 1.1F);
                spawnRing(level, targetCenter.add(0.0D, 0.3D, 0.0D), 2.5D, 20, HOLY_GOLD);
                damageEnemies(level, player, targetCenter, 3.8D, 5.0D, 4.5F, 0.08D, 20);
                healAndBuffAllies(level, player, targetCenter, 4.2D, 2.0F);
            });
        }
    }

    public static void castDivineCathedral(ServerPlayer player, ServerLevel level) {
        Vec3 c = player.position();
        float yaw = player.getYRot();
        player.setDeltaMovement(0.0D, 0.48D, 0.0D);
        player.hurtMarked = true;
        playSound(level, c.x, c.y, c.z, "holy_summon", 1.4F, 0.82F);
        spawnModel(level, c.add(0.0D, 4.2D, 0.0D), yaw, 4.2F, new int[]{ CMD_CATHEDRAL }, 1, 60, 1.2F);
        spawnModel(level, c.add(0.0D, 2.1D, 0.0D), yaw, 3.0F, new int[]{ CMD_CATHEDRAL_WINGS }, 1, 60, 0.0F);
        spawnRing(level, c.add(0.0D, 0.2D, 0.0D), 6.5D, 48, HOLY_GOLD);

        for (int w = 1; w <= 5; w++) {
            final int wave = w;
            schedule(w * 8, () -> {
                if (!player.isAlive()) return;
                playSound(level, c.x, c.y, c.z, wave == 5 ? "explosion_big" : "holy_explosion", 1.2F, 0.9F + wave * 0.05F);
                spawnRing(level, c.add(0.0D, 0.3D + wave * 0.3D, 0.0D), 2.0D + wave * 1.3D, 36, HOLY_GOLD);
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 4.5D, c.z, 22, 4.0D, 1.5D, 4.0D, 0.10D);
                damageEnemies(level, player, c, 7.2D, 4.5D, wave == 5 ? 10.0F : 4.2F, 0.20D, 30);
                healAndBuffAllies(level, player, c, 7.2D, 2.5F);
            });
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        synchronized (MODELS) {
            Iterator<ActiveModel> it = MODELS.iterator();
            while (it.hasNext()) {
                if (it.next().step()) {
                    it.remove();
                }
            }
        }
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
