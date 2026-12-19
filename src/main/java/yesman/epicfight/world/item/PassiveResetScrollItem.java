package yesman.epicfight.world.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import yesman.epicfight.client.gui.screen.PassiveResetConfirmScreen;

import java.util.List;

public class PassiveResetScrollItem extends Item {
    public PassiveResetScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (level.isClientSide() && FMLEnvironment.dist == Dist.CLIENT) {
            ClientOpener.openScreen();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.literal("Right-click to reset your Passive Skill Tree").withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.literal("Refunds all allocated Skill Points").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.literal("Single use (consumed on confirm)").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static final class ClientOpener {
        private static void openScreen() {
            Minecraft.getInstance().setScreen(new PassiveResetConfirmScreen());
        }
    }
}
