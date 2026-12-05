package com.mite.mixin.client;

import com.mite.client.MiteAutoUseMode;
import com.mite.food.MiteFoodData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #4：R196「自动使用/自动收割模式」**输入接线**（canonical {@code atv:1770-1803} 左+右键和弦 +
 * {@code atv:1149-1152} 监听态左键吞掉 + {@code atv:1750-1752/1429} 清除 + {@code atv:1213} 10ms override）。
 *
 * <pre>
 * atv:1770  (R.e &amp;&amp; S.e) { AHM 监听 + 指向方块 → setAutoHarvestMode ; AUM 监听 → setAutoUseMode(手持) }
 * atv:1778  (R.e)          { cancelAHM? clear : setListeningForAutoHarvestMode ; cancelAUM? clear }
 * atv:1788  (S.e)          { 手持非方块物品或具使用动作 → setListeningForAutoUseMode }
 * atv:1792  else inAutoUseMode → cancel_auto_use_mode_on_next_click = true
 * atv:1796  !R.e → W=0 + cancel_auto_harvest_on_next_click = true
 * atv:1801  !S.e → listening_for_auto_use_mode_click = false
 * atv:1149  [左键分支] listening_AUM &amp;&amp; 手持可摄入 → W=5; return   // 吞掉本次左键（防误击）
 * atv:1429  切物品 ≠ auto_use_mode_item → clearAutoUseMode
 * atv:1750  auto_harvest_block 过期 → clearAutoHarvestMode
 * atv:1732  !GUI && (S.e || inAutoUseMode) && !br() → c(1)   // AUM 时持续右键（自动重复使用）
 * </pre>
 *
 * <p><b>登记（未接/待实测）</b>：① {@code atv:1203-1206 RightClickFilter.setExclusive(4)} **已接**（2026-10-16 roll13b：
 * {@code mite$r196AumSkipBlockActivation}/{@code mite$r196AumSkipEntityInteraction} —— AUM 引起的右键仅进食，见下）；
 * ② {@code avj:124-131} 手持槽高亮未接；③ {@code this.W = 5} 计数未建模；
 * ④ {@link #mite$autoUseRepeat} 仅当**未按住右键**时补发（原版路径已处理按住情形）⇒ 不双发（登记，适配）。
 * 本 mixin 置于 **`required:false`** 配置（{@code mite.createworld.mixins.json}）⇒ 失败只告警、不崩客户端。
 */
@Mixin(Minecraft.class)
public abstract class MiteAutoUseModeMixin {
	@org.spongepowered.asm.mixin.Shadow
	protected int missTime;

	@org.spongepowered.asm.mixin.Shadow
	private void startUseItem() {
		throw new AssertionError();
	}

	@org.spongepowered.asm.mixin.Shadow
	private void continueAttack(boolean down) {
		throw new AssertionError();
	}

	/** canonical {@code atv:1770-1803}（`u.R`=attack 键、`u.S`=use 键）。 */
	@Inject(method = "handleKeybinds", at = @At("TAIL"))
	private void mite$autoUseHarvestChord(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		if (self.player == null || self.level == null || self.gui.screen() != null) {
			return;
		}

		boolean attack = self.options.keyAttack.isDown();
		boolean use = self.options.keyUse.isDown();

		if (attack && use) {
			if (MiteAutoUseMode.listeningForAutoHarvestModeClick()
					&& self.hitResult != null && self.hitResult.getType() == HitResult.Type.BLOCK) {
				MiteAutoUseMode.setAutoHarvestMode(
						self.level.getBlockState(((BlockHitResult) self.hitResult).getBlockPos()));
			}

			if (MiteAutoUseMode.listeningForAutoUseModeClick()) {
				MiteAutoUseMode.setAutoUseMode(self.player.getMainHandItem());
			}
		} else if (attack) {
			if (MiteAutoUseMode.cancelAutoHarvestOnNextClick()) {
				MiteAutoUseMode.clearAutoHarvestMode();
			} else {
				MiteAutoUseMode.setListeningForAutoHarvestMode();
			}

			if (MiteAutoUseMode.cancelAutoUseModeOnNextClick()) {
				MiteAutoUseMode.clearAutoUseMode();
			}
		} else if (use) {
			ItemStack held = self.player.getMainHandItem();

			// atv:1789：非方块物品，或具使用动作 → 允许 AUM 监听。
			if (!held.isEmpty() && (!(held.getItem() instanceof BlockItem)
					|| held.getUseAnimation() != ItemUseAnimation.NONE)) {
				MiteAutoUseMode.setListeningForAutoUseMode();
			}
		} else if (MiteAutoUseMode.inAutoUseMode()) {
			MiteAutoUseMode.setCancelAutoUseModeOnNextClick(true);
		}

		if (!attack) {
			MiteAutoUseMode.setCancelAutoHarvestOnNextClick(true);
		}

		if (!use) {
			MiteAutoUseMode.setListeningForAutoUseModeClick(false);
		}
	}

	/** Canonical atv:1149-1152: swallow the initial left click while selecting AUM food. */
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mite$autoUseSwallowInitialAttack(
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		Minecraft self = (Minecraft) (Object) this;
		if (self.player != null && MiteAutoUseMode.listeningForAutoUseModeClick()
				&& MiteAutoUseMode.isItemStackEligibleForAUM(self.player.getMainHandItem())) {
			this.missTime = 5;
			cir.setReturnValue(false);
		}
	}

	/** canonical {@code atv:1149-1152}（左键分支）：AUM 监听中 + 手持可摄入 → 吞掉本次攻击。 */
	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void mite$autoUseSwallowAttack(boolean leftDown, CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		// atv:1754：`if (!h.br() && (R.e || !S.e)) this.a(0, ...)` —— 只按住右键（未按左键）时**不调用**挖掘续接
		// （不推进也不取消；AHM 续挖只在双键松开或按住左键时进行）。
		if (self.player != null && !self.options.keyAttack.isDown() && self.options.keyUse.isDown()
				&& MiteAutoUseMode.hasAutoHarvestBlock()) {
			ci.cancel();
			return;
		}

		if (self.player != null && MiteAutoUseMode.listeningForAutoUseModeClick()
				&& MiteAutoUseMode.isItemStackEligibleForAUM(self.player.getMainHandItem())) {
			// canonical atv:1149-1153：吞掉本次左键并把左键冷却 W 置 5（后续点击在 atv:1141 被挡）。
			// 现代等价：Minecraft.missTime（tick 内递减，>0 时攻击被抑制）。
			this.missTime = 5;
			ci.cancel();
		}
	}

	/**
	 * canonical {@code atv:1756-1765}（**自动挖掘的挖掘续接**）：
	 * <pre>
	 *   this.a(0, !isGuiOpen
	 *            &amp;&amp; (this.u.R.e || (this.t is block &amp;&amp; c.matchesAutoHarvestBlock(...)))
	 *            &amp;&amp; this.A);
	 * </pre>
	 * R196 的 {@code clickMouse(0, held)} 同时承担「开始挖掘」与「持续挖掘」；现代拆成
	 * {@code startAttack():1736} 与 {@code continueAttack(down):1710}，且 {@code Minecraft:2088} 只在
	 * {@code keyAttack.isDown()} 时传 {@code down=true}。AHM 的目标就是**不按左键也持续挖同类方块**
	 * ⇒ 这里把 {@code down} 参数在 AHM 命中时改成 {@code true}（不并发新版攻击冷却/取消逻辑，保持原版路径）。
	 *
	 * <p>门控对齐 canonical：GUI 关闭（{@code !isGuiOpen}）、鼠标被捕获（{@code this.A} 的现代等价）、
	 * 未在使用物品（{@code !this.h.br()} ⇒ {@code !player.isUsingItem()}）、未睡觉（{@code bdc:407 !inBed}），
	 * 且视线目标必须是方块；{@code hasFoodEnergy}/{@code usingItemGate} 由
	 * {@link MiteAutoUseMode#matchesAutoHarvestBlock} 内部按 {@code bdc:402-437} 判定。
	 */
	@ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
	private boolean mite$r196AutoHarvestContinue(boolean down) {
		boolean result = this.mite$r196AutoHarvestDown(down);

		// atv:1033-1035：clickMouse(0, par2=true) 且无 AUM ⇒ 刷新 last_auto_harvest_ms（真左键与 AHM 续挖都算）。
		if (result) {
			MiteAutoUseMode.refreshAutoHarvestTime();
		}

		return result;
	}

	@Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;missTime:I",
			opcode = org.objectweb.asm.Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER))
	private void mite$r196ChatAutoHarvest(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;
		if (!(self.gui.screen() instanceof ChatScreen) || self.isPaused() || self.player == null || self.gameMode == null
				|| !MiteAutoUseMode.hasAutoHarvestBlock() || MiteAutoUseMode.autoHarvestModeHasExpired()) {
			return;
		}

		this.missTime = 0;
		this.continueAttack(false);
	}

	@Unique
	private boolean mite$r196AutoHarvestDown(boolean down) {
		if (down) {
			return true;
		}

		Minecraft self = (Minecraft) (Object) this;

		boolean chatScreen = self.gui.screen() instanceof ChatScreen;
		if (self.player == null || self.level == null || self.gui.screen() != null && !chatScreen
				|| !self.mouseHandler.isMouseGrabbed() && !chatScreen || self.player.isUsingItem()) {
			return false;
		}

		if (self.hitResult == null || self.hitResult.getType() != HitResult.Type.BLOCK) {
			return false;
		}

		BlockState target = self.level.getBlockState(((BlockHitResult) self.hitResult).getBlockPos());
		boolean hasFoodEnergy = ((MiteFoodData) self.player.getFoodData()).mite$stats().hasFoodEnergy();

		return MiteAutoUseMode.matchesAutoHarvestBlock(target, hasFoodEnergy, true, self.player.isSleeping());
	}

	/**
	 * canonical {@code atv:1155-1175}（右键分支）：{@code if (u.R.e) return;}（按住左键 ⇒ 右键不使用物品，
	 * 和弦期间不会误放方块/开箱）；{@code c.g > 0}（正在挖掘）由 {@code MiteUseButtonDelayMixin} 处理；
	 * 其后 {@code this.c.clearAutoHarvestMode()}（真正执行右键动作即退出 AHM）。
	 */
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196RightClickGates(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		if (self.player == null || self.gameMode == null) {
			return;
		}

		if (self.options.keyAttack.isDown()) {
			ci.cancel();   // atv:1160-1162
			return;
		}

		if (!self.gameMode.isDestroying() && MiteAutoUseMode.hasAutoHarvestBlock()) {
			MiteAutoUseMode.clearAutoHarvestMode();   // atv:1172
		}
	}

	/** canonical {@code atv:1750-1752}（AHM 过期清除）+ {@code atv:1429}（切物品清 AUM）。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$autoUseHousekeeping(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		if (self.player == null) {
			return;
		}

		if (MiteAutoUseMode.hasAutoHarvestBlock() && MiteAutoUseMode.autoHarvestModeHasExpired()) {
			MiteAutoUseMode.clearAutoHarvestMode();
		}

		if (MiteAutoUseMode.inAutoUseMode()) {
			Item held = self.player.getMainHandItem().getItem();

			if (held != MiteAutoUseMode.autoUseModeItem()) {
				MiteAutoUseMode.clearAutoUseMode();
			}
		}
	}

	/**
	 * canonical {@code atv:1732}：{@code !isGuiOpen && (S.e || inAutoUseMode) && !br()} → {@code c(1)}
	 * —— AUM 时**持续右键**（自动重复使用）。适配：仅当**未按住右键**时补发（按住情形由原版路径处理，避免双发）。
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$autoUseRepeat(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		if (self.player == null || self.level == null || self.gui.screen() != null) {
			return;
		}

		if (!MiteAutoUseMode.inAutoUseMode() || self.options.keyUse.isDown()) {
			return;
		}

		if (self.player.getMainHandItem().getItem() != MiteAutoUseMode.autoUseModeItem()) {
			return;
		}

		if (((MinecraftAccessor) (Object) self).mite$getRightClickDelay() > 0) {
			return;
		}

		this.startUseItem();
	}

	/**
	 * canonical {@code atv:1203}：本次右键是否由**自动使用模式**引起（{@code !u.S.e && bdc.inAutoUseMode()}，
	 * {@code u.S} = 使用键）—— 即「未按住右键、由 AUM 自动补发的右键」。
	 */
	@Unique
	private boolean mite$r196ClickCausedByAum(Minecraft self) {
		return !self.options.keyUse.isDown() && MiteAutoUseMode.inAutoUseMode();
	}

	/**
	 * canonical {@code atv:1202-1206}：{@code click_caused_by_auto_use_mode ⇒ filter.setExclusive(4)}
	 * —— {@code RightClickFilter.INGESTION}（=4）**仅允许进食**：{@code allowsBlockActivation()=(4&1)!=0=false}、
	 * {@code allowsEntityInteraction()=(4&2)!=0=false}、{@code allowsOnItemRightClick()=(4&8)!=0=false}、
	 * {@code allowsIngestion()=(4&4)!=0=true}。
	 *
	 * <p>现代 {@code Minecraft.startUseItem:1819-1873} 每个手依次走 ENTITY（{@code gameMode.interact}）→
	 * BLOCK（{@code gameMode.useItemOn}）→ 物品使用（{@code gameMode.useItem}）。R196 该 filter 把前两者排除
	 * ⇒ 端口把这两处在 **AUM 引起的右键**下置 {@code PASS}（既不 Success 也不 Fail ⇒ 现代流程落到 {@code useItem}
	 * = 进食路径），与 canonical 同向；**普通右键（按住使用键）不受影响**（{@code !S.e} 门）。
	 */
	@WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult mite$r196AumSkipBlockActivation(MultiPlayerGameMode gameMode, LocalPlayer player,
			InteractionHand hand, BlockHitResult blockHit, Operation<InteractionResult> original) {
		if (this.mite$r196ClickCausedByAum((Minecraft) (Object) this)) {
			return InteractionResult.PASS;   // atv:1205 filter.setExclusive(4) ⇒ 不允许方块激活
		}

		return original.call(gameMode, player, hand, blockHit);
	}

	/** {@code atv:1205 filter.setExclusive(4)} 的**实体交互**侧（{@code allowsEntityInteraction()=false}）。 */
	@WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult mite$r196AumSkipEntityInteraction(MultiPlayerGameMode gameMode, Player player, Entity entity,
			EntityHitResult entityHit, InteractionHand hand, Operation<InteractionResult> original) {
		if (this.mite$r196ClickCausedByAum((Minecraft) (Object) this)) {
			return InteractionResult.PASS;   // atv:1205 filter.setExclusive(4) ⇒ 不允许实体交互
		}

		return original.call(gameMode, player, entity, entityHit, hand);
	}
}
