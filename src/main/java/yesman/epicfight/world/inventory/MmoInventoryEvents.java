package yesman.epicfight.world.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.gui.screen.CharacterCreationScreen;
import yesman.epicfight.client.gui.screen.PassiveResetConfirmScreen;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPUseQuickSlot;
import yesman.epicfight.world.item.AppearanceTicketItem;
import yesman.epicfight.world.item.PassiveResetScrollItem;

/**
 * Enforces MMORPG Survival rules:
 * - Picked-up items go strictly into Backpack slots (9..35), never into locked Main Hand slot 0.
 * - Main Hand stays locked on slot 0 (no scroll-wheel or 1-9 hotbar switching).
 * - Keys 1, 2, 3 trigger Quick Flask / Consumable slots directly.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class MmoInventoryEvents {
    private MmoInventoryEvents() {}

    @SubscribeEvent
    public static void onItemPickupPre(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        if (player.level().isClientSide() || player.isCreative() || player.isSpectator()) {
            return;
        }
        ItemEntity itemEntity = event.getItemEntity();
        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty()) {
            return;
        }

        // Redirect pickups strictly into Backpack slots 9..35
        Inventory inv = player.getInventory();
        int before = stack.getCount();

        // Pass 1: merge with matching partial stacks in 9..35
        for (int i = 9; i < 36 && !stack.isEmpty(); i++) {
            ItemStack slotStack = inv.getItem(i);
            if (!slotStack.isEmpty() && ItemStack.isSameItemSameComponents(slotStack, stack)) {
                int space = slotStack.getMaxStackSize() - slotStack.getCount();
                if (space > 0) {
                    int move = Math.min(space, stack.getCount());
                    slotStack.grow(move);
                    stack.shrink(move);
                }
            }
        }
        // Pass 2: place remainder into empty slots in 9..35
        for (int i = 9; i < 36 && !stack.isEmpty(); i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, stack.copy());
                stack.setCount(0);
            }
        }

        if (stack.getCount() != before) {
            player.inventoryMenu.broadcastChanges();
            if (player.containerMenu != player.inventoryMenu) {
                player.containerMenu.broadcastChanges();
            }
            if (stack.isEmpty()) {
                player.take(itemEntity, before);
                itemEntity.discard();
            } else {
                itemEntity.setItem(stack);
            }
        }
        // Always prevent vanilla from stuffing leftover items into locked hand slot 0 or hidden 4..8
        event.setCanPickup(TriState.FALSE);
    }

    @EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
    public static final class Client {
        private Client() {}

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && !player.isCreative() && !player.isSpectator()) {
                if (player.getInventory().selected != 0) {
                    player.getInventory().selected = 0;
                }
                // Reserve Q (drop), F (swap), E (inventory) for Skill slots in Survival
                while (mc.options.keyDrop.consumeClick()) {}
                while (mc.options.keySwapOffhand.consumeClick()) {}
                while (mc.options.keyInventory.consumeClick()) {}

                // Tick or cancel active hold-to-use on Quick Slots 1-3
                int activeSlot = QuickSlotUseManager.getClientActiveSlot();
                if (activeSlot >= 1 && activeSlot <= 3) {
                    int keyCode = GLFW.GLFW_KEY_1 + (activeSlot - 1);
                    boolean keyDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), keyCode);
                    ItemStack activeStack = player.getInventory().getItem(activeSlot);
                    if (mc.screen != null || !keyDown || !QuickSlotUseManager.canHoldConsume(player, activeStack)) {
                        QuickSlotUseManager.cancelClientHold();
                        EpicFightNetworkManager.sendToServer(new CPUseQuickSlot(activeSlot, CPUseQuickSlot.ACTION_CANCEL));
                    } else {
                        QuickSlotUseManager.tickClientHold();
                    }
                }
            } else if (QuickSlotUseManager.getClientActiveSlot() != -1) {
                QuickSlotUseManager.cancelClientHold();
            }
        }

        @SubscribeEvent
        public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (mc.screen == null && player != null && !player.isCreative() && !player.isSpectator()) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            int action = event.getAction();
            if (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || player.isCreative() || player.isSpectator()) {
                return;
            }

            int key = event.getKey();
            if (key == GLFW.GLFW_KEY_1 || key == GLFW.GLFW_KEY_2 || key == GLFW.GLFW_KEY_3) {
                int slot = 1 + (key - GLFW.GLFW_KEY_1);
                if (action == GLFW.GLFW_RELEASE) {
                    if (QuickSlotUseManager.getClientActiveSlot() == slot) {
                        QuickSlotUseManager.cancelClientHold();
                        EpicFightNetworkManager.sendToServer(new CPUseQuickSlot(slot, CPUseQuickSlot.ACTION_CANCEL));
                    }
                    return;
                }
                if (mc.screen != null) {
                    return;
                }
                ItemStack stack = player.getInventory().getItem(slot);
                if (!stack.isEmpty() && MmoInventoryMenu.isAllowedInQuickSlot(stack)) {
                    if (stack.getItem() instanceof AppearanceTicketItem) {
                        mc.setScreen(new CharacterCreationScreen());
                    } else if (stack.getItem() instanceof PassiveResetScrollItem) {
                        mc.setScreen(new PassiveResetConfirmScreen());
                    } else if (QuickSlotUseManager.canHoldConsume(player, stack) && QuickSlotUseManager.getClientActiveSlot() != slot) {
                        int duration = stack.getUseDuration(player);
                        if (duration <= 0) duration = 32;
                        QuickSlotUseManager.startClientHold(player.getUUID(), slot, stack, duration);
                        EpicFightNetworkManager.sendToServer(new CPUseQuickSlot(slot, CPUseQuickSlot.ACTION_START));
                    }
                }
                player.getInventory().selected = 0;
            } else if (action == GLFW.GLFW_PRESS && mc.screen == null && key >= GLFW.GLFW_KEY_4 && key <= GLFW.GLFW_KEY_9) {
                player.getInventory().selected = 0;
            }
        }
    }
}
