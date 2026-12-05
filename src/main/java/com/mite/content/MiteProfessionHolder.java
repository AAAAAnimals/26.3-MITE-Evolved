package com.mite.content;

import java.util.OptionalInt;

/**
 * R196 **原始职业编号**（可选元数据）的承载接口（S1-024）。
 *
 * <p>canonical 职业为 int 编号（{@code ub.bT():186-188}、{@code ub.p(int):182-184}），**无范围约束**
 * （任何 int 均为合法显式值，含 {@code -1}、{@code Integer.MIN_VALUE/MAX_VALUE}）；NBT 键 {@code "Profession"}
 * （{@code ub:134/144}、{@code tw:214/229}）。故**存在性必须独立于值**：缺失 = 未知，**不得**用任何 int 作哨兵。
 *
 * <p>本接口由 {@code Villager}/{@code ZombieVillager} 的局部 Mixin 实现（{@code boolean+int} 字段）；
 * 仅用于**保真持久化与传播**，**不**驱动现代 {@code Holder<VillagerProfession>}、交易或生成；
 * **不**从现代 Holder 反推、**不**强设 0/1/4；普通新生成实体无已核 canonical 来源时保持**未知**。
 * 本项为**元数据保真基础**，**不是**职业玩法完成。
 */
public interface MiteProfessionHolder {
	/** 原始职业编号；{@link OptionalInt#empty()} = 缺失/未知。 */
	OptionalInt mite$getProfessionId();

	/** 写入显式原始编号（任何 int 均合法，含 {@code -1}/MIN/MAX）。 */
	void mite$setProfessionId(int value);

	/** 清除为缺失/未知（与显式 {@code -1} 不同）。 */
	void mite$clearProfessionId();
}
