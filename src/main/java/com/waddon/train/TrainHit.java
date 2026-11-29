package com.waddon.train;

import com.waddon.WAddon;
import com.waddon.network.PacketTrainHit;
import com.waddon.network.WNetwork;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectBooleanImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mod.client.VehicleRidingMovement;
import org.mtr.mod.render.PositionAndRotation;

import java.util.HashMap;
import java.util.Map;

/**
 * A moving train hits a player who is inside the body of a car down on the tracks (a train does not go through a person).
 * The body is the box of the OBJ model of the car (its real height and width), found from the parts of the model.
 * If the player is hit by the front of the train, or is in the middle of the width of the car, the player is killed. If the player is only touched by the side of the car,
 * the player is hurt and thrown away from the car.
 * The client finds out that its player is inside a car (the cars are only known on the client) and tells the server what happened.
 * Players who ride the train, players on the platform (their feet are at the height of the floor) and players in creative mode or in spectator mode are not touched.
 */
public final class TrainHit {

	/**
	 * The train does not hurt below this speed (blocks per second), so a train that stands or creeps over a person does not hurt.
	 */
	private static final double MIN_SPEED = 3.0;
	/**
	 * The feet must be at least this far below the floor of the car (a person on the platform has the feet almost at the height of the floor).
	 */
	private static final double MIN_BELOW_FLOOR = 0.45;
	/**
	 * Within this distance of the end of the car that goes first, a player is hit by the front.
	 */
	private static final double FRONT_DEPTH = 1.3;
	/**
	 * A player who is only in this band at the side of the car is touched by the side.
	 */
	private static final double SIDE_BAND = 0.8;
	private static final double PLAYER_HEIGHT = 1.8;
	private static final long REPORT_COOLDOWN_MILLIS = 1500;

	private static final Map<Long, double[]> LAST_CAR_POSITIONS = new HashMap<>();
	private static long lastReport;

	private TrainHit() {
	}

