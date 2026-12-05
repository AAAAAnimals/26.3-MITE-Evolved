package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * 用现代 {@code PotionContents.custom_effects} 忠实表达 R196 药水 subtype：不套用现代预定义药水，
 * 而是按 {@link MitePotionHelper}{@code (canonical zp)} 解码出的效果/时长/等级逐条写入。
 * R196 {@code ni:48-53} 的 6 个沼泽小屋常量（火抗I/治疗I/投掷中毒I/虚弱I/缓慢I/伤害I）走此路径。
 */
public final class MitePotions {
	private MitePotions() { }

	public static ItemStack createStack(int r196Damage) {
		boolean splash = (r196Damage & 16384) != 0;
		// canonical zp:290-335 的药水强度/时长只由 `1200*(lvl*3+(lvl-1)*2)>>amp × 因子 ×（溅射 0.75+0.5）`
		// 生成，**不存在**“先套现代预设药水”的分支（SF-0017：此前先返回 minecraft:strong_/long_ 预定义，
		// 使小屋三瓶 676/1351/1351 变成 900/1800/amp3）。

		ItemStack stack = new ItemStack(splash ? Items.SPLASH_POTION : Items.POTION);
		List<MobEffectInstance> effects = new ArrayList<>();
		for (MitePotionHelper.Effect effect : MitePotionHelper.decode(r196Damage)) {
			Holder<MobEffect> holder = effect(effect.id());
			if (holder != null) {
				effects.add(new MobEffectInstance(holder, effect.duration(), effect.amplifier()));
			}
		}
		// A-339：女巫掉落等瓶必须带可被火药/红石配方匹配的 potion holder。
		// 时长仍写在 custom_effects（zp.b），不回退现代预定义时长。
		ItemStack named = createVanillaStack(r196Damage, splash);
		Optional<Holder<net.minecraft.world.item.alchemy.Potion>> potion = named == null
				? Optional.empty()
				: named.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion();
		stack.set(DataComponents.POTION_CONTENTS,
				new PotionContents(potion, Optional.empty(), effects, Optional.empty()));
		setSubtype(stack, r196Damage);
		return stack;
	}

	/**
	 * 2026-10-22（董事长：「药水名字也是错的」）：R196 的药水表**就是 1.6.4 原版药水表**
	 * （dump 里的时长 0:45 / 2:00 / 0:22 与原版预定义药水逐条一致），因此直接套用现代的
	 * 预定义 {@code Potion}（{@code minecraft:regeneration} / {@code strong_} / {@code long_}）
	 * 就能同时得到**正确的本地化名称**与一致的效果/时长。
	 *
	 * <p>R196 damage 编码（1.6.4 {@code ItemPotion}）：{@code base | (strong ? 32 : 0) | (long ? 64 : 0) | (splash ? 16384 : 0)}。
	 *
	 * @return 无法对应现代预定义药水时返回 {@code null}（调用方回落到 custom_effects 路径）
	 */
	private static Holder<net.minecraft.world.item.alchemy.Potion> effectlessPotion(int subtype) {
		return switch (subtype) {
			case 16 -> net.minecraft.world.item.alchemy.Potions.AWKWARD;
			case 32 -> net.minecraft.world.item.alchemy.Potions.THICK;
			case 64, 8192, 16384 -> net.minecraft.world.item.alchemy.Potions.MUNDANE;
			default -> null;
		};
	}

