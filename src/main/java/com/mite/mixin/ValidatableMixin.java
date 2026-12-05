package com.mite.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.storage.loot.Validatable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 战利品表/数据校验容错：引用了「已被删除、因而未绑定」的 holder 时跳过校验，
 * 而不是抛 "Trying to access unbound value"。
 */
@Mixin(Validatable.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public interface ValidatableMixin {
	@Redirect(
			method = {
					"validateHolder(Lnet/minecraft/world/level/storage/loot/ValidationContext;Lnet/minecraft/core/Holder;)V",
					"validateHolder(Lnet/minecraft/world/level/storage/loot/ValidationContext;Ljava/lang/String;Ljava/util/List;)V"
			},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Holder;value()Ljava/lang/Object;")
	)
	private static Object mite$skipUnboundHolder(Holder holder) {
		if (holder instanceof Holder.Reference<?> reference && !reference.isBound()) {
			return (Validatable) context -> {
			};
		}

		return holder.value();
	}
}
