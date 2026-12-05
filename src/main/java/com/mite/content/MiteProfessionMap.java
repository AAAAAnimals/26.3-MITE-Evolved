package com.mite.content;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

/**
 * canonical 村民职业编号（raw {@code int}）→ 26.3 {@link VillagerProfession} 键的**唯一真源**。
 *
 * <p><b>canonical 只有编号，没有名称表。</b>
 * 字段与存取：{@code ub.java:182-186}（{@code public void p(int par1)} 写、{@code public int bT()} 读）；
 * 持久化键 {@code "Profession"}：{@code ub.java:134}（写）、{@code ub.java:144}（读）；
 * 僵尸村民侧：{@code tw.java:11}（{@code private int profession}）、{@code tw.java:214/229}（NBT）、
 * {@code tw.java:342}（{@code var1.p(this.profession)}，治愈时**只**恢复该编号）。
 * 该编号的唯一使用点是交易表 {@code ub.q(int):314-409} 的 {@code switch (this.bT())} 五分支 {@code case 0..4}
 * （**无 default**，越界不产生任何交易）。
 *
 * <p>故本端口的职责切分是：**交易按编号**（{@link MiteVillagerTrades} 内 {@code case 0..4}：147/166/192/212/247
 * 逐条对应 {@code ub.q(int)}），**编号→现代 Holder 仅用于显示/贴图投影**，两者共用本表以免出现
 * Holder/raw 双轨不同源（治愈路径 {@code tw.java:342} 与 {@code VillagerProfessionIdMixin} 的投影）。
 *
 * <p>编号语义（0 农夫 / 1 图书管理员 / 2 牧师 / 3 武器商 / 4 屠夫）沿用端口既有映射；
 * canonical 无名称字符串可取证，保留为既定适配选择，改动需另行定案。
 */
public final class MiteProfessionMap {
	private MiteProfessionMap() {
	}

	/**
	 * raw canonical 编号 → 现代职业键。
	 *
	 * <p>{@code ub.q(int):314-409} 只有 {@code case 0..4}、无 {@code default} ⇒ 越界编号在 canonical 下
	 * 不产生任何交易；此处映射到 {@link VillagerProfession#NONE}（对应"无职业"外观，不引入新交易）。
	 */
	public static ResourceKey<VillagerProfession> keyForRaw(int raw) {
		return switch (raw) {
			case 0 -> VillagerProfession.FARMER;
			case 1 -> VillagerProfession.LIBRARIAN;
			case 2 -> VillagerProfession.CLERIC;
			case 3 -> VillagerProfession.WEAPONSMITH;
			case 4 -> VillagerProfession.BUTCHER;
			default -> VillagerProfession.NONE;
		};
	}
}
