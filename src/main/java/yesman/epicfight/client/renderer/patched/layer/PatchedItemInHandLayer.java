package yesman.epicfight.client.renderer.patched.layer;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public class PatchedItemInHandLayer<E extends LivingEntity, T extends LivingEntityPatch<E>, M extends EntityModel<E>> extends PatchedLayer<E, T, M, RenderLayer<E, M>> {
	@Override
	protected void renderLayer(T entitypatch, E entityliving, RenderLayer<E, M> vanillaLayer, PoseStack postStack, MultiBufferSource buffer, int packedLight, OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partialTicks) {
		if (entityliving instanceof net.minecraft.world.entity.player.Player && entityliving.isInvisible()) {
			return;
		}
		ItemStack mainHandStack = entitypatch.getOriginal().getMainHandItem();
		ItemStack consumeOverride = yesman.epicfight.world.inventory.QuickSlotUseManager.getClientRenderOverride(entityliving);

		if (!consumeOverride.isEmpty() && entitypatch.getArmature() instanceof yesman.epicfight.model.armature.types.ToolHolderArmature toolArmature) {
			yesman.epicfight.api.animation.Joint prevJoint = entitypatch.getParentJointOfHand(InteractionHand.MAIN_HAND);
			try {
				if (mainHandStack.getItem() != Items.AIR && entitypatch.isMainhandItemValid()) {
					entitypatch.setParentJointOfHand(InteractionHand.MAIN_HAND, toolArmature.backToolJoint());
					RenderEngine.getInstance().getItemRenderer(mainHandStack).renderItemInHand(mainHandStack, entitypatch, InteractionHand.MAIN_HAND, poses, buffer, postStack, packedLight, partialTicks);
				}
				entitypatch.setParentJointOfHand(InteractionHand.MAIN_HAND, toolArmature.rightToolJoint());
				RenderEngine.getInstance().getItemRenderer(consumeOverride).renderItemIgnoringModifier(consumeOverride, entitypatch, InteractionHand.MAIN_HAND, poses, buffer, postStack, packedLight);
			} finally {
				entitypatch.setParentJointOfHand(InteractionHand.MAIN_HAND, prevJoint);
			}
		} else if (mainHandStack.getItem() != Items.AIR && entitypatch.isMainhandItemValid()) {
			RenderEngine.getInstance().getItemRenderer(mainHandStack).renderItemInHand(mainHandStack, entitypatch, InteractionHand.MAIN_HAND, poses, buffer, postStack, packedLight, partialTicks);
		}
		
		ItemStack offHandStack = entitypatch.getOriginal().getOffhandItem();
		
		if (entitypatch.isOffhandItemValid()) {
			RenderEngine.getInstance().getItemRenderer(offHandStack).renderItemInHand(offHandStack, entitypatch, InteractionHand.OFF_HAND, poses, buffer, postStack, packedLight, partialTicks);
		}
	}
}