package com.mite.content;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * R196 自定义伤害类的端口登记（工单 09；由 C 窗裁决转入 B 窗）。
 *
 * <p>canonical {@code nb.java:6-8}：R196 **三个不同实例**，不可混同 ——
 * <ul>
 *   <li>{@code e = new nb("drown").setUnblockable()} ⇒ {@code nb.isDrowning()} = {@code this == e} ⇒ 端口 **现代
 *       {@code DamageTypes.DROWN}**（原版溺水）；</li>
 *   <li>{@code water = new nb("drown").setUnblockable()} ⇒ {@code nb.isWater()} = {@code this == water} ⇒ 端口
 *       **{@code mite:water}**（名字同为 "drown" 但**是另一个实例**）；</li>
 *   <li>{@code reverse_drown = new nb("reverse_drown").setUnblockable()} ⇒ 端口 **{@code mite:reverse_drown}**。</li>
 * </ul>
 *
 * <p><b>为何必须分开</b>：{@code nb.isWater()} 的三个 canonical 消费点（{@code td:210} 烈焰使 / {@code tl:26} 岩浆怪 /
 * {@code EntityFireElemental:34}）**都是免疫门**：`if (isWater() || isSnowball()) return false;` ⇒ 若把 `isWater()`
 * 近似成现代 {@code DROWN}，则**原版溺水**会被误判为水伤害（例如烈焰使本应对溺水免疫，却被判定「不免疫」）。
 * 故 `isWater` 必须严格 = {@code mite:water}，与 {@code isDrowning}（{@code DROWN}）**分开**。
 *
 * <p><b>登记（差异）</b>：① R196 {@code setUnblockable()}（盾不可挡）在端口无对应（端口已按 R196 剔除盾牌 ⇒ 无实义）；
 * ② {@code reverse_drown} 的死亡消息键在 R196 原包 lang **未检出** ⇒ 端口暂用 {@code message_id: "drown"}
 * （不新造译文，红线 2）。
 */
public final class MiteDamageSources {
	/** canonical {@code nb.water}（名字 "drown"，但与原版溺水是**不同**实例）。 */
	public static final ResourceKey<DamageType> WATER = key("water");
	/** canonical {@code nb.reverse_drown}。 */
	public static final ResourceKey<DamageType> REVERSE_DROWN = key("reverse_drown");
	/** canonical {@code nb.melt}（{@code nb.java:24}；物品遇水/猪人融化共用一个实例）。 */
	public static final ResourceKey<DamageType> MELT = key("melt");
	/** canonical {@code nb.java:20,140-143}: distinct absolute, not generic kill. */
	public static final ResourceKey<DamageType> ABSOLUTE = key("absolute");
	/** nb:18: poison is unblockable, but neither absolute nor magic. */
	public static final ResourceKey<DamageType> POISON = key("poison");

	/**
	 * canonical {@code nb.java:19} {@code divine_lightning = new nb("divine_lightning").setAbsolute()}：
	 * 神罚天雷（{@code jv:649-654}：每 100 tick 的 {@code Math.random() < 0.01F && isOnHitList() && isThundering && F(x,y,z)}
	 * 分支，先 {@code tryDamageArmor(nb.j, 20.0F, null)} 再 {@code attackEntityFrom(new Damage(nb.divine_lightning, 20.0F))}）。
	 * <b>必须独立成实例</b>：{@code setAbsolute()} 使常规护甲减伤不适用，与 {@code absolute} 同族但**不是同一个实例**，
	 * 死亡消息键亦不同（{@code en_us.json:956} / {@code zh_cn.json:959}）。
	 */
	public static final ResourceKey<DamageType> DIVINE_LIGHTNING = key("divine_lightning");

