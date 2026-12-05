package com.mite.content;

/**
 * R196 逐附魔等级/费用公式（参数化 by {@code difficulty}/{@code numLevels}，不含数据表）。出处 {@code aau.java}。
 *
 * <ul>
 *   <li>{@code getLevelFromEnchantmentLevels:109-119}——由“附魔等级数值(enchantment_levels)”反推附魔等级；</li>
 *   <li>{@code getMinEnchantmentLevelsCost(level):122-139}——达到某附魔等级所需的最少“附魔等级数值”
 *       = {@code max(difficulty-10,0) + difficulty×(level-1) + 1}；无等级附魔仅接受 {@code level==3}；</li>
 *   <li>{@code getMinEnchantmentLevelsCost() = getMinEnchantmentLevelsCost(3)}。</li>
 * </ul>
 *
 * <p>数据来源（{@code aau.java:6-43} 构造第 3 参 difficulty 与 {@code getNumLevels()}）需逐附魔表，见 08 契约。
 */
public final class MiteEnchantLevels {
	private MiteEnchantLevels() {
	}

	/** R196 {@code aau.getLevelFromEnchantmentLevels:109-119}。 */
	public static int levelFromEnchantmentLevels(int enchantmentLevels, int difficulty, int numLevels,
			boolean hasLevels) {
		if (hasLevels) {
			if (enchantmentLevels <= difficulty - 10) {
				return 0;
			}

			int level = (enchantmentLevels + difficulty - 1) / difficulty;
			return level >= 1 && level <= numLevels ? level : 0;
		}

		return enchantmentLevels >= difficulty * 2 + 1 && enchantmentLevels <= difficulty * 3 ? 1 : 0;
	}

	/** R196 {@code aau.getMinEnchantmentLevelsCost(level):122-139}（非法 level 返回 0，不抛异常）。 */
	public static int minEnchantmentLevelsCost(int level, int difficulty, int numLevels, boolean hasLevels) {
		if (level < 1) {
			return 0;
		}

		if (!hasLevels) {
			if (level != 3) {
				return 0;
			}
		} else if (level > numLevels) {
			return 0;
		}

		return Math.max(difficulty - 10, 0) + difficulty * (level - 1) + 1;
	}

	/** R196 {@code aau.getMinEnchantmentLevelsCost():141-143}（无等级附魔：level=3）。 */
	public static int minEnchantmentLevelsCostNoLevel(int difficulty) {
		return minEnchantmentLevelsCost(3, difficulty, 1, false);
	}
}
