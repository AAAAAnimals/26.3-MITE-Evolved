package com.mite.content;

import java.util.Random;

/**
 * R196 玩家诅咒集合（{@code Curse.java:5-21}）。id 与 key 与 R196 完全一致。
 *
 * <p>{@code cursesList[64]}（{@code Curse:5}）仅 id 1..16 有值；{@code getRandomCurse:50-61}
 * 循环 {@code rand.nextInt(64)} 直到命中非空项（开发模式下恒返回 {@code cannot_drink}）。
 */
public enum MiteCurse {
	EQUIPMENT_DECAYS_FASTER(1, "equipmentDecay"),
	CANNOT_HOLD_BREATH(2, "cantHoldBreath"),
	CANNOT_RUN(3, "cantRun"),
	CANNOT_EAT_ANIMALS(4, "cantEatAnimals"),
	CANNOT_EAT_PLANTS(5, "cantEatPlants"),
	CANNOT_DRINK(6, "cantDrink"),
	ENDERMEN_AGGRO(7, "endermenEnemy"),
	CLUMSINESS(8, "clumsiness"),
	ENTANGLEMENT(9, "entanglement"),
	CANNOT_WEAR_ARMOR(10, "cantWearArmor"),
	CANNOT_OPEN_CHESTS(11, "cantOpenChests"),
	CANNOT_SLEEP(12, "cantSleep"),
	FEAR_OF_SPIDERS(13, "fearOfSpiders"),
	FEAR_OF_WOLVES(14, "fearOfWolves"),
	FEAR_OF_CREEPERS(15, "fearOfCreepers"),
	FEAR_OF_UNDEAD(16, "fearOfUndead");

	/** R196 {@code Curse.cursesList[64]}。 */
	private static final MiteCurse[] BY_ID = new MiteCurse[64];

	static {
		for (MiteCurse curse : values()) {
			BY_ID[curse.id] = curse;
		}
	}

	public final int id;
	public final String key;

	MiteCurse(int id, String key) {
		this.id = id;
		this.key = key;
	}

	public static MiteCurse byId(int id) {
		return id > 0 && id < BY_ID.length ? BY_ID[id] : null;
	}

	/** R196 {@code Curse.getRandomCurse:50-61}：{@code java.util.Random} + 循环 {@code nextInt(64)}。 */
	public static MiteCurse getRandomCurse(Random random) {
		MiteCurse curse;

		do {
			curse = BY_ID[random.nextInt(BY_ID.length)];
		} while (curse == null);

		return curse;
	}
}
