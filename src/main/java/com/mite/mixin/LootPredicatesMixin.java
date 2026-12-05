package com.mite.mixin;

import net.minecraft.advancements.predicates.BlockPredicate;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.predicates.LootPredicates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * 修复：MITE 删除了烟熏炉/高炉方块，但 {@code LootPredicates.FAST_FURNACE}
 * （{@code minecraft:block/fast_cooking}）是 Java 内建 predicate，引用了这两个已删方块，
 * 导致 Holder 未绑定；燃料（煤/木炭等）解析燃烧时间时访问该 predicate 会崩溃
 * （{@code ConditionalProvider.selectValue → Holder.value: unbound}）。
 *
 * <p>MITE 没有烟熏炉/高炉，所以 {@code fast_cooking} 应永不匹配（燃料按普通速度燃烧）。
 * 这里把它的方块集合改为空集合。
 */
@Mixin(LootPredicates.class)
public class LootPredicatesMixin {
	@Redirect(method = "bootstrap",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/advancements/predicates/BlockPredicate$Builder;of(Lnet/minecraft/core/HolderGetter;[Lnet/minecraft/world/level/block/Block;)Lnet/minecraft/advancements/predicates/BlockPredicate$Builder;"))
	private static BlockPredicate.Builder mite$noFastFurnace(BlockPredicate.Builder builder,
			HolderGetter<Block> lookup, Block[] blocks) {
		return builder.of(lookup, List.<Block>of());
	}
}
