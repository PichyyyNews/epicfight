package yesman.epicfight.mixin.common;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityArmor {
    @Shadow
    protected abstract void hurtArmor(DamageSource damageSource, float damageAmount);

    /**
     * Replaces vanilla's capped 80% armor formula with uncapped hyperbolic scaling:
     *   reduction = armor / (armor + 100.0)
     * 25 -> 20%, 50 -> 33%, 100 -> 50%, 300 -> 75%. Never reaches 100% immunity.
     * Enchantment Protection & Resistance still run right after in getDamageAfterMagicAbsorb.
     */
    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
    private void epicfight$hyperbolicArmor(DamageSource damageSource, float damageAmount, CallbackInfoReturnable<Float> cir) {
        if (damageSource.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        this.hurtArmor(damageSource, damageAmount);
        double armor = Math.max(0.0D, self.getAttributeValue(Attributes.ARMOR));
        double reduction = armor / (armor + 100.0D);
        float reduced = (float) (damageAmount * (1.0D - reduction));
        cir.setReturnValue(Math.max(0.0F, reduced));
    }
}
