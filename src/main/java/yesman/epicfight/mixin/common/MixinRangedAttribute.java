package yesman.epicfight.mixin.common;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RangedAttribute.class)
public class MixinRangedAttribute {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static double epicfight$unlockMaxAttributeValue(double maxValue) {
        return Math.max(maxValue, 1_000_000.0D);
    }
}
