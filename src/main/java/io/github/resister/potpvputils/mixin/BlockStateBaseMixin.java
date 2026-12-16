package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.respack.ClearGlass;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Clear Glass (see ClearGlass)
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {

	@Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true, require = 0)
	private void potpvputils$clearGlass(CallbackInfoReturnable<RenderShape> cir) {
		if (ClearGlass.hides(((BlockBehaviour.BlockStateBase) (Object) this).getBlock())) cir.setReturnValue(RenderShape.INVISIBLE);
	}
}
