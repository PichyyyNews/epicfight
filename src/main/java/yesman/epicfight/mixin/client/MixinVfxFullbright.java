package yesman.epicfight.mixin.client;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.registry.entries.EpicFightItems;

/**
 * Forces pure FULL_BRIGHT (15/15) emissive lighting on invisible VFX ArmorStands
 * carrying Martial Artist or Awakened Cleric 3D effect models so they always glow crisply.
 */
@Mixin(EntityRenderer.class)
public abstract class MixinVfxFullbright<T extends Entity> {
    @Inject(method = "getPackedLightCoords", at = @At("HEAD"), cancellable = true)
    private void epicfight$vfxFullbright(T entity, float partialTicks, CallbackInfoReturnable<Integer> cir) {
        if (entity instanceof ArmorStand stand && stand.isInvisible()) {
            if (isVfxItem(stand.getItemBySlot(EquipmentSlot.HEAD))
                    || isVfxItem(stand.getItemBySlot(EquipmentSlot.MAINHAND))
                    || isVfxItem(stand.getItemBySlot(EquipmentSlot.OFFHAND))) {
                cir.setReturnValue(LightTexture.FULL_BRIGHT);
            }
        }
    }

    private static boolean isVfxItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item == EpicFightItems.MARTIAL_ARTIST_VFX.get()
                || item == EpicFightItems.AWAKENED_CLERIC_VFX.get();
    }
}