	/** Repair only the old port's five reachable, effectless WATER encodings. */
	public static void normalizeLegacyWaterHolder(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null || !contents.is(net.minecraft.world.item.alchemy.Potions.WATER)
				|| !contents.customEffects().isEmpty()) return;
		int subtype = getSubtype(stack);
		if (stack.is(Items.SPLASH_POTION) != ((subtype & 16384) != 0)) return;
		var replacement = effectlessPotion(subtype);
		if (replacement != null) {
			stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.of(replacement),
					contents.customColor(), contents.customEffects(), contents.customName()));
		}
	}

	public static ItemStack createVanillaStack(int r196Damage, boolean splash) {
		if (r196Damage == 0 && !splash) {
			return PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER);
		}
		var effectless = effectlessPotion(r196Damage);
		if (effectless != null) {
			return PotionContents.createItemStack(splash ? Items.SPLASH_POTION : Items.POTION, effectless);
		}
		int base = r196Damage & 15;
		boolean strong = (r196Damage & 32) != 0;
		boolean extended = (r196Damage & 64) != 0;
		String name = switch (base) {
			case 1 -> "regeneration";
			case 2 -> "swiftness";
			case 3 -> "fire_resistance";
			case 4 -> "poison";
			case 5 -> "healing";
			case 6 -> "night_vision";
			case 8 -> "weakness";
			case 9 -> "strength";
			case 10 -> "slowness";
			case 12 -> "harming";
			case 14 -> "invisibility";
			default -> null;
		};

		if (name == null) {
			return null;
		}

		String id = "minecraft:" + (strong ? "strong_" : extended ? "long_" : "") + name;
		net.minecraft.world.item.alchemy.Potion potion =
				net.minecraft.core.registries.BuiltInRegistries.POTION.getValue(net.minecraft.resources.Identifier.tryParse(id));

		// 2026-10-22：+32（等级 II）并不对所有药水存在（例：fire_resistance 只有普通/延长），
		// 查不到就按「普通 → 延长 → 强化」依次回退，保证**永远有本地化名**（否则显示「不可合成的药水」）。
		if (potion == null) {
			for (String fallback : new String[] { "minecraft:" + name, "minecraft:long_" + name, "minecraft:strong_" + name }) {
				potion = net.minecraft.core.registries.BuiltInRegistries.POTION.getValue(
						net.minecraft.resources.Identifier.tryParse(fallback));

				if (potion != null) {
					break;
				}
			}
		}

		if (potion == null) {
			return null;
		}

		return PotionContents.createItemStack(splash ? Items.SPLASH_POTION : Items.POTION,
				net.minecraft.core.registries.BuiltInRegistries.POTION.wrapAsHolder(potion));
	}

	/** R196 {@code ni.a[]} id → 现代 {@code MobEffects}（同 1.6.4 vanilla 效果 id 顺序）。 */
	private static Holder<MobEffect> effect(int id) {
		return switch (id) {
			case 1 -> MobEffects.SPEED;
			case 2 -> MobEffects.SLOWNESS;
			case 3 -> MobEffects.HASTE;
			case 4 -> MobEffects.MINING_FATIGUE;
			case 5 -> MobEffects.STRENGTH;
			case 6 -> MobEffects.INSTANT_HEALTH;
			case 7 -> MobEffects.INSTANT_DAMAGE;
			case 8 -> MobEffects.JUMP_BOOST;
			case 9 -> MobEffects.NAUSEA;
			case 10 -> MobEffects.REGENERATION;
			case 11 -> MobEffects.RESISTANCE;
			case 12 -> MobEffects.FIRE_RESISTANCE;
			case 13 -> MobEffects.WATER_BREATHING;
			case 14 -> MobEffects.INVISIBILITY;
			case 15 -> MobEffects.BLINDNESS;
			case 16 -> MobEffects.NIGHT_VISION;
			case 17 -> MobEffects.HUNGER;
			case 18 -> MobEffects.WEAKNESS;
			case 19 -> MobEffects.POISON;
			case 20 -> MobEffects.WITHER;
			case 21 -> MobEffects.HEALTH_BOOST;
			case 22 -> MobEffects.ABSORPTION;
			case 23 -> MobEffects.SATURATION;
			default -> null;
		};
	}

	private static final String SUBTYPE_KEY = "mite_r196_potion_subtype";

	/** R196 {@code ye.getItemSubtype()} 的承载：写入 custom_data。 */
	public static void setSubtype(ItemStack stack, int subtype) {
		net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(SUBTYPE_KEY, subtype));
	}

	/** 读取 R196 subtype；水瓶为 0；无法识别返回 -1。 */
	public static int getSubtype(ItemStack stack) {
		if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION)) return -1;
		net.minecraft.world.item.component.CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null) {
			net.minecraft.nbt.CompoundTag tag = data.copyTag();
			if (tag.contains(SUBTYPE_KEY)) return tag.getIntOr(SUBTYPE_KEY, -1);
		}
		PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		if (stack.is(Items.POTION) && contents.customEffects().isEmpty()
				&& contents.potion().map(h -> h.is(net.minecraft.world.item.alchemy.Potions.WATER)).orElse(false)) {
			return 0;
		}
		return -1;
	}
}