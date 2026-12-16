package io.github.resister.potpvputils.respack;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

// Minecraft 26.3 reads a dropped file's path after SDL has already freed it, so the path it hands to
// Screen.onFilesDrop is often garbage ("not a pack" about 3 times in 4). SDLEventHandlerMixin copies the path
// out of the SDL event the moment it arrives; the pack screen uses these instead.
public final class SdlDrops {

	private static final Queue<String> DROPPED = new ConcurrentLinkedQueue<>();
	private static long lastEvent;
	private static long lastTimestamp = -1;

	private SdlDrops() {
	}

	// From the SDL event loop; the same event can be looked at more than once, so skip repeats
	static void add(long eventAddress, long timestamp, String path) {
		if (path == null || path.isEmpty()) return;
		if (eventAddress == lastEvent && timestamp == lastTimestamp) return;
		lastEvent = eventAddress;
		lastTimestamp = timestamp;
		DROPPED.add(path);
	}

	public static void record(long eventAddress, long timestamp, String path) {
		add(eventAddress, timestamp, path);
	}

	public static List<String> take() {
		List<String> out = new ArrayList<>();
		String path;
		while ((path = DROPPED.poll()) != null) out.add(path);
		return out;
	}

	public static void clear() {
		DROPPED.clear();
	}
}
