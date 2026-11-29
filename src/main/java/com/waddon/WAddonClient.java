package com.waddon;

import com.waddon.render.RenderMultiDirectionNode;
import org.mtr.mapping.registry.RegistryClient;

/**
 * The client side of the addon. The addon has its own client registry, because the packets of the addon are registered in the registry of the addon and not in the one of MTR.
 */
public final class WAddonClient {

	public static final RegistryClient REGISTRY_CLIENT = new RegistryClient(WAddon.REGISTRY);

	private WAddonClient() {
	}

	public static void init() {
		REGISTRY_CLIENT.registerBlockEntityRenderer(WAddonBlocks.BLOCK_ENTITY_MULTI_DIRECTION_NODE, RenderMultiDirectionNode::new);
		com.waddon.network.WNetwork.registerClient();
		REGISTRY_CLIENT.init();
		WAddon.LOGGER.info("[Client] the client registry of W-ADDON is ready");
	}
}
