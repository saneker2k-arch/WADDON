package com.waddon.train;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * The server part of the train hit: kills or throws the player that the client reported. It does not touch anything of the client.
 */
public final class TrainHitServer {

	/**
	 * The train hit can be switched off with the command /mtrtrainkill.
	 */
	public static volatile boolean enabled = true;

	/**
	 * How hard a player is thrown away by the side of a train (about 4 to 5 blocks) and how much it hurts (half hearts).
	 */
	private static final double THROW_STRENGTH = 1.1;
	private static final double THROW_UP = 0.3;
	private static final float GRAZE_DAMAGE = 6F;

	private TrainHitServer() {
	}

	private static boolean canHurt(ServerPlayerEntity player) {
		return enabled && !player.isCreative() && !player.isSpectator() && player.isAlive();
	}

	public static void kill(ServerPlayerEntity player) {
		if (!canHurt(player)) {
			return;
		}
		player.sendMessage(Text.translatable("message.w_addon.train_hit"), true);
		player.damage(player.world.getDamageSources().generic(), 1000f);
	}

	/**
	 * The side of a train touches the player: it hurts and throws the player away from the car.
	 *
	 * @param towardCarX the direction from the player to the car (the player is thrown the other way)
	 */
	public static void graze(ServerPlayerEntity player, double towardCarX, double towardCarZ) {
		if (!canHurt(player) || towardCarX * towardCarX + towardCarZ * towardCarZ < 1E-6) {
			return;
		}
		player.sendMessage(Text.translatable("message.w_addon.train_graze"), true);
		player.damage(player.world.getDamageSources().generic(), GRAZE_DAMAGE);
		if (player.isAlive()) {
			player.takeKnockback(THROW_STRENGTH, towardCarX, towardCarZ);
			player.addVelocity(0, THROW_UP, 0);
			player.velocityModified = true;
		}
	}
}
