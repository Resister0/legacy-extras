package io.github.resister.potpvputils.mixin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.respack.PackFiles;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.level.validation.DirectoryValidator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Pack folders: vanilla only looks at the top of the resourcepacks folder. Here, a folder that isn't a pack itself
// is searched too (up to 6 deep), so packs sorted into folders show up and load.
// Packs in subfolders get the id "file/<folder>/<name>" (the path inside resourcepacks), so two packs with the same
// file name in different folders don't clash. Top-level packs keep vanilla's "file/<name>".
// (Same idea as Packed Packs' folders, written separately.)
@Mixin(FolderRepositorySource.class)
public abstract class FolderRepositorySourceMixin {

	@Unique
	private static final int MAX_DEPTH = 6;

	@Unique
	private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

	@Shadow
	@Final
	private Path folder;

	@Shadow
	public static void discoverPacks(Path folder, DirectoryValidator validator, BiConsumer<Path, Pack.ResourcesSupplier> output) throws IOException {
		throw new AssertionError();
	}

	@WrapOperation(method = "discoverPacks", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/packs/repository/FolderRepositorySource$FolderPackDetector;detectPackResources(Ljava/nio/file/Path;Ljava/util/List;)Ljava/lang/Object;"),
		require = 0)
	private static Object potpvputils$searchSubfolders(@Coerce Object detector, Path path, List<?> symlinks, Operation<Object> original,
			@Local(argsOnly = true) DirectoryValidator validator, @Local(argsOnly = true) BiConsumer<Path, Pack.ResourcesSupplier> output) {
		Object found = original.call(detector, path, symlinks);
		if (found != null) return found;

		String name = path.getFileName() == null ? "" : path.getFileName().toString();
		int depth = DEPTH.get();
		if (depth < MAX_DEPTH && !name.startsWith(".") && Files.isDirectory(path) && !Files.isSymbolicLink(path)
				&& !Files.exists(path.resolve("pack.mcmeta"))) {
			DEPTH.set(depth + 1);
			try {
				discoverPacks(path, validator, output);
			} catch (IOException e) {
				PotPvPUtils.LOGGER.warn("Could not look for packs in {}", path, e);
			} finally {
				DEPTH.set(depth);
			}
		}
		return null;
	}

	@ModifyArg(method = "lambda$loadPacks$0", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/packs/repository/Pack;readMetaAndCreate(Lnet/minecraft/server/packs/PackLocationInfo;Lnet/minecraft/server/packs/repository/Pack$ResourcesSupplier;Lnet/minecraft/server/packs/PackType;Lnet/minecraft/server/packs/PackSelectionConfig;)Lnet/minecraft/server/packs/repository/Pack;"),
		index = 0, require = 0)
	private PackLocationInfo potpvputils$folderPackId(PackLocationInfo location, @Local(argsOnly = true) Path path) {
		String id = location.id();
		try {
			Path relative = this.folder.toAbsolutePath().normalize().relativize(path.toAbsolutePath().normalize());
			if (relative.getNameCount() > 1) {
				id = "file/" + relative.toString().replace('\\', '/');
				location = new PackLocationInfo(id, location.title(), location.source(), location.knownPackInfo());
			}
		} catch (IllegalArgumentException ignored) {
			// Different drive or not inside the folder: keep vanilla's id
		}
		PackFiles.put(id, path);
		return location;
	}
}
