package io.github.resister.potpvputils.mixin.optional;

import java.util.function.Function;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.resister.potpvputils.apollo.Apollo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Apollo: wraps the play-phase custom payload packet codec (ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC, the
// first StreamCodec.map in <clinit>, checked in the 26.4.1 jar) so every packet's bytes can be peeked at before decoding.
// OverflowAnimations wraps the same call the same way; MixinExtras chains both wraps.
@Mixin(ClientboundCustomPayloadPacket.class)
public abstract class CustomPayloadTapMixin {

	@SuppressWarnings({"rawtypes", "unchecked"})
	@WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/codec/StreamCodec;map(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;",
		ordinal = 0), require = 0)
	private static StreamCodec potpvputils$tapApollo(StreamCodec codec, Function to, Function from, Operation<StreamCodec> original) {
		StreamCodec mapped = original.call(codec, to, from);
		return new StreamCodec<RegistryFriendlyByteBuf, Object>() {
			@Override
			public Object decode(RegistryFriendlyByteBuf buf) {
				Apollo.tap(buf);
				return mapped.decode(buf);
			}

			@Override
			public void encode(RegistryFriendlyByteBuf buf, Object value) {
				mapped.encode(buf, value);
			}
		};
	}
}
