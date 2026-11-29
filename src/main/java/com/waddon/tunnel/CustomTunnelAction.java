package com.waddon.tunnel;

import com.waddon.WAddon;
import org.mtr.core.data.Rail;
import org.mtr.core.tool.Vector;
import net.minecraft.nbt.NbtCompound;
import org.mtr.mapping.holder.BlockEntity;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.BlockRotation;
import org.mtr.mapping.holder.PlayerEntity;
import org.mtr.mapping.holder.ServerWorld;
import org.mtr.mapping.holder.Text;
import org.mtr.mapping.mapper.TextHelper;
import org.mtr.mod.Init;
import org.mtr.mod.block.BlockNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Builds a tunnel along a rail out of a copied profile. It works like the normal tunnel creator of MTR
 * (the rail is walked in small steps, and every block position is only filled once),
 * but instead of clearing a box it places the blocks that were copied with //mtrcopy.
 */
public final class CustomTunnelAction {

	private static final double INCREMENT = 0.1;

	private final ServerWorld serverWorld;
	private final UUID playerId;
	private final Rail rail;
	private final boolean reverse;
	private final TunnelProfile profile;
	// true: place everything as copied (air replaces blocks); false: only place into free space, never replace blocks
	private final boolean replaceBlocks;
	private final double length;
	// Every world block is decided once, by the first slice that reaches it, whether or not something was placed there
	// What was there before, so that the tunnel can be undone
	private final List<UndoManager.Change> changes = new ArrayList<>();
	private final Set<Long> placedPositions = new HashSet<>();
	// Blocks with data (poles, signs...) are placed only once for every block of the pattern, even on bends
	private final Set<Long> placedDataBlocks = new HashSet<>();

	private double distance = 0;
	private double directionX = 0;
	private double directionZ = 1;
	private boolean hasDirection = false;

	/**
	 * @param reverse true if the rail has to be walked from its end to its start, so that the tunnel is built in the order the player clicked the nodes
	 */
	public CustomTunnelAction(ServerWorld serverWorld, UUID playerId, Rail rail, boolean reverse, TunnelProfile profile, boolean replaceBlocks) {
		this.serverWorld = serverWorld;
		this.playerId = playerId;
		this.rail = rail;
		this.reverse = reverse;
		this.profile = profile;
		this.replaceBlocks = replaceBlocks;
		length = rail.railMath.getLength();
	}

	public UUID getPlayerId() {
		return playerId;
	}

	public boolean isInWorld(ServerWorld otherServerWorld) {
		return serverWorld.data == otherServerWorld.data;
	}

	/**
	 * Should be called every tick.
	 *
	 * @return true if the tunnel is finished
	 */
	public boolean build() {
		final long startTime = System.currentTimeMillis();
		while (System.currentTimeMillis() - startTime < 2) {
			final Vector position = rail.railMath.getPosition(distance, reverse);
			// A slice is one block long and lines up with the world's blocks (the rail node is in the middle of its block),
			// so every block of the copy lands on exactly one block of the tunnel
			final int sliceIndex = (int) Math.floor(distance + 0.5 + 0.000001);
			final int slice = Math.floorMod(sliceIndex, profile.length);
			distance += INCREMENT;
			final Vector nextPosition = rail.railMath.getPosition(distance, reverse);

			final double differenceX = nextPosition.x - position.x;
			final double differenceZ = nextPosition.z - position.z;
			final double horizontalLength = Math.sqrt(differenceX * differenceX + differenceZ * differenceZ);
			if (horizontalLength > 0.000001) {
				directionX = differenceX / horizontalLength;
				directionZ = differenceZ / horizontalLength;
				hasDirection = true;
			}

			if (hasDirection) {
				place(position, slice, sliceIndex);
			}

			if (length - distance < INCREMENT) {
				sendProgress("100%");
				UndoManager.push(playerId, serverWorld, changes);
				return true;
			}
		}

		sendProgress(Math.round(1000 * distance / length) / 10.0 + "%");
		return false;
	}

