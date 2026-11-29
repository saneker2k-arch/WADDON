package com.waddon.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: the superelevation of one rail, edited in the per-rail screen of a universal direction node.
 */
public final class PacketRailTiltEdit implements WPacket {

	private final long position1;
	private final long position2;
	private final boolean setTilt;
	private final boolean clearTilt;
	private final double startDegrees;
	private final double middleDegrees;
	private final double endDegrees;
	private final float halfGauge;

	public static PacketRailTiltEdit read(PacketByteBuf buf) {
		return new PacketRailTiltEdit(buf.readBlockPos(), buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
	}

	@Override
	public net.minecraft.util.Identifier channel() {
		return WNetwork.RAIL_TILT_EDIT;
	}

	public PacketRailTiltEdit(BlockPos position1, BlockPos position2, boolean setTilt, boolean clearTilt, double startDegrees, double middleDegrees, double endDegrees, float halfGauge) {
		this.position1 = position1.asLong();
		this.position2 = position2.asLong();
		this.setTilt = setTilt;
		this.clearTilt = clearTilt;
		this.startDegrees = startDegrees;
		this.middleDegrees = middleDegrees;
		this.endDegrees = endDegrees;
		this.halfGauge = halfGauge;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeBlockPos(BlockPos.fromLong(position1));
		buf.writeBlockPos(BlockPos.fromLong(position2));
		buf.writeBoolean(setTilt);
		buf.writeBoolean(clearTilt);
		buf.writeDouble(startDegrees);
		buf.writeDouble(middleDegrees);
		buf.writeDouble(endDegrees);
		buf.writeFloat(halfGauge);
	}

	public void runServer(net.minecraft.server.network.ServerPlayerEntity player) {
		RailTiltPackets.handleRailTiltEdit(player, BlockPos.fromLong(position1), BlockPos.fromLong(position2), setTilt, clearTilt, startDegrees, middleDegrees, endDegrees, halfGauge);
	}
}
