package yesman.epicfight.mixin.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.client.renderer.CustomSkinManager;
import yesman.epicfight.world.character.EyeColor;
import yesman.epicfight.world.character.FaceStyle;
import yesman.epicfight.world.character.OutfitColor;
import yesman.epicfight.world.character.PlayerCharacterData;
import yesman.epicfight.world.character.SkinTone;

@Mixin(AbstractClientPlayer.class)
public class MixinAbstractClientPlayer {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void epicfight$overrideDefaultSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin original = cir.getReturnValue();
        if (original != null) {
            AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
            SkinTone tone = PlayerCharacterData.getClientSkinTone(self.getUUID());
            FaceStyle face = PlayerCharacterData.getClientFaceStyle(self.getUUID());
            EyeColor eyeColor = PlayerCharacterData.getClientEyeColor(self.getUUID());
            OutfitColor shirt = PlayerCharacterData.getClientShirtColor(self.getUUID());
            OutfitColor pants = PlayerCharacterData.getClientPantsColor(self.getUUID());
            OutfitColor shoes = PlayerCharacterData.getClientShoesColor(self.getUUID());
            ResourceLocation skinLoc = CustomSkinManager.getSkinTexture(tone, face, eyeColor, shirt, pants, shoes);
            cir.setReturnValue(new PlayerSkin(
                    skinLoc,
                    original.textureUrl(),
                    original.capeTexture(),
                    original.elytraTexture(),
                    PlayerSkin.Model.SLIM,
                    original.secure()
            ));
        }
    }
}
