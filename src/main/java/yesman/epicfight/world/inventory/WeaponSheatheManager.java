package yesman.epicfight.world.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Manages weapon & shield sheathing (Z key + 6s out-of-combat auto-sheathe + auto-unsheathe on attack/block).
 * Visually moves BOTH Main Hand and Off-Hand items to the player's back ({@code backToolJoint})
 * and temporarily swaps base living animations to bare hands WITHOUT overwriting default animations.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public final class WeaponSheatheManager {
    private static final long AUTO_SHEATHE_DELAY_MS = 6000L;

    private static boolean sheathed = false;
    private static long lastCombatMs = System.currentTimeMillis();
    private static boolean lastAppliedSheathed = false;
    private static Item lastMainHandItem = Items.AIR;
    private static Item lastOffHandItem = Items.AIR;

    // Saved weapon living animations so unsheathing restores the EXACT current weapon's pose
    private static AssetAccessor<? extends StaticAnimation> savedIdle = null;
    private static AssetAccessor<? extends StaticAnimation> savedWalk = null;
    private static AssetAccessor<? extends StaticAnimation> savedRun = null;

    private WeaponSheatheManager() {}

    public static boolean isClientSheathed() {
        return sheathed;
    }

    public static boolean hasEquippedWeaponOrShield(LocalPlayer player) {
        return player != null && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty());
    }

    public static void markCombatActivity() {
        lastCombatMs = System.currentTimeMillis();
    }

    public static void toggleSheathe() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!hasEquippedWeaponOrShield(player)) {
            return;
        }
        if (sheathed) {
            unsheathe(true);
        } else {
            sheathe(true);
        }
    }

    public static void sheathe(boolean playSound) {
        if (sheathed) return;
        sheathed = true;
        if (playSound) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.78F, 0.45F)
            );
        }
        applyVisualState(Minecraft.getInstance().player);
    }

    public static void unsheathe(boolean playSound) {
        lastCombatMs = System.currentTimeMillis();
        if (!sheathed) return;
        sheathed = false;
        if (playSound) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.25F, 0.48F)
            );
        }
        applyVisualState(Minecraft.getInstance().player);
    }

    private static void clearSavedAnimations() {
        savedIdle = null;
        savedWalk = null;
        savedRun = null;
    }

    private static void applyVisualState(LocalPlayer player) {
        if (player == null) return;
        AbstractClientPlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, AbstractClientPlayerPatch.class);
        if (patch == null) return;

        if (patch.getArmature() instanceof ToolHolderArmature toolArmature) {
            patch.setParentJointOfHand(
                    InteractionHand.MAIN_HAND,
                    (sheathed && !player.getMainHandItem().isEmpty()) ? toolArmature.backToolJoint() : toolArmature.rightToolJoint()
            );
            patch.setParentJointOfHand(
                    InteractionHand.OFF_HAND,
                    (sheathed && !player.getOffhandItem().isEmpty()) ? toolArmature.backToolJoint() : toolArmature.leftToolJoint()
            );
        }

        if (sheathed != lastAppliedSheathed) {
            lastAppliedSheathed = sheathed;
            ClientAnimator animator = patch.getClientAnimator();
            if (sheathed) {
                // Save current weapon animations before temporarily relaxing to bare hands
                savedIdle = animator.getLivingAnimations().get(LivingMotions.IDLE);
                savedWalk = animator.getLivingAnimations().get(LivingMotions.WALK);
                savedRun = animator.getLivingAnimations().get(LivingMotions.RUN);

                animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_IDLE);
                animator.addLivingAnimation(LivingMotions.WALK, Animations.BIPED_WALK);
                animator.addLivingAnimation(LivingMotions.RUN, Animations.BIPED_RUN);
            } else {
                // Restore the exact weapon animations (never overwrite defaultLivingAnimations!)
                if (savedIdle != null) animator.addLivingAnimation(LivingMotions.IDLE, savedIdle);
                if (savedWalk != null) animator.addLivingAnimation(LivingMotions.WALK, savedWalk);
                if (savedRun != null) animator.addLivingAnimation(LivingMotions.RUN, savedRun);
                clearSavedAnimations();
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        Item currentMain = player.getMainHandItem().getItem();
        Item currentOff = player.getOffhandItem().getItem();
        if (currentMain != lastMainHandItem || currentOff != lastOffHandItem) {
            lastMainHandItem = currentMain;
            lastOffHandItem = currentOff;
            sheathed = false;
            lastAppliedSheathed = false;
            clearSavedAnimations();
            lastCombatMs = System.currentTimeMillis();

            AbstractClientPlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, AbstractClientPlayerPatch.class);
            if (patch != null) {
                if (patch.getArmature() instanceof ToolHolderArmature toolArmature) {
                    patch.setParentJointOfHand(InteractionHand.MAIN_HAND, toolArmature.rightToolJoint());
                    patch.setParentJointOfHand(InteractionHand.OFF_HAND, toolArmature.leftToolJoint());
                }
                if (currentMain == Items.AIR && currentOff == Items.AIR) {
                    // Explicitly revert to bare-handed pose when both hands are empty
                    patch.getClientAnimator().resetLivingAnimations();
                }
            }
        }

        if (currentMain == Items.AIR && currentOff == Items.AIR) {
            return;
        }

        long now = System.currentTimeMillis();
        if (QuickSlotUseManager.isClientEntityConsuming(player)) {
            // Keep weapon & shield neatly on back during Quick Slot eat/drink without triggering auto-unsheathe
            lastCombatMs = now;
        } else if (player.swinging || player.hurtTime > 0 || player.isUsingItem()) {
            lastCombatMs = now;
            if (sheathed && (player.swinging || player.isUsingItem())) {
                unsheathe(true);
            }
        } else if (!player.isCreative() && !player.isSpectator()
                && mc.screen == null && !sheathed
                && (now - lastCombatMs >= AUTO_SHEATHE_DELAY_MS)) {
            sheathe(true);
        }

        applyVisualState(player);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;

        if (EpicFightKeyMappings.TOGGLE_SHEATHE.matches(event.getKey(), event.getScanCode())) {
            toggleSheathe();
        }
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT || event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            markCombatActivity();
            if (sheathed && hasEquippedWeaponOrShield(mc.player)) {
                unsheathe(true);
            }
        }
    }
}
