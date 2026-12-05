package com.mite.mixin;

import com.mojang.serialization.DataResult;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 序列化层根治：区块里若残留「已删方块」的 holder（直接 holder），
 * 编码时返回空气的引用而不是抛 Unregistered holder，避免区块保存崩溃。
 */
@Mixin(Registry.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public interface RegistryMixin<T> {
	@Inject(
			method = "safeCastToReference(Lnet/minecraft/core/Holder;)Lcom/mojang/serialization/DataResult;",
			at = @At("HEAD"),
			cancellable = true
	)
	private void mite$safeCastToReference(Holder<T> holder, CallbackInfoReturnable<DataResult<Holder.Reference<T>>> cir) {
		if (!(holder instanceof Holder.Reference) && ((Object) this) == (Object) BuiltInRegistries.BLOCK) {
			cir.setReturnValue((DataResult) DataResult.success(BuiltInRegistries.BLOCK.wrapAsHolder(Blocks.AIR)));
		}
	}
}
