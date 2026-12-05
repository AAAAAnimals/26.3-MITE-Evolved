package com.mite.content;

/**
 * 村民与 R196 村庄的绑定接口（端口 mixin 实现；风格同 {@link MiteProfessionHolder}）。
 *
 * <p>对应 R196 {@code ub} 的字段：{@code bp} 所属村庄（{@code rj}）、{@code bq} 村庄扫描冷却、
 * {@code bv} 成交冷却、{@code bw} 成交标记、{@code by} 最近交易玩家名。
 */
public interface MiteVillageVillager {
	byte BREED_READY_EVENT = 93;

	void mite$showBreedReadiness();

	boolean mite$isShowingBreedReadiness();

	/** R196 {@code ub.a(abl):261-273}：成交时 {@code bv = 40; bw = true; by = 玩家名}。 */
	void mite$onTradeCompleted(String playerName);

	/** 当前所属村庄（R196 {@code bp}；由 {@code ub.bk():67} 的半径 32 查询得到）。 */
	MiteVillageRuntime mite$getVillage();

	/** R196 {@code ub.bX():510-512}（{@code bz = true}；唯一调用方 = 治愈完成 {@code tw.bW():343}）：
	 *  下次村庄扫描（{@code ub.bk():73-76}）对该村庄全体玩家声望 {@code +5}（{@code rj.b(int):391-395}）。 */
	void mite$onCuredIntoVillage();
}
