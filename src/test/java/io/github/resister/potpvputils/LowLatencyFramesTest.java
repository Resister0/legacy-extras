package io.github.resister.potpvputils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

// #1432 Low Latency Mode: the fence rule without a GPU.
class LowLatencyFramesTest {

	static final class FakeFence implements LowLatencyFrames.Fence {
		final List<String> log;
		final boolean done;
		FakeFence(List<String> log, boolean done) { this.log = log; this.done = done; }
		@Override public boolean await(long timeoutNanos) { log.add("await " + timeoutNanos); return done; }
		@Override public void close() { log.add("close"); }
	}

	@Test
	void offDoesNothing() {
		List<String> log = new ArrayList<>();
		LowLatencyFrames f = new LowLatencyFrames();
		f.beforeSubmit(() -> false, () -> { log.add("create"); return new FakeFence(log, true); });
		f.afterPresent();
		assertTrue(log.isEmpty(), "no fence when the setting is off");
		assertFalse(f.waiting());
	}

	@Test
	void onWaitsForTheFrameRightAfterPresent() {
		List<String> log = new ArrayList<>();
		LowLatencyFrames f = new LowLatencyFrames();
		f.beforeSubmit(() -> true, () -> { log.add("create"); return new FakeFence(log, true); });
		assertTrue(f.waiting());
		assertEquals(List.of("create"), log, "nothing waits before the present");
		f.afterPresent();
		assertEquals(List.of("create", "await " + LowLatencyFrames.TIMEOUT_NANOS, "close"), log);
		assertFalse(f.waiting());
	}

	@Test
	void aSkippedPresentIsSettledBeforeTheNextSubmit() {
		List<String> log = new ArrayList<>();
		LowLatencyFrames f = new LowLatencyFrames();
		f.beforeSubmit(() -> true, () -> { log.add("create1"); return new FakeFence(log, true); });
		// window not acquired: no present this frame
		f.beforeSubmit(() -> true, () -> { log.add("create2"); return new FakeFence(log, true); });
		assertEquals(List.of("create1", "await " + LowLatencyFrames.TIMEOUT_NANOS, "close", "create2"), log);
	}

	@Test
	void aTimeoutIsCountedAndTheGameGoesOn() {
		List<String> log = new ArrayList<>();
		LowLatencyFrames f = new LowLatencyFrames();
		f.beforeSubmit(() -> true, () -> new FakeFence(log, false));
		f.afterPresent();
		assertTrue(f.takeStats().contains("timeouts 1"));
		assertFalse(f.broken(), "a slow frame is not a broken backend");
	}

	@Test
	void aBackendThatThrowsTurnsItOffForTheSession() {
		LowLatencyFrames f = new LowLatencyFrames();
		f.beforeSubmit(() -> true, () -> { throw new IllegalStateException("Close the existing render pass"); });
		assertTrue(f.broken());
		List<String> log = new ArrayList<>();
		f.beforeSubmit(() -> true, () -> { log.add("create"); return new FakeFence(log, true); });
		assertTrue(log.isEmpty(), "no more fences after a failure");
	}
}
