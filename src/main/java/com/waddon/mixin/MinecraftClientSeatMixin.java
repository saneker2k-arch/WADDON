package com.waddon.mixin;

import com.waddon.seat.SeatManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The left mouse button sits the player down when they look at a seat.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientSeatMixin {

	@Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
	private void w$sitOnClick(CallbackInfoReturnable<Boolean> cir) {
		if (SeatManager.tryStartSitting()) {
			cir.setReturnValue(true);
		}
	}
}
