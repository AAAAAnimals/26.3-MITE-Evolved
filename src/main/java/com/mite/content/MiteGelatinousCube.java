package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * MITE 凝胶方块族（R196 {@code EntityGelatinousCube extends EntityCubic}）的**种类身份**与数值。
 * 成员：原版史莱姆 {@code ts}（倍率 1）/ {@code EntityJelly}（2）/ {@code EntityBlob}（3）/
 * {@code EntityOoze}（3，酸性）/ {@code EntityPudding}（4，酸性）。
 *
 * <ul>
 *   <li>{@code EntityCubic.preysUpon:118-121}：{@code attacksAnimals() && isTrueAnimal || attacksVillagers() && 村民}
 *       （{@code EntityGelatinousCube.attacksAnimals/Villagers:470-478} 恒 true）。</li>
 *   <li>{@code EntityGelatinousCube:456-458} {@code getExperienceValue() = getSize() * (倍率 + (isAcidic() ? 1 : 0))}。</li>
 *   <li>{@code EntityCubic.isAcidic:510-512} = {@code isOoze() || isPudding()}。</li>
 *   <li>{@code EntityCubic.breathesAir():451-454} = false（凝胶方块不需空气 → 水中不窒息）。</li>
 *   <li>{@code EntityGelatinousCube.onMeleeAttacked:421-430}：玩家近战 → 手持物按 {@code getAttackStrengthMultiplierForType()} 损耗。</li>
 * </ul>
 *
 * <p><b>寻物 AI / 方块溶解 / 岩浆熄火音 / 跳跃延迟 / 声音音量 / 进食计数</b>等**全族共同行为**
 * （canonical {@code EntityCubic.bl/getClosestDissolvableEntityItem}、{@code EntityGelatinousCube.bl/c}）
 * 已统一落在 {@link com.mite.mixin.R196AbstractCubeMobMixin}（作用于 {@code AbstractCubeMob}，
 * 同时覆盖原版史莱姆与岩浆怪），本类不再重复实现。
 *
 * <p><b>登记（未完成）</b>：① {@code canCatchFire()=false}（现代无「可点燃但火不伤害」的分离开关）；
 * ② 手持物损耗的 pepsin/acid 伤害类型以现代耐久近似；
 * ③ {@code EntityOoze} 撞墙攀爬已由 {@link com.mite.mixin.R196OozeClimbMixin} 落地；
 * ④ 接触伤害（{@code EntityCubic.b_/n} 的 {@code getReachSquared} 语义）属另一单元，现代由
 * {@code AbstractCubeMob} 接触伤害承载。
 */
public abstract class MiteGelatinousCube extends Slime implements R196MeleeAttacked {
	protected MiteGelatinousCube(EntityType<? extends Slime> type, Level level) {
		super(type, level);
	}

	/** R196 {@code getAttackStrengthMultiplierForType()}：Jelly 2 / Blob 3 / Ooze 3 / Pudding 4。 */
	public abstract int attackStrengthMultiplier();

	/**
	 * R196 {@code RenderGelatinousCube.getTextures:54-58} 的贴图槽：
	 * slime 0 / jelly 1 / blob 2 / ooze 3 / pudding 4。
	 */
	public abstract int textureSlot();

	/**
	 * O-160 (09-09)：R196 {@code EntityGelatinousCube.canCatchFire():465-468} = false — 整族不会被点燃。
	 * 现代 {@code fireImmune()} 会把火伤一并免疫（R196 是「不点燃」但 {@code isHarmedByFire} 仍可为真，见
	 * {@code nn:536} 双条件），故在唯一点燃入口 {@code Entity.igniteForTicks:659} 拒绝正 tick；熄灭/衰减仍走父类。
	 * canonical 拦下的点燃路径：{@code nn.spentTickInFire:270}（火中方块）、{@code nn.A:612-614}（岩浆）、
	 * {@code nn.d(int):618-621}（任何点燃入口都先查 canCatchFire）。
	 */
	@Override
	public void igniteForTicks(int ticks) {
		if (ticks > 0) {
			return;
		}

		super.igniteForTicks(ticks);
	}

	/** R196 {@code EntityCubic.isAcidic():510-512} = {@code isOoze() || isPudding()}。 */
	public boolean isAcidic() {
		return false;
	}

