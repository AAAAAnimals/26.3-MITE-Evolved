package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 生物伤害免疫（{@code of.isImmuneTo(nb)}）。
 *
 * <ul>
 *   <li>{@code EntityShadow.isImmuneTo:27-29}、{@code EntityNightwing.isImmuneTo:15-17}：
 *       {@code !hasSilverAspect() && !hasMagicAspect() && !isSunlight()}；</li>
 *   <li>{@code EntityWight.isImmuneTo:25-27}：
 *       {@code !hasFireAspect() && !isLavaDamage() && !hasSilverAspect() && !hasMagicAspect()}；</li>
 *   <li>{@code tr.isImmuneTo:356-358}（骷髅族）：对「骷髅射出的箭」免疫；</li>
 *   <li>{@code td.isImmuneTo:209-229}（烈焰使）与 {@code tl.isImmuneTo:25-32}（岩浆怪）MITE 免疫表；</li>
 *   <li>{@code EntityFireElemental.isImmuneTo:33-53}、{@code EntityOoze:49-51}、{@code EntityPudding:37-39}、
 *       {@code EntityEarthElemental:146-163}（含 {@code isNormalClay} 分支）。</li>
 * </ul>
 *
 * <p>火/熔岩「不燃且不受伤害」（{@code isHarmedByFire/Lava = false}）由实体注册 {@code .fireImmune()} 承载：
 * Shadow/EarthElemental/ClayGolem/InfernalCreeper/Hellhound/DemonSpider/Netherspawn/FireElemental/Nightwing。
 *
 * <p>来源 aspect 统一委托 {@link MiteDamageSources}：nc:18-29 的银箭头/燃烧箭/附魔 launcher，
 * nc:31-41 的责任实体银持物/任意附魔持物；阳光使用独立 sunlight 身份，熔岩使用 {@code LAVA}。
 * 现代魔法类型/标签的既有映射仍由来源桥接保留。
 */
public final class MiteDamageImmunity {
	private MiteDamageImmunity() {
	}

