package com.mite.client;

/**
 * R196 客户端「使用按钮 / 进食」节流状态（canonical {@code bdc} 的对应字段，逐式保留毫秒语义）。
 *
 * <p>{@code bdc} 是客户端玩家控制器（{@code atv.O.c}），其字段
 * {@code use_button_unlock_ms}/{@code use_button_unlock_ms_override}/{@code ingestion_unlock_ms}
 * 均为**墙钟毫秒**判定；本类以静态字段等价（存在唯一本地客户端玩家）。
 *
 * <ul>
 *   <li>{@code setUseButtonDelay}（{@code bdc:332-336}）：{@code now+500ms}，**延长不缩短**；门 {@code useButtonEnabled}（{@code bdc:342-354}），
 *       消费点 {@code atv:1173}；override 到期时**同时清两值**（{@code bdc:344-346}）。</li>
 *   <li>{@code setIngestionDelay}（{@code bdc:356-358}）：{@code now+1000ms}；门 {@code ingestionEnabled}（{@code bdc:360-362}），
 *       置点 {@code bdi.n():326-336}（完成 EAT/DRINK 后）、消费点 {@code uf:2491}（本地客户端 {@code !ingestionEnabled()} → {@code cancelRightClick}）。</li>
 *   <li><b>机制 3（工单 #4）</b>：{@code setLastUsedItem}（{@code bdc:272-278}，{@code now+3000ms}）+ {@code autoStockEnabled}
 *       （{@code bdc:364-368}，{@code 0 < 剩余 <= 2750}）→ 手持物耗尽时空手右键 {@code tryAutoSwitchOrRestock}（{@code atv:1118-1126}）；
 *       最相似槽位由 {@link com.mite.content.MiteItemSimilarity} 计算。**登记（未接线）**：客户端切槽/补货本体（{@code ud:117-167}
 *       的 hotbar 切换与 hotbar↔inventory 交换 + `fq` 槽位包）与 server 信号（{@code jv:1657}←{@code ud.convertOneItem:812}）待接。</li>
 * </ul>
 *
 * <p><b>登记（适配）</b>：R196 {@code useButtonEnabled} 的门在 {@code atv:1173} 于**每次右键动作前**判定；
 * 端口 500ms 延迟已由 {@code MiteUseButtonDelayMixin} 以 {@code Minecraft.startUseItem} 的 {@code rightClickDelay}
 * （4→10 tick）承载（墙钟毫秒 ↔ tick，20 TPS 等值；R196 仅动作成功后置延迟，现代起始即置）。
 * 本类保留墙钟毫秒版本以备 override/ingestion 精确接线。
 */
public final class MiteUseButtonDelay {
	private MiteUseButtonDelay() {
	}

	private static long useButtonUnlockMs;
	private static long useButtonUnlockMsOverride;
	private static long ingestionUnlockMs;

	/** canonical {@code bdc.last_used_item} / {@code last_used_item_subtype} / {@code last_used_item_reset_ms}。 */
	private static net.minecraft.world.item.ItemStack lastUsedItem = net.minecraft.world.item.ItemStack.EMPTY;
	private static int lastUsedItemSubtype;
	private static long lastUsedItemResetMs;

	/** canonical {@code bdc.setUseButtonDelay:332-336}。 */
	public static void setUseButtonDelay() {
		long now = System.currentTimeMillis();

		if (now + 500L > useButtonUnlockMs) {
			useButtonUnlockMs = now + 500L;
		}
	}

	/** canonical {@code bdc.setUseButtonDelayOverride:338-340}。 */
	public static void setUseButtonDelayOverride(int milliseconds) {
		useButtonUnlockMsOverride = System.currentTimeMillis() + milliseconds;
	}

	/** canonical {@code bdc.useButtonEnabled:342-354}。 */
	public static boolean useButtonEnabled() {
		if (useButtonUnlockMsOverride > 0L) {
			if (System.currentTimeMillis() >= useButtonUnlockMsOverride) {
				useButtonUnlockMsOverride = 0L;
				useButtonUnlockMs = 0L;
				return true;
			}

			return false;
		}

		return System.currentTimeMillis() >= useButtonUnlockMs;
	}

	/** canonical {@code bdc.setIngestionDelay:356-358}。 */
	public static void setIngestionDelay() {
		ingestionUnlockMs = System.currentTimeMillis() + 1000L;
	}

	/** canonical {@code bdc.ingestionEnabled:360-362}。 */
	public static boolean ingestionEnabled() {
		return System.currentTimeMillis() >= ingestionUnlockMs;
	}

	/** canonical {@code bdc.setLastUsedItem:272-278}：{@code item != null → now+3000ms}；{@code null} 仅清物品（**不动** reset）。 */
	public static void setLastUsedItem(net.minecraft.world.item.ItemStack item, int subtype) {
		boolean present = item != null && !item.isEmpty();
		lastUsedItem = present ? item.copy() : net.minecraft.world.item.ItemStack.EMPTY;
		lastUsedItemSubtype = subtype;

		if (present) {
			lastUsedItemResetMs = System.currentTimeMillis() + 3000L;
		}
	}

	public static net.minecraft.world.item.ItemStack lastUsedItem() {
		return lastUsedItem;
	}

	public static int lastUsedItemSubtype() {
		return lastUsedItemSubtype;
	}

	/** canonical {@code bdc.autoStockEnabled:364-368}：{@code 0 < (reset - now) <= 2750}。 */
	public static boolean autoStockEnabled() {
		if (lastUsedItemResetMs == 0L) {
			return false;
		}

		long remaining = lastUsedItemResetMs - System.currentTimeMillis();
		return remaining > 0L && remaining <= 2750L;
	}

	private static boolean suppressCooldownIngestionSwing;

	public static void beginUseAttempt() {
		suppressCooldownIngestionSwing = false;
	}

	public static void markCooldownIngestionAttempt() {
		suppressCooldownIngestionSwing = true;
	}

	public static boolean suppressCooldownIngestionSwing() {
		return suppressCooldownIngestionSwing;
	}

	private static boolean itemSwitchOrRestockPending;

	public static void setItemSwitchOrRestockPending(boolean pending) {
		itemSwitchOrRestockPending = pending;
	}

	public static boolean itemSwitchOrRestockPending() {
		return itemSwitchOrRestockPending;
	}

	public static void endUseAttempt() {
		suppressCooldownIngestionSwing = false;
	}
}
