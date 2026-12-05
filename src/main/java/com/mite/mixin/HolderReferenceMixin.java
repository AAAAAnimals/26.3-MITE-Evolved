package com.mite.mixin;

import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 根治 "Tags not bound"：已删方块的 holder 在注册表冻结时被丢弃，其标签从未绑定。
 * 让未绑定的 holder 返回空标签集，而不是抛异常——这样 {@code state.is(tag)} 对已删方块返回 false，
 * 世界生成（如矿石地物的 TagMatchTest）不再崩。
 */
@Mixin(Holder.Reference.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public class HolderReferenceMixin {
	@Shadow
	private Set tags;

	@Inject(method = "boundTags", at = @At("HEAD"), cancellable = true)
	private void mite$boundTags(CallbackInfoReturnable<Set<TagKey<?>>> cir) {
		if (this.tags == null) {
			cir.setReturnValue(Set.of());
		}
	}
}
