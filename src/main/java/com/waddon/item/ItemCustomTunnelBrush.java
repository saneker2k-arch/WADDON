package com.waddon.item;

import com.waddon.tunnel.SelectionManager;
import org.mtr.mapping.holder.ActionResult;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.ItemSettings;
import org.mtr.mapping.holder.ItemStack;
import org.mtr.mapping.holder.ItemUsageContext;
import org.mtr.mapping.holder.MutableText;
import org.mtr.mapping.holder.PlayerEntity;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mapping.holder.TextFormatting;
import org.mtr.mapping.holder.TooltipContext;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.mapper.ItemExtension;
import org.mtr.mapping.mapper.TextHelper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * Selects an area like the wand of WorldEdit: left click a block for the first corner, right click a block for the second corner.
 * Then the area is copied with the //mtrcopy command.
 */
public class ItemCustomTunnelBrush extends ItemExtension {

	public ItemCustomTunnelBrush(ItemSettings itemSettings) {
		super(itemSettings.maxCount(1));
	}

	/**
	 * Right click: second corner.
	 */
	@Nonnull
	@Override
	public ActionResult useOnBlock2(ItemUsageContext context) {
		final World world = context.getWorld();
		final PlayerEntity playerEntity = context.getPlayer();
		if (!world.isClient() && playerEntity != null && ServerPlayerEntity.isInstance(playerEntity)) {
			SelectionManager.setPosition2(ServerPlayerEntity.cast(playerEntity), context.getBlockPos());
		}
		return ActionResult.SUCCESS;
	}

	/**
	 * Left click: first corner. The game asks this when the player tries to break a block with the item.
	 * The client has to agree, otherwise it never tells the server about the click in creative mode.
	 * The server records the corner and does not allow the block to be broken.
	 */
	@Override
	public boolean canMine2(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		if (world.isClient()) {
			return true;
		}
		if (miner != null && ServerPlayerEntity.isInstance(miner)) {
			SelectionManager.setPosition1(ServerPlayerEntity.cast(miner), pos);
		}
		return false;
	}

	/**
	 * Makes the "breaking" so fast in survival mode that the first corner is set at once.
	 */
	@Override
	public float getMiningSpeedMultiplier2(ItemStack stack, BlockState state) {
		return 1000;
	}

	@Override
	public void addTooltips(ItemStack stack, @Nullable World world, List<MutableText> tooltip, TooltipContext options) {
		tooltip.add(TextHelper.translatable("tooltip.w_addon.custom_tunnel_brush.1").formatted(TextFormatting.GRAY));
		tooltip.add(TextHelper.translatable("tooltip.w_addon.custom_tunnel_brush.2").formatted(TextFormatting.GRAY));
		tooltip.add(TextHelper.translatable("tooltip.w_addon.custom_tunnel_brush.3").formatted(TextFormatting.GRAY));
		tooltip.add(TextHelper.translatable("tooltip.w_addon.custom_tunnel_brush.4").formatted(TextFormatting.GRAY));
	}
}
