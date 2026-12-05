package com.mite.mixin;

import com.mite.content.MiteGrass;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code aon} 草方块 tramplings metadata（0..15）→ 给现代 {@code SnowyBlock} 注入整型方块状态属性
 * {@link MiteGrass#TRAMPLINGS}。
 *
 * <p>{@code SnowyBlock.createBlockStateDefinition} 是 {@code GrassBlock}/{@code MyceliumBlock}
 * （均 {@code extends SpreadingSnowyBlock extends SnowyBlock}）唯一的状态定义来源；在其上注入意味着
 * 草方块与菌丝体都获得该属性（见 {@link MiteGrass} 注释：菌丝体上的属性恒 0、不产生行为）。
 *
 * <p>{@code Block} 构造函数在子类构造前调用 {@code createBlockStateDefinition}，故 TAIL 注入后
 * {@code SnowyBlock} 构造尾部的 {@code registerDefaultState(...setValue(SNOWY,false))} 已包含该属性（默认 0）。
 * 原版 blockstate JSON（{@code "snowy=false"}/{@code "snowy=true"}）为部分键，仍匹配新增属性，无需改资源。
 */
@Mixin(SnowyBlock.class)
public class SnowyBlockMixin {
	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void mite$addTramplings(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
		builder.add(MiteGrass.TRAMPLINGS);
	}
}
