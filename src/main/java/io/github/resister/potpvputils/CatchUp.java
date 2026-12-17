package io.github.resister.potpvputils;

// 1.8 Movement Catch-up (#1432): how other players are drawn on Nexus Players' 1.7 ladders.
//
// A 1.8 client draws another player by easing towards the newest position it got (a third of the way, then half of what's
// left, then the rest) and never waits. Nexus sends 26.3 clients those eased positions itself, one 1-tick step per tick.
// The 26.3 client puts every step in a queue and plays one per tick: when two steps arrive within one client tick (a bit of
// network jitter), the second waits, and the queue stays one tick long until the player stops moving. Everything that
// player does, knockback included, is then shown one tick (50 ms) later than a 1.8 client would show it.
//
// The rule: once a queue of only 1-tick steps has held more than this tick's step for `k` client ticks in a row, the oldest
// waiting step is skipped (the body moves two steps in that tick, as a 1.8 client restarting its easing would) and the count
// starts again. Nothing else changes: steps of other lengths (players the server doesn't smooth, mobs, teleports) are played
// exactly as vanilla, and the server must have said "lerpCatchUp" (it then knows this client draws players this way).
//
// No Minecraft classes, so it's unit-tested on its own. The fields are those of 26.3's
// SteppedInterpolationHandler.InterpolationData, read at the start of doInterpolate (before the tick's position is taken).
public final class CatchUp {

	private CatchUp() {
	}

	// Whether this tick's queue counts as "behind": at least two steps, all 1 tick long, and more than this tick's step left
	public static boolean behind(int queuedSteps, boolean allOneTick, float remainingTicks, float currentStepTicks) {
		return queuedSteps >= 2 && allOneTick && remainingTicks - currentStepTicks > 1.0F - 1.0E-4F;
	}

	// The new backlog count for this tick (0 when not behind or the rule is off)
	public static int backlog(int previous, int k, boolean behind) {
		return k > 0 && behind ? previous + 1 : 0;
	}

	// Skip the oldest waiting step this tick (then the count starts again at 0)
	public static boolean skip(int backlog, int k) {
		return k > 0 && backlog >= k;
	}
}
