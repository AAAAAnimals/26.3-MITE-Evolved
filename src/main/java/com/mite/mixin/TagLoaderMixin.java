package com.mite.mixin;

import net.minecraft.core.Holder;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 让标签加载器**忽略指向已删除条目的引用**，而不是让整个标签加载失败。
 *
 * <p>配合 {@code MiteContentRemoval}：删除高版本方块/附魔后，原版/模组标签里仍会引用它们；
 * 原版会因此判定标签“缺少引用”而整标签失败，进而导致依赖该标签的附魔/世界生成崩掉。
 *
 * <p>另外跳过「未绑定的悬挂 holder」：被删除的注册表元素（如 {@code minecraft:frost_walker}）
 * 在注册表里留下未绑定的 Reference，若进入标签，注册表网络同步
 * （{@code TagNetworkSerialization.serializeToNetwork → Holder.value}）会抛
 * {@code unbound value} 并中断进入世界。
 */
@Mixin(TagLoader.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public class TagLoaderMixin {
	@Redirect(
			method = "tryBuildTag",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/tags/TagEntry;build(Lnet/minecraft/tags/TagEntry$Lookup;Ljava/util/function/Consumer;)Z"
			)
	)
	private boolean mite$ignoreMissingReferences(TagEntry entry, TagEntry.Lookup lookup, Consumer output) {
		List<Object> collected = new ArrayList<>();
		entry.build(lookup, collected::add);

		for (Object value : collected) {
			if (value instanceof Holder<?> holder && !holder.isBound()) {
				continue; // 已删除条目的悬挂引用：略过，避免网络同步崩溃
			}

			output.accept(value);
		}

		return true; // 强制视为成功：缺失条目直接略过
	}
}
