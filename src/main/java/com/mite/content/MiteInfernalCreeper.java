package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

/** MITE 地狱苦力怕（R111）。出处：{@code EntityInfernalCreeper}。
 *
 * <ul>
 *   <li>{@code EntityInfernalCreeper:49-52} {@code getExperienceValue() = super × 3}
 *       （基类 {@code of:2521-2523} = 5，对应现代 {@code Monster:33} {@code xpReward = 5}）；</li>
 *   <li>{@code EntityInfernalCreeper:39-47} {@code isHarmedByFire()/isHarmedByLava() = false}
 *       → 现代 {@code EntityType.Builder.fireImmune()}（{@code Entity.fireImmune()} 覆盖
 *       {@code #minecraft:is_fire} 全部伤害类型，含 {@code lava}）；</li>
 *   <li>{@code EntityInfernalCreeper:8-11} {@code getNaturalDefense + 2}（见 {@code MiteNaturalDefense}）。</li>
 * </ul>
 *
 * <p><b>爆炸碎片粒子（已落地）</b>：{@code EntityInfernalCreeper:34-37} {@code getFragParticle() = yc.fragsInfernalCreeper.cv}
 * → {@code tf:112-113} {@code has_exploded = true;} {@code entityFX(EnumEntityFX.frags)} →
 * {@code nn.spawnFragParticles():2715-2758}（40 颗、实体随机、逐颗 6 次 nextFloat、速度两段放大循环）→
 * 客户端 {@code bcw:1798-1799}。端口实现：{@link MiteFragParticles#frags}（数值与随机顺序逐项照搬）+
 * {@link MiteFragItems}（三件碎片物品，贴图取自 R196 原包 {@code assets/minecraft/textures/items/frag/}）+
 * {@code com.mite.mixin.MiteCreeperFragsMixin}（注入宿主私有 {@code Creeper.explodeCreeper()} TAIL）。
 *
 * <p><b>未完成（登记）</b>：{@code EntityInfernalCreeper:5} {@code bs *= 2.0F}（爆炸半径，R196 {@code tf:101-102}
 * {@code size_vs_blocks = bs*0.715F} ×{@code 2.0×1.25} 射线初值 → 现代半径 {@code bs*1.7875}；现代
 * {@code Creeper.explosionRadius = 3} 为原版值，整体映射为另一项）；{@code qs:26/52} 起爆距离 ×2。
 */
public class MiteInfernalCreeper extends Creeper {
	public MiteInfernalCreeper(EntityType<? extends Creeper> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196 getExperienceValue():5 × 3
	}

	@Override
	public EntityType<? extends Creeper> getType() {
		return MiteEntities.INFERNAL_CREEPER;
	}

	// Ordinary drops are handled with the base creeper in R196CreeperDropsMixin.

	public static AttributeSupplier.Builder createAttributes() {
		return Creeper.createAttributes();
	}
}
