package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2026-11-12 全模组刷怪审计：R196 狼 {@code sf extends oq extends rp}，自身无 getCanSpawnHere 覆写，
 * 走 {@code rp.getCanSpawnHere:217-225}（非地狱犬）：脚下 == 草方块 {@code aqz.z} && 原始亮度
 * {@code abw.m(x,y,z) > 8}。宿主 {@code Wolf.checkWolfSpawnRules} 用 {@code #wolves_spawnable_on}
 * （额外允许 snow / snow_block / coarse_dirt / podzol）⇒ 收窄为与 {@code Animal.checkAnimalSpawnRules}
 * （{@code #animals_spawnable_on} = 仅 grass_block + rawBrightness(pos,0) > 8）一致。
 */
@Mixin(Wolf.class)
public abstract class R196WolfSpawnRulesMixin {
	@Inject(method = "checkWolfSpawnRules", at = @At("HEAD"), cancellable = true)
	private static void mite$r196WolfSpawnRules(EntityType<Wolf> type, LevelAccessor level,
			EntitySpawnReason spawnReason, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(Animal.checkAnimalSpawnRules(type, level, spawnReason, pos, random));
	}
}
