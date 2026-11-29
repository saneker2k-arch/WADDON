package com.waddon.mixin;

import com.waddon.render.RailRollRenderHelper;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rolls the camera of a player who rides a car on a banked rail, around the axis of the car (ported from FangSu MTR Addon, MIT license, 596wjr).
 */
@Mixin(GameRenderer.class)
public class GameRendererTiltMixin {

	@Inject(
			method = "renderWorld",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/render/WorldRenderer;setupFrustum(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/math/Vec3d;Lorg/joml/Matrix4f;)V",
					shift = At.Shift.BEFORE
			),
			require = 0
	)
	private void w$tiltCameraWhenRiding(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo ci) {
		RailRollRenderHelper.probeCameraTiltFrame();
		final double angleDegrees = RailRollRenderHelper.getCameraRollDegrees();
		if (angleDegrees == 0.0D || matrices == null) {
			return;
		}
		final double[] axis = RailRollRenderHelper.getCameraTiltAxis();
		if (axis == null || axis.length != 3 || !Double.isFinite(axis[0]) || !Double.isFinite(axis[1]) || !Double.isFinite(axis[2])) {
			return;
		}
		matrices.multiply(new Quaternionf().rotationAxis((float) Math.toRadians(-angleDegrees), (float) axis[0], (float) axis[1], (float) axis[2]));
	}
}
