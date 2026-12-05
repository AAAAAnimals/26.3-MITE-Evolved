package com.mite.mixin;

import com.mite.content.MiteExplosionMaterial;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 爆炸掉落「{@code survives_explosion}」门（工单 #18 完整化）。
 *
 * <p>canonical {@code aqz.dropBlockAsEntityItem:1284-1293}：仅材质 {@code x/y/s} 乘 0.4、{@code k/z/l/E} 清零，
 * 其余材质**全额掉落**。现代 {@code ExplosionCondition.test} 爆炸时按 {@code nextFloat() <= 1.0F/radius} 概率衰减，
 * 对普通材质属偏差 → 本 mixin 按 R196 材质三档改写：
 * <ul>
 *   <li>{@code NORMAL} → {@code true}（全额掉落）；</li>
 *   <li>{@code ZERO}（k/z/l/E）→ {@code false}（爆炸不掉）；</li>
 *   <li>{@code FORTY_PERCENT}（x/y/s）→ {@code true}（该条件只做「是否掉落」布尔；×0.4 由
 *       {@code ApplyExplosionDecay}（{@code R196ExplosionDecayMixin}）表达）。</li>
 * </ul>
 * 无爆炸时保持 {@code true}。
 */
@Mixin(ExplosionCondition.class)
public abstract class R196ExplosionSurvivalMixin {
	@Inject(method = "test", at = @At("HEAD"), cancellable = true)
	private void mite$r196NormalMaterialFullDrop(LootContext context, CallbackInfoReturnable<Boolean> cir) {
		if (context.getOptional(LootContextParams.EXPLOSION_RADIUS) == null) {
			cir.setReturnValue(true);
			return;
		}

		BlockState state = context.getOptional(LootContextParams.BLOCK_STATE);

		// 材质 k/z/l/E 的「零掉落」由逐块 mite:was_exploded 表 / ApplyExplosionDecay 表达；此处仅保证
		// 非零档不被现代概率衰减误杀（=R196 全额/由材质函数决定）。
		cir.setReturnValue(MiteExplosionMaterial.of(state) != MiteExplosionMaterial.Cat.ZERO);
	}
}
