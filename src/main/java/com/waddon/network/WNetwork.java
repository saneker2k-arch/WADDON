package com.waddon.network;

import com.waddon.WAddon;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class WNetwork {

	public static final Identifier NODE_SYNC = new Identifier(WAddon.MOD_ID, "node_sync");
	public static final Identifier NODE_REFRESH_RAIL = new Identifier(WAddon.MOD_ID, "node_refresh_rail");
	public static final Identifier RAIL_TILT_EDIT = new Identifier(WAddon.MOD_ID, "rail_tilt_edit");
	public static final Identifier ADD_RAIL_POINT = new Identifier(WAddon.MOD_ID, "add_rail_point");
	public static final Identifier TRAIN_HIT = new Identifier(WAddon.MOD_ID, "train_hit");
	public static final Identifier SEAT_STATE = new Identifier(WAddon.MOD_ID, "seat_state");
	public static final Identifier SEAT_SYNC = new Identifier(WAddon.MOD_ID, "seat_sync");

	private WNetwork() {
	}

	/**
	 * The packets that the client sends to the server. Call on the server and on the client.
	 */
	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(NODE_SYNC, (server, player, handler, buf, responseSender) -> {
			final PacketNodeSync packet = PacketNodeSync.read(buf);
			server.execute(() -> packet.runServer(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(NODE_REFRESH_RAIL, (server, player, handler, buf, responseSender) -> {
			final PacketNodeRefreshRail packet = PacketNodeRefreshRail.read(buf);
			server.execute(() -> packet.runServer(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(RAIL_TILT_EDIT, (server, player, handler, buf, responseSender) -> {
			final PacketRailTiltEdit packet = PacketRailTiltEdit.read(buf);
			server.execute(() -> packet.runServer(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(ADD_RAIL_POINT, (server, player, handler, buf, responseSender) -> {
			final PacketAddRailPoint packet = PacketAddRailPoint.read(buf);
			server.execute(() -> packet.runServer(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(TRAIN_HIT, (server, player, handler, buf, responseSender) -> {
			final PacketTrainHit packet = PacketTrainHit.read(buf);
			server.execute(() -> packet.runServer(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(SEAT_STATE, (server, player, handler, buf, responseSender) -> {
			final PacketSeatState packet = PacketSeatState.read(buf);
			server.execute(() -> packet.runServer(player));
		});
	}

	/**
	 * The packets that the server sends to the client. Call on the client only.
	 */
	public static void registerClient() {
		ClientPlayNetworking.registerGlobalReceiver(SEAT_SYNC, (client, handler, buf, responseSender) -> {
			final PacketSeatSync packet = PacketSeatSync.read(buf);
			client.execute(packet::runClient);
		});
	}

	public static void sendToServer(WPacket packet) {
		final PacketByteBuf buf = PacketByteBufs.create();
		packet.write(buf);
		ClientPlayNetworking.send(packet.channel(), buf);
	}

	public static void sendToClient(ServerPlayerEntity player, WPacket packet) {
		final PacketByteBuf buf = PacketByteBufs.create();
		packet.write(buf);
		ServerPlayNetworking.send(player, packet.channel(), buf);
	}
}
