package com.waddon.mixin;

import com.waddon.seat.SeatManager;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectDoubleImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mod.data.VehicleExtension;
import org.mtr.mod.render.DynamicVehicleModel;
import org.mtr.mod.render.StoredMatrixTransformations;
import org.mtr.mod.resource.ModelProperties;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * Whenever a car is rendered, remembers where its seats are, so the player can sit on them.
 */
@Mixin(value = DynamicVehicleModel.class, remap = false)
public abstract class DynamicVehicleModelSeatMixin {

	@Final
	@Shadow
	public ModelProperties modelProperties;

	// The model has two methods called render, this one is the render of a car (not the one that takes a GraphicsHolder)
	@Inject(method = "render(Lorg/mtr/mod/render/StoredMatrixTransformations;Lorg/mtr/mod/data/VehicleExtension;I[IILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Z)V", at = @At("HEAD"), remap = false)
	private void w$rememberSeats(StoredMatrixTransformations storedMatrixTransformations, @Nullable VehicleExtension vehicle, int carNumber, int[] scrollingDisplayIndexTracker, int light, ObjectArrayList<ObjectDoubleImmutablePair<Box>> openDoorways, boolean fromResourcePackCreator, CallbackInfo ci) {
		if (vehicle != null) {
			modelProperties.iterateParts(part -> SeatManager.addFrameSeats(vehicle.getId(), carNumber, part));
		}
	}
}
