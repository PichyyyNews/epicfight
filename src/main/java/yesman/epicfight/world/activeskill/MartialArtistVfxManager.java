package yesman.epicfight.world.activeskill;

import net.minecraft.core.component.DataComponents;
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
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.registry.entries.EpicFightItems;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plays animated 3D VFX sequences (Display.ItemDisplay using martial_artist_vfx custom_model_data),
 * imported .ogg sound effects, particles, and timed multi-hit/buff logic for all 7 Martial Artist skills.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class MartialArtistVfxManager {
    // Exact custom_model_data ranges matching assets/epicfight/models/item/martial_artist_vfx.json
    public static final int[] AGILE_STRIKE = { 1, 2, 3, 4 };
    public static final int[] BASIC_STRIKE = { 5, 6, 7, 8, 9, 10 };
    public static final int[] BLUE_BASIC_STRIKE = { 11, 12, 13, 14, 15, 16 };
    public static final int[] BLUE_STRIKE = { 17, 18, 19, 20, 21, 22 };
    public static final int[] BLUE_STRIKE_SLASH = { 23, 24, 25, 26, 27, 28 };
    public static final int[] BLUE_UPPERCUT = { 29, 30, 31, 32, 33, 34 };
    public static final int[] DEADLY_SQUASH = { 35, 36, 37, 38 };
    public static final int[] DIVING_STRIKE_RUPTURE = { 39, 40, 41, 42, 43, 44 };
    public static final int[] EVASION = { 45, 46, 47, 48 };
    public static final int[] MULTI_STRIKE_1 = { 49, 50, 51, 52 };
    public static final int[] MULTI_STRIKE_2 = { 53, 54, 55, 56 };
    public static final int[] MULTI_STRIKE_3 = { 57, 58, 59, 60 };
    public static final int[] MULTI_STRIKE_4 = { 61, 62, 63, 64 };
    public static final int[] STRIKE = { 65, 66, 67, 68, 69, 70 };
    public static final int[] STRIKE_SLASH = { 71, 72, 73, 74, 75, 76 };
    public static final int[] UPPERCUT = { 77, 78, 79, 80, 81, 82 };

    private static final List<ActiveVfx> ACTIVE_VFX = new ArrayList<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static final Map<UUID, Long> EVASION_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FALL_IMMUNE_UNTIL = new ConcurrentHashMap<>();

    private MartialArtistVfxManager() {}

    private static final class ActiveVfx {
        final Display.ItemDisplay entity;
        final int[] frames;
        final int ticksPerFrame;
        int tick = 0;

        ActiveVfx(Display.ItemDisplay entity, int[] frames, int ticksPerFrame) {
            this.entity = entity;
            this.frames = frames;
            this.ticksPerFrame = Math.max(1, ticksPerFrame);
        }

        boolean step() {
            if (this.entity.isRemoved() || !this.entity.isAlive()) {
                return true;
            }
            this.tick++;
            int frameIdx = this.tick / this.ticksPerFrame;
            if (frameIdx >= this.frames.length) {
                this.entity.discard();
                return true;
            }
            if (this.tick % this.ticksPerFrame == 0) {
                this.entity.getSlot(0).set(makeVfxStack(this.frames[frameIdx]));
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
        ItemStack stack = new ItemStack(EpicFightItems.MARTIAL_ARTIST_VFX.get());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(cmd));
        return stack;
    }

    public static void playSound(ServerLevel level, double x, double y, double z, String name, float volume, float pitch) {
        ResourceLocation id = EpicFightMod.identifier("martial_artist." + name);
        level.playSound(null, x, y, z, SoundEvent.createVariableRangeEvent(id), SoundSource.PLAYERS, volume, pitch);
    }

    public static void spawnVfx(ServerLevel level, Vec3 pos, float yaw, float pitch, float scale, int[] frames, int ticksPerFrame) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) return;
        CompoundTag nbt = new CompoundTag();
        nbt.putString("item_display", "fixed");
        nbt.putFloat("view_range", 2.0F);
        CompoundTag bright = new CompoundTag();
        bright.putInt("block", 15);
        bright.putInt("sky", 15);
        nbt.put("brightness", bright);
        CompoundTag transform = new CompoundTag();
        ListTag trans = new ListTag();
        trans.add(FloatTag.valueOf(0.0F));
        trans.add(FloatTag.valueOf(0.0F));
        trans.add(FloatTag.valueOf(0.0F));
        transform.put("translation", trans);
        ListTag leftRot = new ListTag();
        leftRot.add(FloatTag.valueOf(0.0F));
        leftRot.add(FloatTag.valueOf(0.0F));
        leftRot.add(FloatTag.valueOf(0.0F));
        leftRot.add(FloatTag.valueOf(1.0F));
        transform.put("left_rotation", leftRot);
        ListTag rightRot = new ListTag();
        rightRot.add(FloatTag.valueOf(0.0F));
        rightRot.add(FloatTag.valueOf(0.0F));
        rightRot.add(FloatTag.valueOf(0.0F));
        rightRot.add(FloatTag.valueOf(1.0F));
        transform.put("right_rotation", rightRot);
        ListTag scl = new ListTag();
        scl.add(FloatTag.valueOf(scale));
        scl.add(FloatTag.valueOf(scale));
        scl.add(FloatTag.valueOf(scale));
        transform.put("scale", scl);
        nbt.put("transformation", transform);
        display.load(nbt);
        display.setPos(pos.x, pos.y, pos.z);
        display.setYRot(yaw);
        display.setXRot(pitch);
        display.getSlot(0).set(makeVfxStack(frames[0]));
        display.setNoGravity(true);
        display.setInvulnerable(true);
        level.addFreshEntity(display);
        synchronized (ACTIVE_VFX) {
            ACTIVE_VFX.add(new ActiveVfx(display, frames, ticksPerFrame));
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

    private static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        return flat.lengthSqr() > 1.0E-4D ? flat.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
    }

    private static Vec3 sideOffset(Vec3 flatLook, double rightOffset) {
        return new Vec3(-flatLook.z * rightOffset, 0.0D, flatLook.x * rightOffset);
    }

    private static void dealAreaDamage(ServerLevel level, ServerPlayer player, Vec3 center, double radiusH, double radiusV, float dmg, double kbH, double kbV) {
        AABB box = new AABB(center.x - radiusH, center.y - radiusV, center.z - radiusH, center.x + radiusH, center.y + radiusV, center.z + radiusH);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
            target.hurt(player.damageSources().playerAttack(player), dmg);
            if (kbH != 0.0D || kbV != 0.0D) {
                Vec3 dir = target.position().subtract(player.position());
                Vec3 flat = new Vec3(dir.x, 0.0D, dir.z);
                Vec3 n = flat.lengthSqr() > 1.0E-4D ? flat.normalize() : flatLook(player);
                target.push(n.x * kbH, kbV, n.z * kbH);
                target.hurtMarked = true;
            }
        }
    }

    // ==================== 7 MARTIAL ARTIST SKILLS ====================

    public static void castEvasion(ServerPlayer player, ServerLevel level) {
        long now = level.getGameTime();
        EVASION_UNTIL.put(player.getUUID(), now + 18L); // 0.9s dodge window
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(-fwd.x * 0.65D, 0.14D, -fwd.z * 0.65D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "evasion", 1.0F, 1.0F);
        spawnVfx(level, player.position().add(0.0D, 1.0D, 0.0D), player.getYRot(), 0.0F, 2.2F, EVASION, 2);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.4D, player.getZ(), 10, 0.35D, 0.25D, 0.35D, 0.04D);
    }

    public static void castDoubleStrike(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        // Hit 1: Red strike
        playSound(level, player.getX(), player.getY(), player.getZ(), "small_swing", 1.0F, 1.0F);
        spawnVfx(level, player.position().add(fwd.scale(2.6D)).add(sideOffset(fwd, 0.35D)).add(0.0D, 1.25D, 0.0D), yaw, 0.0F, 2.4F, STRIKE_SLASH, 1);
        schedule(3, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = player.position().add(fwd.scale(2.4D)).add(0.0D, 1.0D, 0.0D);
            playSound(level, hitPos.x, hitPos.y, hitPos.z, "small_punch", 1.0F, 1.0F);
            spawnVfx(level, hitPos, yaw, 0.0F, 2.1F, BASIC_STRIKE, 1);
            dealAreaDamage(level, player, hitPos, 2.1D, 1.5D, 4.5F, 0.25D, 0.08D);
            level.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 6, 0.3D, 0.25D, 0.3D, 0.05D);
        });

        // Hit 2: Blue strike
        schedule(5, () -> {
            if (!player.isAlive()) return;
            Vec3 f2 = flatLook(player);
            float y2 = player.getYRot();
            playSound(level, player.getX(), player.getY(), player.getZ(), "small_swing", 1.0F, 1.12F);
            spawnVfx(level, player.position().add(f2.scale(2.6D)).add(sideOffset(f2, -0.45D)).add(0.0D, 1.05D, 0.0D), y2, 0.0F, 2.4F, BLUE_STRIKE_SLASH, 1);
            schedule(3, () -> {
                if (!player.isAlive()) return;
                Vec3 hitPos = player.position().add(f2.scale(2.4D)).add(0.0D, 1.0D, 0.0D);
                playSound(level, hitPos.x, hitPos.y, hitPos.z, "small_punch", 1.0F, 1.08F);
                spawnVfx(level, hitPos, y2, 0.0F, 2.2F, BLUE_BASIC_STRIKE, 1);
                dealAreaDamage(level, player, hitPos, 2.2D, 1.5D, 5.0F, 0.35D, 0.12D);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, hitPos.y, hitPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            });
        });
    }

    public static void castAgileStrike(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        player.setDeltaMovement(fwd.x * 1.35D, 0.12D, fwd.z * 1.35D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "agile_strike_dash", 1.0F, 1.0F);
        schedule(3, () -> {
            if (!player.isAlive()) return;
            spawnVfx(level, player.position().add(0.0D, 1.0D, 0.0D), yaw, 0.0F, 2.8F, AGILE_STRIKE, 1);
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.3D, player.getZ(), 8, 0.3D, 0.2D, 0.3D, 0.05D);
        });
        schedule(5, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = player.position().add(flatLook(player).scale(2.2D)).add(0.0D, 1.0D, 0.0D);
            playSound(level, hitPos.x, hitPos.y, hitPos.z, "big_punch", 1.15F, 1.0F);
            spawnVfx(level, hitPos, player.getYRot(), 0.0F, 2.7F, STRIKE, 1);
            dealAreaDamage(level, player, hitPos, 2.4D, 2.0D, 7.5F, 1.05D, 0.35D);
            level.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 12, 0.4D, 0.3D, 0.4D, 0.12D);
        });
    }

    public static void castUppercut(ServerPlayer player, ServerLevel level) {
        FALL_IMMUNE_UNTIL.put(player.getUUID(), level.getGameTime() + 45L);
        Vec3 fwd = flatLook(player);
        float yaw = player.getYRot();
        player.setDeltaMovement(fwd.x * 0.25D, 0.72D, fwd.z * 0.25D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "uppercut_swing", 1.0F, 1.0F);
        spawnVfx(level, player.position().add(fwd.scale(1.0D)).add(0.0D, 1.2D, 0.0D), yaw, 0.0F, 2.8F, UPPERCUT, 1);
        schedule(4, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = player.position().add(flatLook(player).scale(1.8D)).add(0.0D, 1.2D, 0.0D);
            playSound(level, hitPos.x, hitPos.y, hitPos.z, "small_punch", 1.0F, 1.0F);
            playSound(level, hitPos.x, hitPos.y, hitPos.z, "uppercut_punch", 1.3F, 1.0F);
            spawnVfx(level, hitPos.add(0.0D, 0.6D, 0.0D), player.getYRot(), 0.0F, 2.6F, BLUE_UPPERCUT, 1);
            dealAreaDamage(level, player, hitPos, 2.3D, 2.4D, 8.0F, 0.12D, 0.85D);
            level.sendParticles(ParticleTypes.EXPLOSION, hitPos.x, hitPos.y, hitPos.z, 1, 0.1D, 0.1D, 0.1D, 0.0D);
        });
    }

    public static void castDivingStrike(ServerPlayer player, ServerLevel level) {
        FALL_IMMUNE_UNTIL.put(player.getUUID(), level.getGameTime() + 45L);
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(fwd.x * 0.85D, -0.85D, fwd.z * 0.85D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "diving_strike_swing", 1.1F, 1.0F);
        schedule(5, () -> {
            if (!player.isAlive()) return;
            Vec3 impact = player.position();
            playSound(level, impact.x, impact.y, impact.z, "diving_strike_smash", 1.4F, 0.95F);
            spawnVfx(level, impact.add(0.0D, 0.35D, 0.0D), player.getYRot(), 0.0F, 3.6F, DIVING_STRIKE_RUPTURE, 2);
            level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.2D, impact.z, 2, 0.5D, 0.1D, 0.5D, 0.0D);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, impact.x, impact.y + 0.2D, impact.z, 14, 1.3D, 0.2D, 1.3D, 0.04D);
            dealAreaDamage(level, player, impact, 4.0D, 2.2D, 10.5F, 0.35D, -0.45D);
        });
    }

    public static void castDeadlySquash(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        Vec3 targetPos = player.position().add(fwd.scale(5.5D));
        float yaw = player.getYRot();
        playSound(level, player.getX(), player.getY(), player.getZ(), "deadly_squash_swing", 1.1F, 1.0F);
        schedule(6, () -> {
            if (!player.isAlive()) return;
            spawnVfx(level, targetPos.add(0.0D, 2.4D, 0.0D), yaw, 0.0F, 4.2F, DEADLY_SQUASH, 3);
            playSound(level, targetPos.x, targetPos.y, targetPos.z, "deadly_squash_punch", 1.2F, 0.95F);
        });
        schedule(14, () -> {
            if (!player.isAlive()) return;
            playSound(level, targetPos.x, targetPos.y, targetPos.z, "deadly_squash_smash", 1.5F, 0.85F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, targetPos.x, targetPos.y + 0.3D, targetPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, targetPos.x, targetPos.y + 0.2D, targetPos.z, 18, 1.6D, 0.25D, 1.6D, 0.05D);
            AABB area = new AABB(targetPos.x - 4.8D, targetPos.y - 2.0D, targetPos.z - 4.8D, targetPos.x + 4.8D, targetPos.y + 3.5D, targetPos.z + 4.8D);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
                target.hurt(player.damageSources().playerAttack(player), 14.0F);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, false));
                target.push(0.0D, -0.55D, 0.0D);
                target.hurtMarked = true;
            }
        });
    }

    public static void castMultiStrike(ServerPlayer player, ServerLevel level) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 42, 4, false, false));
        int[] shadowCycle = { 1, 2, 1, 2, 1, 2, 1, 2 };
        int t = 0;
        for (int i = 0; i < shadowCycle.length; i++) {
            final int step = i;
            final boolean isRed = (i % 2 == 0);
            t += 3;
            schedule(t, () -> {
                if (!player.isAlive()) return;
                Vec3 fwd = flatLook(player);
                float yaw = player.getYRot();
                Vec3 side = sideOffset(fwd, isRed ? 0.35D : -0.45D);
                Vec3 fxPos = player.position().add(fwd.scale(2.9D)).add(side).add(0.0D, isRed ? 1.25D : 1.0D, 0.0D);
                Vec3 shadowPos = player.position().add(fwd.scale(1.1D)).add(0.0D, 1.0D, 0.0D);
                playSound(level, fxPos.x, fxPos.y, fxPos.z, "multi_strike_small", 0.85F, 0.95F + (step * 0.03F));
                spawnVfx(level, fxPos, yaw, 0.0F, 2.3F, isRed ? STRIKE_SLASH : BLUE_STRIKE_SLASH, 1);
                spawnVfx(level, shadowPos, yaw, 0.0F, 1.9F, isRed ? MULTI_STRIKE_1 : MULTI_STRIKE_2, 1);
                dealAreaDamage(level, player, player.position().add(fwd.scale(2.5D)).add(0.0D, 1.0D, 0.0D), 2.5D, 1.8D, 2.8F, 0.10D, 0.04D);
                level.sendParticles(ParticleTypes.CRIT, fxPos.x, fxPos.y, fxPos.z, 4, 0.35D, 0.25D, 0.35D, 0.08D);
            });
        }
        // Wind-up shadow backstep + massive finisher
        schedule(t + 6, () -> {
            if (!player.isAlive()) return;
            Vec3 fwd = flatLook(player);
            player.setDeltaMovement(-fwd.x * 0.45D, 0.08D, -fwd.z * 0.45D);
            player.hurtMarked = true;
            playSound(level, player.getX(), player.getY(), player.getZ(), "big_swing", 1.0F, 0.95F);
            spawnVfx(level, player.position().add(fwd.scale(1.0D)).add(0.0D, 1.0D, 0.0D), player.getYRot(), 0.0F, 2.2F, MULTI_STRIKE_3, 1);
        });
        schedule(t + 13, () -> {
            if (!player.isAlive()) return;
            Vec3 fwd = flatLook(player);
            float yaw = player.getYRot();
            player.setDeltaMovement(fwd.x * 0.95D, 0.10D, fwd.z * 0.95D);
            player.hurtMarked = true;
            Vec3 hitPos = player.position().add(fwd.scale(3.0D)).add(0.0D, 1.1D, 0.0D);
            playSound(level, hitPos.x, hitPos.y, hitPos.z, "multi_strike_final_punch", 1.35F, 0.95F);
            spawnVfx(level, player.position().add(fwd.scale(1.2D)).add(0.0D, 1.0D, 0.0D), yaw, 0.0F, 2.4F, MULTI_STRIKE_4, 1);
            spawnVfx(level, hitPos, yaw, 0.0F, 3.4F, STRIKE, 1);
            spawnVfx(level, hitPos, yaw, 0.0F, 3.2F, BLUE_STRIKE, 1);
            level.sendParticles(ParticleTypes.EXPLOSION, hitPos.x, hitPos.y, hitPos.z, 2, 0.35D, 0.25D, 0.35D, 0.0D);
            dealAreaDamage(level, player, hitPos, 3.5D, 2.5D, 12.0F, 1.25D, 0.30D);
        });
    }

    // ==================== EVENT HOOKS ====================

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        synchronized (ACTIVE_VFX) {
            Iterator<ActiveVfx> it = ACTIVE_VFX.iterator();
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
        long now = player.level().getGameTime();
        Long evadeUntil = EVASION_UNTIL.get(player.getUUID());
        if (evadeUntil != null && now <= evadeUntil) {
            event.setCanceled(true);
            EVASION_UNTIL.remove(player.getUUID());
            if (player.level() instanceof ServerLevel sl) {
                playSound(sl, player.getX(), player.getY(), player.getZ(), "evasion", 1.15F, 1.15F);
                spawnVfx(sl, player.position().add(0.0D, 1.0D, 0.0D), player.getYRot(), 0.0F, 2.6F, EVASION, 2);
                sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.8D, player.getZ(), 10, 0.3D, 0.3D, 0.3D, 0.05D);
            }
            return;
        }
        Long fallUntil = FALL_IMMUNE_UNTIL.get(player.getUUID());
        if (fallUntil != null && now <= fallUntil && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
        }
    }
}
