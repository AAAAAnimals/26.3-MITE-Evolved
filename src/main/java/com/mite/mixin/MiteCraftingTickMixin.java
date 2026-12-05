package com.mite.mixin;

import com.mite.content.MiteCraftingTier;
import com.mite.food.MiteFoodData;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 持续制作（{@code MITEContainerCrafting.onUpdate:60-105}）：玩家按住结果槽（{@code crafting_proceed}）
 * 且有食物能量时，每 tick 递增 {@code crafting_ticks}；达 {@code crafting_period} 时消耗合成格并产出，
 * 再扣经验费用（{@code crafting_experience_cost}，&gt;0 则停止持续）。
 *
 * <p>{@code ServerPlayer.tick} calls the active menu's logic method before its primary broadcast.
 * Arbitrary {@code broadcastChanges()} calls only synchronize; they never advance crafting.
 * The existing server maturation adapter remains in use; R196's client-authoritative protocol is separate.
 *
 * <p>本 mixin 在 {@code clicked} 的 HEAD 分支里 {@code ci.cancel()}（结果槽点击只启动/继续持续制作，不立即取出），
 * 因此**不要**在这些分支里手动 {@code MiteMenuPlayerContext.pop()}：菜单玩家上下文（当 tick 内 click 用的
 * {@code ThreadLocal}）由 {@code AbstractContainerMenuMixin} 用 MixinExtras {@code @WrapMethod} 的 {@code finally}
 * 释放，取消路径同样会执行；那边 javadoc 说明了为什么不能用 HEAD push + RETURN pop 配对。
 */
