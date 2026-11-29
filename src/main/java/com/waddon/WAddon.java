package com.waddon;

import com.waddon.tunnel.CustomTunnelModule;
import com.waddon.tunnel.SelectionManager;
import com.waddon.tunnel.TunnelCommands;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mapping.holder.Text;
import org.mtr.mapping.mapper.TextHelper;
import org.mtr.mapping.registry.Registry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main class of W-ADDON, started by the Fabric entry point.
 * Items, the creative tab, the command and the server events are registered through MTR's own registry.
 */
public final class WAddon {

	public static final String MOD_ID = "w_addon";
	public static final Logger LOGGER = LoggerFactory.getLogger("W-ADDON");
	public static final Registry REGISTRY = new Registry();

	private WAddon() {
	}

	/**
	 * Written to the log at the start, so it is clear which build of the addon is running.
	 */
	public static final String BUILD_ID = "seat33";

	public static void init() {
		LOGGER.info("[W-ADDON] build {} is loading", BUILD_ID);
		LOGGER.info("Starting W-ADDON");
		WAddonTabs.init();
		WAddonItems.init();
		WAddonBlocks.init();
		com.waddon.network.WNetwork.registerServer();
		SelectionManager.register();
		CustomTunnelModule.register();
		TunnelCommands.register();
		// Finish registration
		REGISTRY.init();
	}

	/**
	 * Sends a translated message to a player, either above the hotbar or in the chat.
	 */
	public static void sendMessage(ServerPlayerEntity serverPlayerEntity, boolean aboveHotbar, String translationKey, Object... arguments) {
		serverPlayerEntity.sendMessage(new Text(TextHelper.translatable(translationKey, arguments).data), aboveHotbar);
	}
}
