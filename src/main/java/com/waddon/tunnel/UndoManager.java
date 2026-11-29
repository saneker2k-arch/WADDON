package com.waddon.tunnel;

import net.minecraft.nbt.NbtCompound;
import org.mtr.mapping.holder.BlockEntity;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.ServerWorld;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Undo and redo of the tunnels that a player has built (//mtrundo and //mtrredo).
 * Every finished tunnel is one step. A step remembers the blocks (and their data) that were there before the tunnel.
 * Undoing a step swaps these blocks with the current ones, so the same step can then be redone.
 */
public final class UndoManager {

	private static final int MAX_STEPS = 10;
	private static final Map<UUID, Deque<Step>> UNDO = new HashMap<>();
	private static final Map<UUID, Deque<Step>> REDO = new HashMap<>();

	private UndoManager() {
	}

	/**
	 * A block of a step: the position, the block and the data of its block entity (or {@code null}).
	 */
	public static final class Change {

		private final BlockPos blockPos;
		private final BlockState blockState;
		private final NbtCompound blockEntityData;

		private Change(BlockPos blockPos, BlockState blockState, NbtCompound blockEntityData) {
			this.blockPos = blockPos;
			this.blockState = blockState;
			this.blockEntityData = blockEntityData;
		}
	}

	private static final class Step {

		private final ServerWorld serverWorld;
		private final List<Change> changes;

		private Step(ServerWorld serverWorld, List<Change> changes) {
			this.serverWorld = serverWorld;
			this.changes = changes;
		}
	}

	/**
	 * Remembers what is at a position right now. Call it before the block is changed.
	 */
	public static Change snapshot(ServerWorld serverWorld, BlockPos blockPos) {
		final BlockEntity blockEntity = serverWorld.getBlockEntity(blockPos);
		return new Change(blockPos, serverWorld.getBlockState(blockPos), blockEntity == null ? null : blockEntity.data.createNbt());
	}

	/**
	 * Adds a finished tunnel as a new step. A new step makes the redo steps meaningless, so they are dropped.
	 */
	public static void push(UUID playerId, ServerWorld serverWorld, List<Change> changes) {
		if (changes.isEmpty()) {
			return;
		}
		final Deque<Step> steps = UNDO.computeIfAbsent(playerId, uuid -> new ArrayDeque<>());
		steps.push(new Step(serverWorld, changes));
		while (steps.size() > MAX_STEPS) {
			steps.removeLast();
		}
		REDO.remove(playerId);
	}

	/**
	 * @return the number of blocks that were put back, or -1 if there is nothing to undo
	 */
	public static int undo(UUID playerId) {
		return move(UNDO, REDO, playerId);
	}

	/**
	 * @return the number of blocks that were placed again, or -1 if there is nothing to redo
	 */
	public static int redo(UUID playerId) {
		return move(REDO, UNDO, playerId);
	}

	public static void clear(UUID playerId) {
		UNDO.remove(playerId);
		REDO.remove(playerId);
	}

	private static int move(Map<UUID, Deque<Step>> from, Map<UUID, Deque<Step>> to, UUID playerId) {
		final Deque<Step> fromSteps = from.get(playerId);
		if (fromSteps == null || fromSteps.isEmpty()) {
			return -1;
		}
		final Step step = fromSteps.pop();
		final List<Change> swapped = new ArrayList<>(step.changes.size());
		for (int i = step.changes.size() - 1; i >= 0; i--) {
			final Change change = step.changes.get(i);
			swapped.add(snapshot(step.serverWorld, change.blockPos));
			restore(step.serverWorld, change);
		}
		to.computeIfAbsent(playerId, uuid -> new ArrayDeque<>()).push(new Step(step.serverWorld, swapped));
		return swapped.size();
	}

	private static void restore(ServerWorld serverWorld, Change change) {
		serverWorld.setBlockState(change.blockPos, change.blockState);
		if (change.blockEntityData != null) {
			final BlockEntity blockEntity = serverWorld.getBlockEntity(change.blockPos);
			if (blockEntity != null) {
				final NbtCompound nbtCompound = change.blockEntityData.copy();
				nbtCompound.putInt("x", change.blockPos.getX());
				nbtCompound.putInt("y", change.blockPos.getY());
				nbtCompound.putInt("z", change.blockPos.getZ());
				blockEntity.data.readNbt(nbtCompound);
				blockEntity.data.markDirty();
				serverWorld.data.updateListeners(change.blockPos.data, serverWorld.getBlockState(change.blockPos).data, serverWorld.getBlockState(change.blockPos).data, 3);
			}
		}
	}
}
