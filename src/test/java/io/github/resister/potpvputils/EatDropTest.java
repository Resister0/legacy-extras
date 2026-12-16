package io.github.resister.potpvputils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.resister.potpvputils.EatDrop.Action;
import io.github.resister.potpvputils.EatDrop.DropInfo;
import org.junit.jupiter.api.Test;

// Q while eating (#1337): when a Q gives the free tick, and the release after letting go
class EatDropTest {

	// a plain Q while eating a stack of golden apples in the main hand
	static DropInfo q() {
		return new DropInfo(false, true, true, true, 64);
	}

	@Test
	void plainQWhileEatingFrees() {
		assertTrue(EatDrop.frees(true, q()));
	}

	@Test
	void notWhenOffOrNotAPlainQ() {
		assertFalse(EatDrop.frees(false, q()), "feature off (setting, address or server flag)");
		assertFalse(EatDrop.frees(true, new DropInfo(true, true, true, true, 64)), "Ctrl+Q");
		assertFalse(EatDrop.frees(true, new DropInfo(false, true, true, true, 1)), "last item");
		assertFalse(EatDrop.frees(true, new DropInfo(false, true, false, true, 64)), "eating with the off hand");
		assertFalse(EatDrop.frees(true, new DropInfo(false, true, true, false, 64)), "sword or other item");
		assertFalse(EatDrop.frees(true, new DropInfo(false, false, true, true, 64)), "not eating");
	}

	@Test
	void oneFreeTickThenVanillaUsesAgain() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertTrue(e.inWindow());
		assertEquals(Action.CLEAR, e.beforeAiStep(true, true, true, true), "free tick: stop using this side only");
		assertTrue(e.inWindow());
		// next tick: right click still held, vanilla's repeat used the item again before the player's tick
		assertEquals(Action.NONE, e.beforeAiStep(true, true, true, true));
		assertFalse(e.inWindow());
		// eating on: nothing more of ours
		assertEquals(Action.NONE, e.beforeAiStep(true, true, true, true));
	}

	@Test
	void heldWhileTheUseDelayRunsKeepsWaiting() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.CLEAR, e.beforeAiStep(true, true, true, true));
		// up to 4 ticks of vanilla's use delay: not using, key held -> more free ticks, no packet
		for (int i = 0; i < 3; i++) {
			assertEquals(Action.NONE, e.beforeAiStep(true, false, true, true));
			assertTrue(e.inWindow());
		}
		assertEquals(Action.NONE, e.beforeAiStep(true, true, true, true));
		assertFalse(e.inWindow());
	}

	@Test
	void lettingGoAfterAQSendsTheReleaseOnce() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.CLEAR, e.beforeAiStep(true, true, true, true));
		assertEquals(Action.RELEASE, e.beforeAiStep(true, false, false, true), "like 1.7/1.8: the server ends the eating");
		assertFalse(e.inWindow());
		assertEquals(Action.NONE, e.beforeAiStep(true, false, false, true), "only once");
	}

	@Test
	void letGoInTheSameTickAsTheQ() {
		// Q and letting go in one tick: vanilla already sent the release itself (it was still using): no CLEAR, no second release
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.NONE, e.beforeAiStep(true, false, false, true));
		assertEquals(Action.NONE, e.beforeAiStep(true, false, false, true));
	}

	@Test
	void switchingAwayClosesTheWindow() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.CLEAR, e.beforeAiStep(true, true, true, true));
		// scrolled to a sword (the server ends its eating on a slot change by itself): no release from us
		assertEquals(Action.NONE, e.beforeAiStep(true, false, false, false));
		assertFalse(e.inWindow());
	}

	@Test
	void turningOffClearsEverything() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.NONE, e.beforeAiStep(false, true, true, true), "flag gone (left the 1.7 ladder): vanilla");
		assertFalse(e.inWindow());
		assertEquals(Action.NONE, e.beforeAiStep(true, false, false, true));
	}

	@Test
	void qDuringAFreeTickDoesNothingMore() {
		EatDrop e = new EatDrop();
		e.onDrop(true, q());
		assertEquals(Action.CLEAR, e.beforeAiStep(true, true, true, true));
		e.onDrop(true, new DropInfo(false, false, true, true, 62)); // not using right now
		assertEquals(Action.NONE, e.beforeAiStep(true, false, true, true));
		assertTrue(e.inWindow());
	}

	@Test
	void anIgnoredQChangesNothing() {
		EatDrop e = new EatDrop();
		e.onDrop(true, new DropInfo(true, true, true, true, 64)); // Ctrl+Q
		assertFalse(e.inWindow());
		assertEquals(Action.NONE, e.beforeAiStep(true, true, true, true));
	}
}
