package com.waddon.seat;

/**
 * Remembers, while MTR reads one model part from a JSON file, that the part was written with "renderStage": "SEAT".
 * MTR does not know that stage and silently replaces it, so this is the only moment to notice it.
 * This class has no references to Minecraft, because it is also loaded on a server.
 */
public final class SeatParseFlag {

	private static final ThreadLocal<Boolean> RENDER_STAGE_SEAT = ThreadLocal.withInitial(() -> false);
	private static volatile boolean firstPartLogged;

	private SeatParseFlag() {
	}

	public static void reset() {
		RENDER_STAGE_SEAT.set(false);
	}

	public static void noteRenderStageSeat() {
		RENDER_STAGE_SEAT.set(true);
	}

	public static boolean consume() {
		final boolean value = RENDER_STAGE_SEAT.get();
		RENDER_STAGE_SEAT.set(false);
		return value;
	}

	/**
	 * @return {@code true} only the first time, to log once that the hook is working
	 */
	public static boolean firstPart() {
		if (firstPartLogged) {
			return false;
		}
		firstPartLogged = true;
		return true;
	}
}
