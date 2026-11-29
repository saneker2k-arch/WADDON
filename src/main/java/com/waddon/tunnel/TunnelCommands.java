package com.waddon.tunnel;

import com.waddon.WAddon;
import org.mtr.mapping.holder.ServerPlayerEntity;

/**
 * The //mtrcopy, //mtrpos1 and //mtrpos2 commands (typed with two slashes, like WorldEdit's //copy, //pos1 and //pos2).
 */
public final class TunnelCommands {

	private TunnelCommands() {
	}

	public static void register() {
		WAddon.REGISTRY.registerCommand("mtrtrainkill", commandBuilder -> commandBuilder.executes(contextHandler -> {
			final ServerPlayerEntity serverPlayerEntity = contextHandler.getServerPlayer();
			if (serverPlayerEntity == null || !serverPlayerEntity.data.hasPermissionLevel(2)) {
				return 0;
			}
			com.waddon.train.TrainHitServer.enabled = !com.waddon.train.TrainHitServer.enabled;
			serverPlayerEntity.data.sendMessage(net.minecraft.text.Text.translatable(com.waddon.train.TrainHitServer.enabled ? "message.w_addon.train_kill_on" : "message.w_addon.train_kill_off"), false);
			return 1;
		}));
		WAddon.REGISTRY.registerCommand("/mtrundo", commandBuilder -> commandBuilder.executes(contextHandler -> runUndoRedo(contextHandler.getServerPlayer(), true)));
		WAddon.REGISTRY.registerCommand("/mtrredo", commandBuilder -> commandBuilder.executes(contextHandler -> runUndoRedo(contextHandler.getServerPlayer(), false)));
		// Like WorldEdit's //pos1 and //pos2: the corner is the block the player stands in
		WAddon.REGISTRY.registerCommand("/mtrpos1", commandBuilder -> commandBuilder.executes(contextHandler -> {
			final ServerPlayerEntity serverPlayerEntity = contextHandler.getServerPlayer();
			if (serverPlayerEntity == null) {
				return 0;
			}
			SelectionManager.setPosition1(serverPlayerEntity, serverPlayerEntity.getBlockPos());
			return 1;
		}));
		WAddon.REGISTRY.registerCommand("/mtrpos2", commandBuilder -> commandBuilder.executes(contextHandler -> {
			final ServerPlayerEntity serverPlayerEntity = contextHandler.getServerPlayer();
			if (serverPlayerEntity == null) {
				return 0;
			}
			SelectionManager.setPosition2(serverPlayerEntity, serverPlayerEntity.getBlockPos());
			return 1;
		}));
		WAddon.REGISTRY.registerCommand("/mtrcopy", commandBuilder -> commandBuilder.executes(contextHandler -> {
			final ServerPlayerEntity serverPlayerEntity = contextHandler.getServerPlayer();
			if (serverPlayerEntity == null) {
				return 0;
			}

			final SelectionManager.Selection selection = SelectionManager.getSelection(serverPlayerEntity.getUuid());
			if (selection == null || selection.pos1 == null || selection.pos2 == null) {
				WAddon.sendMessage(serverPlayerEntity, false, "message.w_addon.no_selection");
				return 0;
			}

			final TunnelProfile tunnelProfile = TunnelProfile.copy(serverPlayerEntity.getServerWorld(), selection.pos1, selection.pos2, serverPlayerEntity.getBlockPos(), serverPlayerEntity.getYaw(1));
			if (tunnelProfile == null) {
				WAddon.sendMessage(serverPlayerEntity, false, "message.w_addon.too_large", TunnelProfile.MAX_VOLUME);
				return 0;
			}

			SelectionManager.setClipboard(serverPlayerEntity.getUuid(), tunnelProfile);
			WAddon.sendMessage(serverPlayerEntity, false, "message.w_addon.copied", tunnelProfile.blockCount, tunnelProfile.length, tunnelProfile.maxLateral - tunnelProfile.minLateral + 1);
			WAddon.sendMessage(serverPlayerEntity, false, tunnelProfile.originFromNode ? "message.w_addon.origin_node" : "message.w_addon.origin_player", tunnelProfile.origin.getX(), tunnelProfile.origin.getY(), tunnelProfile.origin.getZ());
			return 1;
		}));
	}

	private static int runUndoRedo(ServerPlayerEntity serverPlayerEntity, boolean undo) {
		if (serverPlayerEntity == null) {
			return 0;
		}
		if (CustomTunnelModule.isBuilding(serverPlayerEntity.getUuid())) {
			WAddon.sendMessage(serverPlayerEntity, false, "message.w_addon.wait_for_tunnel");
			return 0;
		}
		final int blockCount = undo ? UndoManager.undo(serverPlayerEntity.getUuid()) : UndoManager.redo(serverPlayerEntity.getUuid());
		if (blockCount < 0) {
			WAddon.sendMessage(serverPlayerEntity, false, undo ? "message.w_addon.nothing_to_undo" : "message.w_addon.nothing_to_redo");
			return 0;
		}
		WAddon.sendMessage(serverPlayerEntity, false, undo ? "message.w_addon.undone" : "message.w_addon.redone", blockCount);
		return 1;
	}
}
