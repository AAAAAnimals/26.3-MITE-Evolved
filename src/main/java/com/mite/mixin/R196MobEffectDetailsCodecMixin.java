package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A-345: R196 nj.java:140-153 persists only Id/Amplifier/Duration/Ambient,
 * without reading an extra hidden-effect field.
 *
 * The verified 26.3 Details bytecode has exactly one Codec.optionalFieldOf(String)
 * call in this synthetic method, at offset 110. DFU 10.0.21 MapCodec.unit has no
 * keys, decodes the constant without reading input, and encodes no fields.
 * Keep the other fields and Details.STREAM_CODEC unchanged. Runtime checks pending.
 */
@Mixin(targets = "net.minecraft.world.effect.MobEffectInstance$Details", remap = false)
public abstract class R196MobEffectDetailsCodecMixin {
	@WrapOperation(
			method = "lambda$static$1(Lcom/mojang/serialization/Codec;Lcom/mojang/serialization/codecs/RecordCodecBuilder$Instance;)Lcom/mojang/datafixers/kinds/App;",
			at = @At(value = "INVOKE",
					target = "Lcom/mojang/serialization/Codec;optionalFieldOf(Ljava/lang/String;)Lcom/mojang/serialization/MapCodec;",
					remap = false),
			require = 1)
	private static MapCodec<?> mite$r196IgnoreHiddenField(Codec<?> receiver, String key,
			Operation<MapCodec<?>> original) {
		if ("hidden_effect".equals(key)) {
			return MapCodec.unit(Optional.empty());
		}
		return original.call(receiver, key);
	}
}
