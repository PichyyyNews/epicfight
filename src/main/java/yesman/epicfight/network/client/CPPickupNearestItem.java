package yesman.epicfight.network.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.ManagedCustomPacketPayload;
import yesman.epicfight.world.inventory.MmoInventoryEvents;

import java.util.Comparator;
import java.util.List;

/**
 * Sent when a Survival player presses F near a ground item to manually pick it up
 * directly into Backpack slots (9..35) with range & pickup-delay validation.
 */
public record CPPickupNearestItem(int entityId) implements ManagedCustomPacketPayload {
    private static final double MAX_PICKUP_DIST = 3.5D;

    public static final StreamCodec<ByteBuf, CPPickupNearestItem> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CPPickupNearestItem::entityId,
            CPPickupNearestItem::new
    );

    @Override
    public CustomPacketPayload.Type<?> type() {
        return ManagedCustomPacketPayload.SERVER_BOUND_PICKUP_NEAREST_ITEM;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
                return;
            }

            ItemEntity target = null;
            Entity entity = player.level().getEntity(this.entityId);
            if (entity instanceof ItemEntity itemEntity
                    && itemEntity.isAlive()
                    && !itemEntity.hasPickUpDelay()
                    && !itemEntity.getItem().isEmpty()
                    && player.distanceToSqr(itemEntity) <= MAX_PICKUP_DIST * MAX_PICKUP_DIST) {
                target = itemEntity;
            } else {
                // Fallback: pick up closest eligible item within 3.2 blocks
                AABB box = player.getBoundingBox().inflate(3.2D, 2.0D, 3.2D);
                List<ItemEntity> items = player.level().getEntitiesOfClass(
                        ItemEntity.class,
                        box,
                        ie -> ie.isAlive() && !ie.hasPickUpDelay() && !ie.getItem().isEmpty()
                );
                target = items.stream()
                        .filter(ie -> player.distanceToSqr(ie) <= MAX_PICKUP_DIST * MAX_PICKUP_DIST)
                        .min(Comparator.comparingDouble(player::distanceToSqr))
                        .orElse(null);
            }

            if (target != null) {
                MmoInventoryEvents.insertIntoBackpack(player, target);
            }
        });
    }
}
