package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * MITE 护甲保护值。出处：{@code wh.java:41-119}（{@code getMaterialProtection} / {@code getMultipliedProtection} /
 * {@code getDamageFactor} / {@code getProtectionAfterDamageFactor}）与 {@code abg.java:91-127}
 * （{@code getTotalProtectionOfEnchantments}）。
 *
 * <p>单件“减伤后保护”{@code protectionAfterDamageFactor} = 部件数 × 材质保护 / 24 ×(1 + protection(全部)等级分数×0.5)
 * ×{@code getDamageFactor}。材质保护：皮革 2、锈铁 6、铜/银 7、金 6、铁/古金属 8、秘银 9、艾德曼 10；锁链在此基础 -2。
 * 部件数：头 5、胸 8、腿 7、靴 4。
 *
 * <p>{@code getDamageFactor}（{@code wh.java:207-222}）：主人非玩家 → 0.5；玩家且耐久仅剩 1 → 0.0；
 * 否则 {@code 2 - 当前损耗/最大耐久×2}，上限 1.0（即损耗 &lt;50% 时为 1.0）。
 *
 * <p>四种专项防护附魔（{@code abg} id 1-4，均 4 级）按 {@code abg.getTotalProtectionOfEnchantments:91-127}：
 * 火(e)/爆炸(g)/弹射(h) → 累加 {@code protectionAfterDamageFactor × 等级分数}；摔落(f) → 直接
 * {@code 15.0F × 等级分数 × getDamageFactor} 并短路返回。
 */
public final class MiteArmorProtection {
	private MiteArmorProtection() {
	}

	private static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	/** R196 {@code abg} 的 4 种专项防护（{@code aau.e/f/g/h}，按 {@code getTotalProtectionOfEnchantments:92} 的数组顺序）。 */
	public enum ProtectionType {
		FIRE("mite:fire_protection"),
		FALL("mite:fall_protection"),
		EXPLOSION("mite:explosion_protection"),
		PROJECTILE("mite:projectile_protection");

		private final String enchantment;

		ProtectionType(String enchantment) {
			this.enchantment = enchantment;
		}
	}

	private static final ProtectionType[] SPECIFIC = {
			ProtectionType.FIRE, ProtectionType.FALL, ProtectionType.EXPLOSION, ProtectionType.PROJECTILE
	};

	/** 全部伤害防护附魔（{@code aau.d}）对应的物品 id。 */
	private static final String PROTECTION_ALL = "mite:protection";

	/**
	 * R196 {@code of.getTotalArmorProtection:1142-1144} + {@code wh.getTotalArmorProtection:295-319}
	 * 的“基础护甲”部分（不含专项防护附魔）：仅当伤害未绕过普通护甲时累加
	 * {@code getProtectionAfterDamageFactor}（其中已含 protection(全部) 附魔加成）。
	 */
	public static float totalProtection(LivingEntity entity) {
		float total = 0.0F;
		if (entity instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) {
			// rs.getWornItems -> wh:306-309: horse armor uses its full fixed protection,
			// without the humanoid nonplayer durability factor or four humanoid slots.
			return bardingProtection(entity.getItemBySlot(EquipmentSlot.BODY));
		}

		for (EquipmentSlot slot : SLOTS) {
			total += protectionAfterDamageFactor(entity.getItemBySlot(slot), entity);
		}

		return total;
	}

	public static float bardingProtection(ItemStack stack) {
		if (stack.isEmpty()) return 0.0F;
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		return switch (path) {
			case "copper_horse_armor", "silver_horse_armor" -> 4.0F;
			case "golden_horse_armor" -> 3.0F;
			case "iron_horse_armor", "ancient_metal_horse_armor" -> 5.0F;
			case "mithril_horse_armor" -> 6.0F;
			case "adamantium_horse_armor" -> 7.0F;
			default -> 0.0F;
		};
	}

	/**
	 * R196 {@code wh}（{@code ItemArmor}）身份判定：物品名解析出部件数（头 5/胸 8/腿 7/靴 4，链甲先剥 {@code _chain}）。
	 *
	 * <p>用于 {@code ye:719 → wh.addInformation:238-244} 的**显示门**——canonical 只要该物品属于 {@code wh} 且
	 * {@code extended_info}（Shift）就输出 {@code item.tooltip.protectionBonus}（**含 0 值**），并非按保护值 &gt; 0 判断。
	 */
	public static boolean isR196Armor(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		return id != null && componentsFor(id.getPath()) > 0;
	}

	/** R196 {@code wh.getProtectionAfterDamageFactor:224-226}。 */
	public static float protectionAfterDamageFactor(ItemStack stack, LivingEntity owner) {
		return multipliedProtection(stack) * damageFactor(stack, owner);
	}

