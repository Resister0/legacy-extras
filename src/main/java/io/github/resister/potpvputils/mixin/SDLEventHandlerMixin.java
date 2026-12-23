package io.github.resister.potpvputils.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.SDLEventHandler;
import io.github.resister.potpvputils.respack.SdlDrops;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Copies dropped file paths out of SDL's events while they're still valid (see SdlDrops).
// 26.4 still reads the path the way 26.3 did (wraps SDL_Event.type() in SDLEventHandler.pollEvents).
@Mixin(SDLEventHandler.class)
public abstract class SDLEventHandlerMixin {

	@WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDL_Event;type()I"), require = 0)
	private int potpvputils$copyDroppedPath(SDL_Event event, Operation<Integer> original) {
		int type = original.call(event);
		if (type == SDLEvents.SDL_EVENT_DROP_FILE) {
			try {
				SdlDrops.record(event.address(), event.drop().timestamp(), event.drop().dataString());
			} catch (Throwable ignored) {
				// Leave it to Minecraft's own handling
			}
		}
		return type;
	}
}
