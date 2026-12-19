package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;

/**
 * Triggers a consumable / flask item from Quick Slots (1-3) or right-clicked from the Backpack
 * without switching away from the locked Main Hand weapon slot.
 */
public record CPUseQuickSlot(int containerSlot) implements ManagedCustomPacketPayload {
    public static final StreamCodec<ByteBuf, CPUseQuickSlot> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CPUseQuickSlot::containerSlot,
            CPUseQuickSlot::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_USE_QUICK_SLOT;
    }

    public void handle(IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        int slot = this.containerSlot;
        if (slot < 1 || (slot > 3 && (slot < 9 || slot > 35))) {
            return;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack.isEmpty()) {
            return;
        }

        if (stack.getItem() instanceof PotionItem || stack.has(DataComponents.FOOD)) {
            ItemStack result = stack.finishUsingItem(player.level(), player);
            player.getInventory().setItem(slot, result);
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    stack.getItem() instanceof PotionItem ? SoundEvents.GENERIC_DRINK : SoundEvents.GENERIC_EAT,
                    SoundSource.PLAYERS,
                    0.8F,
                    1.0F
            );
            player.inventoryMenu.broadcastChanges();
            if (player.containerMenu != player.inventoryMenu) {
                player.containerMenu.broadcastChanges();
            }
        } else {
            // Temporarily execute right-click use while keeping weapon slot locked visually
            int prevSel = player.getInventory().selected;
            ItemStack mainPrev = player.getInventory().getItem(0);
            player.getInventory().setItem(0, stack);
            player.getInventory().selected = 0;
            try {
                stack.use(player.level(), player, InteractionHand.MAIN_HAND);
            } finally {
                player.getInventory().setItem(slot, player.getInventory().getItem(0));
                player.getInventory().setItem(0, mainPrev);
                player.getInventory().selected = prevSel;
            }
            player.inventoryMenu.broadcastChanges();
        }
    }
}
