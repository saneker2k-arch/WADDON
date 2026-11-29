package com.waddon;

import com.waddon.item.ItemCustomTunnelBrush;
import com.waddon.item.ItemCustomTunnelCreator;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.holder.Item;
import org.mtr.mapping.registry.ItemRegistryObject;

public final class WAddonItems {

	public static final ItemRegistryObject CUSTOM_TUNNEL_BRUSH;
	public static final ItemRegistryObject CUSTOM_TUNNEL_CREATOR;
	public static final ItemRegistryObject CUSTOM_TUNNEL_CREATOR_KEEP;

	static {
		CUSTOM_TUNNEL_BRUSH = WAddon.REGISTRY.registerItem(new Identifier(WAddon.MOD_ID, "custom_tunnel_brush"), itemSettings -> new Item(new ItemCustomTunnelBrush(itemSettings)), WAddonTabs.MAIN);
		CUSTOM_TUNNEL_CREATOR = WAddon.REGISTRY.registerItem(new Identifier(WAddon.MOD_ID, "custom_tunnel_creator"), itemSettings -> new Item(new ItemCustomTunnelCreator(itemSettings, true)), WAddonTabs.MAIN);
		CUSTOM_TUNNEL_CREATOR_KEEP = WAddon.REGISTRY.registerItem(new Identifier(WAddon.MOD_ID, "custom_tunnel_creator_keep"), itemSettings -> new Item(new ItemCustomTunnelCreator(itemSettings, false)), WAddonTabs.MAIN);
	}

	public static void init() {
		WAddon.LOGGER.info("Registering W-ADDON items");
	}
}
