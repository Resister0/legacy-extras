package io.github.resister.potpvputils.respack;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.resister.potpvputils.PotPvPUtils;

// Drop pack zips / pack folders from your file manager onto the pack screen: they're copied into the folder you're in.
// (26.x windows report dropped files to the screen by themselves, see PackManagerScreen.onFilesDrop.)
public final class FileDrop {

	private FileDrop() {
	}

	public static final class Result {
		public int added;
		public final List<String> skipped = new ArrayList<>();
	}

	public static Result copyInto(List<Path> paths, Path targetDir) {
		Result result = new Result();
		for (Path dropped : paths) {
			Path source = resolve(dropped);
			String name = source.getFileName() == null ? source.toString() : source.getFileName().toString();
			if (!Files.exists(source)) {
				PotPvPUtils.LOGGER.warn("Dropped file not found: raw path was [{}]", dropped);
				result.skipped.add(name + " (not found)");
				continue;
			}
			if (!isPack(source)) {
				result.skipped.add(name);
				continue;
			}
			try {
				Files.createDirectories(targetDir);
				Path target = freeName(targetDir, name);
				if (Files.isDirectory(source)) copyFolder(source, target);
				else Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
				result.added++;
			} catch (Exception e) {
				PotPvPUtils.LOGGER.warn("Could not add dropped pack {}", source, e);
				result.skipped.add(name);
			}
		}
		return result;
	}

	// File managers sometimes hand over the drop as a link ("file:///home/me/My%20Pack.zip") instead of a plain path,
	// sometimes with quotes or a line break at the end. Turn all of those into the real file.
	private static Path resolve(Path dropped) {
		if (Files.exists(dropped)) return dropped;
		String raw = dropped.toString().trim();
		while (!raw.isEmpty() && (raw.endsWith("\0") || raw.charAt(raw.length() - 1) == 0)) raw = raw.substring(0, raw.length() - 1);
		if (raw.length() > 1 && (raw.startsWith("\"") && raw.endsWith("\"") || raw.startsWith("'") && raw.endsWith("'"))) {
			raw = raw.substring(1, raw.length() - 1);
		}
		List<String> attempts = new ArrayList<>();
		attempts.add(raw);
		String noScheme = raw;
		int scheme = raw.indexOf("file:");
		if (scheme >= 0) {
			noScheme = raw.substring(scheme + 5);
			while (noScheme.startsWith("//")) noScheme = noScheme.substring(1);
			if (noScheme.startsWith("/localhost/")) noScheme = noScheme.substring(10);
			attempts.add(noScheme);
		}
		for (String candidate : List.copyOf(attempts)) {
			try {
				attempts.add(java.net.URLDecoder.decode(candidate.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8));
			} catch (IllegalArgumentException ignored) {
				// Not percent-encoded
			}
		}
		for (String candidate : attempts) {
			try {
				Path path = Path.of(candidate);
				if (Files.exists(path)) return path;
			} catch (Exception ignored) {
				// Not a valid path
			}
		}
		return dropped;
	}

	private static boolean isPack(Path path) {
		if (Files.isRegularFile(path)) return path.toString().toLowerCase(Locale.ROOT).endsWith(".zip");
		return Files.isDirectory(path) && Files.isRegularFile(path.resolve("pack.mcmeta"));
	}

	// "Pack.zip" -> "Pack (2).zip" if it's already there
	private static Path freeName(Path dir, String name) {
		Path path = dir.resolve(name);
		if (!Files.exists(path)) return path;
		int dot = name.toLowerCase(Locale.ROOT).endsWith(".zip") ? name.length() - 4 : name.length();
		for (int i = 2; ; i++) {
			path = dir.resolve(name.substring(0, dot) + " (" + i + ")" + name.substring(dot));
			if (!Files.exists(path)) return path;
		}
	}

	private static void copyFolder(Path source, Path target) throws IOException {
		Files.walkFileTree(source, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
				Files.createDirectories(target.resolve(source.relativize(dir).toString()));
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
				Files.copy(file, target.resolve(source.relativize(file).toString()), StandardCopyOption.COPY_ATTRIBUTES);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
