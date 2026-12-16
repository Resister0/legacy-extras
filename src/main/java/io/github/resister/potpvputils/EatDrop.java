package io.github.resister.potpvputils;

// "Q while eating" (#1337), the decisions only: no Minecraft classes, so it's unit-tested on its own (LegacyUse does the
// Minecraft side). Copies what a 1.7/1.8 client did when you dropped food you were eating:
//
// 1.8: Q sent the drop; the server kept eating (same item object in the hand) and sent the hand slot back; the client
// saw a "new" item, stopped using it without telling the server, and walked one tick at full input (no 0.2 slowdown):
// the free tick. With right click still held it used again on its next try (4-tick use delay), the server's eating went
// on; let go instead and it sent the release, so the server stopped the eating (no food).
//
// 26.3 here, per tick (Minecraft.tick runs the keys before the player's tick):
// - Q (MultiPlayerGameMode.dropItem): onDrop() decides; if yes, the use stops at the start of this tick's
//   LocalPlayer.aiStep (beforeAiStep says CLEAR), so this tick's movement isn't slowed: one free tick, like 1.8.
// - Next ticks: nothing of ours while right click is held: vanilla's repeat uses the item again (4-tick delay, as in 1.8).
// - Right click let go while not using after a Q: send the normal release packet once (RELEASE), like the 1.8 client.
//   (The owner, #1337 answer 2: "make it the same as 1.7 and 1.8".)
// - Used again, the hand changed, or the feature went off: the window closes.
public final class EatDrop {

	public enum Action {
		NONE,
		// stop using the item on this side only (sends nothing)
		CLEAR,
		// send the normal "release use item" packet
		RELEASE
	}

	// What the hand looked like right before the drop
	public record DropInfo(boolean fullStack, boolean using, boolean mainHand, boolean eatOrDrink, int countBefore) {
	}

	private boolean clearPending;
	private boolean window;

	// Q pressed. active = setting on + Nexus address + the server's legacyEatDrop flag.
	// Only a single drop (not Ctrl+Q), while using food or a drink in the main hand, with items left after it.
	public static boolean frees(boolean active, DropInfo d) {
		return active && !d.fullStack() && d.using() && d.mainHand() && d.eatOrDrink() && d.countBefore() > 1;
	}

	public void onDrop(boolean active, DropInfo d) {
		if (frees(active, d)) clearPending = true;
	}

	// Start of LocalPlayer.aiStep (this tick's movement comes after it).
	// using = the client is using an item now; useKeyDown = right click held; sameHand = the main hand still holds
	// food or a drink (not emptied, not switched away).
	public Action beforeAiStep(boolean active, boolean using, boolean useKeyDown, boolean sameHand) {
		if (!active) {
			reset();
			return Action.NONE;
		}
		if (clearPending) {
			clearPending = false;
			if (using && sameHand) {
				window = true;
				return Action.CLEAR;
			}
			return Action.NONE;
		}
		if (!window) return Action.NONE;
		if (using || !sameHand) {
			// used again (vanilla's repeat), or the item is gone: the server's own rules from here
			window = false;
			return Action.NONE;
		}
		if (!useKeyDown) {
			window = false;
			return Action.RELEASE;
		}
		return Action.NONE; // still held, waiting for vanilla's use delay
	}

	// Between a Q and the next use: the client isn't using, but right click is still held (free ticks)
	public boolean inWindow() {
		return window || clearPending;
	}

	public void reset() {
		clearPending = false;
		window = false;
	}
}
