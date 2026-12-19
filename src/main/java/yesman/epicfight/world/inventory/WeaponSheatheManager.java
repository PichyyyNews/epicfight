package yesman.epicfight.world.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/**
 * Manages weapon sheathing (Z key + 6s out-of-combat auto-sheathe + auto-unsheathe on attack/block).
 * Visually moves the equipped Main Hand weapon to the player's back ({@code backToolJoint})
 * and relaxes arms to bare-handed motion while keeping the weapon in slot 0.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public final class WeaponSheatheManager {
    private static final long AUTO_SHEATHE_DELAY_MS = 6000L;

    private static boolean sheathed = false;
    private static long lastCombatMs = System.currentTimeMillis();
    private static boolean lastAppliedSheathed = false;

    private WeaponSheatheManager() {}

    public static boolean isClientSheathed() {
        return sheathed;
    }

    public static void markCombatActivity() {
        lastCombatMs = System.currentTimeMillis();
    }

    public static void toggleSheathe() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.getMainHandItem().isEmpty()) {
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

    private static void applyVisualState(LocalPlayer player) {
        if (player == null) return;
        AbstractClientPlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, AbstractClientPlayerPatch.class);
        if (patch == null) return;

        if (patch.getArmature() instanceof ToolHolderArmature toolArmature) {
            patch.setParentJointOfHand(
                    InteractionHand.MAIN_HAND,
                    sheathed ? toolArmature.backToolJoint() : toolArmature.rightToolJoint()
            );
        }

        if (sheathed != lastAppliedSheathed) {
            lastAppliedSheathed = sheathed;
            ClientAnimator animator = patch.getClientAnimator();
            if (sheathed) {
                animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_IDLE);
                animator.addLivingAnimation(LivingMotions.WALK, Animations.BIPED_WALK);
                animator.addLivingAnimation(LivingMotions.RUN, Animations.BIPED_RUN);
                animator.setCurrentMotionsAsDefault();
            } else {
                CapabilityItem mainCap = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
                CapabilityItem offCap = patch.getHoldingItemCapability(InteractionHand.OFF_HAND);
                patch.updateHeldItem(mainCap, offCap);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // If hands are empty, reset sheathed state cleanly
        if (player.getMainHandItem().isEmpty()) {
            sheathed = false;
            lastAppliedSheathed = false;
            return;
        }

        long now = System.currentTimeMillis();
        if (player.swinging || player.hurtTime > 0 || player.isUsingItem()) {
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
            if (sheathed && !mc.player.getMainHandItem().isEmpty()) {
                unsheathe(true);
            }
        }
    }
}
