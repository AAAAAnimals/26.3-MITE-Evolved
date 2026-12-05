package com.mite.mixin;

import com.mite.content.MiteEnchantParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 附魔台（{@code aoc}）的两处现代缺失：
 * <ol>
 *   <li>{@code aoc:61-63} 开启门 —— 正上方不是空气/可通行方块时**完全不可交互**（现代
 *       {@code EnchantingTableBlock.useWithoutItem} 无任何检查）；</li>
 *   <li>{@code aoc:16-47} 随机刻粒子 —— 16 点候选、中间行跳位、中点空气判定、每次 3 次
 *       {@code nextFloat()}（现代 {@code animateTick} 用 {@code BOOKSHELF_OFFSETS} 25 点 + 仅
 *       {@code nextInt(16)==0} + {@code isValidBookShelf}，结构与取数都不同）。</li>
 * </ol>
 *
 * <p>绿宝石台（{@code MiteEmeraldEnchantingTable}，自有 {@code useWithoutItem}/{@code animateTick}）在类内直接实现，
 * 不经过本 mixin。</p>
 */
@Mixin(EnchantingTableBlock.class)
public abstract class R196EnchantingTableMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$requireOpenTop(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (!MiteEnchantParticles.canOpen(level, pos)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}

	@Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196Particles(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		MiteEnchantParticles.tick(level, pos, random);
		ci.cancel();
	}
}
