package com.waddon.network;

import com.waddon.train.TrainHitServer;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Client to server: a moving train has hit the player. If the train only touched the player with its side ({@code graze}), the packet also tells the direction from the player to the car.
 */
public final class PacketTrainHit implements WPacket {

	private final boolean graze;
	private final float towardCarX;
	private final float towardCarZ;

	public PacketTrainHit(boolean graze, float towardCarX, float towardCarZ) {
		this.graze = graze;
		this.towardCarX = towardCarX;
		this.towardCarZ = towardCarZ;
	}

	public static PacketTrainHit read(PacketByteBuf buf) {
		return new PacketTrainHit(buf.readBoolean(), buf.readFloat(), buf.readFloat());
	}

	@Override
	public Identifier channel() {
		return WNetwork.TRAIN_HIT;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeBoolean(graze);
		buf.writeFloat(towardCarX);
		buf.writeFloat(towardCarZ);
	}

	public void runServer(ServerPlayerEntity player) {
		if (graze) {
			TrainHitServer.graze(player, towardCarX, towardCarZ);
		} else {
			TrainHitServer.kill(player);
		}
	}
}
