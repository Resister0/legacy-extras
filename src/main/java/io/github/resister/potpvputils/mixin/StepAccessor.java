package io.github.resister.potpvputils.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// A queued step's length in ticks (1.8 Movement Catch-up, #1432)
@Mixin(targets = "net.minecraft.world.entity.SteppedInterpolationHandler$Step")
public interface StepAccessor {

	@Accessor("tickOffset")
	int potpvputils$tickOffset();
}
