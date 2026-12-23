package io.github.resister.potpvputils.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuFence;
import io.github.resister.potpvputils.LowLatencyFrames;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Low Latency Mode (#1432): see LowLatencyFrames. Minecraft.renderFrame ends with
// "...createCommandEncoder().submit(); ... surface.present(); ... FramerateLimiter.limitDisplayFPS" (26.4.1 bytecode,
// offsets 704 / 734 / 806); both calls appear once in the method.
@Mixin(Minecraft.class)
public abstract class RenderFrameMixin {

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
	private void potpvputils$fenceBeforeSubmit(boolean advanceGameTime, CallbackInfo ci) {
		LowLatencyFrames.INSTANCE.beforeSubmit(LowLatencyFrames::enabled, () -> {
			GpuFence fence = RenderSystem.getDevice().createCommandEncoder().createFence();
			return new LowLatencyFrames.Fence() {
				@Override public boolean await(long timeoutNanos) { return fence.awaitCompletion(timeoutNanos); }
				@Override public void close() { fence.close(); }
			};
		});
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V", shift = At.Shift.AFTER))
	private void potpvputils$waitAfterPresent(boolean advanceGameTime, CallbackInfo ci) {
		LowLatencyFrames.INSTANCE.afterPresent();
		LowLatencyFrames.maybeLogStats();
	}
}
