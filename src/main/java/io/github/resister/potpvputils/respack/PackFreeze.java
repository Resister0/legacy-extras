package io.github.resister.potpvputils.respack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;

// 1.8 Pack Freeze. In 1.7/1.8 applying packs froze the game on the last frame until it was done. 26.x keeps drawing
// the world while it reloads, and with OneClient's setup the loading screen is gone right away, so for a moment the
// old chunks are drawn with the new textures (scrambled blocks, red nametags). A debug build showed the textures are
// replaced while frames keep being drawn, and the scramble happens with or without the old Faster Pack Applying.
// Now: when a reload starts in a world, the main thread waits until the reload is done (still running Minecraft's
// main-thread tasks, so the reload can finish; no frames are drawn, so the screen holds the last frame), then tells
// the world to rebuild all chunks (same as F3+A) so the old ones with wrong
// textures are never drawn.
// We wait on the loading overlay's ReloadInstance, not the CompletableFuture: the future only completes from the
// overlay's next frame, which would never come while we wait. Gives up after 20 s.
public final class PackFreeze {

	private static final long TIMEOUT_MS = 20_000L;

	private PackFreeze() {
	}

	public static void afterReloadStarted(Minecraft mc) {
		if (PotPvPUtils.config == null || !PotPvPUtils.config.packSwitchFreeze) return;
		if (mc.level == null) return; // title screen / startup: vanilla
		Object reload = findReload(mc);
		if (reload == null) return;
		Method isDone;
		try {
			isDone = reload.getClass().getMethod("isDone");
		} catch (NoSuchMethodException e) {
			PotPvPUtils.LOGGER.info("1.8 Pack Freeze: reload has no isDone(), skipped");
			return;
		}
		long start = System.currentTimeMillis();
		long deadline = start + TIMEOUT_MS;
		mc.managedBlock(() -> {
			if (System.currentTimeMillis() > deadline) return true;
			try {
				return (Boolean) isDone.invoke(reload);
			} catch (Throwable t) {
				return true;
			}
		});
		boolean rebuilt = rebuildChunks(mc);
		PotPvPUtils.LOGGER.info("1.8 Pack Freeze: froze {} ms while packs were applied, chunks rebuilt: {}",
			System.currentTimeMillis() - start, rebuilt);
	}

	// F3+A's "reload all chunks". In 26.x it's on the LevelExtractor (it was LevelRenderer.allChanged() up to 1.21.x, and
	// looking for it there never found anything). Minecraft does it too, but about a second later, when its loading screen fades.
	private static boolean rebuildChunks(Minecraft mc) {
		try {
			mc.levelExtractor.allChanged();
			return true;
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.info("1.8 Pack Freeze: chunk reload failed ({})", t.toString());
			return false;
		}
	}

	// The loading overlay (Gui.overlay(), confirmed by the debug build) holds the ReloadInstance in a field
	private static Object findReload(Minecraft mc) {
		try {
			Object overlay = mc.gui.getClass().getMethod("overlay").invoke(mc.gui);
			if (overlay == null) {
				PotPvPUtils.LOGGER.info("1.8 Pack Freeze: no loading overlay, skipped");
				return null;
			}
			for (Class<?> c = overlay.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
				for (Field f : c.getDeclaredFields()) {
					if (f.getType().getSimpleName().equals("ReloadInstance")) {
						f.setAccessible(true);
						return f.get(overlay);
					}
				}
			}
			PotPvPUtils.LOGGER.info("1.8 Pack Freeze: {} has no ReloadInstance field, skipped", overlay.getClass().getName());
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.info("1.8 Pack Freeze: couldn't find the reload ({}), skipped", t.toString());
		}
		return null;
	}
}
