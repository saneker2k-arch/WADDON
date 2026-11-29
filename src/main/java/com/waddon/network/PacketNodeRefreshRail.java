package com.waddon.network;

import com.waddon.WAddon;
import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.util.NodeConnector;
import com.waddon.util.RailTiltCarry;
import io.netty.buffer.Unpooled;
import net.minecraft.block.Block;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;
import org.mtr.core.data.Rail;


/**
 * Client to server: the new pose of a universal direction node and the rails that have to be rebuilt to follow it.
 * The pose is sent together with the request, so the server never rebuilds a rail with an old pose.
 */
public final class PacketNodeRefreshRail implements WPacket {

	private final byte[] data;

	public PacketNodeRefreshRail(byte[] data) {
		this.data = data;
	}

	public static PacketNodeRefreshRail read(PacketByteBuf buf) {
		return new PacketNodeRefreshRail(buf.readByteArray());
	}

	@Override
	public net.minecraft.util.Identifier channel() {
		return WNetwork.NODE_REFRESH_RAIL;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeByteArray(data);
	}

	public void runServer(net.minecraft.server.network.ServerPlayerEntity serverPlayerEntity) {
		final NodeRefreshRailPayload.Payload payload = NodeRefreshRailPayload.read(new PacketByteBuf(Unpooled.wrappedBuffer(data)));
		WAddon.LOGGER.info("[Node] the server got a refresh for the node {} with {} rail(s)", payload.nodePos(), payload.rails().size());
		final net.minecraft.world.World level = serverPlayerEntity.world;
		final BlockPos nodePos = payload.nodePos();
		final double newDirection = payload.direction();
		final net.minecraft.block.entity.BlockEntity blockEntity = level.getBlockEntity(nodePos);
		if (!(blockEntity instanceof BlockEntityMultiDirectionNode)) {
			WAddon.LOGGER.warn("[NodeConnector] no universal direction node at {}", nodePos);
			return;
		}
		final BlockEntityMultiDirectionNode node = (BlockEntityMultiDirectionNode) blockEntity;
		node.setNodeOffset(payload.offsetX(), payload.offsetY(), payload.offsetZ());
		node.setNodeAngles(payload.pitchDeg(), payload.rollDeg());
		node.setSuperelevation(payload.superelevation());
		node.setRollOffsetM(payload.rollOffsetM());
		if (payload.directionBonded()) {
			node.setDirectionBonded(newDirection);
		} else {
			node.setDirectionUnbound(newDirection);
		}
		node.setConnected(true);
		level.updateListeners(nodePos, level.getBlockState(nodePos), level.getBlockState(nodePos), Block.NOTIFY_ALL);

		for (final NodeRefreshRailPayload.RailEntry entry : payload.rails()) {
			final BlockPos otherPos = entry.otherPos();
			final NodeConnector.RailAttrs attrs = new NodeConnector.RailAttrs(
					entry.speedAtNode(), entry.speedAtOther(), Rail.Shape.values()[entry.shapeOrdinal()],
					(entry.flags() & 1) != 0, (entry.flags() & 2) != 0, (entry.flags() & 4) != 0, (entry.flags() & 8) != 0, (entry.flags() & 16) != 0,
					entry.styles());
			final RailTiltCarry tiltCarry = entry.tilt();
			if (!NodeConnector.refreshNodeRail(level, nodePos, newDirection, otherPos, attrs, tiltCarry)) {
				WAddon.LOGGER.warn("[NodeConnector] rail {}->{} was not rebuilt (invalid pose), the old rail is kept", nodePos, otherPos);
				continue;
			}
			NodeConnector.markConnected(level, nodePos);
			NodeConnector.markConnected(level, otherPos);
		}
	}
}