	/**
	 * canonical {@code nb.java:42,176-180}：{@code is_hand_damage} 标志 + {@code setUnblockable()}。
	 *
	 * <p>唯一写入点 {@code og.java:1688-1712}（受击者反手伤手）：
	 * <pre>
	 * attacker.attackEntityFrom(new Damage(nb.a(this).setHandDamage(), amount));
	 * </pre>
	 * 其中 {@code nb.a(of)} = {@code new nc("mob", attacker)}（{@code nb.java:44-46}）⇒ 端口用
	 * {@code mobAttack} 同构的「直接=加害实体」。{@code setHandDamage} 同时
	 * {@code setUnblockable()}（{@code nb.java:176-180}）⇒ 护甲不减伤，故本类型登记进
	 * {@code data/minecraft/tags/damage_type/bypasses_armor.json}（与 {@code water}/{@code reverse_drown}/
	 * {@code absolute}/{@code poison} 同组）。
	 *
	 * <p>死亡消息：{@code nc.java:70}
	 * {@code "death.attack." + (this.is_hand_damage ? "hand_damage" : this.o)} ⇒ 消息键固定为
	 * {@code death.attack.hand_damage}（语言键已存在：{@code en_us.json:957}、{@code zh_cn.json:960}），
	 * 且 {@code nc:71-74} 有 {@code .item} 变体；故 {@code message_id} 用 {@code hand_damage}。
	 */
	public static final ResourceKey<DamageType> HAND_DAMAGE = key("hand_damage");

	public static boolean isPoison(DamageSource source) {
		return source.is(POISON);
	}

	/** canonical {@code nb.java:19} 的实例入口（{@code jv:653}）。 */
	public static DamageSource divineLightning(Level level) {
		return source(level, DIVINE_LIGHTNING, null, null);
	}

	/** canonical {@code jv:653} 的伤害源判定。 */
	public static boolean isDivineLightning(DamageSource source) {
		return source.is(DIVINE_LIGHTNING);
	}

	public static DamageSource poison(Level level) {
		return source(level, POISON, null, null);
	}

	private MiteDamageSources() {
	}

