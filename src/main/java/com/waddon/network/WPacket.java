package com.waddon.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * A packet of the addon. The packets use the networking of Fabric API on their own channels (w_addon:...),
 * so they never depend on how MTR registers its own packets.
 */
public interface WPacket {

	Identifier channel();

	void write(PacketByteBuf buf);
}
