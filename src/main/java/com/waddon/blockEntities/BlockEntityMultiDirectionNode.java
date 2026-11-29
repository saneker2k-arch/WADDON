package com.waddon.blockEntities;

import com.waddon.WAddonBlocks;
import com.waddon.mappings.rail.RailPoseExtra;
import com.waddon.network.PacketNodeSync;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.mapping.holder.*;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mod.Init;
import org.mtr.mod.client.MinecraftClientData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The data of a universal direction node: a rail node with any direction, a free offset inside the block, and a pitch and roll.
 * The client edits the values and sends them to the server, which rebuilds the rails that are connected to the node.
 * Ported from FangSu MTR Addon (MIT license, 596wjr).
 */
public class BlockEntityMultiDirectionNode extends BlockEntityExtension {

	private static final String KEY_DIRECTION = "direction";
	private static final String KEY_CONNECTED = "connected";
	private static final String KEY_DIRECTION_BONDED = "directionBonded";
	private static final String KEY_OFFSET_X = "offsetX";
	private static final String KEY_OFFSET_Y = "offsetY";
	private static final String KEY_OFFSET_Z = "offsetZ";
	private static final String KEY_PITCH_DEG = "pitchDeg";
	private static final String KEY_ROLL_DEG = "rollDeg";
	private static final String KEY_SUPERELEVATION = "superelevation";
	private static final String KEY_ROLL_OFFSET_M = "rollOffsetM";

	public static final double MAX_OFFSET = 2.0D;
	public static final double MAX_PITCH_DEG = 60.0D;
	public static final double MAX_ROLL_DEG = 45.0D;
	public static final double MIN_HALF_GAUGE = 0.25D;
	public static final double MAX_HALF_GAUGE = 2.0D;

	private double direction;
	private boolean connected;
	private boolean directionBonded;
	private double offsetX;
	private double offsetY;
	private double offsetZ;
	private double pitchDeg;
	private double rollDeg;
	private boolean superelevation = true;
	private double rollOffsetM = RailPoseExtra.DEFAULT_HALF_GAUGE;

	private boolean pendingRefresh;
	private long nextRetryTime;
	private int retryCount;
	private static final int MAX_RETRY = 10;
	private static final long RETRY_INTERVAL_MS = 1000;

	public BlockEntityMultiDirectionNode(BlockPos blockPos, BlockState blockState) {
		super(WAddonBlocks.BLOCK_ENTITY_MULTI_DIRECTION_NODE.get(), blockPos, blockState);
	}

	// ---- NBT ----

	@Override
	public void readCompoundTag(CompoundTag compoundTag) {
		direction = wrapDirectionDegrees(compoundTag.getDouble(KEY_DIRECTION));
		connected = compoundTag.getBoolean(KEY_CONNECTED);
		directionBonded = compoundTag.getBoolean(KEY_DIRECTION_BONDED);
		offsetX = clampOffset(compoundTag.getDouble(KEY_OFFSET_X));
		offsetY = clampOffset(compoundTag.getDouble(KEY_OFFSET_Y));
		offsetZ = clampOffset(compoundTag.getDouble(KEY_OFFSET_Z));
		pitchDeg = clampPitch(compoundTag.getDouble(KEY_PITCH_DEG));
		rollDeg = clampRoll(compoundTag.getDouble(KEY_ROLL_DEG));
		superelevation = !compoundTag.contains(KEY_SUPERELEVATION) || compoundTag.getBoolean(KEY_SUPERELEVATION);
		rollOffsetM = compoundTag.contains(KEY_ROLL_OFFSET_M) ? clampHalfGauge(compoundTag.getDouble(KEY_ROLL_OFFSET_M)) : RailPoseExtra.DEFAULT_HALF_GAUGE;
	}

	@Override
	public void writeCompoundTag(CompoundTag compoundTag) {
		compoundTag.putDouble(KEY_DIRECTION, direction);
		compoundTag.putBoolean(KEY_CONNECTED, connected);
		compoundTag.putBoolean(KEY_DIRECTION_BONDED, directionBonded);
		compoundTag.putDouble(KEY_OFFSET_X, offsetX);
		compoundTag.putDouble(KEY_OFFSET_Y, offsetY);
		compoundTag.putDouble(KEY_OFFSET_Z, offsetZ);
		compoundTag.putDouble(KEY_PITCH_DEG, pitchDeg);
		compoundTag.putDouble(KEY_ROLL_DEG, rollDeg);
		compoundTag.putBoolean(KEY_SUPERELEVATION, superelevation);
		compoundTag.putDouble(KEY_ROLL_OFFSET_M, rollOffsetM);
	}

