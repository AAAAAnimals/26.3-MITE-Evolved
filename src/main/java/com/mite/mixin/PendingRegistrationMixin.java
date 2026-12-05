package com.mite.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mite.content.MiteJsonSanitizer;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Decoder;

import java.io.IOException;
import java.io.Reader;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.StrictJsonParser;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 动态注册表元素加载：
 * 1. {@code StrictJsonParser.parse} 之后立刻清洗 json——世界生成注册表里把已删方块→石头、
 *    实体→僵尸、群系→平原；
 * 2. {@code worldgen/feature} 若仍解析失败，用 {@code minecraft:no_op} 兜底。
 *
 * <p>O-224：被移除的群系不再在这里"制造解析失败"，而是由
 * {@link R196RemovedBiomeFilterMixin} 在资源枚举阶段排除（零 WARN）。
 */
@Mixin(targets = "net.minecraft.resources.RegistryLoadTask$PendingRegistration")
public class PendingRegistrationMixin {
	@Redirect(
			method = "loadFromResource",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/util/StrictJsonParser;parse(Ljava/io/Reader;)Lcom/google/gson/JsonElement;"
			)
	)
	private static JsonElement mite$parseAndSanitize(
			Reader reader,
			Decoder<?> elementDecoder,
			RegistryOps<JsonElement> ops,
			ResourceKey<?> elementKey,
			Resource thunk
	) throws IOException {
		JsonElement json = StrictJsonParser.parse(reader);
		Identifier registry = elementKey.registry();
		if (registry.equals(Identifier.withDefaultNamespace("worldgen/world_preset"))) {
			com.mite.MiteMod.LOGGER.info("[MITE] preset resource: key={} pack={} json={}",
					elementKey.identifier(), thunk.sourcePackId(), json);
		}

		// O-224：被移除的群系已在枚举阶段排除（R196RemovedBiomeFilterMixin），这里不再制造解析失败
		// （旧实现返回非对象的哨兵字符串，会让解码失败并产生逐条 WARN/异常栈）。
		return MiteJsonSanitizer.sanitize(json, registry);
	}

	@Inject(method = "loadFromResource", at = @At("RETURN"), cancellable = true)
	private static <T> void mite$fallbackNoOpFeature(
			Decoder<T> elementDecoder,
			RegistryOps<JsonElement> ops,
			ResourceKey<T> elementKey,
			Resource thunk,
			CallbackInfoReturnable<Either<T, Exception>> cir
	) {
		Either<T, Exception> result = cir.getReturnValue();

		if (result == null || result.left().isPresent()) {
			return;
		}

		Identifier registry = elementKey.registry();

		if (!"minecraft".equals(registry.getNamespace()) || !"worldgen/feature".equals(registry.getPath())) {
			return;
		}

		try {
			JsonElement noop = JsonParser.parseString("{\"type\":\"minecraft:no_op\"}");
			T value = elementDecoder.parse(ops, noop).getOrThrow();
			cir.setReturnValue(Either.left(value));
		} catch (Exception ignored) {
			// 保持原错误
		}
	}
}
