package com.mite.mixin;

import java.util.ArrayList;
import java.util.List;

import com.mite.content.MiteBlockCarryable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-272 消费点 ①（破坏掉落）+ ②（精准采集）：
 * {@code Block.getDrops} 的 6 参重载是 26.3 破坏/精准采集的统一出口（{@code playerDestroy} → {@code dropResources}
 * → 本方法），因此把 R196 的"不可携带 ⇒ 掉落里不出现自身方块物品"（{@code aqz.d_=null}，{@code aqz:1300-1315}）
 * 与"不可携带 ⇒ 不可精准采集"（{@code aqz.canSilkHarvest = canBeCarried}，{@code aqz:1628-1630}）一次性落实：
 * <b>只过滤掉自身方块物品</b>，其它掉落（种子、经验等）原样保留。
 */
@Mixin(Block.class)
public class R196CarryableDropsMixin {
	@Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",
			at = @At("RETURN"), cancellable = true)
	private static void mite$r196DropNonCarryable(BlockState state, ServerLevel level,
			net.minecraft.core.BlockPos pos, BlockEntity blockEntity, Entity entity, ItemInstance tool,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		// anh.dropBlockAsEntityItem:113-114: intact cake is an item drop, never a portable block.
		if (state.getBlock() instanceof net.minecraft.world.level.block.CakeBlock) {
			cir.setReturnValue(state.getValue(net.minecraft.world.level.block.CakeBlock.BITES) == 0
					? List.of(new ItemStack(net.minecraft.world.item.Items.CAKE)) : List.of());
			return;
		}
		if (!MiteBlockCarryable.dropsNothing(state)) {
			return;
		}

		List<ItemStack> drops = cir.getReturnValue();

		if (drops == null || drops.isEmpty()) {
			return;
		}

		List<ItemStack> filtered = new ArrayList<>(drops.size());

		for (ItemStack stack : drops) {
			if (!MiteBlockCarryable.isSelfDropOfNonCarryable(state, stack)) {
				filtered.add(stack);
			}
		}

		cir.setReturnValue(filtered);
	}
}