	// ---- direction ----

	public double getDirectionDegrees() {
		return direction;
	}

	public boolean isConnected() {
		return connected;
	}

	public boolean isDirectionBonded() {
		return directionBonded;
	}

	public static double wrapDirectionDegrees(double value) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return 0;
		}
		double wrapped = value % 360.0;
		if (wrapped < 0) {
			wrapped += 360.0;
		}
		return wrapped == 0 ? 0 : wrapped;
	}

	public void setDirectionAndBind(double degrees) {
		setDirectionBonded(degrees);
	}

	public void setConnected(boolean connected) {
		this.connected = connected;
		markDirty2();
		syncToPeer();
	}

	public void setDirectionBonded(double degrees) {
		direction = wrapDirectionDegrees(degrees);
		directionBonded = true;
		markDirty2();
		syncToPeer();
	}

	public void setDirectionUnbound(double degrees) {
		direction = wrapDirectionDegrees(degrees);
		markDirty2();
		sendUpdateC2S();
	}

	public void setRotationBonded(boolean bonded) {
		directionBonded = bonded;
		markDirty2();
		sendUpdateC2S();
	}

	// ---- offset ----

	public double getOffsetX() {
		return offsetX;
	}

	public double getOffsetY() {
		return offsetY;
	}

	public double getOffsetZ() {
		return offsetZ;
	}

	public boolean hasOffset() {
		return offsetX != 0 || offsetY != 0 || offsetZ != 0;
	}

	public void setNodeOffset(double x, double y, double z) {
		final double newX = clampOffset(x);
		final double newY = clampOffset(y);
		final double newZ = clampOffset(z);
		if (newX == offsetX && newY == offsetY && newZ == offsetZ) {
			return;
		}
		offsetX = newX;
		offsetY = newY;
		offsetZ = newZ;
		markDirty2();
		syncToPeer();
	}

	/**
	 * Client: writes the offset and sends it to the server.
	 */
	public void setOffsetAndSync(double x, double y, double z) {
		setNodeOffset(x, y, z);
		final World world = getWorld2();
		if (world != null && world.isClient()) {
			sendUpdateC2S();
		}
	}

	/**
	 * Client: writes the offset, sends it to the server and rebuilds the connected rails.
	 */
	public void applyOffsetAndSync(double x, double y, double z) {
		setNodeOffset(x, y, z);
		final World world = getWorld2();
		if (world == null || !world.isClient()) {
			return;
		}
		sendUpdateC2S();
		refreshConnectedRailsIfNeeded();
	}

	public static double clampOffset(double value) {
		if (Double.isNaN(value)) {
			return 0;
		}
		return Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, value));
	}

	// ---- pitch and roll ----

	public double getPitchDegrees() {
		return pitchDeg;
	}

	public double getRollDegrees() {
		return rollDeg;
	}

	public boolean hasTilt() {
		return pitchDeg != 0 || rollDeg != 0;
	}

	public void setNodeAngles(double pitch, double roll) {
		final double newPitch = clampPitch(pitch);
		final double newRoll = clampRoll(roll);
		if (newPitch == pitchDeg && newRoll == rollDeg) {
			return;
		}
		pitchDeg = newPitch;
		rollDeg = newRoll;
		markDirty2();
		syncToPeer();
	}

	public void setAnglesAndSync(double pitch, double roll) {
		setNodeAngles(pitch, roll);
		final World world = getWorld2();
		if (world != null && world.isClient()) {
			sendUpdateC2S();
		}
	}

	public static double clampPitch(double value) {
		return clampAngle(value, MAX_PITCH_DEG);
	}

	public static double clampRoll(double value) {
		return clampAngle(value, MAX_ROLL_DEG);
	}

	private static double clampAngle(double value, double limit) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return 0;
		}
		return Math.max(-limit, Math.min(limit, value));
	}

	public boolean isSuperelevationEnabled() {
		return superelevation;
	}

	public double getRollOffsetM() {
		return rollOffsetM;
	}

	public void setSuperelevation(boolean enabled) {
		if (superelevation != enabled) {
			superelevation = enabled;
			markDirty2();
			syncToPeer();
		}
	}

	public void setRollOffsetM(double metres) {
		final double clamped = clampHalfGauge(metres);
		if (clamped != rollOffsetM) {
			rollOffsetM = clamped;
			markDirty2();
			syncToPeer();
		}
	}

	public static double clampHalfGauge(double value) {
		if (Double.isNaN(value)) {
			return RailPoseExtra.DEFAULT_HALF_GAUGE;
		}
		return Math.max(MIN_HALF_GAUGE, Math.min(MAX_HALF_GAUGE, value));
	}

	// ---- rebuilding the rails that are connected to this node ----

	/**
	 * Client: collects the rails of this node from the synced data and asks the server to rebuild them with the new pose.
	 */
	public void refreshConnectedRailsIfNeeded() {
		final World world = getWorld2();
		if (world == null || !world.isClient()) {
			return;
		}
		final BlockPos blockPos = getPos2();
		final List<net.minecraft.util.math.BlockPos> others = com.waddon.util.NodeConnector.findConnectedEndpoints(blockPos.data);
		com.waddon.WAddon.LOGGER.info("[Node] refresh requested at {}: {} endpoint(s) in the client data", blockPos.data, others.size());
		if (others.isEmpty()) {
			scheduleRetry();
			return;
		}
		final Position nodePosition = Init.blockPosToPosition(blockPos);
		final Map<Position, Rail> connections = MinecraftClientData.getInstance().positionsToRail.get(nodePosition);
		final List<net.minecraft.util.math.BlockPos> connectedList = new ArrayList<>();
		if (connections != null) {
			for (final net.minecraft.util.math.BlockPos other : others) {
				if (connections.containsKey(Init.blockPosToPosition(new BlockPos(other)))) {
					connectedList.add(other);
				}
			}
		}
		if (connectedList.isEmpty()) {
			com.waddon.WAddon.LOGGER.info("[Node] refresh at {} waits: the rails are not in the client data yet", blockPos.data);
			scheduleRetry();
			return;
		}
		final List<com.waddon.network.NodeRefreshRailPayload.RailEntry> entries = new ArrayList<>(connectedList.size());
		for (final net.minecraft.util.math.BlockPos other : connectedList) {
			final Position otherPosition = Init.blockPosToPosition(new BlockPos(other));
			final Rail rail = connections.get(otherPosition);
			final long speedAtNode = Math.round(rail.getSpeedLimitMetersPerMillisecond(nodePosition) * 3600);
			final long speedAtOther = Math.round(rail.getSpeedLimitMetersPerMillisecond(otherPosition) * 3600);
			final int flags = (rail.isPlatform() ? 1 : 0) | (rail.isSiding() ? 2 : 0) | (rail.canTurnBack() ? 4 : 0) | (rail.canAccelerate() ? 8 : 0) | (rail.canConnectRemotely() ? 16 : 0);
			entries.add(new com.waddon.network.NodeRefreshRailPayload.RailEntry(
					other, speedAtNode, speedAtOther, rail.railMath.getShape().ordinal(), flags,
					new ArrayList<>(rail.getStyles()), carryRailTilt(rail, nodePosition, otherPosition)));
		}
		final PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
		com.waddon.network.NodeRefreshRailPayload.write(buf, new com.waddon.network.NodeRefreshRailPayload.Payload(
				blockPos.data, direction, offsetX, offsetY, offsetZ, pitchDeg, rollDeg, superelevation, rollOffsetM, directionBonded, entries));
		com.waddon.WAddon.LOGGER.info("[Node] sending the refresh of {} rail(s) to the server (direction={}, pitch={}, roll={})", entries.size(), direction, pitchDeg, rollDeg);
		com.waddon.network.WNetwork.sendToServer(new com.waddon.network.PacketNodeRefreshRail(toBytes(buf)));
		pendingRefresh = false;
		retryCount = 0;
	}

	/**
	 * The properties of a rail, in the form that is sent to the server.
	 */
	public static com.waddon.network.NodeRefreshRailPayload.RailEntry describeRail(Rail rail, Position nodePosition, Position otherPosition, net.minecraft.util.math.BlockPos other) {
		final long speedAtNode = Math.round(rail.getSpeedLimitMetersPerMillisecond(nodePosition) * 3600);
		final long speedAtOther = Math.round(rail.getSpeedLimitMetersPerMillisecond(otherPosition) * 3600);
		final int flags = (rail.isPlatform() ? 1 : 0) | (rail.isSiding() ? 2 : 0) | (rail.canTurnBack() ? 4 : 0) | (rail.canAccelerate() ? 8 : 0) | (rail.canConnectRemotely() ? 16 : 0);
		return new com.waddon.network.NodeRefreshRailPayload.RailEntry(
				other, speedAtNode, speedAtOther, rail.railMath.getShape().ordinal(), flags,
				new ArrayList<>(rail.getStyles()), carryRailTilt(rail, nodePosition, otherPosition));
	}

	private static com.waddon.util.RailTiltCarry carryRailTilt(Rail rail, Position nodePosition, Position otherPosition) {
		final RailPoseExtra pose = com.waddon.mtr.rail.RailPoseExtraHolder.peek(rail);
		if (!pose.hasRailTilt()) {
			return com.waddon.util.RailTiltCarry.NONE;
		}
		final Position oldFirst = ((com.waddon.mtr.rail.RailPoseExtraHolder) (Object) rail).fangsu$getPosition1();
		if (samePosition(oldFirst, nodePosition)) {
			return com.waddon.util.RailTiltCarry.fromPose(pose, false);
		}
		if (samePosition(oldFirst, otherPosition)) {
			return com.waddon.util.RailTiltCarry.fromPose(pose, true);
		}
		return com.waddon.util.RailTiltCarry.fromPose(pose, false);
	}

	private static boolean samePosition(Position left, Position right) {
		return left != null && right != null && left.getX() == right.getX() && left.getY() == right.getY() && left.getZ() == right.getZ();
	}

	private void scheduleRetry() {
		final World world = getWorld2();
		if (world == null || !world.isClient()) {
			return;
		}
		if (retryCount >= MAX_RETRY) {
			pendingRefresh = false;
			retryCount = 0;
			return;
		}
		pendingRefresh = true;
		retryCount++;
		nextRetryTime = System.currentTimeMillis() + RETRY_INTERVAL_MS;
	}

	/**
	 * Called by the client tick: repeats a refresh that had to wait for the rail data to arrive.
	 */
	public void tickPendingRefresh() {
		if (pendingRefresh && System.currentTimeMillis() >= nextRetryTime) {
			pendingRefresh = false;
			refreshConnectedRailsIfNeeded();
		}
	}

	// ---- client to server sync ----

	public void sendUpdateC2S() {
		final World world = getWorld2();
		if (world != null && world.isClient()) {
			final PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
			writeC2S(buf);
			com.waddon.network.WNetwork.sendToServer(new PacketNodeSync(getPos2().data, toBytes(buf)));
		}
		markDirty2();
	}

	private void syncToPeer() {
		final World world = getWorld2();
		if (world != null && !world.isClient()) {
			final BlockState state = getCachedState2();
			world.data.updateListeners(getPos2().data, state.data, state.data, 3);
		}
	}

	public void writeC2S(PacketByteBuf buf) {
		buf.writeDouble(direction);
		buf.writeBoolean(connected);
		buf.writeBoolean(directionBonded);
		buf.writeDouble(offsetX);
		buf.writeDouble(offsetY);
		buf.writeDouble(offsetZ);
		buf.writeDouble(pitchDeg);
		buf.writeDouble(rollDeg);
		buf.writeBoolean(superelevation);
		buf.writeDouble(rollOffsetM);
	}

	public void readC2S(PacketByteBuf buf) {
		direction = wrapDirectionDegrees(buf.readDouble());
		connected = buf.readBoolean();
		directionBonded = buf.readBoolean();
		if (buf.readableBytes() >= 24) {
			offsetX = clampOffset(buf.readDouble());
			offsetY = clampOffset(buf.readDouble());
			offsetZ = clampOffset(buf.readDouble());
		}
		if (buf.readableBytes() >= 16) {
			pitchDeg = clampPitch(buf.readDouble());
			rollDeg = clampRoll(buf.readDouble());
		}
		if (buf.readableBytes() >= 9) {
			superelevation = buf.readBoolean();
			rollOffsetM = clampHalfGauge(buf.readDouble());
		}
		markDirty2();
		syncToPeer();
	}

	public static byte[] toBytes(ByteBuf buf) {
		final byte[] bytes = new byte[buf.readableBytes()];
		buf.getBytes(buf.readerIndex(), bytes);
		return bytes;
	}
}
