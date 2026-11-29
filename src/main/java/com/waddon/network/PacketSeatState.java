package com.waddon.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Client to server: the player sat down on a seat of a vehicle or stood up.
 * The server tells the other players, so that everyone sees the player sitting.
 * While the player sits, the client repeats this every couple of seconds, so the state is never stuck if a player leaves.
 */
public final class PacketSeatState implements WPacket {

	private final boolean seated;

	public PacketSeatState(boolean seated) {
		this.seated = seated;
	}

	public static PacketSeatState read(PacketByteBuf buf) {
		return new PacketSeatState(buf.readBoolean());
	}

	@Override
	public Identifier channel() {
		return WNetwork.SEAT_STATE;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeBoolean(seated);
	}

	public void runServer(ServerPlayerEntity player) {
		final String uuid = player.getUuid().toString();
		for (final ServerPlayerEntity other : ((net.minecraft.server.world.ServerWorld) player.world).getPlayers()) {
			if (other != player) {
				WNetwork.sendToClient(other, new PacketSeatSync(uuid, seated));
			}
		}
	}
}
