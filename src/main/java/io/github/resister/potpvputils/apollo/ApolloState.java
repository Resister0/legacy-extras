package io.github.resister.potpvputils.apollo;

import java.util.List;

import net.minecraft.network.chat.Component;

// Put on every EntityRenderState (EntityRenderStateMixin): what PlayerLooks said when this frame's state was made
public interface ApolloState {

	int potpvputils$getFire();

	void potpvputils$setFire(int color);

	// The nametag lines above the first one, or null
	List<Component> potpvputils$getLines();

	void potpvputils$setLines(List<Component> lines);
}
