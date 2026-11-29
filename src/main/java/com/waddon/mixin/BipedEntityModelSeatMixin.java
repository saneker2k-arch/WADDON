package com.waddon.mixin;

import com.waddon.seat.SeatManager;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Puts the model of a player who sits on a seat of a vehicle into the sitting pose (the legs go forward, like in a boat),
 * at the moment when the model sets the angles of its parts.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelSeatMixin {

	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("HEAD"), require = 0)
	private void w$sitPose(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
		if (SeatManager.isSeated(entity)) {
			((EntityModel<?>) (Object) this).riding = true;
		}
	}
}