	/**
	 * R196 {@code EntityCubic.getSquishParticle()}（落地粒子类型，{@code EntityCubic.java:85-90}）：
	 * <pre>
	 * ts（基类 slime） → EnumParticle.slime         → bdo(world, x, y, z, yc.aO, 0)
	 * EntityJelly      → EnumParticle.ochre_jelly   → bdo(..., yc.aO, 1)
	 * EntityBlob       → EnumParticle.crimson_blob  → bdo(..., yc.aO, 2)
	 * EntityOoze       → EnumParticle.gray_ooze     → bdo(..., yc.aO, 3)
	 * EntityPudding    → EnumParticle.black_pudding → bdo(..., yc.aO, 4)
	 * </pre>
	 * {@code yc.aO} = {@code ItemGelatinousSphere}（{@code yc.java:82}）；{@code bdo} 用
	 * {@code par8Item.getIconFromSubtype(par9)} 取图标（{@code bdo.java:11}），而
	 * {@code ItemGelatinousSphere.getIconFromSubtype:19-23} = {@code icons[clamp(subtype, 0, 4)]}，
	 * 图标名 {@code gelatinous_sphere/<names[subtype]>.png}（{@code :42-49}）⇒ 现代等价物 =
	 * 该颜色凝胶球物品的 {@link net.minecraft.core.particles.ItemParticleOption}（ITEM 粒子即物品贴图四边形）。
	 *
	 * <p>子类型序与 {@link #textureSlot()} 同源（{@code RenderGelatinousCube.java:5-8}：
	 * texture_ochre_jelly=1 … texture_black_pudding=4），故直接复用槽位号。未覆写时现代
	 * {@code Slime.getParticleType()} 返回 {@code ITEM_SLIME}（史莱姆球），与 R196 不符（清单 A-280）。
	 */
	@Override
	protected net.minecraft.core.particles.ParticleOptions getParticleType() {
		int subtype = this.textureSlot();

		if (subtype >= 0 && subtype < MiteGelatinousSpheres.ITEMS.size()) {
			return new net.minecraft.core.particles.ItemParticleOption(
					net.minecraft.core.particles.ParticleTypes.ITEM, MiteGelatinousSpheres.ITEMS.get(subtype));
		}

		return super.getParticleType();
	}

	/**
	 * R196 {@code EntityCubic.breathesAir():451-454} = false（凝胶方块不需空气 → 水中不窒息）；
	 * {@code nn:1667} 的溺水语义映射为现代 {@code canBreatheUnderwater}（{@code LivingEntity:444} 取反作溺水门）。
	 */
	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	/** R196 {@code EntityCubic.canBeDamagedByCacti():469-472} = false（仙人掌不伤害凝胶方块）。 */
	public boolean canBeDamagedByCacti() {
		return false;
	}

	/** R196 {@code EntityCubic.preysUpon:118-121}（{@code attacksAnimals/Villagers} 恒 true）。 */
	public boolean preysUpon(LivingEntity entity) {
		return MitePredation.isTrueAnimal(entity) || entity instanceof Villager;
	}

	/** R196 {@code EntityGelatinousCube:456-458} {@code getExperienceValue()}。 */
	@Override
	public void setSize(int size, boolean updateHealth) {
		super.setSize(size, updateHealth);
		int actualSize = this.getSize();
		this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
				.setBaseValue(actualSize * this.attackStrengthMultiplier());
		this.xpReward = actualSize * (this.attackStrengthMultiplier() + (this.isAcidic() ? 1 : 0));
	}

	/**
	 * R196 {@code EntityGelatinousCube.onMeleeAttacked:421-430}：**先**跑基类
	 * {@code og.onMeleeAttacked:1688-1712} 的反手伤手门（{@code :423 super.onMeleeAttacked}），
	 * **后**做手持物损耗（{@code :424-429}）。
	 *
	 * <p>顺序是硬要求：基类那一支自己会给攻击者的手造成 {@code nb.a(setHandDamage)} 伤害并扣手持物耐久，
	 * 若把本类的损耗提到基类之前，被基类打碎的物品会被本类重复计入（或反之漏计）。
	 *
	 * <p>基类门在端口有**唯一一份**实现：{@link MiteMeleeAttackGate#apply(net.minecraft.world.entity.Mob,
	 * net.minecraft.world.entity.LivingEntity)}（canonical {@code og:1688-1712} 全链，由
	 * {@code R196SpawnBonusMixin} 与{@link MiteGelatinousCube} 共用）。原先进位时本类曾自带一份逐句副本，
	 * 现已删除 —— 两份会分叉，而 canonical 也只有一份基类实现。
	 *
	 * <p>族身份：本类恒为 {@code EntityCubic}（{@code og:1694-1698} 恒命中，
	 * {@code chance = 1.0F}、{@code amount = getAttackStrengthMultiplierForType()}），且恒不是
	 * {@code EntityFireElemental}/{@code td}（{@code og:1700} 的否定分支恒真）。
	 */
	@Override
	public void mite$onMeleeAttacked(LivingEntity attacker, boolean harmed, float damage) {
		MiteMeleeAttackGate.apply(this, attacker); // canonical :423 super.onMeleeAttacked(...)

		// canonical :424-429
		if (attacker instanceof Player player && !player.getMainHandItem().isEmpty()) {
			ItemStack held = player.getMainHandItem();

			if (MiteItemDissolve.takeDamageFromCube(player, held, this.isAcidic(), this.attackStrengthMultiplier())) {
				if (this.level() instanceof ServerLevel serverLevel) {
					MiteEntityFX.steamWithHiss(serverLevel, player); // :427 entityFX(steam_with_hiss)
				}
			}
		}
	}
}
