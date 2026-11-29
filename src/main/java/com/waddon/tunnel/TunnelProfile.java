package com.waddon.tunnel;

import net.minecraft.nbt.NbtCompound;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.Blocks;
import org.mtr.mapping.holder.ServerWorld;
import org.mtr.mod.block.BlockNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The blocks copied with //mtrcopy, in a form that can be repeated along a rail.
 * <p>
 * Every block is described by three numbers relative to the center of the track and the way the player was looking:
 * how far to the right it is (lateral), how far up (dy), and how far forward (slice).
 * The center of the track is the rail node inside the selection that is closest to the player.
 * If there is none, the block the player stands in is used.
 * The forward direction becomes the direction of the rail, so a selection that is one block thick
 * is a cross-section of the tunnel, and a thicker selection is a pattern that repeats along the rail.
 */
public final class TunnelProfile {

	public static final int MAX_VOLUME = 250000;

	public static final class Entry {

		public final int dy;
		public final BlockState state;
		// The data of the block entity (MTR blocks, signs...) or null if the block has none
		public final NbtCompound blockEntityData;

		private Entry(int dy, BlockState state, NbtCompound blockEntityData) {
			this.dy = dy;
			this.state = state;
			this.blockEntityData = blockEntityData;
		}
	}

	/**
	 * How many blocks the pattern is long along the rail.
	 */
	public final int length;
	public final int minLateral;
	public final int maxLateral;
	// The direction the player was looking at when copying, as one of the four directions along the axes
	public final int forwardX;
	public final int forwardZ;
	public final int blockCount;
	// Where the center of the track was while copying, and whether it was found from a rail node
	public final BlockPos origin;
	public final boolean originFromNode;

	private final Map<Long, List<Entry>> columns;

	private TunnelProfile(int length, int minLateral, int maxLateral, int forwardX, int forwardZ, int blockCount, BlockPos origin, boolean originFromNode, Map<Long, List<Entry>> columns) {
		this.length = length;
		this.minLateral = minLateral;
		this.maxLateral = maxLateral;
		this.forwardX = forwardX;
		this.forwardZ = forwardZ;
		this.blockCount = blockCount;
		this.origin = origin;
		this.originFromNode = originFromNode;
		this.columns = columns;
	}

	/**
	 * @return the blocks (with their heights) at the given slice and lateral position, or null if there are none
	 */
	public List<Entry> get(int slice, int lateral) {
		return columns.get(key(slice, lateral));
	}

	/**
	 * Copies everything between two corners, air included, so the tunnel is carved out as well.
	 *
	 * @param playerPos the block the player stands in
	 * @param yaw    the direction the player is looking in, in degrees
	 * @return the copied profile, or null if the area is bigger than MAX_VOLUME blocks
	 */
	public static TunnelProfile copy(ServerWorld serverWorld, BlockPos pos1, BlockPos pos2, BlockPos playerPos, float yaw) {
		final int minX = Math.min(pos1.getX(), pos2.getX());
		final int maxX = Math.max(pos1.getX(), pos2.getX());
		final int minY = Math.min(pos1.getY(), pos2.getY());
		final int maxY = Math.max(pos1.getY(), pos2.getY());
		final int minZ = Math.min(pos1.getZ(), pos2.getZ());
		final int maxZ = Math.max(pos1.getZ(), pos2.getZ());
		final long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
		if (volume > MAX_VOLUME) {
			return null;
		}

		// The center of the track is a rail node inside the selection (the closest one to the player), because the track
		// passes through the middle of its node block and at the height of it. Without a node, the player's own position is used.
		BlockPos origin = playerPos;
		boolean originFromNode = false;
		long closestDistance = Long.MAX_VALUE;
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int y = minY; y <= maxY; y++) {
					final BlockPos blockPos = new BlockPos(x, y, z);
					if (serverWorld.getBlockState(blockPos).getBlock().data instanceof BlockNode) {
						final long distance = (long) (x - playerPos.getX()) * (x - playerPos.getX()) + (long) (z - playerPos.getZ()) * (z - playerPos.getZ()) + (long) (y - playerPos.getY()) * (y - playerPos.getY());
						if (distance < closestDistance) {
							closestDistance = distance;
							origin = blockPos;
							originFromNode = true;
						}
					}
				}
			}
		}

		// Snap the way the player is looking to one of the four directions along the axes
		final double yawRadians = Math.toRadians(yaw);
		final double lookX = -Math.sin(yawRadians);
		final double lookZ = Math.cos(yawRadians);
		final int forwardX;
		final int forwardZ;
		if (Math.abs(lookX) > Math.abs(lookZ)) {
			forwardX = lookX > 0 ? 1 : -1;
			forwardZ = 0;
		} else {
			forwardX = 0;
			forwardZ = lookZ > 0 ? 1 : -1;
		}
		// Looking along (forwardX, forwardZ), the right hand side is (-forwardZ, forwardX)
		final int rightX = -forwardZ;
		final int rightZ = forwardX;

		int minForward = Integer.MAX_VALUE;
		int maxForward = Integer.MIN_VALUE;
		int minLateral = Integer.MAX_VALUE;
		int maxLateral = Integer.MIN_VALUE;
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				final int forward = (x - origin.getX()) * forwardX + (z - origin.getZ()) * forwardZ;
				final int lateral = (x - origin.getX()) * rightX + (z - origin.getZ()) * rightZ;
				minForward = Math.min(minForward, forward);
				maxForward = Math.max(maxForward, forward);
				minLateral = Math.min(minLateral, lateral);
				maxLateral = Math.max(maxLateral, lateral);
			}
		}

		final Map<Long, List<Entry>> columns = new HashMap<>();
		int blockCount = 0;
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				final int slice = (x - origin.getX()) * forwardX + (z - origin.getZ()) * forwardZ - minForward;
				final int lateral = (x - origin.getX()) * rightX + (z - origin.getZ()) * rightZ;
				for (int y = minY; y <= maxY; y++) {
					final BlockPos blockPos = new BlockPos(x, y, z);
					BlockState state = serverWorld.getBlockState(blockPos);
					NbtCompound blockEntityData = null;
					if (state.getBlock().data instanceof BlockNode) {
						// Rail nodes are never copied
						state = Blocks.getAirMapped().getDefaultState();
					} else if (serverWorld.getBlockEntity(blockPos) != null) {
						// MTR blocks and other blocks with data are copied together with their data
						blockEntityData = serverWorld.getBlockEntity(blockPos).data.createNbt();
					}
					columns.computeIfAbsent(key(slice, lateral), key -> new ArrayList<>()).add(new Entry(y - origin.getY(), state, blockEntityData));
					blockCount++;
				}
			}
		}

		return new TunnelProfile(maxForward - minForward + 1, minLateral, maxLateral, forwardX, forwardZ, blockCount, origin, originFromNode, columns);
	}

	private static long key(int slice, int lateral) {
		return ((long) slice << 32) | (lateral & 0xFFFFFFFFL);
	}
}
