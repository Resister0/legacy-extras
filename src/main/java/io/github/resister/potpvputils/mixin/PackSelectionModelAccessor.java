package io.github.resister.potpvputils.mixin;

import java.util.function.Consumer;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PackSelectionModel.class)
public interface PackSelectionModelAccessor {

	@Accessor("repository")
	PackRepository potpvputils$getRepository();

	// What vanilla does when you press Done (Options screen: save options, reload resources, go back)
	@Accessor("output")
	Consumer<PackRepository> potpvputils$getOutput();
}
