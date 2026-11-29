package com.waddon.init;

import com.waddon.WAddon;
import net.fabricmc.api.ModInitializer;

public final class WAddonFabric implements ModInitializer {

	@Override
	public void onInitialize() {
		WAddon.init();
	}
}
