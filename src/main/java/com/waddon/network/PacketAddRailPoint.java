package com.waddon.network;

import com.waddon.WAddon;
import com.waddon.util.NodeConnector;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: put a new universal direction node on a rail (the rail is split in two at the node).
 * The packet carries the pose of the new node and the properties of the rail (in the same format as the refresh of a rail).
 */
public final class PacketAddRailPoint implements WPacket {

	private static final double MAX_PLAYER_DISTANCE = 128;

	private final BlockPos nodeA;
	private final String oldRailHexId;
	private final byte[] data;

	public PacketAddRailPoint(BlockPos nodeA, String oldRailHexId, byte[] data) {
		this.nodeA = nodeA;
		this.oldRailHexId = oldRailHexId;
		this.data = data;
	}

	public static PacketAddRailPoint read(PacketByteBuf buf) {
		return new PacketAddRailPoint(buf.readBlockPos(), buf.readString(256), buf.readByteArray());
	}

	@Override
	public Identifier channel() {
		return WNetwork.ADD_RAIL_POINT;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeBlockPos(nodeA);
		buf.writeString(oldRailHexId, 256);
		buf.writeByteArray(data);
	}

	public void runServer(ServerPlayerEntity player) {
		final net.minecraft.world.World level = player.world;
		if (!(player.hasPermissionLevel(2) || player.isCreative())) {
			player.sendMessage(Text.translatable("message.w_addon.rail_point_permission"), false);
			return;
		}
		final NodeRefreshRailPayload.Payload payload = NodeRefreshRailPayload.read(new PacketByteBuf(Unpooled.wrappedBuffer(data)));
		if (payload.rails().isEmpty()) {
			return;
		}
		final NodeRefreshRailPayload.RailEntry entry = payload.rails().get(0);
		final BlockPos newPos = payload.nodePos();
		final BlockPos nodeB = entry.otherPos();
		if (newPos.equals(nodeA) || newPos.equals(nodeB) || nodeA.equals(nodeB)
				|| !oldRailHexId.matches("[0-9A-Fa-f]+(-[0-9A-Fa-f]+){5}")
				|| player.squaredDistanceTo(newPos.getX() + 0.5, newPos.getY() + 0.5, newPos.getZ() + 0.5) > MAX_PLAYER_DISTANCE * MAX_PLAYER_DISTANCE
				|| !level.isChunkLoaded(newPos) || !level.isChunkLoaded(nodeA) || !level.isChunkLoaded(nodeB)
				|| !isNode(level, nodeA) || !isNode(level, nodeB)) {
			player.sendMessage(Text.translatable("message.w_addon.rail_point_failed"), false);
			return;
		}
		final String problem = NodeConnector.splitRail(level, nodeA, nodeB, oldRailHexId, payload, entry);
		if (problem == null) {
			player.sendMessage(Text.translatable("message.w_addon.rail_point_added", newPos.getX(), newPos.getY(), newPos.getZ()), false);
		} else {
			WAddon.LOGGER.info("[Node] the point at {} was not added: {}", newPos, problem);
			player.sendMessage(Text.translatable(problem), false);
		}
	}

	private static boolean isNode(net.minecraft.world.World level, BlockPos pos) {
		final net.minecraft.block.Block block = level.getBlockState(pos).getBlock();
		return block instanceof org.mtr.mod.block.BlockNode || block instanceof com.waddon.blocks.BlockMultiDirectionNode;
	}
}
