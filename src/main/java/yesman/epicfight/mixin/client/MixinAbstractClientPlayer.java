package yesman.epicfight.mixin.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.main.EpicFightMod;

@Mixin(AbstractClientPlayer.class)
public class MixinAbstractClientPlayer {
    @Unique
    private static final ResourceLocation EPICFIGHT_DEFAULT_SKIN = EpicFightMod.identifier("textures/entity/default_player_skin.png");

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void epicfight$overrideDefaultSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin original = cir.getReturnValue();
        if (original != null) {
            cir.setReturnValue(new PlayerSkin(
                    EPICFIGHT_DEFAULT_SKIN,
                    original.textureUrl(),
                    original.capeTexture(),
                    original.elytraTexture(),
                    original.model(),
                    original.secure()
            ));
        }
    }
}
