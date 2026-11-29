package com.waddon.mixin;

import com.waddon.render.RailRollRenderHelper;
import com.waddon.seat.SeatManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the player in the sitting pose while they are on a seat of a vehicle.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererSeatMixin {

	@ModifyVariable(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("STORE"), ordinal = 0)
	private boolean w$sitPose(boolean shouldSit, LivingEntity livingEntity, float yaw, float tickDelta, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int light) {
		return shouldSit || SeatManager.isSeated(livingEntity);
	}

	// True while the model of the local player is turned together with the car (it is turned back after the render)
	private static boolean w$tilted;

	/**
	 * The camera is rolled by the angle of the car, so that the car looks level. The model of the player is always vertical in the world,
	 * so he would look tilted the other way, against the floor. That is why the model is turned by the same roll around the axis of the car, around the feet.
	 */
	@Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("HEAD"), require = 0)
	private void w$rollPlayerModel(LivingEntity livingEntity, float yaw, float tickDelta, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int light, CallbackInfo ci) {
		w$tilted = false;
		final net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
		if (livingEntity != client.player) {
			return;
		}
		final double angleDegrees = RailRollRenderHelper.getCameraRollDegrees();
		if (angleDegrees == 0.0D || !Double.isFinite(angleDegrees)) {
			return;
		}
		final double[] axis = RailRollRenderHelper.getCameraTiltAxis();
		if (axis == null || axis.length != 3 || !Double.isFinite(axis[0]) || !Double.isFinite(axis[1]) || !Double.isFinite(axis[2])) {
			return;
		}
		matrixStack.push();
		matrixStack.multiply(new Quaternionf().rotationAxis((float) Math.toRadians(angleDegrees), (float) axis[0], (float) axis[1], (float) axis[2]));
		w$tilted = true;
	}

	@Inject(method = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("RETURN"), require = 0)
	private void w$unrollPlayerModel(LivingEntity livingEntity, float yaw, float tickDelta, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int light, CallbackInfo ci) {
		if (w$tilted) {
			w$tilted = false;
			matrixStack.pop();
		}
	}
}