@Mixin(AbstractContainerMenu.class)
public class MiteCraftingTickMixin {
	/** R196 {@code wd.onSlotClicked}：点击结果槽只启动持续制作（{@code crafting_proceed=true}），不立即取出。 */
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void mite$startContinuousCraft(int slotIndex, int button, ContainerInput input, Player player, CallbackInfo ci) {
		if (slotIndex != 0
				|| !((Object) this instanceof MiteCraftingTier tier)
				|| !((Object) this instanceof AbstractCraftingMenu menu)) {
			return;
		}

		if (menu.getSlot(0).getItem().isEmpty()) {
			return;
		}

		// canonical wd.java:188-228：**只有 button 0（左键/Shift）**才设 crafting_proceed；
		// button 1（右键）只尝试切换结果，绝不会从空闲状态启动持续制作（SF-0039）。
		if (button != 0) {
			ci.cancel();
			return;
		}

		// canonical wd.onSlotClicked:192-194 —— canPlayerCraftItem 未过则不启动。
		if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
			if (!com.mite.content.MiteCraftingGate.canPlayerCraft(menu, player)) {
				ci.cancel();
				return;
			}

			tier.mite$setCraftingProceed(true);
			ci.cancel();
		}
	}

	@org.spongepowered.asm.mixin.Unique
	public void mite$tickCraftingLogic() {
		if (!((Object) this instanceof MiteCraftingTier tier) || !((Object) this instanceof AbstractCraftingMenu menu)) {
			return;
		}
        if (tier.mite$isSupplementTransaction()) return;

		Player player = ((AbstractCraftingMenuAccessor) menu).mite$owner();

		if (player == null || player.level().isClientSide()) {
			return;
		}

		// MITEContainerCrafting:62-78 rechecks the affordable index each tick, before maturation.
		com.mite.content.MiteCraftingGate.updateState(menu, player);
		if (!com.mite.content.MiteCraftingGate.canPlayerCraft(menu, player)) {
			tier.mite$setCraftingProceed(false);
			tier.mite$setCraftingTicks(0);
		}
		Slot result = menu.getSlot(0);
		ItemStack output = result.getItem();

		if (output.isEmpty()) {
			tier.mite$setCraftingProceed(false);
			tier.mite$setCraftingTicks(0);
			return;
		}

		if (!tier.mite$isCraftingProceed()) {
			return;
		}

		// canonical MITEContainerCrafting.onUpdate:93: require hasFoodEnergy; no ingestion-permission gate.
		boolean hasEnergy = player.getFoodData() instanceof MiteFoodData food && food.mite$stats().hasFoodEnergy();

		if (!hasEnergy) {
			return;
		}

		// MITEContainerCrafting:80-90 is client-only; R196W10CraftingFXClientMixin now owns
		// its entity RNG and Packet90 initiation. The server only relays that existing payload.

		int ticks = tier.mite$getCraftingTicks() + 1;

		if (ticks < tier.mite$getCraftingPeriod()) {
			tier.mite$setCraftingTicks(ticks);
			return;
		}

		// Recheck at completion: XP/materials may have changed during the crafting period.
		if (!com.mite.content.MiteCraftingGate.canPlayerCraft(menu, player)) {
			tier.mite$setCraftingProceed(false);
			tier.mite$setCraftingTicks(0);
			return;
		}
		int cost = tier.mite$getCraftingExperienceCost();
		ItemStack crafted = output.copy();
        var slotResult = tier.mite$getSlotCraftingResult();
        var currentResult = tier.mite$getCurrentCraftingResult();
        if (slotResult != null && (slotResult.kind() == com.mite.content.MiteCraftingResult.Kind.LEATHER_REPAIR
                || (currentResult != null
                    && (currentResult.kind() == com.mite.content.MiteCraftingResult.Kind.LEATHER_REPAIR
                        || (currentResult.kind() == com.mite.content.MiteCraftingResult.Kind.LEATHER_DYE
                            && currentResult.recipe() == null))))) {
            // Snapshot BEFORE removeItem: each removal synchronously refreshes CURRENT/SLOT.
            // Holder-less R196 dye aliases must not use host onTake's copy-all-inputs remainder.
            int consumption = slotResult.consumption();
            tier.mite$setSupplementTransaction(true);
            try {
                com.mite.content.MiteW10CraftingTake.take(menu, player, crafted, consumption);
                if (cost > 0) {
                    player.giveExperiencePoints(-cost);
                    tier.mite$setCraftingProceed(false);
                }
                tier.mite$setCraftingTicks(0);
            } finally {
                tier.mite$setSupplementTransaction(false);
            }
            return; // take already did callback, achievement, delivery and consumption. Never host onTake.
        }
		// wd:104–139: charge output coins, deliver output, then consume inputs and reclaim XP.
		if (crafted.getItem() instanceof com.mite.content.MiteCoinItem coin) {
			com.mite.content.MiteXpSounds.withoutSound(
					() -> player.giveExperiencePoints(-coin.experienceValue() * crafted.getCount()));
		}
		var matrix = ((AbstractCraftingMenuAccessor) menu).mite$craftSlots();
		int reclaimed = 0;
		for (int i = 0; i < matrix.getContainerSize(); i++) {
			if (matrix.getItem(i).getItem() instanceof com.mite.content.MiteCoinItem coin) {
				reclaimed += coin.experienceValue();
			}
		}
        // wd:106-108: the item callback and MITE achievements precede inventory delivery.
        crafted.onCraftedBy(player, crafted.getCount());
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            com.mite.content.MiteAchievementGrant.onCraft(serverPlayer, crafted);
        }
		ItemStack delivery = crafted.copy();
		if (!player.getInventory().add(delivery)) player.drop(delivery, false, net.minecraft.util.Prediction.PREDICTED);
		result.onTake(player, crafted);
		if (reclaimed > 0) {
			// canonical wd:137-139 `addExperience(xp_reclaimed, true, false)` ⇒ **音效在 addExperience 内**
			// （random.orb，音量 0.1、音高 0.5F*((nextFloat-nextFloat)*0.7F+1.8F)）；由 R196XpSoundMixin 统一播，
			// 端口不得在此自播（会与其双播）。
			player.giveExperiencePoints(reclaimed);
		}

		if (cost > 0) {
			// SF-0040（2026-10-25）：canonical 的品质制作扣费走 `uf.s(int, boolean, boolean)`（{@code uf.java:1777-1790}
			// → {@code ka.java:919-925}），**不抑制音效** ⇒ 经验为负时播放 `random.level_drain`；
			// 端口原先用 {@code MiteXpSounds.withoutSound} 静音，属多做的静默，已按 canonical 去掉。
			player.giveExperiencePoints(-cost);
			tier.mite$setCraftingProceed(false);
		}

		tier.mite$setCraftingTicks(0);
	}

	/**
	 * canonical {@code bcw:1336} (the client-side {@code crafting_ticks} is written by a network packet) -- O-242
	 * RS-013: the port needs this S2C channel, otherwise the client always reads 0 and the R196 progress arrow
	 * ({@code axk:26-28} / {@code axv:55-57}) can never be drawn. Sent only when (ticks, period) changes, which
	 * includes the (0, 0) reset at the end of a craft.
	 */
	@org.spongepowered.asm.mixin.Unique
	private int mite$sentTicks = -1;
	@org.spongepowered.asm.mixin.Unique
	private int mite$sentPeriod = -1;
	@org.spongepowered.asm.mixin.Unique
	private int mite$sentCost = -1;
	@org.spongepowered.asm.mixin.Unique
	private int mite$sentQuality = -1;

	@Inject(method = "broadcastChanges", at = @At("RETURN"))
	private void mite$syncCraftingProgress(CallbackInfo ci) {
		if (!((Object) this instanceof MiteCraftingTier tier)) {
			return;
		}

		int ticks = tier.mite$getCraftingTicks();
		int period = tier.mite$getCraftingPeriod();

		int cost = tier.mite$getCraftingExperienceCost();
		int quality = tier.mite$getCraftingQualityIndex();
		if (ticks == this.mite$sentTicks && period == this.mite$sentPeriod
				&& cost == this.mite$sentCost && quality == this.mite$sentQuality) {
			return;
		}

		Player owner = ((AbstractCraftingMenuAccessor) this).mite$owner();

		if (!(owner instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
			return;
		}

		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
				new com.mite.content.MiteCraftingProgressPayload(
						((AbstractContainerMenu) (Object) this).containerId, ticks, period, cost, quality));
		this.mite$sentTicks = ticks;
		this.mite$sentPeriod = period;
		this.mite$sentCost = cost;
		this.mite$sentQuality = quality;
	}
}
