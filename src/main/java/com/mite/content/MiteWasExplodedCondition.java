package com.mite.content;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * 战利品条件 {@code mite:was_exploded} —— R196 {@code info.wasExploded()} 的忠实布尔等价。
 *
 * <p>现代内建 {@code minecraft:survives_explosion} 是概率条件（{@code nextFloat() <= 1/radius}），
 * 无法表达 R196 的干净二分支；本条件读取 {@link MiteExplosionDropContext#wasExploded()}——
 * 仅在 {@code BlockBehaviour.onExplosionHit} 求值掉落时为真。
 *
 * <p>用法与 R196 掉落分支一一对应：
 * <ul>
 *   <li>{@code mite:was_exploded} → 爆炸分支（如床掉木棍/线 {@code anb:271-272}）；</li>
 *   <li>{@code inverted mite:was_exploded} → 非爆炸分支（正常掉自身）。</li>
 * </ul>
 *
 * <p>在 {@code MiteMod.onInitialize} 注册进 {@code BuiltInRegistries.LOOT_CONDITION_TYPE}（在注册表冻结前）。
 */
public final class MiteWasExplodedCondition implements LootItemCondition {
	public static final MapCodec<MiteWasExplodedCondition> MAP_CODEC = MapCodec.unit(new MiteWasExplodedCondition());

	private MiteWasExplodedCondition() {
	}

	@Override
	public MapCodec<? extends LootItemCondition> codec() {
		return MAP_CODEC;
	}

	@Override
	public boolean test(LootContext context) {
		return MiteExplosionDropContext.wasExploded();
	}
}