	private void place(Vector position, int slice, int sliceIndex) {
		// The right hand side of the rail, in the same way as it was worked out when copying
		final double rightX = -directionZ;
		final double rightZ = directionX;
		final BlockRotation rotation = getRotation();

		for (double lateralPosition = profile.minLateral - 0.5; lateralPosition <= profile.maxLateral + 0.5; lateralPosition += INCREMENT) {
			final int lateralIndex = (int) Math.round(lateralPosition);
			final List<TunnelProfile.Entry> column = profile.get(slice, lateralIndex);
			if (column == null) {
				continue;
			}

			final double x = position.x + rightX * lateralPosition;
			final double z = position.z + rightZ * lateralPosition;
			for (final TunnelProfile.Entry entry : column) {
				// The tiny extra height keeps a rail at a whole-number height from falling into the block below because of rounding
				final BlockPos blockPos = Init.newBlockPos(x, position.y + entry.dy + 0.0001, z);
				final long key = blockPos.asLong();
				if (placedPositions.contains(key)) {
					continue;
				}
				final long dataKey = ((long) sliceIndex << 40) ^ ((long) (lateralIndex & 0xFFFFF) << 20) ^ (entry.dy & 0xFFFFF);
				if (entry.blockEntityData != null && placedDataBlocks.contains(dataKey)) {
					continue;
				}
				placedPositions.add(key);
				if (canPlace(blockPos, entry)) {
					changes.add(UndoManager.snapshot(serverWorld, blockPos));
					serverWorld.setBlockState(blockPos, entry.state.rotate(rotation));
					placeBlockEntityData(blockPos, entry);
					if (entry.blockEntityData != null) {
						placedDataBlocks.add(dataKey);
					}
				}
			}
		}
	}

	/**
	 * Turns the copied blocks (stairs, doors...) in steps of 90 degrees so that they face the same way relative to the rail as they did relative to the player.
	 */
	private BlockRotation getRotation() {
		final double profileYaw = Math.toDegrees(Math.atan2(-profile.forwardX, profile.forwardZ));
		final double railYaw = Math.toDegrees(Math.atan2(-directionX, directionZ));
		switch (Math.floorMod((int) Math.round((railYaw - profileYaw) / 90), 4)) {
			case 1:
				return BlockRotation.CLOCKWISE_90;
			case 2:
				return BlockRotation.CLOCKWISE_180;
			case 3:
				return BlockRotation.COUNTERCLOCKWISE_90;
			default:
				return BlockRotation.NONE;
		}
	}

	/**
	 * Gives the block entity of a freshly placed block the data that was copied with it.
	 */
	private void placeBlockEntityData(BlockPos blockPos, TunnelProfile.Entry entry) {
		if (entry.blockEntityData == null) {
			return;
		}
		final BlockEntity blockEntity = serverWorld.getBlockEntity(blockPos);
		if (blockEntity != null) {
			final NbtCompound nbtCompound = entry.blockEntityData.copy();
			nbtCompound.putInt("x", blockPos.getX());
			nbtCompound.putInt("y", blockPos.getY());
			nbtCompound.putInt("z", blockPos.getZ());
			blockEntity.data.readNbt(nbtCompound);
			blockEntity.data.markDirty();
			// Send the data to the players who are nearby
			serverWorld.data.updateListeners(blockPos.data, serverWorld.getBlockState(blockPos).data, serverWorld.getBlockState(blockPos).data, 3);
		}
	}

	/**
	 * Rail nodes and blocks with data that was not copied are never replaced (the same rule as in MTR's own tunnel creator).
	 * In the mode that keeps blocks, only free space (air, water, grass...) is filled and copied air is skipped.
	 */
	private boolean canPlace(BlockPos blockPos, TunnelProfile.Entry entry) {
		final BlockState existingState = serverWorld.getBlockState(blockPos);
		if (existingState.getBlock().data instanceof BlockNode) {
			return false;
		}
		if (replaceBlocks) {
			return serverWorld.getBlockEntity(blockPos) == null;
		}
		return !entry.state.data.isAir() && existingState.data.getMaterial().isReplaceable();
	}

	private void sendProgress(String percentage) {
		final PlayerEntity playerEntity = serverWorld.getPlayerByUuid(playerId);
		if (playerEntity != null) {
			playerEntity.sendMessage(new Text(TextHelper.translatable("message.w_addon.tunnel_progress", percentage).data), true);
		}
	}
}
