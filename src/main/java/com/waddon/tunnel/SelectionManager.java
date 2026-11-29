package com.waddon.tunnel;

import com.waddon.WAddon;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Remembers the area every player has selected with the Custom Tunnel Brush, and the area they copied with //mtrcopy.
 * This is kept in memory on the server only.
 */
public final class SelectionManager {

	public static final class Selection {

		public BlockPos pos1;
		public BlockPos pos2;
	}

	private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();
	private static final Map<UUID, TunnelProfile> CLIPBOARDS = new HashMap<>();

	private SelectionManager() {
	}

	public static void register() {
		WAddon.REGISTRY.eventRegistry.registerPlayerDisconnect((minecraftServer, serverPlayerEntity) -> {
			SELECTIONS.remove(serverPlayerEntity.getUuid());
			CLIPBOARDS.remove(serverPlayerEntity.getUuid());
			UndoManager.clear(serverPlayerEntity.getUuid());
		});
	}

	public static void setPosition1(ServerPlayerEntity serverPlayerEntity, BlockPos blockPos) {
		SELECTIONS.computeIfAbsent(serverPlayerEntity.getUuid(), uuid -> new Selection()).pos1 = blockPos;
		WAddon.sendMessage(serverPlayerEntity, true, "message.w_addon.pos1_set", blockPos.getX(), blockPos.getY(), blockPos.getZ());
	}

	public static void setPosition2(ServerPlayerEntity serverPlayerEntity, BlockPos blockPos) {
		SELECTIONS.computeIfAbsent(serverPlayerEntity.getUuid(), uuid -> new Selection()).pos2 = blockPos;
		WAddon.sendMessage(serverPlayerEntity, true, "message.w_addon.pos2_set", blockPos.getX(), blockPos.getY(), blockPos.getZ());
	}

	public static Selection getSelection(UUID uuid) {
		return SELECTIONS.get(uuid);
	}

	public static void setClipboard(UUID uuid, TunnelProfile tunnelProfile) {
		CLIPBOARDS.put(uuid, tunnelProfile);
	}

	public static TunnelProfile getClipboard(UUID uuid) {
		return CLIPBOARDS.get(uuid);
	}
}
