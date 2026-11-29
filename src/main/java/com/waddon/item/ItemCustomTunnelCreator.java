package com.waddon.item;

import com.waddon.WAddon;
import com.waddon.tunnel.CustomTunnelAction;
import com.waddon.tunnel.CustomTunnelModule;
import com.waddon.tunnel.SelectionManager;
import com.waddon.tunnel.TunnelProfile;
import net.minecraft.nbt.NbtCompound;
import org.mtr.core.data.TransportMode;
import org.mtr.core.tool.Angle;
import org.mtr.core.tool.Vector;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.ItemSettings;
import org.mtr.mapping.holder.ItemStack;
import org.mtr.mapping.holder.MutableText;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mapping.holder.TextFormatting;
import org.mtr.mapping.holder.TooltipContext;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.mapper.TextHelper;
import org.mtr.mod.item.ItemNodeModifierBase;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Works like MTR's normal tunnel creator: click two rail nodes and the blocks are placed along the rail between them.
 * The blocks are the ones the player copied with //mtrcopy instead of a plain box.
 */
public class ItemCustomTunnelCreator extends ItemNodeModifierBase {

	// true: the blocks are placed exactly as copied (copied air removes blocks); false: only free space is filled
	private final boolean replaceBlocks;

	public ItemCustomTunnelCreator(ItemSettings itemSettings, boolean replaceBlocks) {
		super(true, false, false, true, itemSettings);
		this.replaceBlocks = replaceBlocks;
	}

	/**
	 * Like the normal tunnel creator of MTR, the item glows while the first node is selected,
	 * so it is clear whether the next click is the first or the second node.
	 * The item has no other data, so any data on it means that a node is selected.
	 */
	@Override
	public boolean hasGlint2(ItemStack stack) {
		final NbtCompound nbtCompound = stack.data.getNbt();
		return nbtCompound != null && !nbtCompound.isEmpty();
	}

	@Override
	protected void onConnect(World world, ItemStack stack, TransportMode transportMode, BlockState stateStart, BlockState stateEnd, BlockPos posStart, BlockPos posEnd, Angle facingStart, Angle facingEnd, @Nullable ServerPlayerEntity player) {
		if (player == null) {
			return;
		}

		final TunnelProfile tunnelProfile = SelectionManager.getClipboard(player.getUuid());
		if (tunnelProfile == null) {
			WAddon.sendMessage(player, true, "message.w_addon.no_clipboard");
			return;
		}

		getRail(world, posStart, posEnd, player, rail -> {
			// Build in the order the nodes were clicked: if the rail starts at the node that was clicked second, walk it backwards
			final Vector railStart = rail.railMath.getPosition(0, false);
			final Vector railEnd = rail.railMath.getPosition(rail.railMath.getLength(), false);
			final double startX = posStart.getX() + 0.5;
			final double startZ = posStart.getZ() + 0.5;
			final boolean reverse = Math.hypot(railStart.x - startX, railStart.z - startZ) > Math.hypot(railEnd.x - startX, railEnd.z - startZ);
			CustomTunnelModule.add(new CustomTunnelAction(player.getServerWorld(), player.getUuid(), rail, reverse, tunnelProfile, replaceBlocks));
		});
	}

	@Override
	protected void onRemove(World world, BlockPos posStart, BlockPos posEnd, @Nullable ServerPlayerEntity player) {
	}

	@Override
	public void addTooltips(ItemStack stack, @Nullable World world, List<MutableText> tooltip, TooltipContext options) {
		tooltip.add(TextHelper.translatable("tooltip.w_addon.custom_tunnel_creator.1").formatted(TextFormatting.GRAY));
		tooltip.add(TextHelper.translatable(replaceBlocks ? "tooltip.w_addon.custom_tunnel_creator.2" : "tooltip.w_addon.custom_tunnel_creator_keep.2").formatted(TextFormatting.GRAY));
		super.addTooltips(stack, world, tooltip, options);
	}
}