	/**
	 * Called every frame for every car of the vehicles that are drawn.
	 */
	public static void checkCar(long vehicleId, int carNumber, ObjectArrayList<ObjectBooleanImmutablePair<Box>> floorsAndDoorways, PositionAndRotation positionAndRotation) {
		final ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (player == null || floorsAndDoorways == null || floorsAndDoorways.isEmpty() || player.isCreative() || player.isSpectator() || !player.isAlive() || VehicleRidingMovement.isRiding(vehicleId)) {
			return;
		}

		// The speed and the direction of the car, from how far its middle moved since the last frame
		final Vector3d origin = transform(positionAndRotation, 0, 0, 0);
		final long key = vehicleId * 31 + carNumber;
		final long now = System.currentTimeMillis();
		final double[] last = LAST_CAR_POSITIONS.get(key);
		LAST_CAR_POSITIONS.put(key, new double[]{origin.getXMapped(), origin.getYMapped(), origin.getZMapped(), now});
		if (last == null || now - last[3] <= 0 || now - last[3] > 500 || now - lastReport < REPORT_COOLDOWN_MILLIS) {
			return;
		}
		final double moveX = origin.getXMapped() - last[0];
		final double moveY = origin.getYMapped() - last[1];
		final double moveZ = origin.getZMapped() - last[2];
		final double moveLength = Math.sqrt(moveX * moveX + moveY * moveY + moveZ * moveZ);
		final double speed = moveLength / ((now - last[3]) / 1000.0);
		if (speed < MIN_SPEED) {
			return;
		}

		// The floors give the height of the floor; the body of the car is the box of its model (the floors alone are only the inside)
		double floorMinX = Double.MAX_VALUE;
		double floorMaxX = -Double.MAX_VALUE;
		double floorMinZ = Double.MAX_VALUE;
		double floorMaxZ = -Double.MAX_VALUE;
		double floorTop = -Double.MAX_VALUE;
		for (final ObjectBooleanImmutablePair<Box> pair : floorsAndDoorways) {
			final Box box = pair.left();
			floorMinX = Math.min(floorMinX, box.getMinXMapped());
			floorMaxX = Math.max(floorMaxX, box.getMaxXMapped());
			floorMinZ = Math.min(floorMinZ, box.getMinZMapped());
			floorMaxZ = Math.max(floorMaxZ, box.getMaxZMapped());
			floorTop = Math.max(floorTop, box.getMaxYMapped());
		}
		final double[] body = BodyBoxes.bodyOf(vehicleId, carNumber);
		final double minX;
		final double maxX;
		final double minY;
		final double maxY;
		final double minZ;
		final double maxZ;
		if (body != null) {
			minX = body[0];
			minY = body[1];
			minZ = body[2];
			maxX = body[3];
			maxY = body[4];
			maxZ = body[5];
		} else {
			// The model is not known yet: a box around the floors
			final double halfWidth = Math.max((floorMaxX - floorMinX) / 2 + 0.45, 1.2);
			minX = (floorMinX + floorMaxX) / 2 - halfWidth;
			maxX = (floorMinX + floorMaxX) / 2 + halfWidth;
			minY = floorTop - 1.9;
			maxY = floorTop + 2.5;
			minZ = floorMinZ - 0.9;
			maxZ = floorMaxZ + 0.9;
		}

		final net.minecraft.util.math.Vec3d position = player.getPos();
		final Vector3d local = positionAndRotation.transformBackwards(new Vector3d(position.x, position.y, position.z), Vector3d::rotateX, Vector3d::rotateY, Vector3d::add);
		final double localX = local.getXMapped();
		final double localY = local.getYMapped();
		final double localZ = local.getZMapped();
		final boolean inside = localX > minX && localX < maxX && localZ > minZ && localZ < maxZ
				&& localY < maxY && localY + PLAYER_HEIGHT > minY
				// A player on the platform stands at the height of the floor, this is not a hit
				&& floorTop - localY > MIN_BELOW_FLOOR;
		if (!inside) {
			return;
		}

		// Which end of the car goes first: the end that the car moves toward
		final Vector3d forwardPoint = transform(positionAndRotation, 0, 0, 1);
		final double forwardX = forwardPoint.getXMapped() - origin.getXMapped();
		final double forwardY = forwardPoint.getYMapped() - origin.getYMapped();
		final double forwardZ = forwardPoint.getZMapped() - origin.getZMapped();
		final boolean movesAlongPlusZ = forwardX * moveX + forwardY * moveY + forwardZ * moveZ > 0;
		final double leadingZ = movesAlongPlusZ ? maxZ : minZ;
		final boolean frontHit = Math.abs(localZ - leadingZ) < FRONT_DEPTH;
		final double edge = (maxX - minX) / 2 - Math.abs(localX - (minX + maxX) / 2);
		// The front of the train, or the middle of the width of the car, kills. The side of the car throws the player away.
		final boolean graze = !frontHit && edge < SIDE_BAND;

		lastReport = now;
		float awayX = 0;
		float awayZ = 0;
		if (graze) {
			// The side of the car that the player is on, in the world; the player is thrown to that side, the server wants the direction from the player to the car
			final Vector3d sidePoint = transform(positionAndRotation, 1, 0, 0);
			final double sideSign = localX >= (minX + maxX) / 2 ? 1 : -1;
			awayX = (float) (-sideSign * (sidePoint.getXMapped() - origin.getXMapped()));
			awayZ = (float) (-sideSign * (sidePoint.getZMapped() - origin.getZMapped()));
		}
		WAddon.LOGGER.info("[Train] {} by the car {} of the vehicle {} that moves at {} blocks per second", graze ? "the player is touched by the side" : "the player is hit", carNumber, vehicleId, speed);
		WNetwork.sendToServer(new PacketTrainHit(graze, awayX, awayZ));
	}

	private static Vector3d transform(PositionAndRotation positionAndRotation, double x, double y, double z) {
		return positionAndRotation.transformForwards(new Vector3d(x, y, z), Vector3d::rotateX, Vector3d::rotateY, Vector3d::add);
	}
}
