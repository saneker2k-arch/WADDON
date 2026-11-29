package com.waddon.mixin;

import com.waddon.seat.SeatManager;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectBooleanImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.ClientPlayerEntity;
import org.mtr.mapping.holder.Entity;
import org.mtr.mapping.holder.MinecraftClient;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mapping.mapper.EntityHelper;
import com.waddon.render.RailRollRenderHelper;
import org.mtr.mod.client.GangwayMovementPositions;
import org.mtr.mod.client.VehicleRidingMovement;
import org.mtr.mod.render.PositionAndRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * While the player is sitting, holds them on the seat instead of letting them walk around the car.
 * Every frame it also checks which seat the player is looking at.
 */
@Mixin(value = VehicleRidingMovement.class, remap = false)
public abstract class VehicleRidingMovementSeatMixin {

	@Shadow
	private static int ridingVehicleCooldown;
	@Shadow
	private static int ridingVehicleCarNumber;
	@Shadow
	private static double ridingVehicleX;
	@Shadow
	private static double ridingVehicleZ;
	@Shadow
	private static boolean isOnGangway;
	@Shadow
	private static Vector3d ridingPositionCache;
	@Shadow
	private static Double ridingYawDifference;
	@Shadow
	private static double previousVehicleYaw;

	@Shadow
	public static boolean isRiding(long vehicleId) {
		throw new AssertionError();
	}

	@Shadow
	private static void movePlayer(double x, double y, double z) {
		throw new AssertionError();
	}

	@Inject(method = "movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/client/GangwayMovementPositions;Lorg/mtr/mod/render/PositionAndRotation;)V", at = @At("HEAD"), cancellable = true, remap = false)
	private static void w$seat(long millisElapsed, long vehicleId, int carNumber, ObjectArrayList<ObjectBooleanImmutablePair<Box>> floorsAndDoorways, @Nullable GangwayMovementPositions previousCarGangwayMovementPositions, @Nullable GangwayMovementPositions thisCarGangwayMovementPositions1, @Nullable GangwayMovementPositions thisCarGangwayMovementPositions2, PositionAndRotation positionAndRotation, CallbackInfo ci) {
		final ClientPlayerEntity clientPlayerEntity = MinecraftClient.getInstance().getPlayerMapped();
		if (clientPlayerEntity == null || !isRiding(vehicleId) || ridingVehicleCarNumber != carNumber || isOnGangway) {
			return;
		}
		final Vector3d seatPosition = SeatManager.update(vehicleId, carNumber, positionAndRotation, clientPlayerEntity);
		if (seatPosition == null) {
			return;
		}

		// Keeps the player on the seat, the same way MTR keeps them on the floor
		ridingVehicleCooldown = 0;
		final double entityYawOld = EntityHelper.getYaw(new Entity(clientPlayerEntity.data));
		ridingVehicleX = seatPosition.getXMapped();
		ridingVehicleZ = seatPosition.getZMapped();
		ridingPositionCache = seatPosition;
		final Vector3d newPlayerPosition = positionAndRotation.transformForwards(SeatManager.rotateRoll(seatPosition, RailRollRenderHelper.getCurrentCarRollDegrees()), Vector3d::rotateX, Vector3d::rotateY, Vector3d::add);
		movePlayer(newPlayerPosition.getXMapped(), newPlayerPosition.getYMapped(), newPlayerPosition.getZMapped());
		EntityHelper.setYaw(new Entity(clientPlayerEntity.data), (float) (Math.toDegrees(previousVehicleYaw - positionAndRotation.yaw) + entityYawOld));
		ridingYawDifference = Math.abs(positionAndRotation.yaw - previousVehicleYaw) > 0.001 ? previousVehicleYaw + Math.toRadians(entityYawOld) : null;
		previousVehicleYaw = positionAndRotation.yaw;
		ci.cancel();
	}
}