	/** nn:1694: absolute/ignoreSpecific skip only the species-specific dispatch. */
	public static boolean bypassesSpecificImmunities(DamageSource source) {
		return MiteDamageSources.isAbsolute(source)
				|| source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.IN_WALL)
				|| source.is(DamageTypes.GENERIC_KILL)
				|| source instanceof AspectSource aspect && aspect.ignoreSpecific;
	}

	/** uf:1222: mark this attack instance, without globally changing its damage type tags. */
	public static DamageSource withFireAspect(DamageSource source) {
		return new AspectSource(source, true, source instanceof AspectSource aspect && aspect.ignoreSpecific);
	}

	/** canonical {@code Damage.ignoreSpecificImmunities()}（{@code nb:140-143} / {@code nn:1694}）：本伤害实例已标记跳过物种免疫。 */
	public static boolean ignoresSpecificImmunities(DamageSource source) {
		return source instanceof AspectSource aspect && aspect.ignoreSpecific;
	}

	/** canonical {@code tj:23-24}（Ghast 被玩家反弹火球击中）：标记本实例跳过物种免疫。 */
	public static DamageSource ignoringSpecificImmunities(DamageSource source) {
		return new AspectSource(source, source instanceof AspectSource aspect && aspect.fireAspect, true);
	}

	static final class AspectSource extends DamageSource {
		private final DamageSource delegate;
		final boolean fireAspect;
		private final boolean ignoreSpecific;

		private AspectSource(DamageSource source, boolean fireAspect, boolean ignoreSpecific) {
			super(source.typeHolder(), source.getDirectEntity(), source.getEntity());
			this.delegate = source;
			this.fireAspect = fireAspect;
			this.ignoreSpecific = ignoreSpecific;
		}

		@Override public net.minecraft.world.phys.Vec3 getSourcePosition() { return delegate.getSourcePosition(); }
		@Override public net.minecraft.world.phys.Vec3 sourcePositionRaw() { return delegate.sourcePositionRaw(); }
		@Override public ItemStack getWeaponItem() { return delegate.getWeaponItem(); }
	}

	public static boolean isImmune(LivingEntity entity, DamageSource source) {
		if (bypassesSpecificImmunities(source)) return false;
		// R196 tr.isImmuneTo:356-358：`isArrowDamage() && getResponsibleEntity() instanceof tr` → 免疫
		// （骷髅族对骷髅射出的箭免疫；EntityLongdead/EntityBoneLord 继承 tr）。
		if (entity instanceof net.minecraft.world.entity.monster.skeleton.Skeleton
				&& source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow
				&& arrow.getOwner() instanceof net.minecraft.world.entity.monster.skeleton.Skeleton) {
			return true;
		}

		// R196 td.isImmuneTo:209-229（烈焰使）：水/雪球 → 不免疫；否则除「魔法」外免疫；
		// 魔法伤害仅当「箭带 flame（aau.x）」或「武器带 fire aspect（aau.p）」时才免疫。
		if (entity instanceof net.minecraft.world.entity.monster.Blaze) {
			// O-178 D7-1: 水伤在现代由 DROWN 送达（LivingEntity.java:3162-3163），必须一并认作 canonical 的 nb.water。
			if (waterIncludingModernCarrier(source) || snowball(source)) {
				return false;
			}

			if (magic(source)) {
				if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow) {
					if (!(arrow.getOwner() instanceof LivingEntity owner
							&& hasEnchantment(entity, owner.getMainHandItem(), "minecraft:flame"))) {
						return false;
					}
				} else {
					ItemStack weapon = source.getWeaponItem();

					if (weapon == null || weapon.isEmpty()
							|| !hasEnchantment(entity, weapon, "minecraft:fire_aspect")) {
						return false;
					}
				}
			}

			return true;
		}

		// R196 tl.isImmuneTo:25-32（岩浆怪）：水/雪球 → 不免疫；否则「有效工具（对石生效）」或「爆炸」可伤，其余免疫
		// （`nb.c()` = 爆炸，见 `nb:72-74/88-95`：唯一置 `w` 者为爆炸工厂 `nb.a(abr)`）。
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube) {
			if (water(source) || snowball(source)) {
				return false;
			}

			return !effectiveTool(source, entity) && !explosion(source);
		}

		if (entity instanceof MiteShadow || entity instanceof MiteNightwing) {
			return !silver(source) && !magic(source) && !sunlight(source);
		}

		if (entity instanceof MiteWight) {
			return !fire(source) && !lava(source) && !silver(source) && !magic(source);
		}

		// R196 `sd:227-235`（VillagerGolem = 现代 `minecraft:iron_golem`）：`canCatchFire()=false`、`isHarmedByFire()=false`；
		// `isHarmedByLava()` **未覆写** ⇒ 基类 `nn:1341-1348`「无 model item ⇒ false」（铁傀儡不持装备模型）
		// ⇒ **火与熔岩伤害均不生效**（消费点 `nn:1655-1657` 的两个取消分支），其余伤害照常。
		// SF-0024（2026-10-25 修）：火元素 `EntityFireElemental extends sd`（现代 `MiteFireElemental extends IronGolem`）
		// 必须先落到下面的专表；本分支若吞掉它，「非火/熔岩 ⇒ false（不免疫）」会让普通近战直接生效。
		if (entity instanceof net.minecraft.world.entity.animal.golem.IronGolem
				&& !(entity instanceof MiteFireElemental) && !(entity instanceof MiteEarthElemental)) {
			return fire(source) || lava(source) || baseChemicalImmunity(entity, source);
		}

		// R196 EntityFireElemental.isImmuneTo:33-53：除「水伤害」与「雪球」外全部免疫；
		// 但**魔法**伤害在箭无 {@code aau.x}（flame）/武器无 {@code aau.p}（fire aspect）时仍可生效。
		if (entity instanceof MiteFireElemental) {
			if (water(source) || snowball(source)) {
				return false;
			}

			if (magic(source)) {
				if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow) {
					if (!(arrow.getOwner() instanceof LivingEntity owner
							&& hasEnchantment(entity, owner.getMainHandItem(), "minecraft:flame"))) {
						return false;
					}
				} else {
					ItemStack weapon = source.getWeaponItem();

					if (weapon == null || weapon.isEmpty()
							|| !hasEnchantment(entity, weapon, "minecraft:fire_aspect")) {
						return false;
					}
				}
			}

			return true;
		}

		// R196 EntityPudding.isImmuneTo:37-39：除「火」「熔岩」「魔法」「雪球」外全部免疫。
		if (entity instanceof MitePudding) {
			return !fire(source) && !lava(source) && !magic(source) && !snowball(source);
		}

		// R196 EntityEarthElemental.isImmuneTo:146-163：`isNormalClay()`（仅 EntityClayGolem 未硬化时成立）→ 基类；
		// 否则除 fall / 村民傀儡（sd）近战 / 有效工具 / 爆炸 外免疫。
		if (entity instanceof MiteEarthElemental elemental) {
			if (elemental.isNormalClay()) {
				return baseChemicalImmunity(entity, source); // isNormalClay() → super.isImmuneTo
			}

			return !fall(source) && !villagerGolemMelee(source) && !effectiveTool(source, elemental) && !explosion(source);
		}

		// R196 EntityOoze.isImmuneTo:49-51：除「熔岩」「魔法」「雪球」外全部免疫。
		// 端口 `MiteOoze` ↔ R196 `EntityOoze`（R196 史莱姆族为 Jelly/Blob/Ooze/Pudding，均已按 R196 定名）。
		if (entity instanceof MiteOoze) {
			return !lava(source) && !magic(source) && !snowball(source);
		}

		return baseChemicalImmunity(entity, source);
	}

	/** nn:1646-1652: reached only after subclass overrides have delegated to the base implementation. */
	private static boolean baseChemicalImmunity(LivingEntity entity, DamageSource source) {
		if (source.getDirectEntity() instanceof MiteThrownGelatinousSphere sphere) {
			// nb.pepsin/acid carry neither a direct entity nor responsible-item aspects.
			return isImmune(entity, new ChemicalSource(entity.damageSources().generic(),
					MiteGelatinousSpheres.hasPepsin(MiteGelatinousSpheres.subtypeOf(sphere.getItem().getItem()))));
		}
		if (source instanceof ChemicalSource chemical) {
			return chemical.pepsin && !isHarmedByPepsin(entity);
		}
		return false;
	}

	private static final class ChemicalSource extends DamageSource {
		private final boolean pepsin;

		private ChemicalSource(DamageSource carrier, boolean pepsin) {
			super(carrier.typeHolder());
			this.pepsin = pepsin;
		}
	}

	/** nn:1350-1355; of:593/2541-2543; tw:403-404; EntityCubic:524-531. */
	private static boolean isHarmedByPepsin(LivingEntity entity) {
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.Slime
				|| entity instanceof net.minecraft.world.entity.animal.golem.IronGolem
				|| entity instanceof net.minecraft.world.entity.animal.golem.SnowGolem
				|| entity instanceof net.minecraft.world.entity.monster.Enderman
				|| entity instanceof MiteHellhound) return false;
		// tw's final override remains true even though zombies are undead; Ghoul is biologically alive.
		if (entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE
				|| entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE_VILLAGER
				|| entity.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIFIED_PIGLIN
				|| entity instanceof MiteRevenant) return true;
		return !MiteEntityIdentity.isR196Undead(entity);
	}

	/** R196 {@code nb.h}（fall）。 */
	private static boolean fall(DamageSource source) {
		return source.is(DamageTypes.FALL);
	}

	/** R196 {@code damage_source.isMelee() && getResponsibleEntity() instanceof sd}（sd = VillagerGolem）。 */
	private static boolean villagerGolemMelee(DamageSource source) {
		return source.getDirectEntity() instanceof net.minecraft.world.entity.animal.golem.IronGolem;
	}

	/**
	 * R196 {@code item_stack.b() instanceof xj && getItemAsTool().isEffectiveAgainstBlock(<该实体方块>, 0)}。
	 * 土元素/黏土傀儡按**自身方块类型**（`EntityEarthElemental.getBlock()`：石/黑曜石/地狱岩/末地石）判定；
	 * 岩浆怪恒用石（`tl:28 aqz.y`）。
	 */
	private static boolean effectiveTool(DamageSource source, LivingEntity entity) {
		ItemStack weapon = source.getWeaponItem();

		if (weapon == null || weapon.isEmpty()) {
			return false;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(weapon);

		if (tool == null) {
			return false;
		}

		net.minecraft.world.level.block.Block target = entity instanceof MiteEarthElemental elemental
				? elemental.getBlock()
				: net.minecraft.world.level.block.Blocks.STONE;
		return MiteToolStats.isEffective(tool, target.defaultBlockState());
	}

	/** R196 {@code nb.c()} = isExplosion。 */
	private static boolean explosion(DamageSource source) {
		return source.is(DamageTypeTags.IS_EXPLOSION);
	}

	/** R196 {@code nb.isWater()}：**严格** = {@code nr.water}（**不等于**原版溺水 {@code DROWN}；见 {@link MiteDamageSources}）。 */
	private static boolean water(DamageSource source) {
		return MiteDamageSources.isWater(source);
	}

	/**
	 * canonical {@code td.isImmuneTo:209-228} / {@code tl.isImmuneTo:25-32} 的「水 ⇒ 不免疫」门。
	 * <b>O-178 D7-1</b>：R196 的 {@code nb.water}（水中每 tick 1.0，{@code td.c:50-52}）在 26.3 由
	 * {@code LivingEntity.isSensitiveToWater()} 路径以 {@code damageSources().drown()} 送达
	 * （{@code mc-26.3 LivingEntity.java:3162-3163}，{@code isInWaterOrRain()} ⇒ 1.0F/tick）⇒ **该族必须把
	 * DROWN 也认作水**；否则免疫表（{@code MiteDamageSources.isWater} 严格取 {@code mite:water}）会把这条水伤吃掉
	 * ⇒ 烈焰使在水里不掉血（canonical 应每 tick 1.0）。{@code mite:water} 仍是 MITE 自有的水元素类型，二者互补。
	 * <p><b>登记</b>：现代 {@code MagmaCube} **未覆写** {@code isSensitiveToWater}
	 * （26.3 覆写者仅 SnowGolem/Blaze/Enderman/Strider）⇒ {@code tl:26} 的水门在该族**无送达路径**，
	 * 需另单为岩浆怪补「水中 tick 伤害」。
	 */
	private static boolean waterIncludingModernCarrier(DamageSource source) {
		return water(source) || source.is(DamageTypes.DROWN);
	}

	/** R196 {@code nb.getImmediateEntity() instanceof up}（雪球）。 */
	private static boolean snowball(DamageSource source) {
		return source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
	}

	/** nc:18-22/31-37: arrowhead silver does not require a launcher or living shooter. */
	private static boolean silver(DamageSource source) {
		return MiteDamageSources.hasSilverAspect(source);
	}

	/** R196 {@code nb.hasMagicAspect()}。 */
	private static boolean magic(DamageSource source) {
		return com.mite.content.MiteDamageSources.hasMagicAspect(source);
	}

	/** R196 {@code nb.isSunlight()}：仅独立 sunlight 身份，火焰仍走原免疫门。 */
	private static boolean sunlight(DamageSource source) {
		return source.is(MiteShadowSunlight.SUNLIGHT);
	}

	/** R196 ye:571-583 hasEnchantment(id,true): exactly one entry with this id, irrespective of level. */
	private static boolean hasEnchantment(LivingEntity entity, ItemStack stack, String id) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		var registry = entity.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		var holder = registry.get(Identifier.parse(id));
		return holder.isPresent() && stack.getEnchantments().size() == 1
				&& stack.getEnchantments().keySet().contains(holder.get());
	}

	/** R196 {@code nb.hasFireAspect()}。 */
	private static boolean fire(DamageSource source) {
		return com.mite.content.MiteDamageSources.hasFireAspect(source);
	}

	/** R196 {@code nb.isLavaDamage()}。 */
	private static boolean lava(DamageSource source) {
		return com.mite.content.MiteDamageSources.isLavaDamage(source);
	}

	/**
	 * R196 {@code sj:63-79}（末影水晶，{@code sj extends nn}）：
	 * {@code super.isImmuneTo(...) || !(isMelee() && 手持工具 instanceof xj && tool.isEffectiveAgainstBlock(aqz.blockMithril, 0))}
	 * ⇒ **除「近战 + 手持对秘银块(id206)有效的工具」外一律免疫**。
	 *
	 * <p>现代等价：{@code EndCrystal} 非 {@code LivingEntity} ⇒ 由
	 * {@code R196EnderCrystalImmunityMixin} 注入 {@code EndCrystal.hurtServer/hurtClient}。
	 */
	public static boolean isEnderCrystalImmune(DamageSource source) {
		if (bypassesSpecificImmunities(source)) return false;
		if (!(source.getDirectEntity() instanceof LivingEntity)) {
			return true; // 非近战（箭/爆炸/魔法/环境…）⇒ 免疫
		}

		ItemStack weapon = source.getWeaponItem();

		if (weapon == null || weapon.isEmpty()) {
			return true;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(weapon);

		if (tool == null) {
			return true;
		}

		// canonical aqz:224 `blockMithril`（id 206）⇒ 端口 `mite:mithril_block`。
		net.minecraft.world.level.block.Block mithril = MiteBlocks.METAL_BLOCKS.get("mithril_block");
		return mithril == null || !MiteToolStats.isEffective(tool, mithril.defaultBlockState());
	}
}
