package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.inventory.MmoInventoryMenu;

public record CPOpenMmoInventory() implements ManagedCustomPacketPayload {
    public static final CPOpenMmoInventory INSTANCE = new CPOpenMmoInventory();
    public static final StreamCodec<ByteBuf, CPOpenMmoInventory> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_OPEN_MMO_INVENTORY;
    }

    public void handle(IPayloadContext context) {
        if (context.player() instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (containerId, inv, player) -> new MmoInventoryMenu(containerId, inv),
                    Component.literal("Inventory")
            ));
        }
    }
}