	private static ResourceKey<DamageType> key(String path) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("mite", path));
	}

	/** canonical {@code nb.isWater()}：**仅** {@code nr.water}。 */
	public static boolean isWater(DamageSource source) {
		return source.is(WATER);
	}

	/** canonical {@code nb.isDrowning()}：原版溺水（现代 {@code DROWN}，此处提供同名入口以便调用点对照）。 */
	public static boolean isDrowning(DamageSource source) {
		return source.is(net.minecraft.world.damagesource.DamageTypes.DROWN);
	}

	/** canonical {@code nb.reverse_drown}。 */
	public static boolean isReverseDrown(DamageSource source) {
		return source.is(REVERSE_DROWN);
	}

	/** canonical {@code nb.melt}：物品遇水溶解 / 猪人融化共用（{@code nb.java:24}）。 */
	public static boolean isMelt(DamageSource source) {
		return source.is(MELT);
	}

	/** canonical {@code new Damage(nb.water, amount)}（无直接/加害实体，如『站在水中』的自伤）。 */
	public static DamageSource water(Level level) {
		return source(level, WATER, null, null);
	}

	/** canonical {@code new Damage(nb.water, amount)}（带直接/加害实体，如桶倒水、水球）。 */
	public static DamageSource water(Level level, Entity directEntity, Entity causingEntity) {
		return source(level, WATER, directEntity, causingEntity);
	}

	/** canonical {@code new Damage(nb.reverse_drown, amount)}。 */
	public static DamageSource reverseDrown(Level level) {
		return source(level, REVERSE_DROWN, null, null);
	}

	/** canonical {@code new Damage(nb.melt, amount)}（无直接/加害实体，如「站在水里自融」「物品被水溶解」）。 */
	public static DamageSource melt(Level level) {
		return source(level, MELT, null, null);
	}

	/** canonical nb:20 identity; used before species immunity and protection dispatch. */
	public static boolean isAbsolute(DamageSource source) {
		return source.is(ABSOLUTE);
	}

	/** canonical new Damage(nb.absolute, amount), with no responsible entity. */
	public static DamageSource absolute(Level level) {
		return source(level, ABSOLUTE, null, null);
	}

	/**
	 * canonical {@code og.java:1711} 的反手伤手伤害源：
	 * {@code attacker.attackEntityFrom(new Damage(nb.a(this).setHandDamage(), amount))}。
	 *
	 * @param level   伤害发生维度（用于查 {@code mite:hand_damage} 注册项）
	 * @param attacker 加害实体（canonical {@code nb.a(of)} 的 {@code responsible_entity}；
	 *                 端口同时作为 {@code directEntity}，与 {@code mobAttack} 同构）
	 */
	public static DamageSource handDamage(Level level, Entity attacker) {
		return source(level, HAND_DAMAGE, attacker, attacker);
	}

	/** nc:18-29 / uh:372-379: capture arrow aspects before impact side effects can extinguish it. */
	public static DamageSource arrow(AbstractArrow arrow) {
		DamageSource source = arrow.damageSources().arrow(arrow, arrow.getOwner() != null ? arrow.getOwner() : arrow);
		return new ArrowAspectSource(source, hasMagicAspect(source), hasSilverAspect(source), arrow.isOnFire());
	}

	private static final class ArrowAspectSource extends DamageSource {
		private final boolean magic;
		private final boolean silver;
		private final boolean fire;

		private ArrowAspectSource(DamageSource source, boolean magic, boolean silver, boolean fire) {
			super(source.typeHolder(), source.getDirectEntity(), source.getEntity());
			this.magic = magic;
			this.silver = silver;
			this.fire = fire;
		}
	}

	/** canonical {@code nb.java:42} 的 {@code is_hand_damage} 判定（{@code nc.java:70} 的消息分派据此切换）。 */
	public static boolean isHandDamage(DamageSource source) {
		return source.is(HAND_DAMAGE);
	}
	/** nb:14/65/69 plus nc:13-41: enchanted launcher/held item gives magic, regardless of enchantment kind. */
	public static boolean hasMagicAspect(DamageSource source) {
		if (source instanceof ArrowAspectSource aspect) {
			return aspect.magic;
		}
		if (source.is(DamageTypes.MAGIC)
				|| source.is(DamageTypes.INDIRECT_MAGIC)
				|| source.is(DamageTypes.THORNS)
				|| (source.is(DamageTypeTags.WITCH_RESISTANT_TO) && !source.is(DamageTypes.DRAGON_BREATH))) {
			return true;
		}
		ItemStack item = source.getDirectEntity() instanceof AbstractArrow arrow
				? (arrow.getOwner() instanceof LivingEntity owner ? owner.getMainHandItem() : ItemStack.EMPTY)
				: responsibleHeldItem(source);
		return item != null && item.isEnchanted(); // ye:881-883: enchantment presence, not damage bonus.
	}

	/** nc:18-22/31-37: silver comes from the arrowhead, otherwise the responsible living entity's held item. */
	public static boolean hasSilverAspect(DamageSource source) {
		if (source instanceof ArrowAspectSource aspect) {
			return aspect.silver;
		}
		if (source.getDirectEntity() instanceof AbstractArrow arrow) {
			return MiteArrows.isSilver(arrow.getPickupItemStackOrigin());
		}
		ItemStack weapon = responsibleHeldItem(source);
		if (weapon == null || weapon.isEmpty()) {
			return false;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(weapon.getItem());
		return id != null && "mite".equals(id.getNamespace()) && id.getPath().startsWith("silver_");
	}

	/** nc:13-18/31: throwables/fireballs must not inherit the shooter's current melee item aspects. */
	private static ItemStack responsibleHeldItem(DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct instanceof ThrowableProjectile || direct instanceof AbstractHurtingProjectile) {
			return ItemStack.EMPTY;
		}
		return source.getEntity() instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
	}

	/** canonical {@code nb.hasFireAspect()}：火 aspect 与 {@code IS_FIRE} 标签各自为凭。 */
	public static boolean hasFireAspect(DamageSource source) {
		return source.is(DamageTypeTags.IS_FIRE)
				|| source instanceof MiteDamageImmunity.AspectSource aspect && aspect.fireAspect
				|| (source instanceof ArrowAspectSource arrowAspect ? arrowAspect.fire
						: source.getDirectEntity() instanceof AbstractArrow arrow && arrow.isOnFire());
	}

	/** canonical {@code nb.java:4} 的 {@code setLavaDamage()}：岩浆是独立身份，不算火 aspect。 */
	public static boolean isLavaDamage(DamageSource source) {
		return source.is(DamageTypes.LAVA);
	}

	private static DamageSource source(Level level, ResourceKey<DamageType> key, Entity directEntity, Entity causingEntity) {
		Holder<DamageType> holder = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
		return new DamageSource(holder, directEntity, causingEntity);
	}
}
