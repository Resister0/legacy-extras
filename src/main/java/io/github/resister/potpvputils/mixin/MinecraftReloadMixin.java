package io.github.resister.potpvputils.mixin;

import java.util.concurrent.CompletableFuture;

import io.github.resister.potpvputils.respack.PackFreeze;
import io.github.resister.potpvputils.ShinyPots;
import io.github.resister.potpvputils.apollo.FireTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.Minecraft;

// 1.8 Pack Freeze: right after a pack reload starts, wait for it here (PackFreeze)
@Mixin(Minecraft.class)
public abstract class MinecraftReloadMixin {

	@Inject(method = "reloadResourcePacks()Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"), require = 0)
	private void potpvputils$freeze(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		// Shiny Pots: build its shine again from the new glint texture once the reload is done
		Minecraft mc = (Minecraft) (Object) this;
		CompletableFuture<Void> reload = cir.getReturnValue();
		if (reload != null) reload.thenRun(() -> mc.execute(() -> {
			ShinyPots.reset();
			FireTextures.reset();
		}));
		PackFreeze.afterReloadStarted((Minecraft) (Object) this);
	}
}
