package com.waddon.network;

import com.waddon.seat.SeatManager;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Server to client: another player sat down on a seat of a vehicle or stood up.
 */
public final class PacketSeatSync implements WPacket {

	private final String uuid;
	private final boolean seated;

	public PacketSeatSync(String uuid, boolean seated) {
		this.uuid = uuid;
		this.seated = seated;
	}

	public static PacketSeatSync read(PacketByteBuf buf) {
		return new PacketSeatSync(buf.readString(), buf.readBoolean());
	}

	@Override
	public Identifier channel() {
		return WNetwork.SEAT_SYNC;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeString(uuid);
		buf.writeBoolean(seated);
	}

	public void runClient() {
		SeatManager.setRemoteSeated(uuid, seated);
	}
}
