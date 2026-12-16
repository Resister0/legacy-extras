package io.github.resister.potpvputils.respack;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;

// Pack icons (pack.png), read in the background the first time a pack is on screen, then kept for the session.
public final class PackIcons {

	public static final Identifier UNKNOWN = Identifier.withDefaultNamespace("textures/misc/unknown_pack.png");

	private static final Map<String, Identifier> ICONS = new ConcurrentHashMap<>();
	private static int counter;

	private PackIcons() {
	}

	public static Identifier get(Pack pack) {
		Identifier icon = ICONS.get(pack.getId());
		if (icon != null) return icon;
		ICONS.put(pack.getId(), UNKNOWN);
		load(pack);
		return UNKNOWN;
	}

	// After a pack file changed (dropped in again, etc.)
	public static void forget(String id) {
		Identifier old = ICONS.remove(id);
		// Free the old icon's texture (it was kept in memory for the whole session before)
		if (old != null && old != UNKNOWN) {
			try {
				Minecraft.getInstance().getTextureManager().release(old);
			} catch (Throwable ignored) {
				// Not loaded any more
			}
		}
	}

	private static void load(Pack pack) {
		Minecraft mc = Minecraft.getInstance();
		String id = pack.getId();
		CompletableFuture.supplyAsync(() -> {
			try (PackMetadataResources resources = pack.openMetadata()) {
				IoSupplier<InputStream> supplier = resources.getRootResource("pack.png");
				if (supplier == null) return null;
				try (InputStream in = supplier.get()) {
					return NativeImage.read(in);
				}
			} catch (Exception e) {
				return null;
			}
		}, Util.backgroundExecutor()).thenAcceptAsync(image -> {
			if (image == null) return;
			Identifier location = Identifier.fromNamespaceAndPath("potpvputils", "pack_icon/" + (counter++) + "_" + safe(id));
			mc.getTextureManager().register(location, new DynamicTexture(location::toString, image));
			ICONS.put(id, location);
		}, mc);
	}

	private static String safe(String id) {
		StringBuilder sb = new StringBuilder();
		for (char c : id.toLowerCase(Locale.ROOT).toCharArray()) {
			sb.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '-' ? c : '_');
		}
		return sb.length() > 60 ? sb.substring(0, 60) : sb.toString();
	}
}
