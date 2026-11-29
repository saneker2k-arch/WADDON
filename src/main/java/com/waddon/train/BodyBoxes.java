package com.waddon.train;

import com.waddon.WAddon;
import com.waddon.seat.SeatManager;
import org.mtr.mapping.holder.Box;
import org.mtr.mod.data.VehicleExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The size of the body of every car, from the boxes of the parts of its model (the OBJ model: the walls, the roof, the underside).
 * Every part that MTR draws adds its box (in the space of the car) to the box of its car, so the box grows to the whole model.
 */
public final class BodyBoxes {

	private static final Map<Object, List<double[]>> PART_BOXES = Collections.synchronizedMap(new IdentityHashMap<>());
	// vehicle ID * 31 + car number to {min x, min y, min z, max x, max y, max z}
	private static final Map<Long, double[]> BODIES = new HashMap<>();

	private BodyBoxes() {
	}

	/**
	 * Called when MTR draws a part of a vehicle model.
	 */
	public static void onPartRender(Object part, VehicleExtension vehicle, int carNumber) {
		final List<double[]> boxes = PART_BOXES.computeIfAbsent(part, BodyBoxes::boxesOf);
		if (boxes.isEmpty()) {
			return;
		}
		final long key = vehicle.getId() * 31 + carNumber;
		double[] body = BODIES.get(key);
		if (body == null) {
			body = new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
			BODIES.put(key, body);
		}
		for (final double[] box : boxes) {
			for (int i = 0; i < 3; i++) {
				body[i] = Math.min(body[i], box[i]);
				body[i + 3] = Math.max(body[i + 3], box[i + 3]);
			}
		}
	}

	/**
	 * @return the box of the body of the car, or {@code null} if no part of it has been drawn yet
	 */
	public static double[] bodyOf(long vehicleId, int carNumber) {
		final double[] body = BODIES.get(vehicleId * 31 + carNumber);
		return body == null || body[0] > body[3] ? null : body;
	}

	private static List<double[]> boxesOf(Object part) {
		final List<double[]> result = new ArrayList<>();
		try {
			final Object details = SeatManager.readField(part, "partDetailsList");
			if (details instanceof Iterable) {
				for (final Object detail : (Iterable<?>) details) {
					final Object box = SeatManager.readField(detail, "box");
					if (box instanceof Box) {
						final Box b = (Box) box;
						result.add(new double[]{b.getMinXMapped(), b.getMinYMapped(), b.getMinZMapped(), b.getMaxXMapped(), b.getMaxYMapped(), b.getMaxZMapped()});
					}
				}
			}
		} catch (Throwable throwable) {
			WAddon.LOGGER.warn("[Train] could not read the boxes of a model part", throwable);
		}
		return result;
	}
}
