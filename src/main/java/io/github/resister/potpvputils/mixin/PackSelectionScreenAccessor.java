package io.github.resister.potpvputils.mixin;

import java.nio.file.Path;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenAccessor {

	@Accessor("model")
	PackSelectionModel potpvputils$getModel();

	@Accessor("packDir")
	Path potpvputils$getPackDir();

	// Vanilla starts a folder watcher in its constructor; we close it since our screen replaces this one
	@Invoker("closeWatcher")
	void potpvputils$closeWatcher();
}
