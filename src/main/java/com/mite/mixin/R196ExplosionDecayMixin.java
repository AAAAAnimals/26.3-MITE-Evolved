package com.mite.mixin;

import com.mite.content.MiteExplosionMaterial;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 爆炸掉落「{@code explosion_decay}」函数（工单 #18 完整化）。
 *
 * <p>canonical {@code aqz.dropBlockAsEntityItem:1284-1293}：{@code k/z/l/E} → {@code chance = 0}（零掉落、
 * 且**不消费**逐单位 {@code nextFloat}）；{@code x/y/s} → {@code chance *= 0.4}；其余材质不变（全额）。
 * 现代 {@code ApplyExplosionDecay.run} 一律按 {@code nextFloat() <= 1.0F/radius} 衰减 → 按材质三档改写。
 */
@Mixin(ApplyExplosionDecay.class)
public abstract class R196ExplosionDecayMixin {
	@Inject(method = "run", at = @At("HEAD"), cancellable = true)
	private void mite$r196ExplosionDecay(ItemStack itemStack, LootContext context,
			CallbackInfoReturnable<ItemStack> cir) {
		if (context.getOptional(LootContextParams.EXPLOSION_RADIUS) == null) {
			return; // 无爆炸 → 原实现本就无操作
		}

		BlockState state = context.getOptional(LootContextParams.BLOCK_STATE);
		MiteExplosionMaterial.Cat cat = MiteExplosionMaterial.of(state);

		if (cat == MiteExplosionMaterial.Cat.NORMAL) {
			return; // R196 普通材质：不衰减（全额掉落）
		}

		float chance = cat == MiteExplosionMaterial.Cat.FORTY_PERCENT ? 0.4F : 0.0F;
		RandomSource random = context.getRandom();
		int count = itemStack.getCount();
		int result = 0;

		for (int i = 0; i < count; i++) {
			if (chance > 0.0F && random.nextFloat() < chance) {
				result++;
			}
		}

		itemStack.setCount(result);
		cir.setReturnValue(itemStack);
	}
}
