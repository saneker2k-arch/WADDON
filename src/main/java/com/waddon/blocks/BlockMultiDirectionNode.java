package com.waddon.blocks;

import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.ui.MultiDirectionNodeConfigScreen;
import org.mtr.core.data.Rail;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectObjectImmutablePair;
import org.mtr.mapping.holder.*;
import org.mtr.mapping.mapper.BlockExtension;
import org.mtr.mapping.mapper.BlockWithEntity;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mod.Init;
import org.mtr.mod.Items;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.packet.ClientPacketHelper;
import org.mtr.mod.packet.PacketDeleteData;

import javax.annotation.Nonnull;

/**
 * The universal direction node: a rail node that can point in any direction, be moved inside the block and be tilted.
 * Right-click it with the hand (or any item that is not a rail tool) to open its settings.
 * Ported from FangSu MTR Addon (MIT license, 596wjr).
 */
public class BlockMultiDirectionNode extends BlockExtension implements BlockWithEntity {

	public BlockMultiDirectionNode() {
		super(org.mtr.mod.Blocks.createDefaultBlockSettings(true).nonOpaque());
	}

	@Nonnull
	@Override
	public BlockEntityExtension createBlockEntity(BlockPos blockPos, BlockState blockState) {
		return new BlockEntityMultiDirectionNode(blockPos, blockState);
	}

	@Nonnull
	@Override
	public ActionResult onUse2(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		com.waddon.WAddon.LOGGER.info("[Node] the node block is used on the {} (item: {}, sneaking: {})", world.isClient() ? "client" : "server", player.getMainHandStack().getItem().data, player.isSneaking());
		// Rail connectors, rail removers and the other node tools must reach the item, on the server too,
		// so that a simple right click on the node connects the rails (without this the click is eaten by the block)
		if (player.getMainHandStack().getItem().data instanceof org.mtr.mod.item.ItemNodeModifierBase) {
			return ActionResult.PASS;
		}
		// The settings of the node open with the MTR brush
		if (player.isHolding(Items.BRUSH.get())) {
			if (world.isClient()) {
				final BlockEntity blockEntity = world.getBlockEntity(pos);
				if (blockEntity != null && blockEntity.data instanceof BlockEntityMultiDirectionNode) {
					net.minecraft.client.MinecraftClient.getInstance().setScreen(new MultiDirectionNodeConfigScreen((BlockEntityMultiDirectionNode) blockEntity.data));
				}
			}
			return ActionResult.SUCCESS;
		}
		return ActionResult.PASS;
	}

	@Override
	public void onBreak2(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		super.onBreak2(world, pos, state, player);
		if (!world.isClient()) {
			PacketDeleteData.sendDirectlyToServerRailNodePosition(ServerWorld.cast(world), Init.blockPosToPosition(pos));
		}
	}

	@Nonnull
	@Override
	public VoxelShape getOutlineShape2(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		double offsetX = 0;
		double offsetY = 0;
		double offsetZ = 0;
		final BlockEntity blockEntity = world.getBlockEntity(pos);
		if (blockEntity != null && blockEntity.data instanceof BlockEntityMultiDirectionNode) {
			final BlockEntityMultiDirectionNode node = (BlockEntityMultiDirectionNode) blockEntity.data;
			offsetX = node.getOffsetX() * 16;
			offsetY = node.getOffsetY() * 16;
			offsetZ = node.getOffsetZ() * 16;
		}
		// The selection box moves together with the node, so the node that is seen can be clicked
		return Block.createCuboidShape(1 + offsetX, offsetY, 1 + offsetZ, 15 + offsetX, 4 + offsetY, 15 + offsetZ);
	}

	@Nonnull
	@Override
	public VoxelShape getCollisionShape2(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return VoxelShapes.empty();
	}
}
