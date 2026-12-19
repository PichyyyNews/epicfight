package yesman.epicfight.mixin.client;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Disables the vanilla red hurt flash overlay on all living entities (players, mobs, monsters)
 * while preserving the white flash U coordinate (e.g., Creeper charge/swell).
 */
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRendererOverlay {
    @Inject(method = "getOverlayCoords", at = @At("HEAD"), cancellable = true)
    private static void epicfight$disableHurtRedOverlay(LivingEntity entity, float u, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(false)));
    }
}
