package com.waddon.mixin;

import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.ui.MultiDirectionNodeConfigScreen;
import org.mtr.mapping.holder.ActionResult;
import org.mtr.mapping.holder.BlockEntity;
import org.mtr.mapping.holder.ItemUsageContext;
import org.mtr.mapping.holder.World;
import org.mtr.mod.item.ItemBrush;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Right click on a universal direction node with the MTR brush opens the settings of the node,
 * also while the player sneaks (the block itself does not get the click then, only the item).
 */
@Mixin(value = ItemBrush.class, remap = false)
public abstract class ItemBrushNodeMixin {

	@Inject(method = "useOnBlock2(Lorg/mtr/mapping/holder/ItemUsageContext;)Lorg/mtr/mapping/holder/ActionResult;", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void w$openNodeSettings(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir) {
		final World world = context.getWorld();
		if (world.isClient()) {
			final BlockEntity blockEntity = world.getBlockEntity(context.getBlockPos());
			if (blockEntity != null && blockEntity.data instanceof BlockEntityMultiDirectionNode) {
				com.waddon.WAddon.LOGGER.info("[Node] opening the settings of the node with the brush");
				net.minecraft.client.MinecraftClient.getInstance().setScreen(new MultiDirectionNodeConfigScreen((BlockEntityMultiDirectionNode) blockEntity.data));
				cir.setReturnValue(ActionResult.SUCCESS);
			}
		}
	}
}
