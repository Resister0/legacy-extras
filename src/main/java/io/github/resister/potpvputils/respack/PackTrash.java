package io.github.resister.potpvputils.respack;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;

import io.github.resister.potpvputils.PotPvPUtils;

// Deleting resource packs from the pack screen. Moves them to the system trash when possible, so a misclick can be undone
// (Linux: the freedesktop trash that Dolphin/Nautilus use; Windows/macOS: Java's moveToTrash).
// A pack that's a shortcut/symlink (e.g. OneClient's Modrinth packs) only has the link removed, never the real files.
public final class PackTrash {
	private PackTrash() {
	}

	public static boolean moveToTrash(File pack) {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		try {
			if (os.contains("linux") || os.contains("bsd")) return freedesktopTrash(pack.toPath());
			if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH)) {
				return Desktop.getDesktop().moveToTrash(pack);
			}
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("Could not move {} to the trash", pack, t);
		}
		return false;
	}

	public static boolean deletePermanently(File pack) {
		Path path = pack.toPath();
		try {
			if (Files.isSymbolicLink(path) || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
				Files.deleteIfExists(path);
			} else {
				try (Stream<Path> walk = Files.walk(path)) { // doesn't follow links
					walk.sorted(Comparator.reverseOrder()).forEach(p -> {
						try {
							Files.delete(p);
						} catch (IOException e) {
							throw new RuntimeException(e);
						}
					});
				}
			}
			return true;
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Could not delete {}", pack, e);
			return false;
		}
	}

	private static boolean freedesktopTrash(Path path) throws IOException {
		String dataHome = System.getenv("XDG_DATA_HOME");
		Path trash = (dataHome != null && !dataHome.isEmpty() ? Paths.get(dataHome) : Paths.get(System.getProperty("user.home"), ".local", "share")).resolve("Trash");
		Path files = trash.resolve("files");
		Path info = trash.resolve("info");
		Files.createDirectories(files);
		Files.createDirectories(info);

		String base = path.getFileName().toString();
		String name = base;
		for (int i = 2; Files.exists(files.resolve(name), LinkOption.NOFOLLOW_LINKS) || Files.exists(info.resolve(name + ".trashinfo")); i++) {
			name = base + "." + i;
		}
		Path infoFile = info.resolve(name + ".trashinfo");
		String encoded = URLEncoder.encode(path.toAbsolutePath().toString(), StandardCharsets.UTF_8).replace("+", "%20").replace("%2F", "/");
		String date = LocalDateTime.now().withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
		Files.writeString(infoFile, "[Trash Info]\nPath=" + encoded + "\nDeletionDate=" + date + "\n");
		try {
			Files.move(path, files.resolve(name), LinkOption.NOFOLLOW_LINKS);
			if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
				PotPvPUtils.LOGGER.warn("Moved {} to the trash but it's still there (another program put it back?)", path);
				return false;
			}
			return true;
		} catch (IOException e) {
			Files.deleteIfExists(infoFile); // e.g. a folder pack on another drive can't be moved: caller offers a real delete
			PotPvPUtils.LOGGER.warn("Could not move {} to the trash", path, e);
			return false;
		}
	}
}
