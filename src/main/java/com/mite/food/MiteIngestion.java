package com.mite.food;

import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 摄入（进食/饮用）共同门槛与 MITE 判定，客户端与服务端共用。
 *
 * <p>出处：
 * <ul>
 *   <li>{@code uf.java:2481-2495 checkForIngestion}：对所有 {@code isIngestion()}（EAT/DRINK）动作先调用
 *       {@code canIngest(item)}，不区分物品是否在食物数值表。</li>
 *   <li>{@code uf.java:1902-1914 canIngest(item,subtype)}：首行 {@code if (!canEatAndDrink()) return false;}
 *       （{@code uf.java:1852-1854}），在任何食物数值 / alwaysEdible / 诅咒判断之前。</li>
 *   <li>{@code uf.java:378-389}：使用过程中（本地客户端）若动作为 EAT/DRINK 且 {@code !canIngest(item)}，
 *       立即取消使用。</li>
 * </ul>
 *
 * <p>因此共同门槛必须对**所有摄入动作**生效；药水/饮品虽不在 MITE 食物表，也不能跳过。
 */
public final class MiteIngestion {
	private MiteIngestion() {
	}

	/**
	 * {@code uf.java:1852-1854 canEatAndDrink()}：
	 * {@code isInsideOfMaterial(akc.h=water) && !aA() ? false : !hasPotion(ni.k=confusion)}。
	 * {@code uf extends of}、{@code of.aA()=false}，故对玩家等价于「眼在水中 或 反胃(confusion→NAUSEA) 时不可进食/饮用」。
	 */
	public static boolean canEatAndDrink(Player player) {
		return !player.isEyeInFluid(FluidTags.WATER) && !player.hasEffect(MobEffects.NAUSEA);
	}

	/**
	 * MITE 摄入判定（{@code uf.java:1902-1914}）：
	 * <ol>
	 *   <li>共同门槛 {@link #canEatAndDrink(Player)}（对**所有**摄入物品生效）；</li>
	 *   <li>非 MITE 食物（不在数值表）→ 只受共同门槛约束，其余交原版（返回 {@code true}）；</li>
	 *   <li>MITE 食物 → {@link MiteFoodStats#canIngest}（营养不良优先 / 饱食营养上限）。</li>
	 * </ol>
	 */
	public static boolean canIngest(Player player, MitePlayerData data, MiteFoodStats stats, ItemStack stack) {
		if (!canEatAndDrink(player)) {
			return false;
		}

		MiteFoodValues.Value value = MiteFoodValues.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
		if (value != null && !canIngestValue(player, data, stats, value)) {
			return false;
		}

		// uf:1910-1912: refusing food must not learn a curse.
		return !com.mite.content.MiteFoodCurses.forbiddenByCurse(player, stack);
	}

	/**
	 * MITE 食物数值判定（{@code uf.java:1902-1914 canIngest(item,subtype)}）：
	 * <ol>
	 *   <li>{@code item.isAlwaysEdible()} → 跳过饱食/营养判定直接可食（{@code uf.java:1907-1908}；
	 *       原版此分支仅额外检查诅咒，诅咒未移植）；</li>
	 *   <li>否则 {@link MiteFoodStats#canIngest}（营养不良优先 / 饱食营养上限）。</li>
	 * </ol>
	 */
	public static boolean canIngestValue(Player player, MitePlayerData data, MiteFoodStats stats,
			MiteFoodValues.Value value) {
		if (value.alwaysEdible()) {
			return true;
		}

		int limit = MiteFoodStats.nutritionLimitForPlayer(player);
		int satiation = value.satiation();
		if (!data.mite$canMetabolizeFoodSugars() && value.sugar() > 0) {
			satiation -= value.sugar() < 1000 ? 1 : value.sugar() / 1000;
		}
		return MiteFoodStats.canIngest(stats, true,
				satiation, value.nutrition(), value.sugar(), value.protein() && value.nutrition() > 0,
				value.phytonutrients() && value.nutrition() > 0,
				data.mite$getProtein() < 1, data.mite$getPhytonutrients() < 1,
				limit, limit);
	}
}
