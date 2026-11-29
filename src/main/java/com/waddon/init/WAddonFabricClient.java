package com.waddon.init;

import com.waddon.WAddonClient;
import net.fabricmc.api.ClientModInitializer;

public final class WAddonFabricClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		WAddonClient.init();
	}
}
