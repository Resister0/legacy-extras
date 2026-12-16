package io.github.resister.potpvputils.respack;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.EnumSet;

// Faster pack screen: re-reading all packs (repository.reload) took ~0.25 s with 279 packs, every time the screen
// opened. This makes a quick fingerprint of the resourcepacks folder (names, sizes, change times of everything in it,
// a few ms) and the screen only reloads when it changed since last time.
public final class PackFolderState {

	private static long lastFingerprint;
	private static boolean known;

	private PackFolderState() {
	}

	// True if the folder changed since the last call that returned (or was marked) up to date
	public static boolean changed(Path folder) {
		long now = fingerprint(folder);
		boolean changed = !known || now != lastFingerprint;
		lastFingerprint = now;
		known = true;
		return changed;
	}

	// After we reloaded ourselves (dropped files, deleted a pack)
	public static void markReloaded(Path folder) {
		lastFingerprint = fingerprint(folder);
		known = true;
	}

	private static long fingerprint(Path folder) {
		long[] hash = {1125899906842597L};
		try {
			Files.walkFileTree(folder, EnumSet.noneOf(FileVisitOption.class), 8, new SimpleFileVisitor<>() {
				@Override
				public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
					add(dir, attrs);
					// A folder with pack.mcmeta is one pack: its own change time is enough, no need to look at every file in it
					return dir.equals(folder) || !Files.exists(dir.resolve("pack.mcmeta")) ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
				}

				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
					add(file, attrs);
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult visitFileFailed(Path file, IOException e) {
					return FileVisitResult.CONTINUE;
				}

				private void add(Path path, BasicFileAttributes attrs) {
					long h = hash[0];
					h = 31 * h + folder.relativize(path).toString().hashCode();
					h = 31 * h + attrs.size();
					h = 31 * h + attrs.lastModifiedTime().toMillis();
					hash[0] = h;
				}
			});
		} catch (IOException e) {
			return System.nanoTime(); // can't tell: treat as changed
		}
		return hash[0];
	}
}
