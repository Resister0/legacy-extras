package io.github.resister.potpvputils.mixin.optional;

import java.util.List;

import io.github.resister.potpvputils.apollo.ApolloState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements ApolloState {

	@Unique
	private int potpvputils$fire;
	@Unique
	private List<Component> potpvputils$lines;

	@Override
	public int potpvputils$getFire() {
		return potpvputils$fire;
	}

	@Override
	public void potpvputils$setFire(int color) {
		potpvputils$fire = color;
	}

	@Override
	public List<Component> potpvputils$getLines() {
		return potpvputils$lines;
	}

	@Override
	public void potpvputils$setLines(List<Component> lines) {
		potpvputils$lines = lines;
	}
}
