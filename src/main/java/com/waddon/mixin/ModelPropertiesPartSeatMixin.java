package com.waddon.mixin;

import com.waddon.WAddon;
import com.waddon.seat.SeatManager;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectObjectImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mod.MutableBox;
import org.mtr.mod.resource.ModelPropertiesPart;
import org.mtr.mod.resource.PartType;
import org.mtr.mod.resource.PositionDefinitions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * A part of the type SEAT is a seat. Its boxes are worked out exactly like the boxes of a floor (the model groups of the part, moved to each of its positions),
 * but they are kept as seats instead of floors. The part itself is not drawn, add a normal part with the same groups to draw the seat.
 */
@Mixin(value = ModelPropertiesPart.class, remap = false)
public abstract class ModelPropertiesPartSeatMixin {

	/**
	 * A part with the type SEAT is turned into a normal part, so that MTR draws it, and is remembered as a seat.
	 */
	@Inject(method = "<init>", at = @At("TAIL"), remap = false)
	private void w$markSeat(CallbackInfo ci) {
		final Object partType = SeatManager.readField(this, "type");
		final boolean seatRenderStage = com.waddon.seat.SeatParseFlag.consume();
		if (com.waddon.seat.SeatParseFlag.firstPart()) {
			WAddon.LOGGER.info("[Seat] the model part hook is working (the type of the first part: {})", partType);
		}
		if (partType == PartType.SEAT || seatRenderStage) {
			// "type": "SEAT" is a zone that is not drawn (MTR draws nothing for that type), "renderStage": "SEAT" is a part that is drawn normally and is also a seat
			SeatManager.markSeatPart(this);
			WAddon.LOGGER.info("[Seat] found a seat part (written as {})", seatRenderStage ? "renderStage SEAT, it is drawn" : "type SEAT, it is a zone that is not drawn");
		}
	}

	@Inject(method = "writeCache(Lorg/mtr/mapping/holder/Identifier;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;Lorg/mtr/mod/resource/PositionDefinitions;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArraySet;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArraySet;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;)V", at = @At("TAIL"), remap = false)
	private void w$writeSeats(
			Identifier texture,
			Object2ObjectOpenHashMap<String, ObjectObjectImmutablePair<?, MutableBox>> nameToPart,
			Object2ObjectOpenHashMap<?, ?> nameToDisplayParts,
			PositionDefinitions positionDefinitionsObject,
			ObjectArraySet<Box> floors,
			ObjectArraySet<Box> doorways,
			Object2ObjectOpenHashMap<?, ?> materialGroups,
			Object2ObjectOpenHashMap<?, ?> materialGroupsDoorsClosed,
			CallbackInfo ci
	) {
		if (!SeatManager.isMarkedSeatPart(this)) {
			return;
		}
		final MutableBox mutableBox = new MutableBox();
		final Object names = SeatManager.readField(this, "names");
		final Object positionDefinitions = SeatManager.readField(this, "positionDefinitions");
		if (!(names instanceof Iterable) || !(positionDefinitions instanceof Iterable)) {
			WAddon.LOGGER.warn("[Seat] could not read the names or the positions of a SEAT part");
			return;
		}
		for (final Object name : (Iterable<?>) names) {
			final ObjectObjectImmutablePair<?, MutableBox> part = nameToPart.get(String.valueOf(name));
			if (part != null) {
				mutableBox.add(part.right());
			}
		}
		final List<Box> seats = new ArrayList<>();
		int foundGroups = 0;
		for (final Object name : (Iterable<?>) names) {
			if (nameToPart.get(String.valueOf(name)) != null) {
				foundGroups++;
			} else {
				WAddon.LOGGER.warn("[Seat] the model group {} of a seat part was not found in the model", name);
			}
		}
		WAddon.LOGGER.info("[Seat] a seat part uses {} (found in the model: {}) at the positions {}", names, foundGroups, positionDefinitions);
		for (final Object positionDefinitionName : (Iterable<?>) positionDefinitions) {
			SeatManager.forEachPosition(positionDefinitionsObject, String.valueOf(positionDefinitionName), (positions, positionsFlipped) -> {
				positions.forEach(position -> addSeatBoxes(mutableBox, seats, position, false));
				positionsFlipped.forEach(position -> addSeatBoxes(mutableBox, seats, position, true));
			});
		}
		SeatManager.registerSeatBoxes(this, seats);
		WAddon.LOGGER.info("[Seat] registered {} seat(s) for a part with {} model group(s)", seats.size(), ((Iterable<?>) names).spliterator().getExactSizeIfKnown());
	}

	/**
	 * The same maths as the floors of a vehicle: a box of the model group moved by the position (in sixteenths of a block), mirrored if the position is flipped.
	 */
	private static void addSeatBoxes(MutableBox mutableBox, List<Box> seats, Object position, boolean flipped) {
		final double[] p = SeatManager.readPosition(position);
		final double x = flipped ? -p[0] : p[0];
		for (final Box box : mutableBox.getAll()) {
			final double x1 = (flipped ? -1 : 1) * box.getMinXMapped() + x / 16;
			final double x2 = (flipped ? -1 : 1) * box.getMaxXMapped() + x / 16;
			final double z1 = (flipped ? 1 : -1) * box.getMinZMapped() + p[2] / 16;
			final double z2 = (flipped ? 1 : -1) * box.getMaxZMapped() + p[2] / 16;
			seats.add(new Box(Math.min(x1, x2), box.getMinYMapped() + p[1] / 16, Math.min(z1, z2), Math.max(x1, x2), box.getMaxYMapped() + p[1] / 16, Math.max(z1, z2)));
		}
	}
}
