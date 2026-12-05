package com.mite.client;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 工单 #4 剩余项：R196「自动使用模式(AUM)/自动收割模式(AHM)」**状态与逻辑**（canonical {@code bdc:24-32/370-466}）。
 *
 * <p><b>本类只承载状态与纯逻辑</b>（不注入任何输入路径）——输入/节流/渲染接线见
 * {@code tasks/b-roll10-04-auto-use-harvest-plan.md} §4（**待接线；未游戏验证**）。这样可离线编译+守卫，
 * 且对运行中的客户端零风险。
 *
 * <p>逐式对应（canonical → 本类）：
 * <ul>
 *   <li>{@code listening_for_auto_harvest_mode_click / listening_for_auto_use_mode_click /
 *       cancel_auto_harvest_on_next_click / cancel_auto_use_mode_on_next_click / last_auto_harvest_ms} → 同名字段。</li>
 *   <li>{@code auto_harvest_block(aqz) + auto_harvest_block_metadata} → {@link #autoHarvestState}（现代 BlockState 承载块+metadata）。</li>
 *   <li>{@code auto_use_mode_item(yc)} → {@link #autoUseModeItem}（{@code net.minecraft.world.item.Item}，canonical 亦按物品类比较）。</li>
 *   <li>{@code blocks_for_which_metadata_must_match_for_automatic_harvest_mode = {aqz.ac}}（{@code aqz.ac = aqv(31) 高草}）
 *       → {@link #METADATA_MUST_MATCH}（26.3 高草/蕨两方块同映 R196 id 31）。</li>
 *   <li>{@code aqz.A}=泥土、{@code aqz.z}=草方块（AHM 互换）；{@code aqz.aT}↔{@code aqz.aS}=红石矿(亮/灭)。</li>
 * </ul>
 *
 * <p><b>登记（待接线/未游戏验证）</b>：① {@link #clearAutoHarvestMode()} 的 canonical 尾部
 * {@code if (!this.a.u.R.e) this.c();}（非按住左键 → 取消挖掘）**已接线**（2026-10-16 roll14：
 * {@link #setClearHook(Runnable)} 钩子，由 `MiteModClient` 注册 `MultiPlayerGameMode.stopDestroyBlock()`）；
 * ② {@code matchesAutoHarvestBlock} 的 {@code hasFoodEnergy / !M / !inBed} 门由调用方传入；
 * ③ {@link #isItemStackEligibleForAUM} 以 {@code getUseAnimation()==EAT/DRINK} 表达 canonical
 * {@code EnumItemInUseAction.isIngestion()}。
 */
public final class MiteAutoUseMode {
	private MiteAutoUseMode() {
	}

	// ---- canonical bdc auto-harvest-mode fields ----
	private static boolean listeningForAutoHarvestModeClick;
	private static boolean cancelAutoHarvestOnNextClick;
	private static long lastAutoHarvestMs;
	private static BlockState autoHarvestState;

	// ---- canonical bdc auto-use-mode fields ----
	private static boolean listeningForAutoUseModeClick;
	private static boolean cancelAutoUseModeOnNextClick;
	private static Item autoUseModeItem;

	/** canonical {@code bdc:32}。 */
	private static final Block[] METADATA_MUST_MATCH = { Blocks.SHORT_GRASS, Blocks.FERN };
	/** 自动收割**过期**阈值（canonical {@code bdc:398-400} 5000ms）。 */
	private static final long AUTO_HARVEST_EXPIRY_MS = 5000L;

	// ---------- accessors（接线侧读取） ----------
	public static boolean listeningForAutoHarvestModeClick() {
		return listeningForAutoHarvestModeClick;
	}

	public static boolean listeningForAutoUseModeClick() {
		return listeningForAutoUseModeClick;
	}

	public static boolean cancelAutoUseModeOnNextClick() {
		return cancelAutoUseModeOnNextClick;
	}

	public static boolean cancelAutoHarvestOnNextClick() {
		return cancelAutoHarvestOnNextClick;
	}

	public static boolean hasAutoHarvestBlock() {
		return autoHarvestState != null;
	}

	public static Item autoUseModeItem() {
		return autoUseModeItem;
	}

	// ---------- canonical bdc:370-400 (AHM) ----------

	/** canonical {@code bdc:370-374}。 */
	public static void setListeningForAutoHarvestMode() {
		listeningForAutoHarvestModeClick = true;
		listeningForAutoUseModeClick = false;
		cancelAutoHarvestOnNextClick = false;
	}

	/** canonical {@code bdc:376-386}（{@code world.getBlock} 为 null → clear）。 */
	public static void setAutoHarvestMode(BlockState state) {
		if (state == null || state.isAir()) {
			clearAutoHarvestMode();
			return;
		}

		autoHarvestState = state;
		cancelAutoHarvestOnNextClick = false;
		lastAutoHarvestMs = System.currentTimeMillis();
		clearAutoUseMode();
	}

	/** canonical {@code bdc:393-395} 的 dig-reset 接线钩子（由客户端 {@code MiteModClient} 注册；内部自判攻击键）。 */
	private static Runnable clearHook;

	public static void setClearHook(Runnable hook) {
		clearHook = hook;
	}

	/** canonical {@code bdc:388-396}：清字段后，若**未按住攻击键** ⇒ {@code this.c()}（取消挖掘；{@code :393-395}）。 */
	public static void clearAutoHarvestMode() {
		autoHarvestState = null;
		cancelAutoHarvestOnNextClick = false;
		lastAutoHarvestMs = 0L;

		if (clearHook != null) {
			clearHook.run();   // bdc:393-395（钩子内部自判 `!attackKey` ⇒ 取消挖掘）
		}
	}

	/** canonical {@code bdc:398-400}。 */
	public static boolean autoHarvestModeHasExpired() {
		return System.currentTimeMillis() - lastAutoHarvestMs > AUTO_HARVEST_EXPIRY_MS;
	}

	/**
	 * canonical {@code atv:1029-1035}：{@code clickMouse(0, true)} 且 {@code auto_use_mode_item == null}
	 * ⇒ {@code last_auto_harvest_ms = System.currentTimeMillis()} —— 每个挖掘 tick 刷新，
	 * 使 AHM 只在**停止挖掘 5 秒后**过期（此前端口只在 setAutoHarvestMode 时写一次 ⇒ 5 秒后必失效）。
	 */
	public static void refreshAutoHarvestTime() {
		if (autoUseModeItem == null) {
			lastAutoHarvestMs = System.currentTimeMillis();
		}
	}

	/**
	 * canonical {@code bdc:402-437}。
	 *
	 * @param hasFoodEnergy {@code player.hasFoodEnergy()}
	 * @param usingItemGate canonical {@code !player.M}（接线侧传入等价谓词）
	 * @param inBed         {@code player.inBed()}
	 */
	public static boolean matchesAutoHarvestBlock(BlockState target, boolean hasFoodEnergy, boolean usingItemGate,
			boolean inBed) {
		if (autoHarvestState == null) {
			return false;
		}

		if (hasFoodEnergy && usingItemGate && !inBed && !autoHarvestModeHasExpired()) {
			Block autoHarvestBlock = autoHarvestState.getBlock();
			Block block = target.getBlock();
			boolean bothDirtOrGrass = (autoHarvestBlock == Blocks.DIRT || autoHarvestBlock == Blocks.GRASS_BLOCK)
					&& (block == Blocks.DIRT || block == Blocks.GRASS_BLOCK);

			if (bothDirtOrGrass) {
				return true;
			}

			// bdc:410: lit -> unlit is allowed, the reverse is not (old distinct IDs).
			if (autoHarvestBlock == Blocks.REDSTONE_ORE && block == Blocks.REDSTONE_ORE) {
				return autoHarvestState.getValue(net.minecraft.world.level.block.RedStoneOreBlock.LIT)
						|| !target.getValue(net.minecraft.world.level.block.RedStoneOreBlock.LIT);
			}

			if (block != autoHarvestBlock) {
				return false;
			}

			if (target.equals(autoHarvestState)) {
				return true;
			}

			for (Block mustMatch : METADATA_MUST_MATCH) {
				if (mustMatch == block) {
					return false;
				}
			}

			return true;
		}

		clearAutoHarvestMode();
		return false;
	}

	// ---------- canonical bdc:439-466 (AUM) ----------

	/** canonical {@code bdc:439-443}。 */
	public static void setListeningForAutoUseMode() {
		listeningForAutoUseModeClick = true;
		listeningForAutoHarvestModeClick = false;
		cancelAutoUseModeOnNextClick = false;
	}

	/** canonical {@code bdc:445-448}：{@code EnumItemInUseAction.isIngestion()} = EAT/DRINK。 */
	public static boolean isItemStackEligibleForAUM(ItemStack itemStack) {
		if (itemStack == null || itemStack.isEmpty()) {
			return false;
		}

		ItemUseAnimation action = itemStack.getUseAnimation();
		return action == ItemUseAnimation.EAT || action == ItemUseAnimation.DRINK;
	}

	/** canonical {@code bdc:450-457}。 */
	public static boolean setAutoUseMode(ItemStack itemStack) {
		autoUseModeItem = isItemStackEligibleForAUM(itemStack) ? itemStack.getItem() : null;
		listeningForAutoUseModeClick = false;
		cancelAutoUseModeOnNextClick = false;
		clearAutoHarvestMode();
		return autoUseModeItem != null;
	}

	/** canonical {@code bdc:459-461}。 */
	public static boolean inAutoUseMode() {
		return autoUseModeItem != null;
	}

	/** canonical {@code bdc:463-466}。 */
	public static void clearAutoUseMode() {
		autoUseModeItem = null;
		cancelAutoUseModeOnNextClick = false;
	}

	public static void setCancelAutoUseModeOnNextClick(boolean value) {
		cancelAutoUseModeOnNextClick = value;
	}

	public static void setCancelAutoHarvestOnNextClick(boolean value) {
		cancelAutoHarvestOnNextClick = value;
	}

	public static void setListeningForAutoUseModeClick(boolean value) {
		listeningForAutoUseModeClick = value;
	}
}
