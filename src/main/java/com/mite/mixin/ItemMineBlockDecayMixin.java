package com.mite.mixin;

import com.mite.content.MitePortableBlocks;
import com.mite.content.MiteToolStats;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 工具**方块破坏耐久消耗**（{@code xj.onBlockDestroyed:195-205} → {@code xj.getToolDecayFromBreakingBlock:161-169}）。
 *
 * <p>原版仅当**全部**满足才扣损：物品可损坏、**非便携方块**、**非创造**、{@code hardness > 0}、**工具层 {@code getStrVsBlock > 1.0F}**；
 * 否则 {@code return false}（不扣损）。现代 {@code Item.mineBlock:273-283} 对带 {@code TOOL} 组件的物品无条件
 * {@code hurtAndBreak(tool.damagePerBlock())}（多数=1），故须在 MITE 工具上**取消原版**并显式判定：条件不满足 → 0（**不跌回现代扣 1**）。
 *
 * <p>便携方块（{@code block.isPortable}）：{@code xj:198} 豁免工具损耗，由
 * {@link MitePortableBlocks#isPortable} 判定（与 {@code xj.onBlockDestroyed} 语义一致）。
 */
@Mixin(Item.class)
public class ItemMineBlockDecayMixin {
	@Inject(method = "mineBlock", at = @At("HEAD"), cancellable = true)
	private void mite$r196BlockDecay(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner,
			CallbackInfoReturnable<Boolean> cir) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);

		if (tool == null) {
			return; // 非 MITE 工具：走原版
		}

		boolean eligible = false;

		if (!level.isClientSide()) {
			boolean creative = owner instanceof Player player && player.isCreative();
			float hardness = state.getDestroySpeed(level, pos);

			// R196 xj.onBlockDestroyed:197-201 前置条件（保留原 !(x<=y) 比较以保持 NaN 语义）。
			eligible = stack.isDamageableItem()
					&& !MitePortableBlocks.isPortable(level, owner, pos, state)
					&& !creative
					&& !(hardness <= 0.0F)
					&& !(MiteToolStats.miningSpeed(tool, state) <= 1.0F);

			if (eligible) {
				int amount = MiteToolStats.blockDecayAmount(tool, state, hardness);

				if (amount > 0) {
					stack.hurtAndBreak(amount, owner, EquipmentSlot.MAINHAND);
				}
			}
		}

		// canonical ItemMattock:43-55 / ItemScythe:37-47 / yb:90-100：hoe/mattock/scythe 破坏**成熟且有效**的作物时，
		// `Math.random() < getEnchantmentLevelFraction(aau.fertility, held)` ⇒ `aof.setFertilized(x, y-1, z, true)`
		// （aof:187-192 = 置农田 bit8 + manure FX）。canonical 用 `Math.random()`（非世界随机），作物门为 `instanceof anr`。
		if (!level.isClientSide() && owner instanceof Player
				&& ("hoe".equals(tool.type()) || "mattock".equals(tool.type()) || "scythe".equals(tool.type()))
				&& state.getBlock() instanceof net.minecraft.world.level.block.CropBlock
				&& MiteToolStats.isEffective(tool, state)
				&& !com.mite.content.MiteCropState.isDead(state)
				&& state.getValue(net.minecraft.world.level.block.CropBlock.AGE) >= 7
				&& Math.random() < com.mite.content.MiteEnchantments.levelFraction(stack, "mite:fertility", 5)) {
			BlockPos below = pos.below();
			BlockState soil = level.getBlockState(below);
			if (soil.is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
				level.setBlock(below, com.mite.content.MiteFarmland.setFertilized(soil, true), 2);
			}
		}

		// MITE 工具一律取消原版（不跌回现代固定扣损）；返回原版 onBlockDestroyed 语义：进入扣损分支→true，否则 false
		// （现代 ItemStack.mineBlock:561-565 与 R196 jw:150-155 均据返回值计 ITEM_USED；勿以实际是否掉耐久为布尔值）。
		cir.setReturnValue(eligible);
	}
}
