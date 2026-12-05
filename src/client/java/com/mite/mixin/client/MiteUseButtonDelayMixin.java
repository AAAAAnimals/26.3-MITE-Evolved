package com.mite.mixin.client;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * R196 右键「使用」按钮节流（{@code bdc.setUseButtonDelay:332-336} + {@code useButtonEnabled:342-354}）。
 *
 * <p>R196 每次右键动作后把 {@code use_button_unlock_ms} 设为 {@code now + 500ms}，在下一次右键前
 * {@code atv:1173} 用 {@code useButtonEnabled()} 拒绝（{@code atv:1164-1175}）。现代等价为
 * {@code Minecraft.startUseItem()} 起始的 {@code this.rightClickDelay = 4}（4 tick ≈ 200ms，见 {@code tick()} 每 tick 递减）。
 * 本 mixin 把该常量改为 {@code 10}（10 tick = 500ms）。
 *
 * <p><b>登记（适配/未接）</b>：① R196 以**墙钟毫秒**计时，现代以 tick；10 tick=500ms 在 20 TPS 下等值；
 * ② R196 仅在**动作成功/自动切换**后才置延迟（{@code atv:1211-1216/1223-1224}），现代在 {@code startUseItem}
 * 起始即置（含空操作）。
 *
 * <p><b>已接</b>：进食/饮水 1000ms 门（{@code bdc:356-358}/{@code bdi:326-336}/{@code uf:2491}）→
 * {@link MiteIngestionDelayMixin}（置门）+ {@link MiteIngestionGateMixin}（门控 {@code MultiPlayerGameMode.useItem}）。
 * <b>未接（登记）</b>：{@code setUseButtonDelayOverride(10)}（{@code atv:1213}，仅自动使用模式 {@code inAutoUseMode} 下触发；
 * 端口无自动使用/自动收割模式）——最小续接点见 {@code RESOURCE-USE.md}。
 */
// 2026-10-13: atv:1213 setUseButtonDelayOverride(10) (q.v. uf.bv():202-204 == xj tool) is now wired via
// mite$detectBlockingUseAction + mite$useButtonDelay (0 tick for tools, 10 tick base otherwise).
@Mixin(Minecraft.class)
public class MiteUseButtonDelayMixin {
	/** R196 {@code uf.bv():202-204}：手持物品非空且其使用动作 == {@code BLOCK}（{@code atv:1212} 门）。 */
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$blockUseAction;

	@org.spongepowered.asm.mixin.injection.Inject(method = "startUseItem", at = @At("HEAD"))
	private void mite$detectBlockingUseAction(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;
		// J1-12：uf.bv():202-204 = br()（itemInUse != null，正在使用中）&& 动作 BLOCK（xj 工具基类:216）。
		this.mite$blockUseAction = self.player != null
				&& self.player.isUsingItem()
				&& !self.player.getMainHandItem().isEmpty()
				&& (com.mite.content.MiteToolStats.of(self.player.getMainHandItem()) != null
						|| self.player.getMainHandItem().getUseAnimation() == net.minecraft.world.item.ItemUseAnimation.BLOCK);
	}
	/**
	 * canonical {@code atv:1160-1170}（右键分支 `button == 1`）：
	 * <pre>
	 * if (this.right_click_counter > 0) return;
	 * if (this.u.R.e) return;                       // 按住左键 ⇒ 不使用
	 * if (this.c.g > 0.0F) {                        // ★ 正在挖掘（字段 g = 破坏进度 0..1，bdc:8）
	 *    if (this.tryAutoSwitchOrRestock()) this.c.setUseButtonDelay();
	 *    return;                                    // ★ 不使用物品
	 * }
	 * </pre>
	 * ⇒ 「**正在挖掘**时右键不触发物品使用**，仅尝试自动切换/补货」。
	 *
	 * <p>端口判定：`MultiPlayerGameMode.isDestroying():565` ≈ {@code c.g > 0}。
	 * **登记（适配）**：现代无「破坏进度」数值，`isDestroying` 在**起始**即为 true（R196 `g>0` 需先累积一次伤害 ⇒ 首 tick 差）；
	 * 现代该字段语义为「正在破坏中」而非「进度>0」。
	 */
	@org.spongepowered.asm.mixin.injection.Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196MiningSuppressesUse(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;

		if (self.player == null || self.gameMode == null) {
			return;
		}

		if (self.gameMode.isDestroying()
				&& ((MultiPlayerGameModeAccessor) (Object) self.gameMode).mite$getDestroyProgress() > 0.0F) {   // atv:1164 this.c.g > 0.0F
			// atv:1165-1167 = tryAutoSwitchOrRestock():1118-1126（手持空 + last_used_item + autoStockEnabled）
			if (self.player.getInventory().getSelectedItem().isEmpty()
					&& !com.mite.client.MiteUseButtonDelay.lastUsedItem().isEmpty()
					&& com.mite.client.MiteUseButtonDelay.autoStockEnabled()) {
				com.mite.client.MiteUseButtonDelay.setItemSwitchOrRestockPending(true);
				com.mite.client.MiteUseButtonDelay.setUseButtonDelay();
			}

			ci.cancel();   // atv:1169 return（不使用物品）
		}
	}

