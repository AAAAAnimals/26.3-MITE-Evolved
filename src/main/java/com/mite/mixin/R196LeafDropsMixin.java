package com.mite.mixin;

import java.util.List;

import com.mite.content.MiteLeafDrops;

import net.minecraft.core.BlockPos;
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
 * O-302：**关掉现代树叶/藤蔓/枯木的 loot table**，改由 {@link MiteLeafDrops} 按 R196 规则产出
 * （canonical {@code aoz:224-242} / {@code ant:64-82} / {@code arm:348-355}）。
 *
 * <p>无破坏者时使用 {@link MiteLeafDrops}；六参查询中的藤蔓由
 * {@link StartingPlantDropsMixin} 保留有效工具的精准采集结果。爆炸的材质门见 {@link MiteLeafDrops}。
 * 两个查询入口必须在 HEAD 接管，否则内部 BlockBehaviour 查询已抽过一次随机，RETURN 再抽会重复。
 */
@Mixin(Block.class)
public class R196LeafDropsMixin {
	@Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)Ljava/util/List;",
			at = @At("HEAD"), cancellable = true)
	private static void mite$r196LeafDrops(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		List<ItemStack> override = MiteLeafDrops.overrideDrops(level, pos, state);

		if (override != null) {
			cir.setReturnValue(override);
		}
	}

	@Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",
			at = @At("HEAD"), cancellable = true)
	private static void mite$r196LeafDropsWithBreaker(BlockState state, ServerLevel level, BlockPos pos,
			BlockEntity blockEntity, Entity breaker, ItemInstance tool,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		if (state.is(net.minecraft.world.level.block.Blocks.VINE)) return;
		List<ItemStack> override = MiteLeafDrops.overrideDrops(level, pos, state);

		if (override != null) {
			cir.setReturnValue(override);
		}
	}
}
