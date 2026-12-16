package io.github.resister.potpvputils.respack;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Where each folder pack lives on disk. Filled by FolderRepositorySourceMixin every time Minecraft scans the
// resourcepacks folder (including packs inside subfolders, which vanilla doesn't look at).
public final class PackFiles {

	private static final Map<String, Path> BY_ID = new ConcurrentHashMap<>();

	private PackFiles() {
	}

	public static void put(String id, Path path) {
		BY_ID.put(id, path.toAbsolutePath().normalize());
	}

	public static Path get(String id) {
		return BY_ID.get(id);
	}

	public static void remove(String id) {
		BY_ID.remove(id);
	}
}
