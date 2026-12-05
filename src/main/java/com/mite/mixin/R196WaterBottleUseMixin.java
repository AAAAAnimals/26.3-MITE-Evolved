package com.mite.mixin;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteCauldronInteraction;
import com.mite.content.MiteFarmland;
import com.mite.content.MiteMycelium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code yp.onItemRightClick:102-132} 的水瓶分支（03-06）。
 *
 * <pre>
 * yp:102  if (isBottleOfWater(player.getHeldItemStack())) {
 * yp:105     if (rc.getNeighborOfBlockHit() == aqz.aw) {            // aqz.aw = fire
 * yp:107        rc.world.douseFire(...); convertOneOfHeldItem(new ye(bv));   // bv = glass bottle
 * yp:119     if (block instanceof anr || block instanceof aqq || block == aqz.ak) { 下方; face = TOP; }
 * yp:124     if (block == aqz.aF && face == TOP && aof.fertilize(...)) { convertOneOfHeldItem(bv); }
 * </pre>
 *
 * <p>端口映射：现代 {@code PotionItem.useOn} 只处理「水→泥」（{@code CONVERTIBLE_TO_MUD}），缺 R196 的灭火与浇地两支；
 * 本 mixin 在 HEAD 跑R196灭火/植物重定向/成功浇地分支；其余水瓶目标返回PASS，禁止现代水变泥。
 * 浇地复用端口既有实现 {@link MiteFarmland#water}（= {@code aof.water:198-209}）与
 * {@link MiteAncientMetalBucket#waterEvaporationInHellFX}（= {@code aof.fertilize:238-244} 的下界蒸发 FX），
 * 与 {@code MiteBowlItem} 的水碗分支同一套。只补调用点与 FX，不改任何数值/饥饿逻辑。
 *
 * <p>接口适配：R196 用一次 {@code getSelectedObject} 同时取得命中块/相邻块/面；现代 {@code useOn} 直接给
 * {@code clickedPos} + {@code clickedFace}，相邻块 = {@code pos.relative(face)}，等价。
 */
@Mixin(PotionItem.class)
public class R196WaterBottleUseMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196WaterBottleUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack held = context.getItemInHand();
		PotionContents contents = held.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);

		if (!contents.is(Potions.WATER)) {
			return;
		}

		Player player = context.getPlayer();

		if (player == null) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}

		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockPos neighbor = pos.relative(context.getClickedFace());

		// 优先级 ①：炼药锅（R196 anj:109-146 注水/取水段）。水瓶或玻璃瓶点炼药锅一律先交给
		// MiteCauldronInteraction.interact，避免被下面的 ②③ 截断。
		if (level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
				&& (MiteCauldronInteraction.isWaterBottle(held) || held.is(Items.GLASS_BOTTLE))) {
			InteractionResult cauldron = MiteCauldronInteraction.interact(level.getBlockState(pos), level, pos, player,
					context.getHand(), held);

			if (cauldron.consumesAction()) {
				cir.setReturnValue(cauldron);
				return;
			}
		}

		// yp:105-112: the block adjacent to the hit face is fire -> douseFire + convert to glass bottle.
		if (level.getBlockState(neighbor).is(Blocks.FIRE)) {
			if (!level.isClientSide()) {
				MiteAncientMetalBucket.douseFire(level, neighbor, player);
				mite$r196ConvertWaterBottle(context, player, held, true);
			}

			// Conversion is complete. ItemStack's automatic USE_REMAINDER would add another bottle
			// and can replace the single converted hand with the now-empty original water stack.
			cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
			return;
		}

		// A-343 / yp:119-122: crops, stems, and specifically brown mushroom redirect below and force TOP.
		BlockPos farmPos = pos;
		Direction farmFace = context.getClickedFace();
		var hitState = level.getBlockState(pos);
		if (hitState.getBlock() instanceof net.minecraft.world.level.block.CropBlock
				|| hitState.getBlock() instanceof net.minecraft.world.level.block.StemBlock
				|| hitState.getBlock() instanceof net.minecraft.world.level.block.AttachedStemBlock
				|| hitState.is(Blocks.BROWN_MUSHROOM)) {
			farmPos = pos.below();
			farmFace = Direction.UP;
		}

		// A-342 / aof:237-251: only a successful fertilize converts the bottle.
		var farmState = level.getBlockState(farmPos);
		if (farmFace == Direction.UP && farmState.is(Blocks.FARMLAND)) {
			boolean success;
			if (level instanceof ServerLevel server) {
				if (server.dimension() == Level.NETHER) {
					MiteAncientMetalBucket.waterEvaporationInHellFX(server, farmPos.above());
					success = true;
				} else {
					success = MiteFarmland.water(server, farmPos);
					if (success) MiteMycelium.checkForMyceliumConditions(server, farmPos, player);
				}
				if (success) mite$r196ConvertWaterBottle(context, player, held, false);
			} else {
				// Canonical water() predicts success without writing client world state.
				success = level.dimension() == Level.NETHER
						|| farmState.getValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE) < 7;
			}
			cir.setReturnValue(success ? InteractionResult.SUCCESS.withoutItem() : InteractionResult.PASS);
			return;
		}

		// A-344 player entry: R196 has no water-to-mud branch. Never fall through to PotionItem.useOn.
		cir.setReturnValue(InteractionResult.PASS);
	}

	@org.spongepowered.asm.mixin.Unique
	private static void mite$r196ConvertWaterBottle(UseOnContext context, Player player, ItemStack held, boolean dousing) {
		if (player.getAbilities().instabuild && !dousing) return; // yp:107-110 always converts; only 125-126 has creative guard
		// ServerPlayerGameMode restores the original object's count in creative useOn.
		// Detach the canonical converted stack so that restore cannot undo yp:107.
		if (dousing && player.getAbilities().instabuild) {
			held = held.copy();
			player.setItemInHand(context.getHand(), held);
		}
		held.shrink(1);
		ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
		if (held.isEmpty()) player.setItemInHand(context.getHand(), bottle);
		else if (!player.getInventory().add(bottle)) {
			net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), bottle);
		}
	}
}
