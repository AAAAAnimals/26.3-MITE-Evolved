package com.mite.content;

/**
 * R196 技能集合（{@code Skill.java:7-19}）：13 个技能，每个占位一个 bit（{@code 1 << n}）。
 * {@code areSkillsEnabled()} 由世界开关控制（{@code abw.areSkillsEnabled()}）。
 *
 * <p>位序与 R196 注册顺序一致；{@code id == 0} 表示无技能；技能集（skillset）为多个技能按位或。
 */
public enum MiteSkill {
	FIGHTING(0, "fighting"),
	ARCHERY(1, "archery"),
	MINING(2, "mining"),
	FOOD_PREPARATION(3, "foodPreparation"),
	MASONRY(4, "masonry"),
	FARMING(5, "farming"),
	TINKERING(6, "tinkering"),
	CARPENTRY(7, "carpentry"),
	BLACKSMITHING(8, "blacksmithing"),
	BREWING(9, "brewing"),
	FINE_ARTS(10, "fineArts"),
	ENCHANTING(11, "enchanting"),
	FISHING(12, "fishing");

	/** R196 {@code Skill.NONE}。 */
	public static final int NONE = 0;

	public final int bit;
	public final String unlocalizedName;

	MiteSkill(int index, String unlocalizedName) {
		this.bit = 1 << index;
		this.unlocalizedName = "skill." + unlocalizedName;
	}

	public int mask() {
		return this.bit;
	}

	/** R196 {@code Skill.skillExistsIn:109-111}。 */
	public static boolean skillExistsIn(MiteSkill skill, int skills) {
		return (skills & skill.bit) != 0;
	}

	/** R196 {@code Skill.getById:29-37}：取最低位命中的技能。 */
	public static MiteSkill getById(int skills) {
		for (MiteSkill skill : values()) {
			if ((skills & skill.bit) != 0) {
				return skill;
			}
		}

		return null;
	}

	/** R196 {@code Skill.getNumSkills(int):97-107}。 */
	public static int getNumSkills(int skills) {
		int count = 0;

		for (MiteSkill skill : values()) {
			if ((skills & skill.bit) != 0) {
				count++;
			}
		}

		return count;
	}

	/** R196 {@code Skill.getSkillsByIds:39-55}。 */
	public static MiteSkill[] getSkillsByIds(int skills) {
		int count = getNumSkills(skills);

		if (count == 0) {
			return null;
		}

		MiteSkill[] result = new MiteSkill[count];
		int j = 0;

		for (MiteSkill skill : values()) {
			if ((skills & skill.bit) != 0) {
				result[j++] = skill;
			}
		}

		return result;
	}

	private static final java.util.Map<String, String> FALLBACK_LANGUAGE = loadFallbackLanguage();

	private static java.util.Map<String, String> loadFallbackLanguage() {
		java.util.Map<String, String> entries = new java.util.HashMap<>();
		try (java.io.InputStream stream = MiteSkill.class.getResourceAsStream("/assets/mite/lang/en_us.json")) {
			if (stream == null) throw new IllegalStateException("Missing R196 English language resource");
			net.minecraft.locale.Language.loadFromJson(stream, entries::put);
		} catch (java.io.IOException exception) {
			throw new ExceptionInInitializerError(exception);
		}
		return java.util.Map.copyOf(entries);
	}

	/** bv/bu: use the active language when present, otherwise R196's English defaults. */
	public static String localize(String key) {
		return net.minecraft.locale.Language.getInstance().getOrDefault(key, FALLBACK_LANGUAGE.getOrDefault(key, key));
	}

	public String getLocalizedName() {
		return getLocalizedName(false);
	}

	public String getLocalizedName(boolean profession) {
		return localize(this.unlocalizedName + (profession ? ".profession" : ""));
	}

	public String getLocalizedDescription() {
		return localize(this.unlocalizedName + ".description");
	}

	/** Skill.getByLocalizedName:57-65: no trimming and no translation-key aliases. */
	public static MiteSkill getByLocalizedName(String name, boolean profession) {
		for (MiteSkill skill : values()) {
			if (skill.getLocalizedName(profession).equalsIgnoreCase(name)) return skill;
		}
		return null;
	}

	public static MiteSkill getByName(String name) {
		MiteSkill skill = getByLocalizedName(name, false);
		return skill != null ? skill : getByLocalizedName(name, true);
	}

	/** R196 Skill.getSkillsString:67-79. */
	public static String getLocalizedList(int skills) {
		StringBuilder sb = new StringBuilder();

		for (MiteSkill skill : values()) {
			if ((skills & skill.bit) != 0) {
				if (sb.length() > 0) {
					sb.append(", ");
				}

				sb.append(skill.getLocalizedName());
			}
		}

		return sb.toString();
	}
}
