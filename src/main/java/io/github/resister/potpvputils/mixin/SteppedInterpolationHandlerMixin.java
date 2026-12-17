package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.LegacyHits;
import net.minecraft.world.entity.AbstractInterpolationHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SteppedInterpolationHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8 Movement Catch-up (#1432): which body is being moved this tick (the queue itself is in InterpolationDataMixin)
@Mixin(SteppedInterpolationHandler.class)
public abstract class SteppedInterpolationHandlerMixin extends AbstractInterpolationHandler {

	protected SteppedInterpolationHandlerMixin(Entity entity, int steps) {
		super(entity, steps);
	}

	@Inject(method = "doInterpolate", at = @At("HEAD"))
	private void potpvputils$catchUpBegin(CallbackInfo ci) {
		LegacyHits.beginInterpolate(this.entity);
	}

	@Inject(method = "doInterpolate", at = @At("RETURN"))
	private void potpvputils$catchUpEnd(CallbackInfo ci) {
		LegacyHits.endInterpolate();
	}
}
