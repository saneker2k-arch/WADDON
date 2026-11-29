package com.waddon.seat;

import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.ClientPlayerEntity;
import org.mtr.mapping.holder.MinecraftClient;
import org.mtr.mapping.holder.Vector3d;
import com.waddon.network.PacketSeatState;
import com.waddon.render.RailRollRenderHelper;
import org.mtr.mod.render.PositionAndRotation;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Seats for Blockbench vehicle models: a part with the type {@code SEAT} in the model properties becomes a seat.
 * Look at a seat while riding a vehicle and press the left mouse button to sit down. Sneak, jump or walk to stand up.
 * The seat is only on the client of the player who sits.
 */
public final class SeatManager {

	/**
	 * The boxes of every seat part, in the same coordinate space as the floors of the vehicle.
	 */
	/**
	 * The parts that were written with the type SEAT. MTR does not know how to draw that type, so such a part is turned into a normal part (it is drawn) and is only remembered here.
	 */
	private static final java.util.Set<Object> SEAT_PARTS = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));
	private static final Map<Object, List<Box>> SEAT_BOXES = Collections.synchronizedMap(new IdentityHashMap<>());
	/**
	 * The seats of the cars that were rendered recently, as [vehicle ID, car number] to the seat boxes.
	 */
	private static final Map<Long, SeatEntry> FRAME_SEATS = new HashMap<>();

	private static final double REACH = 3.5;
	private static final double SIT_DROP = 0.72;
	private static final long STAND_UP_DELAY_MILLIS = 400;

	private static long seatedVehicleId;
	private static int seatedCarNumber;
	private static Box seatedBox;
	private static long seatedSince;

	private static long hoveredVehicleId;
	private static int hoveredCarNumber;
	private static Box hoveredBox;
	private static boolean hintShown;
	private static long lastRidingLog;
	private static long lastStateSent;
	private static long lastSeatedUpdate;

	/**
	 * The players who sit on a seat, as seen by this client: UUID to the time of the last message about them.
	 */
	private static final Map<String, Long> REMOTE_SEATED = new HashMap<>();
	private static final long STATE_REPEAT_MILLIS = 2000;
	private static final long REMOTE_EXPIRE_MILLIS = 5000;

	private SeatManager() {
	}

	// ---- registering seats ----

	public static void markSeatPart(Object part) {
		SEAT_PARTS.add(part);
	}

	public static boolean isMarkedSeatPart(Object part) {
		return SEAT_PARTS.contains(part);
	}

	/**
	 * Changes the type of a part (a final field of MTR) with reflection.
	 */
	public static boolean writeField(Object object, String name, Object value) {
		try {
			Class<?> clazz = object.getClass();
			while (clazz != null) {
				try {
					final Field field = clazz.getDeclaredField(name);
					field.setAccessible(true);
					field.set(object, value);
					return true;
				} catch (NoSuchFieldException ignored) {
					clazz = clazz.getSuperclass();
				}
			}
		} catch (Exception ignored) {
		}
		return false;
	}

	public static void registerSeatBoxes(Object part, List<Box> boxes) {
		SEAT_BOXES.put(part, boxes);
	}

	public static boolean isSeatPart(Object part) {
		return SEAT_BOXES.containsKey(part);
	}

	/**
	 * Called every time a model of a car is rendered, to remember where the seats of the car are.
	 */
	public static void addFrameSeats(long vehicleId, int carNumber, Object part) {
		final List<Box> boxes = SEAT_BOXES.get(part);
		if (boxes == null) {
			return;
		}
		final long key = key(vehicleId, carNumber);
		final long now = System.currentTimeMillis();
		if (!FRAME_SEATS.containsKey(key)) {
			com.waddon.WAddon.LOGGER.info("[Seat] the car {} of the vehicle {} has {} seat box(es) in a part", carNumber, vehicleId, boxes.size());
		}
		SeatEntry entry = FRAME_SEATS.get(key);
		if (entry == null || now - entry.time > 500) {
			entry = new SeatEntry();
			FRAME_SEATS.put(key, entry);
		}
		entry.time = now;
		entry.boxes.addAll(boxes);
	}

	// ---- sitting ----

	public static boolean isSeated() {
		return seatedBox != null;
	}

	/**
	 * If MTR stopped asking about the seat (the player left the vehicle or the vehicle is gone), the player stands up.
	 */
	private static void checkStale() {
		if (seatedBox != null && System.currentTimeMillis() - lastSeatedUpdate > 1000) {
			standUp();
		}
	}

	public static boolean isSeated(Object entity) {
		checkStale();
		final MinecraftClient minecraftClient = MinecraftClient.getInstance();
		if (seatedBox != null && minecraftClient.getPlayerMapped() != null && minecraftClient.getPlayerMapped().data == entity) {
			return true;
		}
		if (entity instanceof net.minecraft.entity.player.PlayerEntity) {
			final Long time = REMOTE_SEATED.get(((net.minecraft.entity.player.PlayerEntity) entity).getUuid().toString());
			return time != null && System.currentTimeMillis() - time < REMOTE_EXPIRE_MILLIS;
		}
		return false;
	}

	/**
	 * Called when the server says that another player sat down or stood up.
	 */
	public static void setRemoteSeated(String uuid, boolean seated) {
		if (seated) {
			REMOTE_SEATED.put(uuid, System.currentTimeMillis());
		} else {
			REMOTE_SEATED.remove(uuid);
		}
	}

	private static void sendState(boolean seated) {
		lastStateSent = System.currentTimeMillis();
		com.waddon.network.WNetwork.sendToServer(new PacketSeatState(seated));
	}

	public static void standUp() {
		if (seatedBox != null) {
			seatedBox = null;
			sendState(false);
		}
	}

	/**
	 * Left click: sits on the seat that is being looked at.
	 *
	 * @return {@code true} if the click was used to sit down, so that it must not do anything else
	 */
	public static boolean tryStartSitting() {
		checkStale();
		if (seatedBox == null && hoveredBox != null) {
			seatedVehicleId = hoveredVehicleId;
			seatedCarNumber = hoveredCarNumber;
			seatedBox = hoveredBox;
			seatedSince = System.currentTimeMillis();
			com.waddon.WAddon.LOGGER.info("[Seat] sitting down");
			lastSeatedUpdate = seatedSince;
			sendState(true);
			return true;
		}
		return false;
	}

	/**
	 * Called every frame for the car the player is riding, before MTR moves the player.
	 *
	 * @return the position in the vehicle where the player has to be if they are sitting, or {@code null} if they are not
	 */
	public static Vector3d update(long vehicleId, int carNumber, PositionAndRotation positionAndRotation, ClientPlayerEntity player) {
		if (seatedBox != null) {
			if (seatedVehicleId != vehicleId || seatedCarNumber != carNumber) {
				return null;
			}
			if (System.currentTimeMillis() - seatedSince > STAND_UP_DELAY_MILLIS && wantsToStand(player)) {
				standUp();
				return null;
			}
			lastSeatedUpdate = System.currentTimeMillis();
			if (System.currentTimeMillis() - lastStateSent > STATE_REPEAT_MILLIS) {
				sendState(true);
			}
			return new Vector3d((seatedBox.getMinXMapped() + seatedBox.getMaxXMapped()) / 2, seatedBox.getMaxYMapped() - SIT_DROP, (seatedBox.getMinZMapped() + seatedBox.getMaxZMapped()) / 2);
		}

		hoveredBox = null;
		final SeatEntry entry = FRAME_SEATS.get(key(vehicleId, carNumber));
		if (System.currentTimeMillis() - lastRidingLog > 5000) {
			lastRidingLog = System.currentTimeMillis();
			com.waddon.WAddon.LOGGER.info("[Seat] riding the car {}: seats known for it: {}", carNumber, entry == null ? 0 : entry.boxes.size());
		}
		if (entry == null || System.currentTimeMillis() - entry.time > 500) {
			return null;
		}
		final net.minecraft.util.math.Vec3d eye = player.data.getEyePos();
		final net.minecraft.util.math.Vec3d look = player.data.getRotationVec(1);
		// The car is rolled on a banked rail, so the view is turned back by the roll to find the seat in the car
		final double roll = RailRollRenderHelper.getCurrentCarRollDegrees();
		final Vector3d origin = rotateRoll(positionAndRotation.transformBackwards(new Vector3d(eye.x, eye.y, eye.z), Vector3d::rotateX, Vector3d::rotateY, Vector3d::add), -roll);
		final Vector3d direction = rotateRoll(positionAndRotation.transformBackwards(new Vector3d(look.x, look.y, look.z), Vector3d::rotateX, Vector3d::rotateY, (vector, x, y, z) -> vector), -roll);
		double nearest = REACH;
		for (final Box box : entry.boxes) {
			final double distance = rayBoxDistance(origin, direction, box);
			if (distance >= 0 && distance < nearest) {
				nearest = distance;
				hoveredBox = box;
				hoveredVehicleId = vehicleId;
				hoveredCarNumber = carNumber;
			}
		}
		if (hoveredBox != null && !hintShown) {
			player.data.sendMessage(net.minecraft.text.Text.translatable("gui.w_addon.seat.sit"), true);
		}
		hintShown = hoveredBox != null;
		return null;
	}

	/**
	 * Turns a point of a car around the long axis of the car (the same turn that the original FangSu code does for a rider).
	 */
	public static Vector3d rotateRoll(Vector3d vector, double rollDegrees) {
		if (!Double.isFinite(rollDegrees) || rollDegrees == 0) {
			return vector;
		}
		final double radians = Math.toRadians(rollDegrees);
		final double cos = Math.cos(radians);
		final double sin = Math.sin(radians);
		return new Vector3d(vector.getXMapped() * cos - vector.getYMapped() * sin, vector.getXMapped() * sin + vector.getYMapped() * cos, vector.getZMapped());
	}

	private static boolean wantsToStand(ClientPlayerEntity player) {
		return player.isSneaking() || player.data.input.jumping || Math.abs(player.getForwardSpeedMapped()) > 0.5 || Math.abs(player.getSidewaysSpeedMapped()) > 0.5;
	}

	/**
	 * Slab test of a ray against a box. Returns the distance along the ray, or -1 if the ray misses.
	 */
	private static double rayBoxDistance(Vector3d origin, Vector3d direction, Box box) {
		double tMin = 0;
		double tMax = Double.MAX_VALUE;
		final double[] o = {origin.getXMapped(), origin.getYMapped(), origin.getZMapped()};
		final double[] d = {direction.getXMapped(), direction.getYMapped(), direction.getZMapped()};
		// Seats are thin in some directions, so the box is made a little bigger to be easy to point at
		final double margin = 0.05;
		final double[] min = {box.getMinXMapped() - margin, box.getMinYMapped() - margin, box.getMinZMapped() - margin};
		final double[] max = {box.getMaxXMapped() + margin, box.getMaxYMapped() + margin, box.getMaxZMapped() + margin};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(d[i]) < 1E-9) {
				if (o[i] < min[i] || o[i] > max[i]) {
					return -1;
				}
			} else {
				double t1 = (min[i] - o[i]) / d[i];
				double t2 = (max[i] - o[i]) / d[i];
				if (t1 > t2) {
					final double swap = t1;
					t1 = t2;
					t2 = swap;
				}
				tMin = Math.max(tMin, t1);
				tMax = Math.min(tMax, t2);
				if (tMin > tMax) {
					return -1;
				}
			}
		}
		return tMin;
	}

	private static long key(long vehicleId, int carNumber) {
		return vehicleId * 31 + carNumber;
	}

	// ---- reflection helpers, because MTR keeps these members package-private ----

	public static Object readField(Object object, String name) {
		try {
			Class<?> clazz = object.getClass();
			while (clazz != null) {
				try {
					final Field field = clazz.getDeclaredField(name);
					field.setAccessible(true);
					return field.get(object);
				} catch (NoSuchFieldException ignored) {
					clazz = clazz.getSuperclass();
				}
			}
		} catch (Exception e) {
			com.waddon.WAddon.LOGGER.warn("[Seat] could not read the field {}", name, e);
		}
		return null;
	}

	public static double[] readPosition(Object partPosition) {
		try {
			final double[] result = new double[3];
			final String[] names = {"getX", "getY", "getZ"};
			for (int i = 0; i < 3; i++) {
				final Method method = partPosition.getClass().getDeclaredMethod(names[i]);
				method.setAccessible(true);
				result[i] = (double) method.invoke(partPosition);
			}
			return result;
		} catch (Exception e) {
			com.waddon.WAddon.LOGGER.warn("[Seat] could not read the position of a part", e);
			return new double[3];
		}
	}

	public static void forEachPosition(Object positionDefinitions, String name, BiConsumer<List<?>, List<?>> consumer) {
		try {
			final Method method = positionDefinitions.getClass().getDeclaredMethod("getPositionDefinition", String.class, BiConsumer.class);
			method.setAccessible(true);
			method.invoke(positionDefinitions, name, consumer);
		} catch (Exception e) {
			com.waddon.WAddon.LOGGER.warn("[Seat] could not read the position definition {}", name, e);
		}
	}

	private static final class SeatEntry {

		private long time;
		// Every box is only in here once, even though the models are rendered every frame
		private final java.util.Set<Box> boxes = Collections.newSetFromMap(new IdentityHashMap<>());
	}
}
