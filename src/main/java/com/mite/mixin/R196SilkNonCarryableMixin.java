package com.mite.mixin;

import com.mite.content.MiteBlockCarryable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** aqz:1628-1630: a noncarriable block follows its normal drop path, never silk self-drop. */
@Mixin(Block.class)
public class R196SilkNonCarryableMixin {
	@ModifyVariable(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",
			at = @At("HEAD"), argsOnly = true)
	private static ItemInstance mite$normalDropTool(ItemInstance tool, BlockState state, ServerLevel level, BlockPos pos,
			net.minecraft.world.level.block.entity.BlockEntity blockEntity, net.minecraft.world.entity.Entity breaker,
			ItemInstance originalTool) {
		// of:2651-2657 also requires an effective tool. Modern silk loot omits this gate.
		if (MiteBlockCarryable.canBeCarried(state) && (!state.is(net.minecraft.world.level.block.Blocks.MYCELIUM)
				|| com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool))) return tool;
		ItemEnchantments original = tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		boolean hasSilk = original.keySet().stream().anyMatch(holder -> holder.is(Enchantments.SILK_TOUCH)
				&& original.getLevel(holder) > 0);
		if (!hasSilk) return tool;
		ItemEnchantments.Mutable normal = new ItemEnchantments.Mutable(original);
		normal.removeIf(holder -> holder.is(Enchantments.SILK_TOUCH));
		ItemEnchantments withoutSilk = normal.toImmutable();
		return new ItemInstance() {
			@Override public Holder<Item> typeHolder() { return tool.typeHolder(); }
			@Override public int count() { return tool.count(); }
			@SuppressWarnings("unchecked")
			@Override public <T> T get(DataComponentType<? extends T> type) {
				return type == DataComponents.ENCHANTMENTS ? (T) withoutSilk : tool.get(type);
			}
		};
	}
}
