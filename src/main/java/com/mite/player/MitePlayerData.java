package com.mite.player;

/**
 * 挂在玩家实体上的 MITE 数据（由 {@code PlayerMixin} 实现，服务端权威）。
 *
 * <p>对应原版 MITE 的 {@code protein} / {@code essential_fats} / {@code phytonutrients} /
 * {@code insulin_resistance}（jv.java）以及营养不良判定。
 */
public interface MitePlayerData {
	// 营养（jv.java:394-404）
	int mite$getProtein();

	void mite$setProtein(int value);

	void mite$addProtein(int value);

	int mite$getEssentialFats();

	void mite$setEssentialFats(int value);

	void mite$addEssentialFats(int value);

	int mite$getPhytonutrients();

	void mite$setPhytonutrients(int value);

	void mite$addPhytonutrients(int value);

	// 胰岛素抗性（jv.java:373-392,428）
	int mite$getInsulinResistance();

	/** EnumInsulinResistanceLevel:26-31: null=0, mild/moderate/severe=1/2/3. */
	int mite$getInsulinResistanceLevelForTransmission();

	/** R196 {@code jv.insulin_resistance_level} 状态机当前等级（-1 = null / 0 = mild / 1 = moderate / 2 = severe）。 */
	int mite$getInsulinResistanceLevel();

	/** 直接写入状态机等级（-1..2）；仅用于跨实体重建的忠实复制（canonical {@code hn:306} / {@code jv:168-169}）。 */
	void mite$setInsulinResistanceLevel(int level);

	/** Client-only Packet85 malnourished application in bcw:1375-1380 order. */
	void mite$applyMalnourishedSync(int bits);

	void mite$setInsulinResistance(int value);

	void mite$addInsulinResistance(int value);

	/**
	 * 营养不良 = {@code protein==0 || phytonutrients==0}（jv.java:606-613 发送位 / bdi.java:363）。
	 */
	boolean mite$isMalnourished();

	/** 是否能代谢糖（mild 可以，moderate/severe 不行）——即 insulin < 96000。 */
	boolean mite$canMetabolizeFoodSugars();

	/** 每 tick 扣三类营养各 1（非创造）（jv.java:335）。 */
	void mite$decrementNutrients();

	/** 每 tick 扣胰岛素抗性 1（非创造）（jv.java:351）。 */
	void mite$decrementInsulinResistance();

	/** 雨/水/寒冷/营养不良 的饥饿倍率（jv.java:1725）。 */
	float mite$hungerMultiplier();

	// ---- 玩家诅咒（R196 Curse / uf.curse_id / js.checkCurses）----

	boolean mite$isCursed();

	void mite$setCursed(boolean value);

	int mite$getCurseId();

	void mite$setCurseId(int value);

	boolean mite$isCurseEffectKnown();

	void mite$setCurseEffectKnown(boolean value);

	/** R196 {@code uf.hasCurse:2313-2320}：{@code is_cursed && curse_id == id}；{@code learn} 会在未知时学会。 */
	boolean mite$hasCurse(com.mite.content.MiteCurse curse, boolean learnEffectIfSo);

	int mite$getPendingCurseId();

	void mite$setPendingCurseId(int value);

	long mite$getCurseRealizeAt();

	void mite$setCurseRealizeAt(long value);

	java.util.UUID mite$getCursingWitch();

	void mite$setCursingWitch(java.util.UUID value);

	// ---- 技能（R196 Skill / uf.getSkills / jv:191,251 NBT "skills"）----

	int mite$getSkills();

	void mite$setSkills(int value);

	/** R196 {@code uf.addSkill:107-109} = {@code setSkills(getSkills() | skill.id)}。 */
	void mite$addSkill(com.mite.content.MiteSkill skill);

	/** R196 {@code uf.hasSkill:119-126} = {@code Skill.skillExistsIn(skill, getSkills())}。 */
	boolean mite$hasSkill(com.mite.content.MiteSkill skill);

	/** R196 {@code uf.hasAnyOfTheseSkills:128-135} = {@code (skills & mask) != 0}。 */
	boolean mite$hasAnyOfTheseSkills(int mask);

	/** R196 {@code uf.hasAllOfTheseSkills:137-144} = {@code (skills & mask) == mask}。 */
	boolean mite$hasAllOfTheseSkills(int mask);

	// ---- 视野变暗（R196 uf.vision_dimming / avj:75-77 渲染）----

	float mite$getVisionDimming();

	void mite$setVisionDimming(float value);

	/** R196 EntityShadow:63 / EntityNightwing:66 受击加成（经 getAmountAfterResistance(.,4)）。 */
	void mite$addVisionDimming(float amount);

	// ---- 重生经验（R196 jv.respawn_experience；NBT 键 "respawn_experience"）----

	/**
	 * R196 {@code jv.java:40 respawn_experience}：死亡瞬间按 {@code jv.java:910-914} 结算，
	 * 重生于 {@code hn.java:300} 写回新玩家的 {@code bJ}，并随存档持久化（{@code jv.java:121/:224}）。
	 */
	int mite$getRespawnExperience();

	void mite$setRespawnExperience(int value);
}
