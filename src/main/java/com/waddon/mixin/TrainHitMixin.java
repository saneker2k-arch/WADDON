package com.waddon.mixin;

import com.waddon.train.TrainHit;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectBooleanImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mod.client.GangwayMovementPositions;
import org.mtr.mod.client.VehicleRidingMovement;
import org.mtr.mod.render.PositionAndRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * MTR calls this for every car that is drawn, every frame, with the position of the car. This is where the client checks whether a moving car has hit the player.
 */
@Mixin(value = VehicleRidingMovement.class, remap = false)
public abstract class TrainHitMixin {

	@Inject(method = "movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/render/PositionAndRotation;)V", at = @At("HEAD"), require = 0, remap = false)
	private static void w$checkTrainHit(long millisElapsed, long vehicleId, int carNumber, ObjectArrayList<ObjectBooleanImmutablePair<Box>> floorsAndDoorways, @Nullable GangwayMovementPositions previousCarGangwayMovementPositions, @Nullable GangwayMovementPositions thisCarGangwayMovementPositions1, @Nullable GangwayMovementPositions thisCarGangwayMovementPositions2, PositionAndRotation positionAndRotation, CallbackInfo ci) {
		TrainHit.checkCar(vehicleId, carNumber, floorsAndDoorways, positionAndRotation);
	}
}
