package com.mite.mixin;

import com.mite.content.MiteCraftingTier;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #38/品质系统：合成格右键切换品质（canonical 见 {@code CraftingMenuMixin} 原注释）。
 *
 * <p><b>26.3 适配</b>：{@code clicked} 声明于 {@code AbstractContainerMenu:321}（{@code AbstractCraftingMenu} 仅继承），
 * 而 Mixin 的 {@code method=} **不解析父类** → 本 mixin 挂 {@code AbstractContainerMenu} 并以
 * {@code instanceof AbstractCraftingMenu} 限定（原实现整体自 {@link CraftingMenuMixin} 平移，逻辑未改）。
 */
// Explicit injector order precedes the generic button!=0 HEAD cancellation (default order 1000).
@Mixin(AbstractContainerMenu.class)
public abstract class MiteContainerMenuClickMixin {
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true, order = 900)
	private void mite$cycleCraftingQuality(int slotIndex, int buttonNum,
			net.minecraft.world.inventory.ContainerInput containerInput, Player player, CallbackInfo ci) {
		if (!(((Object) this) instanceof AbstractCraftingMenu self)) {
			return; // 仅背包/合成台共有的合成菜单
		}

		if (slotIndex != 0 || buttonNum != 1 || !(player instanceof com.mite.player.MitePlayerData data)
				|| !(player.level() instanceof ServerLevel level)) {
			return;
		}

		if (!(self instanceof MiteCraftingTier tier)) {
			return;
		}

		ItemStack result = self.getSlot(0).getItem();

		if (result.isEmpty()) {
			return;
		}

        // wd:315-326 then :210-213: fixed quality means exactly ONE result, with no range query.
        var slotResult = tier.mite$getSlotCraftingResult();
        if (slotResult != null && slotResult.qualityOverride() != null) {
            ci.cancel();
            return;
        }

		// canonical wd:207-228 tryIncrementCraftingResultIndex：品质物品走品质范围、符文石走子类型 0..15
		// （二者共用 wd.crafting_result_index）。符文石分支必须在此**真实运行路径**（clicked 声明于
		// AbstractContainerMenu；CraftingMenu 上的同名注入因 method= 不解析父类而 require=0 空转）。
		String metal = com.mite.content.MiteCraftingRules.runestoneMetal(result);

		if (metal != null) {
			int rune = com.mite.content.MiteCraftingRules.nextRunestoneIndex(tier.mite$getCraftingQualityIndex());
			ItemStack subtype = com.mite.content.MiteCraftingRules.runestoneSubtype(metal, rune);

			if (subtype == null) {
				// 该子类型物品尚未注册（物品层属主线12/C 窗）⇒ 不推进索引，避免循环卡死（已登记跨窗依赖）。
				ci.cancel();
				return;
			}

			tier.mite$setCraftingQualityIndex(rune);
			self.getSlot(0).set(subtype);
			// canonical wd:270-273：索引变化 ⇒ resetCraftingProgress()（bex:561-563 = crafting_ticks = 0）
			tier.mite$setCraftingTicks(0);
			// canonical wd:296：modifyStackForRightClicks 末尾无条件 updatePlayerCrafting（符文石无品质 ⇒ 费用 0）
			com.mite.content.MiteCraftingRules.updatePlayerCrafting(tier, player, data, subtype,
					com.mite.content.MiteQuality.AVERAGE, mite$recipeDifficulty(self));
			self.broadcastChanges();
			ci.cancel();
			return;
		}

		if (!com.mite.content.MiteItemQuality.hasQuality(result)) {
			return;
		}

		float difficulty = mite$recipeDifficulty(self);
		int[] range = com.mite.content.MiteCraftingGate.qualityRange(player, tier, result);
		int index = tier.mite$getCraftingQualityIndex();

		if (range[1] <= range[0]) {
			ci.cancel();
			return;
		}

		index = index + 1 <= range[1] ? index + 1 : range[0];
		tier.mite$setCraftingQualityIndex(index);
        tier.mite$setCraftingTicks(0);
		com.mite.content.MiteQuality.set(result, com.mite.content.MiteQuality.get(index));
		// canonical wd:299-311：写入品质后**立即**按新品质重算周期与经验费用
		com.mite.content.MiteCraftingRules.updatePlayerCrafting(tier, player, data, result,
				com.mite.content.MiteQuality.get(index), difficulty);
		self.broadcastChanges();
		ci.cancel();
	}

	/** wd:217/247 uses the stored SLOT result's difficulty, not a fresh ingredient sum. */
	@Unique
	private static float mite$recipeDifficulty(AbstractCraftingMenu self) {
        return ((MiteCraftingTier) self).mite$getCraftingSlotDifficulty();
	}
}
