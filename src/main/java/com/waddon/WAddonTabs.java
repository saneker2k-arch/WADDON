package com.waddon;

import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.holder.ItemConvertible;
import org.mtr.mapping.holder.ItemStack;
import org.mtr.mapping.registry.CreativeModeTabHolder;

public final class WAddonTabs {

	public static final CreativeModeTabHolder MAIN;

	static {
		MAIN = WAddon.REGISTRY.createCreativeModeTabHolder(new Identifier(WAddon.MOD_ID, "main"), () -> new ItemStack(new ItemConvertible(WAddonItems.CUSTOM_TUNNEL_CREATOR.get().data)));
	}

	public static void init() {
		WAddon.LOGGER.info("Registering W-ADDON creative mode tabs");
	}
}
