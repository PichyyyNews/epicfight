package yesman.epicfight.world.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.level.block.TrainingDummyBlock;

/**
 * Immortal Zombie Villager training dummy anchored to a {@link TrainingDummyBlock}.
 * Receives full Epic Fight hits, crits, armor calculations, and damage indicators
 * while never dying or moving off its pedestal.
 */
public class TrainingDummyEntity extends ZombieVillager {
    public static final double BASE_MAX_HEALTH = 1000.0D;
    public static final double PEDESTAL_TOP_OFFSET = 0.125D;
    private static final int AUTO_RESET_TICKS = 40;

    private BlockPos anchorPos;
    private float anchorYaw;
    private int ticksSinceHit;
    private boolean allowDeath;

    public TrainingDummyEntity(EntityType<? extends TrainingDummyEntity> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return ZombieVillager.createAttributes()
                .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
                .add(Attributes.ARMOR, 0.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.ATTACK_DAMAGE, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 0.0D);
    }

    public void setAnchor(BlockPos pos, float yaw) {
        this.anchorPos = pos.immutable();
        this.anchorYaw = yaw;
        this.applyAnchorTransform();
    }

    public BlockPos getAnchorPos() {
        return this.anchorPos;
    }

    private void applyAnchorTransform() {
        if (this.anchorPos != null) {
            this.setPos(
                    this.anchorPos.getX() + 0.5D,
                    this.anchorPos.getY() + PEDESTAL_TOP_OFFSET,
                    this.anchorPos.getZ() + 0.5D
            );
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.setYRot(this.anchorYaw);
        this.yRotO = this.anchorYaw;
        this.setYBodyRot(this.anchorYaw);
        this.yBodyRotO = this.anchorYaw;
        this.setYHeadRot(this.anchorYaw);
        this.yHeadRotO = this.anchorYaw;
        this.setXRot(0.0F);
        this.xRotO = 0.0F;
    }

    @Override
    protected void registerGoals() {
        // Stationary training dummy: no AI goals
    }

    @Override
    protected void customServerAiStep() {
        // Do not target, chase, or convert
    }

    @Override
    public void tick() {
        super.tick();
        if (this.anchorPos != null) {
            this.applyAnchorTransform();
        } else {
            this.setDeltaMovement(Vec3.ZERO);
        }

        if (!this.level().isClientSide()) {
            this.clearFire();
            if (this.getHealth() < this.getMaxHealth()) {
                this.ticksSinceHit++;
                if (this.ticksSinceHit >= AUTO_RESET_TICKS) {
                    super.setHealth(this.getMaxHealth());
                    this.ticksSinceHit = 0;
                }
            } else {
                this.ticksSinceHit = 0;
            }

            if (this.anchorPos != null && this.tickCount % 20 == 0 && this.level().isLoaded(this.anchorPos)) {
                if (!(this.level().getBlockState(this.anchorPos).getBlock() instanceof TrainingDummyBlock)) {
                    this.discard();
                }
            }
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.FREEZE)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.IN_FIRE)) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.allowDeath = true;
            try {
                return super.hurt(source, amount);
            } finally {
                this.allowDeath = false;
            }
        }
        this.ticksSinceHit = 0;
        boolean hit = super.hurt(source, amount);
        this.setDeltaMovement(Vec3.ZERO);
        return hit;
    }

    @Override
    public void setHealth(float health) {
        if (!this.allowDeath && health < 1.0F) {
            super.setHealth(1.0F);
        } else {
            super.setHealth(health);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.allowDeath) {
            super.die(source);
        } else {
            super.setHealth(1.0F);
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Stay anchored on pedestal
    }

    @Override
    public void push(Entity entity) {
        // Do not push or get pushed
    }

    @Override
    public void push(double x, double y, double z) {
        // Do not push or get pushed
    }

    @Override
    protected void doPush(Entity entity) {
        // Do not push other entities
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isConverting() {
        return false;
    }

    @Override
    public SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ARMOR_STAND_HIT;
    }

    @Override
    public SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.anchorPos != null) {
            tag.putInt("DummyAnchorX", this.anchorPos.getX());
            tag.putInt("DummyAnchorY", this.anchorPos.getY());
            tag.putInt("DummyAnchorZ", this.anchorPos.getZ());
            tag.putBoolean("HasDummyAnchor", true);
        }
        tag.putFloat("DummyAnchorYaw", this.anchorYaw);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("HasDummyAnchor")) {
            this.anchorPos = new BlockPos(
                    tag.getInt("DummyAnchorX"),
                    tag.getInt("DummyAnchorY"),
                    tag.getInt("DummyAnchorZ")
            );
        }
        this.anchorYaw = tag.getFloat("DummyAnchorYaw");
        if (this.anchorPos != null) {
            this.applyAnchorTransform();
        }
    }
}
