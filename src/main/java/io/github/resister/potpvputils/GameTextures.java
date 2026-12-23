package io.github.resister.potpvputils;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

// Pictures the mod makes itself (pack icons, the potion shine) as game textures. Up to 26.3 that was DynamicTexture, which
// 26.4 removed. What replaces it (ExternalTextureProvider) never frees the texture: whoever made it has to, so the ones
// made here are remembered and closed when they're replaced or released. Render thread only.
public final class GameTextures {

	private static final Map<Identifier, TextureResources> OURS = new HashMap<>();

	private GameTextures() {
	}

	// Takes over the picture: it's closed here, also when this fails
	public static void register(Identifier location, NativeImage image) {
		TextureResources texture;
		try (image) {
			texture = TextureResources.from2dImage(location::toString, image);
		}
		Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(texture));
		close(OURS.put(location, texture));
	}

	public static void release(Identifier location) {
		Minecraft.getInstance().getTextureManager().release(location);
		close(OURS.remove(location));
	}

	private static void close(TextureResources texture) {
		if (texture != null) texture.close();
	}
}
