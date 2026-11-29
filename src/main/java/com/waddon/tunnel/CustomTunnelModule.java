package com.waddon.tunnel;

import com.waddon.WAddon;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Runs the tunnels that are being built. Like MTR's own rail actions, only one tunnel per world is built at a time.
 */
public final class CustomTunnelModule {

	private static final List<CustomTunnelAction> ACTIONS = new CopyOnWriteArrayList<>();

	private CustomTunnelModule() {
	}

	public static void register() {
		WAddon.REGISTRY.eventRegistry.registerEndWorldTick(serverWorld -> {
			for (final CustomTunnelAction action : ACTIONS) {
				if (action.isInWorld(serverWorld)) {
					if (action.build()) {
						ACTIONS.remove(action);
					}
					break;
				}
			}
		});
	}

	public static boolean isBuilding(java.util.UUID playerId) {
		for (final CustomTunnelAction action : ACTIONS) {
			if (action.getPlayerId().equals(playerId)) {
				return true;
			}
		}
		return false;
	}

	public static void add(CustomTunnelAction action) {
		ACTIONS.add(action);
	}
}
