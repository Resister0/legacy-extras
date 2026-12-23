package io.github.resister.potpvputils;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

// Low Latency Mode (#1432, 1.0.28): at most one frame on its way to the screen, like NVIDIA Reflex's "max pre-rendered
// frames 1" (without its driver-side sleep).
//
// Why: 26.x draws through Blaze3D/renderpearl. Its Vulkan backend lets the CPU start the next frame while the GPU is
// still drawing up to two older ones (VulkanCommandEncoder.submit waits only for submit index - 2), and the OpenGL
// backend leaves the queue to the driver. When the GPU is the slow side (shaders, high resolution, a weak GPU), frames
// wait in that queue and what you see is that much older than your mouse and the newest packets. 1.8's fixed-function
// GL had the same driver queue, but drew so little that the GPU almost never was the slow side.
//
// How: just before the frame's final submit (Minecraft.renderFrame), ask the device for a fence on that frame; right
// after the present, wait for it. The next frame then starts (and reads input and packets) only once the GPU has
// finished the last one. Costs frames per second when the CPU and GPU used to overlap; when the CPU is the slow side
// it removes nothing (the queue was already empty), so the setting is off by default.
//
// Client only: nothing is sent or received differently, so nothing an anticheat judges changes.
public final class LowLatencyFrames {

	/** The part of a renderpearl GpuFence this needs (kept apart so the rule can be tested without a GPU). */
	public interface Fence {
		boolean await(long timeoutNanos);
		void close();
	}

	/** Longest wait for one frame; past this the frame goes on as vanilla (a stuck driver must not freeze the game). */
	public static final long TIMEOUT_NANOS = 100_000_000L;

	private Fence pending;
	private boolean broken;
	// Lane statistics only (-Dnexusclassic.latencyStats=true): frames waited on, total time waited
	long frames, waitedNanos, timeouts, presents;

	/** Before the frame's final submit. */
	public void beforeSubmit(BooleanSupplier enabled, Supplier<Fence> createFence) {
		if (this.pending != null) this.finish(); // the last frame had no present (window not acquired): settle it first
		if (this.broken || !enabled.getAsBoolean()) return;
		try {
			this.pending = createFence.get();
		} catch (Throwable t) {
			this.broken = true; // a backend that can't do this (or a mod in the way): vanilla for the rest of the session
			PotPvPUtils.LOGGER.warn("Low Latency Mode turned off for this session: {}", t.toString());
		}
	}

	/** Right after the present (and also before the next submit if a present was skipped). */
	public void afterPresent() {
		this.presents++;
		if (this.pending != null) this.finish();
	}

	private void finish() {
		Fence f = this.pending;
		this.pending = null;
		long t0 = System.nanoTime();
		try {
			if (!f.await(TIMEOUT_NANOS)) this.timeouts++;
		} catch (Throwable t) {
			this.broken = true;
			PotPvPUtils.LOGGER.warn("Low Latency Mode turned off for this session: {}", t.toString());
		} finally {
			try { f.close(); } catch (Throwable ignored) { }
		}
		this.frames++;
		this.waitedNanos += System.nanoTime() - t0;
	}

	public boolean broken() { return this.broken; }

	public boolean waiting() { return this.pending != null; }

	/** One line of lane statistics, then reset. */
	public String takeStats() {
		String s = String.format(java.util.Locale.ROOT, "presents %d, waited on %d, %.2f ms per frame waited, timeouts %d",
			this.presents, this.frames, this.frames == 0 ? 0.0 : this.waitedNanos / 1e6 / this.frames, this.timeouts);
		this.frames = 0; this.waitedNanos = 0; this.timeouts = 0; this.presents = 0;
		return s;
	}

	// ---------- the game's instance ----------

	public static final LowLatencyFrames INSTANCE = new LowLatencyFrames();
	public static final boolean STATS = Boolean.getBoolean("nexusclassic.latencyStats");
	private static long lastStats;

	public static boolean enabled() {
		return PotPvPUtils.config != null && PotPvPUtils.config.lowLatencyMode;
	}

	/** Lane runs only (system property): one line every 5 s. */
	public static void maybeLogStats() {
		if (!STATS) return;
		long now = System.nanoTime();
		if (now - lastStats < 5_000_000_000L) return;
		lastStats = now;
		PotPvPUtils.LOGGER.info("[latencyStats] on={} {}", enabled(), INSTANCE.takeStats());
	}
}
