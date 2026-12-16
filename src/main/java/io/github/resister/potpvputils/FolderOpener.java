package io.github.resister.potpvputils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

// Opens a folder in the system file manager. On Linux, launchers like OneClient start the game with their own
// library paths (LD_LIBRARY_PATH etc.), which break xdg-open/dolphin when they're started from inside the game.
// So we start them with those variables removed, and try several file managers until one works.
public final class FolderOpener {
	private FolderOpener() {
	}

	private static final List<List<String>> LINUX_OPENERS = List.of(
		List.of("xdg-open"),
		List.of("gio", "open"),
		List.of("kde-open"),
		List.of("kde-open5"),
		List.of("dolphin"),
		List.of("nautilus"),
		List.of("thunar"),
		List.of("nemo"),
		List.of("pcmanfm"));

	public static void open(Path dir) {
		try {
			Files.createDirectories(dir);
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Open folder: could not create {}", dir, e);
		}
		String path = dir.toAbsolutePath().toString();
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		Thread thread = new Thread(() -> {
			if (os.contains("win")) {
				run(List.of("explorer", path));
			} else if (os.contains("mac")) {
				run(List.of("open", path));
			} else {
				for (List<String> opener : LINUX_OPENERS) {
					List<String> command = new java.util.ArrayList<>(opener);
					command.add(path);
					if (run(command)) return;
				}
				try {
					java.awt.Desktop.getDesktop().open(dir.toFile());
				} catch (Throwable e) {
					PotPvPUtils.LOGGER.warn("Open folder: nothing could open {}", path, e);
				}
			}
		}, "Nexus Classic folder opener");
		thread.setDaemon(true);
		thread.start();
	}

	// True if the program started and didn't fail within a few seconds (file managers may keep running)
	private static boolean run(List<String> command) {
		try {
			ProcessBuilder builder = new ProcessBuilder(command);
			Map<String, String> env = builder.environment();
			env.remove("LD_LIBRARY_PATH");
			env.remove("LD_PRELOAD");
			env.remove("JAVA_TOOL_OPTIONS");
			env.remove("_JAVA_OPTIONS");
			builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
			builder.redirectError(ProcessBuilder.Redirect.DISCARD);
			builder.directory(new File(System.getProperty("user.home", ".")));
			Process process = builder.start();
			if (!process.waitFor(4, TimeUnit.SECONDS)) return true; // still running = it opened
			return process.exitValue() == 0;
		} catch (Exception e) {
			return false; // not installed: try the next one
		}
	}
}
