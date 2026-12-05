package com.mite.content;

/**
 * MITE 家畜健康（R148/R127.5/R113.2）。出处：{@code EntityLivestock.java}。
 *
 * <p>food/water/freedom ∈ [0,1]，三者最小值 ≥ 0.25 视为「健康（well）」。
 * 仅 R196 继承 {@code EntityLivestock} 的 4 类（{@code rq} 鸡、{@code rr} 牛（{@code rw} 蘑菇牛 {@code extends rr}）、{@code ry} 猪、{@code rz} 羊）
 * 具备该机制。现代映射：{@code Chicken} / {@code Cow} / {@code MushroomCow} / {@code Pig} / {@code Sheep}——
 * 注意 26.3 中 {@code Cow} 与 {@code MushroomCow} 均 {@code extends AbstractCow}，二者是**兄弟**，故须**分别**判类型。
 */
public interface MiteLivestock {
	/** 每 tick 调用（仅服务端）；内部按 100 tick、且 {@code nextInt(10)>0}（9/10）更新 wellness。 */
	void mite$tickLivestock();

	boolean mite$isWell();

	/** R196 {@code isHungry():125}（food &lt; 0.5）。 */
	boolean mite$isHungry();

	/** R196 {@code isDesperateForFood():132-134} (food &lt; 0.05). */
	boolean mite$isDesperateForFood();

	/** R196 {@code isThirsty():120-122} (water &lt; 0.5，服务端等价). */
	boolean mite$isThirsty();

	/** R196 {@code isVeryThirsty():136-138} (water &lt; 0.25). */
	boolean mite$isVeryThirsty();

	/** R196 {@code isDesperateForWater():140-142} (water &lt; 0.05). */
	boolean mite$isDesperateForWater();

	/** R196 {@code isVeryHungry():128-130} (food &lt; 0.25). */
	boolean mite$isVeryHungry();

	void mite$setFood(float food);
	float mite$getFood();
	float mite$getWater();
	float mite$getFreedom();
	int mite$getFeathers();
	void mite$adoptWellnessFrom(MiteLivestock first, MiteLivestock second);
	void mite$recordFireDamage(boolean damaged);
	boolean mite$tryDropFeather(boolean retainAtLeastOne);

	/** R196 {@code addFood(float):45-47}（= setFood(getFood() + food)）。 */
	void mite$addFood(float food);

	/** R196 {@code addWater(float):61-63}（= setWater(getWater() + water)，{@code setWater:53-57} 夹 0..1）。 */
	void mite$addWater(float water);
	int mite$getMilk();
	void mite$setMilk(int milk);

	/** R196 {@code EntityLivestock.considerFleeing:344-349}：最近伤害来源在 32 格内则决定逃跑。 */
	boolean mite$considerFleeing();

	/** R196 {@code EntityLivestock.considerStopFleeing:351-364}：无攻击者或 >40 格则停止。 */
	boolean mite$considerStopFleeing();

	boolean mite$hasDecidedToFlee();

	boolean mite$isFleeing();

	void mite$setFleeing(boolean value);

	/** R196 {@code EntityLivestock.b(NBTTagCompound):84-93}：写入 food/water/freedom（键名同原版）。 */
	void mite$writeLivestock(net.minecraft.world.level.storage.ValueOutput output);

	/** R196 {@code EntityLivestock.a(NBTTagCompound):95-104}：读取 food/water/freedom。 */
	void mite$readLivestock(net.minecraft.world.level.storage.ValueInput input);

	/**
	 * R196 仅 {@code EntityLivestock} 子类（鸡/牛/蘑菇牛/猪/羊）具备家畜健康。
	 * 现代映射：Chicken/Cow/MushroomCow/Pig/Sheep——{@code Cow} 与 {@code MushroomCow} 是兄弟（均 extends AbstractCow），须分别判。
	 * 用于更新/交互/保存入口，避免扩及狼猫等。
	 */
	static boolean isR196Livestock(Object entity) {
		return entity instanceof net.minecraft.world.entity.animal.chicken.Chicken
				|| entity instanceof net.minecraft.world.entity.animal.cow.Cow
				|| entity instanceof net.minecraft.world.entity.animal.cow.MushroomCow
				|| entity instanceof net.minecraft.world.entity.animal.pig.Pig
				|| entity instanceof net.minecraft.world.entity.animal.sheep.Sheep;
	}
}
