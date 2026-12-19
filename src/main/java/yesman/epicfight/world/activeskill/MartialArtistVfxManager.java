package yesman.epicfight.world.activeskill;

import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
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
 * Exact 1:1 port of Martial Artist v1.4 ArmorStand VFX positioning, equipment slot,
 * bone pose rotation, frame-by-frame animation timing, sounds, and multi-hit logic.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class MartialArtistVfxManager {
    // Exact custom_model_data IDs matching assets/epicfight/models/item/martial_artist_vfx.json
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

    private static final int[] TIMING_FAST_6 = { 0, 1, 2, 3, 4, 5 }; // remove at 6
    private static final int[] TIMING_STEP2_4 = { 0, 2, 4, 6 };       // remove at 8
    private static final int[] TIMING_STEP3_4 = { 0, 3, 6, 9 };       // remove at 12
    private static final int[] TIMING_RUPTURE = { 0, 12, 14, 16, 18, 20 }; // remove at 22

    private static final List<ActiveVfx> ACTIVE_VFX = new ArrayList<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static final Map<UUID, Long> EVASION_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FALL_IMMUNE_UNTIL = new ConcurrentHashMap<>();

    private MartialArtistVfxManager() {}

    private static final class ActiveVfx {
        final ArmorStand entity;
        final EquipmentSlot slot;
        final int[] frames;
        final int[] frameTicks;
        final int removeAtTick;
        int tick = 0;

        ActiveVfx(ArmorStand entity, EquipmentSlot slot, int[] frames, int[] frameTicks, int removeAtTick) {
            this.entity = entity;
            this.slot = slot;
            this.frames = frames;
            this.frameTicks = frameTicks;
            this.removeAtTick = removeAtTick;
        }

        boolean step() {
            if (this.entity.isRemoved() || !this.entity.isAlive()) {
                return true;
            }
            this.tick++;
            if (this.tick >= this.removeAtTick) {
                this.entity.discard();
                return true;
            }
            for (int i = 0; i < this.frameTicks.length && i < this.frames.length; i++) {
                if (this.tick == this.frameTicks[i]) {
                    this.entity.setItemSlot(this.slot, makeVfxStack(this.frames[i]));
                }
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

    /**
     * Spawns an invisible marker ArmorStand with exact bone pose and equipment slot,
     * preserving the pack's native display.head / thirdperson_righthand / thirdperson_lefthand transforms.
     */
    private static ArmorStand spawnStandVfx(
            ServerLevel level,
            Vec3 pos,
            float yaw,
            EquipmentSlot slot,
            float rightArmZ,
            float leftArmZ,
            boolean marker,
            int[] frames,
            int[] frameTicks,
            int removeAtTick
    ) {
        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        if (stand == null) return null;

        stand.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        stand.setYBodyRot(yaw);
        stand.setYHeadRot(yaw);
        stand.setInvisible(true);
        stand.setInvulnerable(true);
        stand.setNoGravity(true);
        stand.setSilent(true);
        stand.setNoBasePlate(true);
        stand.setShowArms(true);
        stand.setHeadPose(new Rotations(0.0F, 0.0F, 0.0F));
        stand.setRightArmPose(new Rotations(0.0F, 0.0F, rightArmZ));
        stand.setLeftArmPose(new Rotations(0.0F, 0.0F, leftArmZ));
        if (marker) {
            CompoundTag nbt = new CompoundTag();
            stand.saveWithoutId(nbt);
            nbt.putBoolean("Marker", true);
            stand.load(nbt);
        }
        stand.setItemSlot(slot, makeVfxStack(frames[0]));
        level.addFreshEntity(stand);

        synchronized (ACTIVE_VFX) {
            ACTIVE_VFX.add(new ActiveVfx(stand, slot, frames, frameTicks, removeAtTick));
        }
        return stand;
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

    /** Right-hand side offset matching MythicMobs sideOffset (positive = right). */
    private static Vec3 rightVec(Vec3 flatLook, double sideOffset) {
        return new Vec3(-flatLook.z * sideOffset, 0.0D, flatLook.x * sideOffset);
    }

    private static Vec3 forwardPos(ServerPlayer player, double forward, double yOffset, double sideOffset) {
        Vec3 fwd = flatLook(player);
        return player.position().add(fwd.scale(forward)).add(rightVec(fwd, sideOffset)).add(0.0D, yOffset, 0.0D);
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

    // ==================== 7 MARTIAL ARTIST SKILLS (1:1 from MythicMobs YAML) ====================

    public static void castEvasion(ServerPlayer player, ServerLevel level) {
        EVASION_UNTIL.put(player.getUUID(), level.getGameTime() + 18L);
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(-fwd.x * 0.65D, 0.14D, -fwd.z * 0.65D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "evasion", 1.0F, 1.0F);
        spawnStandVfx(level, player.position(), player.getYRot(), EquipmentSlot.HEAD, 0.0F, 0.0F, true, EVASION, TIMING_STEP3_4, 12);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.4D, player.getZ(), 8, 0.3D, 0.2D, 0.3D, 0.04D);
    }

    public static void castDoubleStrike(ServerPlayer player, ServerLevel level) {
        // Hit 1: Red slash (f=5, y=0.2, side=0.3) + Red hit (f=3) at delay 3
        float yaw1 = player.getYRot();
        playSound(level, player.getX(), player.getY(), player.getZ(), "small_swing", 1.0F, 1.0F);
        spawnStandVfx(level, forwardPos(player, 5.0D, 0.2D, 0.3D), yaw1, EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, STRIKE_SLASH, TIMING_FAST_6, 6);
        schedule(3, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = forwardPos(player, 3.0D, 0.0D, 0.0D);
            playSound(level, player.getX(), player.getY(), player.getZ(), "small_punch", 1.0F, 1.0F);
            spawnStandVfx(level, hitPos, player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, BASIC_STRIKE, TIMING_FAST_6, 6);
            dealAreaDamage(level, player, hitPos.add(0.0D, 1.0D, 0.0D), 2.1D, 1.5D, 4.5F, 0.25D, 0.08D);
        });

        // Hit 2 (delay 5): Blue slash (f=5, y=-0.2, side=-0.7, RightArm Z=180) + Blue hit (f=3) at +3
        schedule(5, () -> {
            if (!player.isAlive()) return;
            float yaw2 = player.getYRot();
            playSound(level, player.getX(), player.getY(), player.getZ(), "small_swing", 1.0F, 1.0F);
            spawnStandVfx(level, forwardPos(player, 5.0D, -0.2D, -0.7D), yaw2, EquipmentSlot.MAINHAND, 180.0F, 0.0F, true, BLUE_STRIKE_SLASH, TIMING_FAST_6, 6);
            schedule(3, () -> {
                if (!player.isAlive()) return;
                Vec3 hitPos = forwardPos(player, 3.0D, 0.0D, 0.0D);
                playSound(level, player.getX(), player.getY(), player.getZ(), "small_punch", 1.0F, 1.0F);
                spawnStandVfx(level, hitPos, player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, BLUE_BASIC_STRIKE, TIMING_FAST_6, 6);
                dealAreaDamage(level, player, hitPos.add(0.0D, 1.0D, 0.0D), 2.2D, 1.5D, 5.0F, 0.35D, 0.12D);
            });
        });
    }

    public static void castAgileStrike(ServerPlayer player, ServerLevel level) {
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(fwd.x * 1.45D, 0.05D, fwd.z * 1.45D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "agile_strike_dash", 1.0F, 1.0F);
        schedule(4, () -> {
            if (!player.isAlive()) return;
            spawnStandVfx(level, player.position(), player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, AGILE_STRIKE, TIMING_STEP2_4, 8);
        });
        schedule(5, () -> {
            if (!player.isAlive()) return;
            Vec3 hitPos = forwardPos(player, 2.5D, 0.0D, 0.0D);
            playSound(level, player.getX(), player.getY(), player.getZ(), "big_punch", 1.0F, 1.0F);
            spawnStandVfx(level, hitPos, player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, BLUE_STRIKE, TIMING_FAST_6, 6);
            dealAreaDamage(level, player, hitPos.add(0.0D, 1.0D, 0.0D), 2.3D, 2.5D, 7.5F, 1.05D, 0.35D);
        });
    }

    public static void castUppercut(ServerPlayer player, ServerLevel level) {
        FALL_IMMUNE_UNTIL.put(player.getUUID(), level.getGameTime() + 45L);
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(fwd.x * 0.25D, 0.72D, fwd.z * 0.25D);
        player.hurtMarked = true;
        playSound(level, player.getX(), player.getY(), player.getZ(), "uppercut_swing", 1.0F, 1.0F);
        spawnStandVfx(level, player.position(), player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, UPPERCUT, TIMING_FAST_6, 6);
        schedule(4, () -> {
            if (!player.isAlive()) return;
            playSound(level, player.getX(), player.getY(), player.getZ(), "small_punch", 1.0F, 1.0F);
            playSound(level, player.getX(), player.getY(), player.getZ(), "uppercut_punch", 1.5F, 1.0F);
            Vec3 hitPos = forwardPos(player, 1.0D, 2.0D, 0.0D);
            spawnStandVfx(level, hitPos, player.getYRot(), EquipmentSlot.HEAD, 0.0F, 0.0F, true, STRIKE, TIMING_FAST_6, 6);
            dealAreaDamage(level, player, forwardPos(player, 2.0D, 1.0D, 0.0D), 2.2D, 2.2D, 8.0F, 0.12D, 0.85D);
        });
    }

    public static void castDivingStrike(ServerPlayer player, ServerLevel level) {
        FALL_IMMUNE_UNTIL.put(player.getUUID(), level.getGameTime() + 45L);
        Vec3 fwd = flatLook(player);
        player.setDeltaMovement(fwd.x * 0.90D, -0.95D, fwd.z * 0.90D);
        player.hurtMarked = true;
        schedule(2, () -> {
            if (!player.isAlive()) return;
            playSound(level, player.getX(), player.getY(), player.getZ(), "diving_strike_swing", 1.0F, 1.0F);
            spawnStandVfx(level, player.position(), player.getYRot(), EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, BLUE_UPPERCUT, TIMING_FAST_6, 6);
        });
        schedule(6, () -> {
            if (!player.isAlive()) return;
            Vec3 impact = player.position();
            float yaw = player.getYRot();
            playSound(level, impact.x, impact.y, impact.z, "diving_strike_smash", 1.5F, 1.0F);
            spawnStandVfx(level, impact, yaw, EquipmentSlot.OFFHAND, 0.0F, 0.0F, true, BLUE_STRIKE, TIMING_FAST_6, 6);
            spawnStandVfx(level, impact, yaw, EquipmentSlot.OFFHAND, 0.0F, 0.0F, true, DIVING_STRIKE_RUPTURE, TIMING_RUPTURE, 22);
            dealAreaDamage(level, player, impact, 4.0D, 2.5D, 10.5F, 0.25D, -0.45D);
        });
    }

    public static void castDeadlySquash(ServerPlayer player, ServerLevel level) {
        Vec3 origin = forwardPos(player, 5.0D, 0.0D, 0.0D);
        float yaw = player.getYRot();
        schedule(10, () -> {
            if (!player.isAlive()) return;
            playSound(level, player.getX(), player.getY(), player.getZ(), "deadly_squash_swing", 1.0F, 1.0F);
        });
        // Spawn giant palm at origin + 5Y, drop smoothly to origin ground at delay 13
        ArmorStand palm = spawnStandVfx(
                level,
                origin.add(0.0D, 5.0D, 0.0D),
                yaw,
                EquipmentSlot.MAINHAND,
                0.0F, 0.0F, true,
                DEADLY_SQUASH,
                new int[]{ 0, 2, 4, 6 },
                38
        );
        if (palm != null) {
            for (int t = 13; t <= 17; t++) {
                final double yTarget = origin.y + Math.max(0.0D, 5.0D - (t - 12) * 1.15D);
                schedule(t, () -> {
                    if (palm.isAlive()) {
                        palm.setPos(origin.x, yTarget, origin.z);
                    }
                });
            }
        }
        schedule(15, () -> {
            if (!player.isAlive()) return;
            spawnStandVfx(level, origin.add(0.0D, -1.0D, 0.0D), yaw, EquipmentSlot.OFFHAND, 0.0F, 0.0F, true, STRIKE, TIMING_FAST_6, 6);
        });
        schedule(20, () -> {
            if (!player.isAlive()) return;
            playSound(level, origin.x, origin.y, origin.z, "deadly_squash_punch", 1.0F, 1.0F);
        });
        schedule(22, () -> {
            if (!player.isAlive()) return;
            playSound(level, origin.x, origin.y, origin.z, "deadly_squash_smash", 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, origin.x, origin.y + 0.2D, origin.z, 12, 1.3D, 0.2D, 1.3D, 0.04D);
            AABB area = new AABB(origin.x - 5.0D, origin.y - 2.0D, origin.z - 5.0D, origin.x + 5.0D, origin.y + 3.5D, origin.z + 5.0D);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
                target.hurt(player.damageSources().playerAttack(player), 14.0F);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, false));
                target.push(0.0D, -0.5D, 0.0D);
                target.hurtMarked = true;
            }
        });
    }

    public static void castMultiStrike(ServerPlayer player, ServerLevel level) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 4, false, false));
        int[] delays = { 0, 4, 4, 4, 3, 3, 3, 3, 3, 3, 2, 2, 2, 2 };
        int elapsed = 0;
        for (int i = 0; i < delays.length; i++) {
            elapsed += delays[i];
            final boolean isRed = (i % 2 == 0);
            final int tStart = elapsed;
            schedule(tStart, () -> {
                if (!player.isAlive()) return;
                float yaw = player.getYRot();
                if (isRed) {
                    spawnStandVfx(level, forwardPos(player, 4.0D, 0.2D, 0.3D), yaw, EquipmentSlot.OFFHAND, 0.0F, 0.0F, true, UPPERCUT, TIMING_FAST_6, 6);
                } else {
                    spawnStandVfx(level, forwardPos(player, 4.0D, -0.2D, -0.7D), yaw, EquipmentSlot.OFFHAND, 0.0F, 180.0F, true, BLUE_UPPERCUT, TIMING_FAST_6, 6);
                }
            });
            schedule(tStart + 3, () -> {
                if (!player.isAlive()) return;
                float yaw = player.getYRot();
                playSound(level, player.getX(), player.getY(), player.getZ(), "multi_strike_small", 0.8F, 1.0F);
                spawnStandVfx(level, forwardPos(player, 5.0D, 0.0D, 0.0D), yaw, EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, isRed ? STRIKE : BLUE_STRIKE, TIMING_FAST_6, 6);
                spawnStandVfx(level, forwardPos(player, 1.2D, 0.0D, 0.0D), yaw, EquipmentSlot.HEAD, 0.0F, 0.0F, true, isRed ? MULTI_STRIKE_1 : MULTI_STRIKE_2, TIMING_STEP2_4, 8);
                dealAreaDamage(level, player, forwardPos(player, 3.0D, 1.0D, 0.0D), 2.2D, 1.8D, 2.5F, 0.10D, 0.0D);
            });
        }

        // Backstep shadow 3
        final int tBack = elapsed + 10;
        schedule(tBack, () -> {
            if (!player.isAlive()) return;
            Vec3 fwd = flatLook(player);
            player.setDeltaMovement(-fwd.x * 0.75D, 0.05D, -fwd.z * 0.75D);
            player.hurtMarked = true;
        });
        schedule(tBack + 3, () -> {
            if (!player.isAlive()) return;
            playSound(level, player.getX(), player.getY(), player.getZ(), "big_swing", 0.9F, 1.0F);
            spawnStandVfx(level, forwardPos(player, 1.2D, 0.0D, 0.0D), player.getYRot(), EquipmentSlot.HEAD, 0.0F, 0.0F, true, MULTI_STRIKE_3, TIMING_STEP2_4, 8);
        });

        // Final massive punch shadow 4
        final int tFin = tBack + 10;
        schedule(tFin, () -> {
            if (!player.isAlive()) return;
            Vec3 fwd = flatLook(player);
            float yaw = player.getYRot();
            player.setDeltaMovement(fwd.x * 0.85D, 0.05D, fwd.z * 0.85D);
            player.hurtMarked = true;
            spawnStandVfx(level, forwardPos(player, 4.0D, -0.2D, -0.7D), yaw, EquipmentSlot.OFFHAND, 0.0F, 180.0F, true, BLUE_UPPERCUT, TIMING_FAST_6, 6);
            spawnStandVfx(level, forwardPos(player, 4.0D, 0.2D, 0.3D), yaw, EquipmentSlot.OFFHAND, 0.0F, 0.0F, true, UPPERCUT, TIMING_FAST_6, 6);
        });
        schedule(tFin + 3, () -> {
            if (!player.isAlive()) return;
            float yaw = player.getYRot();
            playSound(level, player.getX(), player.getY(), player.getZ(), "multi_strike_final_punch", 1.1F, 1.0F);
            spawnStandVfx(level, forwardPos(player, 1.2D, 0.0D, 0.0D), yaw, EquipmentSlot.HEAD, 0.0F, 0.0F, true, MULTI_STRIKE_4, TIMING_STEP2_4, 8);
            spawnStandVfx(level, forwardPos(player, 5.0D, 0.0D, 0.0D), yaw, EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, BLUE_STRIKE, TIMING_FAST_6, 6);
            spawnStandVfx(level, forwardPos(player, 6.0D, 0.0D, 0.0D), yaw, EquipmentSlot.MAINHAND, 0.0F, 0.0F, true, STRIKE, TIMING_FAST_6, 6);
            dealAreaDamage(level, player, forwardPos(player, 3.0D, 1.0D, 0.0D), 3.2D, 2.6D, 12.0F, 1.2D, 0.25D);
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
                spawnStandVfx(sl, player.position(), player.getYRot(), EquipmentSlot.HEAD, 0.0F, 0.0F, true, EVASION, TIMING_STEP3_4, 12);
                sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.8D, player.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
            }
            return;
        }
        Long fallUntil = FALL_IMMUNE_UNTIL.get(player.getUUID());
        if (fallUntil != null && now <= fallUntil && event.getSource().is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
        }
    }
}
