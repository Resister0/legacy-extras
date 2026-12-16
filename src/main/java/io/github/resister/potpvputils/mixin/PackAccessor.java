package io.github.resister.potpvputils.mixin;

import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Pack.class)
public interface PackAccessor {

	// Holds the pack's description (pack.mcmeta)
	@Accessor("metadata")
	Pack.Metadata potpvputils$getMetadata();
}