	/** R196 {@code wh.getMultipliedProtection:74-82}（含 {@code aau.d} protection(全部) 附魔加成）。 */
	public static float multipliedProtection(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0.0F;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return 0.0F;
		}

		String path = id.getPath();
		int components = componentsFor(path);

		if (components <= 0) {
			return 0.0F;
		}

		float material = materialProtection(id.getNamespace(), path);

		if (material <= 0.0F) {
			return 0.0F;
		}

		float base = components * material / 24.0F;
		int protectionLevel = enchantLevel(stack, PROTECTION_ALL);

		// wh.java:74-76：原运算顺序 base += base × 等级分数 × 0.5F（等级分数 = 等级/4，abg.getNumLevels()==4）。
		if (protectionLevel > 0) {
			base += base * (protectionLevel / 4.0F) * 0.5F;
		}

		return base;
	}

	/** R196 {@code wh.getDamageFactor:207-222}。 */

	/**
	 * R196 {@code wh.getMultipliedProtection:65-79} 的**不含附魔**分支：{@code components * material / 24}，
	 * 跳过 {@code aau.d}（protection 全部）加成。
	 */
	public static float multipliedProtectionBase(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0.0F;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return 0.0F;
		}

		int components = componentsFor(id.getPath());
		float material = materialProtection(id.getNamespace(), id.getPath());

		if (components <= 0 || material <= 0.0F) {
			return 0.0F;
		}

		return components * material / 24.0F;
	}

	/**
	 * R196 {@code of.java:1142-1144 getProtectionFromArmor(source,false)}：
	 * {@code wh.getTotalArmorProtection(worn, source, include_enchantments=false, owner)}
	 * —— 只算护甲本体（含耐久折扣），**不含** protection 附魔加成；用于
	 * {@code Damage.java:213} 的护甲耐久口径。
	 */
	public static float totalProtectionWithoutEnchants(LivingEntity entity) {
		float total = 0.0F;

		for (EquipmentSlot slot : SLOTS) {
			ItemStack stack = entity.getItemBySlot(slot);
			total += multipliedProtectionBase(stack) * damageFactor(stack, entity);
		}

		return total;
	}
	public static float damageFactor(ItemStack stack, LivingEntity owner) {
		// wh.java:207-210：主人存在且非玩家 → 0.5。
		if (owner != null && !(owner instanceof Player)) {
			return 0.5F;
		}

		int max = stack.getMaxDamage();
		int damage = stack.getDamageValue();

		// wh.java:212-214：玩家且 max>1 且耐久仅剩 1（k >= l-1）→ 0.0。
		if (owner instanceof Player && max > 1 && damage >= max - 1) {
			return 0.0F;
		}

		// wh.java:216-219：armor_damage_factor = 2 - 损耗/最大耐久 × 2，上限 1.0（owner 为 null 亦按此计算）。
		// 边界差异（未建模）：R196 护甲必有 maxDamage；现代无 MAX_DAMAGE 组件时 max<=0 为现代特有，按 1.0 处理不猜原值。
		if (max <= 0) {
			return 1.0F;
		}

		float factor = 2.0F - (float) damage / (float) max * 2.0F;
		return Math.min(factor, 1.0F);
	}

	/**
	 * R196 {@code abg.getTotalProtectionOfEnchantments:94-126}（{@code aau.e/f/g/h}）。
	 *
	 * <p>前置：调用方须已排除 {@code nb.e()}（unblockable/absolute → 0 保护）与 {@code isAbsolute()} 分支。
	 * 专项防护对绕过普通护甲的伤害（摔落/魔法/普通/火/岩浆等）**仍然生效**，与 R196
	 * {@code wh.getTotalArmorProtection:295-319} 一致。
	 */
	public static float enchantmentProtection(LivingEntity entity, DamageSource source) {
		float total = 0.0F;

		for (ProtectionType type : SPECIFIC) {
			if (!canReduceDamage(type, source)) {
				continue;
			}

			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = entity.getItemBySlot(slot);

				if (stack.isEmpty()) {
					continue;
				}

				float fraction = levelFraction(stack, type);

				if (fraction <= 0.0F) {
					continue;
				}

				// abg.java:116-120：非护甲的附魔物品记错误、跳过（不影响其余）。
				if (multipliedProtection(stack) <= 0.0F) {
					continue;
				}

				// abg.java:112-114：摔落防护直接 15 × 等级分数 × getDamageFactor 并短路整函数。
				if (type == ProtectionType.FALL) {
					return 15.0F * fraction * damageFactor(stack, entity);
				}

				total += protectionAfterDamageFactor(stack, entity) * fraction;
			}
		}

		return total;
	}

	/** R196 {@code abg.canReduceDamage:33-65} 的伤害源判定（现代伤害类型映射，含近似）。 */
	private static boolean canReduceDamage(ProtectionType type, DamageSource source) {
		return switch (type) {
			case FIRE -> isFireDamage(source);
			case FALL -> source.is(DamageTypes.FALL);
			case EXPLOSION -> source.is(DamageTypes.EXPLOSION) || source.is(DamageTypes.PLAYER_EXPLOSION);
			case PROJECTILE -> source.is(DamageTypeTags.IS_PROJECTILE);
		};
	}

	/**
	 * R196 {@code nb.m()}/{@code l()} 设定伤害（{@code inFire}/{@code onFire}/{@code fireball}/无主火球）。
	 * 现代映射：{@code in_fire}/{@code on_fire}/{@code fireball}/{@code unattributed_fireball}；
	 * **不含** lava（R196 lava 为 {@code nb.c}，非 {@code l()}）、campfire/hot_floor（1.6.4 无）。
	 */
	public static boolean isFireDamage(DamageSource source) {
		return source.is(DamageTypes.IN_FIRE)
				|| source.is(DamageTypes.ON_FIRE)
				|| source.is(DamageTypes.FIREBALL)
				|| source.is(DamageTypes.UNATTRIBUTED_FIREBALL);
	}

	/**
	 * R196 {@code nb.bypassesMundaneArmor()}（普通护甲不生效）：现代 {@code BYPASSES_ARMOR} 集，
	 * 外加 R196 视为绕甲的火焰（{@code l()}）与岩浆（{@code nb.c}）。火系/岩浆近似含 campfire/hot_floor。
	 */
	public static boolean bypassesMundaneArmor(DamageSource source) {
		return isAbsoluteOrUnblockable(source)
				|| source.is(DamageTypeTags.BYPASSES_ARMOR)
				|| isFireDamage(source)
				|| source.is(DamageTypes.LAVA)
				|| source.is(DamageTypes.CAMPFIRE)
				|| source.is(DamageTypes.HOT_FLOOR);
	}

	/**
	 * nb:105/140-143: only absolute bypasses natural, armor and potion protection together.
	 *
	 * <p>{@code LIGHTNING_BOLT}：R196 的天雷伤害用 {@code nb.divine_lightning}
	 * （{@code nb.java:19} {@code new nb("divine_lightning").setAbsolute()}），唯一发射点
	 * {@code jv.java:653} {@code attackEntityFrom(new Damage(nb.divine_lightning, 20.0F))}，
	 * 所以现代 {@code minecraft:lightning_bolt} 必须按 absolute 处理；它既不在
	 * {@code bypasses_armor} 标签里、也不在 unblockable 集合里，缺这一行时普通护甲与附魔保护
	 * 都会替玩家挡雷。{@code OUTSIDE_BORDER} 属平台新增（1.6.4 无世界边界），沿用 absolute 近似。
	 */
	public static boolean isAbsolute(DamageSource source) {
		return MiteDamageSources.isAbsolute(source)
				|| source.is(DamageTypes.IN_WALL)
				|| source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| source.is(DamageTypes.GENERIC_KILL)
				|| source.is(DamageTypes.OUTSIDE_BORDER)
				|| source.is(DamageTypes.LIGHTNING_BOLT);
	}

	/**
	 * nb.e()：wh:297-299 把护甲与附魔保护一起归零；药水保护另算。
	 *
	 * <p>{@code setHandDamage()} 是 unblockable 的来源之一：canonical nb:176-180 先把
	 * {@code is_hand_damage} 置真，再调 {@code setUnblockable()}，所以反手伤手（og:1709）与
	 * 一切徒手伤害都不吃护甲与附魔保护。端口把这类伤害承载成 {@code mite:hand_damage}
	 * （MiteDamageSources:72/157-163，由 R196SpawnBonusMixin 调用），该类型此前只进了
	 * {@code bypasses_armor} 标签（普通护甲不生效），没有进本方法 ⇒ 附魔保护仍会生效，与
	 * canonical 的 e() 归零不相等；这里补上以对齐 nb:176-180。
	 */
	public static boolean isAbsoluteOrUnblockable(DamageSource source) {
		return isAbsolute(source)
				|| source.is(DamageTypes.DROWN)
				|| source.is(DamageTypes.STARVE)
				|| MiteDamageSources.isPoison(source)
				|| MiteDamageSources.isHandDamage(source)
				|| MiteDamageSources.isWater(source)
				|| MiteDamageSources.isReverseDrown(source);
	}

	/** R196 {@code ls.tryFitToNearestInteger:225-233}（容差内取最近整数）。 */
	public static float tryFitToNearestInteger(float value, float tolerance) {
		float floor = value < 0.0F ? (int) value - 1 : (int) value;
		float fraction = value - floor;

		if (fraction < 0.5F) {
			return value - floor <= tolerance ? floor : value;
		}

		return floor + 1.0F - value <= tolerance ? floor + 1.0F : value;
	}

	/** R196 {@code aaw.getEnchantmentLevelFraction:41-47}：等级/4（{@code abg} 为 4 级）。 */
	private static float levelFraction(ItemStack stack, ProtectionType type) {
		return enchantLevel(stack, type.enchantment) / 4.0F;
	}

	/**
	 * R196 {@code aaw.a(enchantment_id, entity.ae())}（{@code aaw.java:132-149}）：遍历护甲取该附魔的
	 * **最大值**（{@code if (var7 > var2) var2 = var7}），**非求和**；无法则 0。（不自行钳制 4，由附魔上限决定。）
	 */
	public static int wornLevel(LivingEntity entity, ProtectionType type) {
		int max = 0;

		for (EquipmentSlot slot : SLOTS) {
			int level = enchantLevel(entity.getItemBySlot(slot), type.enchantment);

			if (level > max) {
				max = level;
			}
		}

		return max;
	}

	/** abg:146-153: reduce one already-converted ignition duration. */
	public static int reduceFireDuration(LivingEntity entity, int ticks) {
		if (ticks <= 0) {
			return ticks;
		}
		int level = wornLevel(entity, ProtectionType.FIRE);
		return level > 0 ? ticks - lsD((float) ticks * level * 0.15F) : ticks;
	}

	/** R196 {@code ls.d(float)}（{@code ls.java:22-25}）：向下取整（返回值类型 int，注意极值与 Math.floor(double) 不完全等价）。 */
	public static int lsD(float value) {
		int truncated = (int) value;
		return value < truncated ? truncated - 1 : truncated;
	}

	/** R196 {@code ls.c(double)}（{@code ls.java:31-34}）：向下取整，返回 int。 */
	public static int lsC(double value) {
		int truncated = (int) value;
		return value < truncated ? truncated - 1 : truncated;
	}

	/** 读取物品上指定附魔（现代数据附魔以命名空间 id 存储于 ENCHANTMENTS 组件）的等级。 */
	private static int enchantLevel(ItemStack stack, String id) {
		return MiteEnchantments.itemLevel(stack, id);
	}

	private static int componentsFor(String path) {
		// 链甲身份以 `_chain` 结尾（canonical yc:303 等 is_chain_mail）；解析部件数前先剥离。
		String p = path.endsWith("_chain") ? path.substring(0, path.length() - "_chain".length()) : path;

		if (p.endsWith("_helmet") || p.endsWith("_cap")) {
			return 5;
		}

		if (p.endsWith("_chestplate") || p.endsWith("_tunic")) {
			return 8;
		}

		if (p.endsWith("_leggings") || p.endsWith("_pants")) {
			return 7;
		}

		if (p.endsWith("_boots")) {
			return 4;
		}

		return 0;
	}

	/** canonical {@code wh:65-67}：链甲（is_chain_mail）有效材质防护 = 基础 − 2。 */
	private static float materialProtection(String namespace, String path) {
		float base = materialProtectionBase(namespace, path);
		if (base > 0.0F && path.endsWith("_chain")) {
			base -= 2.0F;
		}
		return base;
	}

	private static float materialProtectionBase(String namespace, String path) {
		if ("mite".equals(namespace)) {

			// wh.java:41-70 rusted_iron is its own material branch (effective 6); it does not match iron_.
			if (path.startsWith("rusted_iron_")) {
				return 6.0F;
			}
			if (path.startsWith("copper_") || path.startsWith("silver_")) {
				return 7.0F;
			}

			if (path.startsWith("gold_")) {
				return 6.0F;
			}

			if (path.startsWith("iron_") || path.startsWith("ancient_metal_")) {
				return 8.0F;
			}

			if (path.startsWith("mithril_")) {
				return 9.0F;
			}

			if (path.startsWith("adamantium_")) {
				return 10.0F;
			}

			return 0.0F;
		}

		if ("minecraft".equals(namespace)) {
			if (path.startsWith("leather_")) {
				return 2.0F;
			}

			if (path.startsWith("chainmail_")) {
				return 6.0F; // 铁 8 − 锁链 2
			}

			if (path.startsWith("iron_")) {
				return 8.0F;
			}

			if (path.startsWith("golden_")) {
				return 6.0F;
			}

			return 0.0F;
		}

		return 0.0F;
	}
}