	/** 4 tick(200ms) → 10 tick(500ms)：R196 {@code bdc.setUseButtonDelay} 的 500ms。 */
	@ModifyConstant(method = "startUseItem", constant = @Constant(intValue = 4))
	private int mite$useButtonDelay(int original) {
		// R196 atv:1212-1216: bv() == BLOCK 使用动作 -> setUseButtonDelayOverride(10) (10ms < 1 tick => 0 tick);
		// atv:1203-1213: AUM 引起的右键（!S.e && inAutoUseMode）同样 override(10)。
		return (this.mite$blockUseAction || com.mite.client.MiteAutoUseMode.inAutoUseMode()) ? 0 : 10;
	}

	/**
	 * R196 {@code uf:2611-2614}（成功放置方块 → {@code setUseButtonDelayOverride(250)}）与
	 * {@code yb:61-63}（锄成功翻土 → {@code setUseButtonDelayOverride(200)}）。
	 *
	 * <p>端口以 tick 近似：锄 → 4 tick(200ms)、方块放置 → 5 tick(250ms)；其余保持基础 10 tick(500ms)。
	 * 仅在 {@code useItemOn} 返回 {@code Success} 时生效（R196 亦仅动作成功后置）。
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
			method = "startUseItem",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
	private net.minecraft.world.InteractionResult mite$useButtonOverride(
			net.minecraft.client.multiplayer.MultiPlayerGameMode gameMode,
			net.minecraft.client.player.LocalPlayer player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hitResult,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.world.InteractionResult> original) {
		net.minecraft.world.InteractionResult result = original.call(gameMode, player, hand, hitResult);

		if (result instanceof net.minecraft.world.InteractionResult.Success) {
			net.minecraft.world.item.ItemStack item = player.getItemInHand(hand);
			com.mite.content.MiteToolStats.Tool tool = com.mite.content.MiteToolStats.of(item);

			// R196 `yb`(锄) && 翻土成功 → setUseButtonDelayOverride(200)；注意 `mite:*_scythe` 亦走 properties.hoe，
			// 但 R196 镰刀不在 `yb` → 仅 type=="hoe" 命中。
			if (tool != null && "hoe".equals(tool.type())) {
				((MinecraftAccessor) (Object) this).mite$setRightClickDelay(4); // R196 yb:63 → 200ms
			} else if (item.getItem() instanceof net.minecraft.world.item.BlockItem) {
				((MinecraftAccessor) (Object) this).mite$setRightClickDelay(5); // R196 uf:2614 → 250ms
			}
		}

		// atv:1208-1224: rejected block placement performs no action and spends no cooldown.
		if (!result.consumesAction() && player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
			((MinecraftAccessor) (Object) this).mite$setRightClickDelay(0);
		}
		return result;
	}

	/**
	 * R196 {@code atv:1164-1169}：手持空、{@code last_used_item != null} 且 {@code autoStockEnabled()} 时，
	 * {@code tryAutoSwitchOrRestock()} 置 pending 并 `setUseButtonDelay()`，且**不执行本次使用**（`return`）。
	 *
	 * <p><b>登记（适配）</b>：R196 该分支前置 `this.c.g > 0.0F`（右键保持计时）未建模；端口以「手持为空」为门。
	 */
	// J1-11：atv:1222-1224 仅当 filter.allowsNoActions()（无任何方块/实体/物品交互）时才补货；宿主 startUseItem 仅在无交互时走到 TAIL。
	@org.spongepowered.asm.mixin.injection.Inject(method = "startUseItem", at = @At("TAIL"))
	private void mite$tryAutoSwitchOrRestock(
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;
		net.minecraft.client.player.LocalPlayer player = self.player;

		if (player == null) {
			return;
		}

		if (player.getInventory().getSelectedItem().isEmpty()
				&& !com.mite.client.MiteUseButtonDelay.lastUsedItem().isEmpty()
				&& com.mite.client.MiteUseButtonDelay.autoStockEnabled()) {
			com.mite.client.MiteUseButtonDelay.setItemSwitchOrRestockPending(true);
			com.mite.client.MiteUseButtonDelay.setUseButtonDelay();
		}
	}
}
