package com.mite.content;

import net.minecraft.world.entity.player.Player;

/**
 * R196 玩家等级曲线与等级加成（{@code uf.java:576-624, 2853-2862}）。
 *
 * <p>用途：玩家采掘速度的 HARVESTING 修正（{@code uf.getCurrentPlayerStrVsBlock:927}）需要
 * {@code getLevelModifier(EnumLevelBonus.HARVESTING)}。为**不猜等级数值**，此处逐行移植原版等级曲线，
 * 正常经验变动从累计经验重算可见等级；运行时消费者统一读取 {@code experienceLevel}。
 * 命令直接设置等级属于现代适配：生命、营养、等级加成同步采用该可见值。
 */
public final class MiteLevel {
	private MiteLevel() {
	}

	/** {@code uf.java:576-578 getHighestPossibleLevel()}。 */
	public static final int HIGHEST_POSSIBLE_LEVEL = 200;

	/** {@code EnumLevelBonus.java:1-5}。 */
	public enum Bonus {
		HARVESTING,
		CRAFTING,
		MELEE_DAMAGE
	}

	/**
	 * {@code uf.java:580-582 getExperienceRequired(level)}：
	 * {@code level<0 ? level*20 : (level>200 ? MAX : experience_for_level[level])}。
	 */
	public static int experienceRequired(int level) {
		if (level < 0) {
			return level * 20;
		}

		if (level > HIGHEST_POSSIBLE_LEVEL) {
			return Integer.MAX_VALUE;
		}

		return experienceForLevel(level);
	}

	/**
	 * {@code uf.java:2853-2862} 静态表：{@code xp} 从 0 起、{@code increase} 初值 20 且每级 +10，
	 * 故 {@code experience_for_level[n] = Σ_{k=1..n}(10+10k) = 5n²+15n}（{@code [0]=0}）。
	 */
	static int experienceForLevel(int level) {
		return 5 * level * level + 15 * level;
	}

	/**
	 * {@code uf.java:584-599 getExperienceLevel(experience)}：
	 * 创造模式且负经验 → 0；负经验 → {@code max(-(((-exp)-1)/20+1), -40)}；
	 * 否则取满足 {@code experience_for_level[level] <= experience} 的最大 level。
	 *
	 * <p><b>有界适配</b>：原版 {@code experience_for_level} 仅到 200，且 {@code getExperienceRequired(>200)} 恒为
	 * {@code Integer.MAX_VALUE}（哨兵）。现代 {@code totalExperience} 可取到 {@code Integer.MAX_VALUE}，
	 * 若照抄哨兵循环会在最大输入上持续满足条件而无法返回，故此处对 {@code >= experienceRequired(200)} 直接返回 200
	 * （{@code uf.java:576-578 getHighestPossibleLevel}）。这是现代接入所需的有界处理，不是声称原版另有守卫。
	 */
	public static int experienceLevel(int experience, boolean creative) {
		if (experience < 0 && creative) {
			return 0;
		}

		if (experience < 0) {
			return Math.max(-((-experience - 1) / 20 + 1), -40);
		}

		if (experience >= experienceRequired(HIGHEST_POSSIBLE_LEVEL)) {
			return HIGHEST_POSSIBLE_LEVEL;
		}

		int level = 0;

		while (experienceRequired(++level) <= experience) {
			// 因 experience < required(200)，最多到 200 即停止
		}

		return level - 1;
	}

	/** 统筹裁决：运行时唯一等级为可见字段；总经验推导仅用于经验变动接线。 */
	public static int experienceLevel(Player player) {
		return player.experienceLevel;
	}

	/**
	 * {@code uf.java:618-620 getLevelModifier(level, kind)}：
	 * {@code level>0 && kind==MELEE_DAMAGE ? level*0.005F : level*0.02F}。
	 * HARVESTING 恒为 {@code level*0.02F}。
	 */
	public static float levelModifier(int level, Bonus kind) {
		return level > 0 && kind == Bonus.MELEE_DAMAGE ? level * 0.005F : level * 0.02F;
	}

	/** {@code uf.java:622-624 getLevelModifier(kind)} = {@code getLevelModifier(getExperienceLevel(), kind)}。 */
	public static float levelModifier(Player player, Bonus kind) {
		return levelModifier(experienceLevel(player), kind);
	}

	/**
	 * {@code uf.java:610-612 getHealthLimit(level)} = {@code max(min(6 + level / 5 * 2, 20), 6)}（**整数除法**）。
	 *
	 * <p>玩家运行入口：R196PlayerMaxHealthMixin，按 of.aT:1352 替换玩家 getMaxHealth。
	 * uf.addExperience:1786 强制 suppress_healing=true，升级不额外回血。
	 */
	public static int healthLimit(int level) {
		return Math.max(Math.min(6 + level / 5 * 2, 20), 6);
	}
}
