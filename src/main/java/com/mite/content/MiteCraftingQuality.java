package com.mite.content;

import com.mite.player.MitePlayerData;

import net.minecraft.util.Mth;

/**
 * R196 合成品质门（纯函数）。canonical：{@code uf.getMinCraftingQuality:2358-2370}、
 * {@code uf.getMaxCraftingQuality:2372-2397}、{@code uf.getCraftingExperienceCost:2399-2406}、
 * {@code CraftingResult.getQualityAdjustedDifficulty:34-45}。
 *
 * <p>R196 合成结果品质由**玩家在合成 GUI 中选择**（{@code wd:217-343}：范围 {@code [min, max]}，
 * {@code wd:289} 写入结果品质），并非随机掷取。
 *
 * <p><b>已实现（O-241 复核；原“登记未完成”为陈旧注记）</b>：每物品品质上限见
 * {@link MiteItemQuality#maxQuality(net.minecraft.world.item.ItemStack)}（{@code yc.getMaxQuality:1337-1354}，
 * 材质表 {@code EnumEquipmentMaterial:1-17} 的 17 项逐值一致）；合成 GUI 的范围由 {@link #qualityRange}
 * 按 {@code wd.getMin/MaxCraftingResultIndex:230-251} 给出。
 */
public final class MiteCraftingQuality {
	private MiteCraftingQuality() {
	}

	/** R196 {@code uf.getMinCraftingQuality:2358-2370}。 */
	public static MiteQuality getMinCraftingQuality(MitePlayerData data, boolean skillsEnabled, int experienceLevel,
			int[] applicableSkillsets) {
		int[] skillsets = skillsEnabled ? applicableSkillsets : null;
		int effectiveExperienceLevel = experienceLevel;

		if (data.mite$hasCurse(MiteCurse.CLUMSINESS, true)) {
			effectiveExperienceLevel -= 20; // uf:2364-2366
		}

		MiteQuality quality = MiteQuality.get(Mth.clamp(
				MiteQuality.AVERAGE.ordinal() + effectiveExperienceLevel / 10,
				0, MiteQuality.AVERAGE.ordinal()));

		return skillsets != null && !hasAnyOfTheseSkillsets(data, skillsets)
				? MiteQuality.getLowest(quality, MiteQuality.POOR)
				: quality;
	}

	/**
	 * R196 {@code uf.getMaxCraftingQuality:2372-2397}。
	 *
	 * @param totalExperience      {@code uf.bJ}（总经验）
	 * @param itemMaxQuality       R196 {@code item.getMaxQuality()}（每物品上限）——端口由 {@link MiteItemQuality#maxQuality}
	 *                             按材质表给出（{@code EnumEquipmentMaterial.max_quality}，数据源
	 *                             `data/mite/reference/r196_materials.tsv` 的 {@code max_quality} 列；O-135/04-02 已核对 17 条全一致）
	 */
	public static MiteQuality getMaxCraftingQuality(MitePlayerData data, boolean skillsEnabled, int totalExperience,
			int experienceLevel, float unadjustedCraftingDifficulty, MiteQuality itemMaxQuality,
			int[] applicableSkillsets) {
		int[] skillsets = skillsEnabled ? applicableSkillsets : null;

		if (totalExperience <= 0) {
			return getMinCraftingQuality(data, skillsEnabled, experienceLevel, applicableSkillsets);
		}

		if (skillsets != null && !hasAnyOfTheseSkillsets(data, skillsets)) {
			return getMinCraftingQuality(data, skillsEnabled, experienceLevel, applicableSkillsets);
		}

		for (int i = itemMaxQuality.ordinal(); i > MiteQuality.AVERAGE.ordinal(); i--) {
			if (getCraftingExperienceCost(data,
					getQualityAdjustedDifficulty(unadjustedCraftingDifficulty, MiteQuality.get(i))) <= totalExperience) {
				return MiteQuality.get(i);
			}
		}

		return getMinCraftingQuality(data, skillsEnabled, experienceLevel, applicableSkillsets);
	}

	/** R196 {@code uf.getCraftingExperienceCost:2399-2406}：{@code round(difficulty / 5)}，{@code clumsiness} 时 ×2。 */
	public static int getCraftingExperienceCost(MitePlayerData data, float qualityAdjustedCraftingDifficulty) {
		int cost = Math.round(qualityAdjustedCraftingDifficulty / 5.0F);

		if (data.mite$hasCurse(MiteCurse.CLUMSINESS, true)) {
			cost *= 2;
		}

		return cost;
	}

	/** R196 {@code CraftingResult.getQualityAdjustedDifficulty:34-45}：每高于 average 一级 ×2。 */
	public static float getQualityAdjustedDifficulty(float difficulty, MiteQuality quality) {
		if (quality == null) {
			return difficulty;
		}

		int levelsAboveAverage = quality.ordinal() - MiteQuality.AVERAGE.ordinal();
		float modified = difficulty;

		for (int i = 0; i < levelsAboveAverage; i++) {
			modified *= 2.0F;
		}

		return modified;
	}

	/** R196 {@code uf.hasAnyOfTheseSkillsets:146-160}：{@code skillsets==null → true}；否则任一技能集命中即为真。 */
	public static boolean hasAnyOfTheseSkillsets(MitePlayerData data, int[] skillsets) {
		if (skillsets == null) {
			return true;
		}

		for (int skillset : skillsets) {
			if (data.mite$hasAllOfTheseSkills(skillset)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * 合成品质可选范围 {@code [min, max]}（R196 {@code wd.getMin/MaxCraftingResultIndex:230-251}）。
	 * 返回 {@code {minOrdinal, maxOrdinal}}；非品质物品返回 {@code {0, 0}}。
	 */
	public static int[] qualityRange(net.minecraft.world.entity.player.Player player, MitePlayerData data,
			net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.ItemStack result, float difficulty) {
		if (!MiteItemQuality.hasQuality(result)) {
			return new int[] {0, 0};
		}

		boolean skillsEnabled = MiteSkillSettings.of(level).skillsEnabled();
		int experienceLevel = MiteLevel.experienceLevel(player);
		// R196：合成配方的技能集 = skillset_override（未建模）或 getDefaultSkillsetForItem(产物)（aaf:438-446/461）。
		int[] skillsets = MiteSkillsets.defaultSkillsetFor(result);
		MiteQuality min = getMinCraftingQuality(data, skillsEnabled, experienceLevel, skillsets);
		MiteQuality max = getMaxCraftingQuality(data, skillsEnabled, player.totalExperience, experienceLevel,
				difficulty, MiteItemQuality.maxQuality(result), skillsets);

		return new int[] {min.ordinal(), max.ordinal()};
	}
}
