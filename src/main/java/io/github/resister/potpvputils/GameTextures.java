package io.github.resister.potpvputils;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// Pictures made by the mod as game textures (the 26.4 version has more to do here; same call in both)
public final class GameTextures {

	private GameTextures() {
	}

	// Takes over the picture
	public static void register(Identifier location, NativeImage image) {
		Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(location::toString, image));
	}
}
