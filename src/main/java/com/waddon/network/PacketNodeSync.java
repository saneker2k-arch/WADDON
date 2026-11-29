package com.waddon.network;

import com.waddon.WAddon;
import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: the values of a universal direction node.
 */
public final class PacketNodeSync implements WPacket {

	private final BlockPos blockPos;
	private final byte[] data;

	public PacketNodeSync(BlockPos blockPos, byte[] data) {
		this.blockPos = blockPos;
		this.data = data;
	}

	public static PacketNodeSync read(PacketByteBuf buf) {
		return new PacketNodeSync(buf.readBlockPos(), buf.readByteArray());
	}

	@Override
	public Identifier channel() {
		return WNetwork.NODE_SYNC;
	}

	@Override
	public void write(PacketByteBuf buf) {
		buf.writeBlockPos(blockPos);
		buf.writeByteArray(data);
	}

	public void runServer(ServerPlayerEntity player) {
		final net.minecraft.world.World world = player.world;
		if (!world.isChunkLoaded(blockPos)) {
			return;
		}
		final net.minecraft.block.entity.BlockEntity blockEntity = world.getBlockEntity(blockPos);
		WAddon.LOGGER.info("[Node] the server got the values of the node at {} (block entity found: {})", blockPos, blockEntity instanceof BlockEntityMultiDirectionNode);
		if (blockEntity instanceof BlockEntityMultiDirectionNode) {
			((BlockEntityMultiDirectionNode) blockEntity).readC2S(new PacketByteBuf(Unpooled.wrappedBuffer(data)));
		}
	}
}
