package com.mite.mixin;

import com.mite.content.MiteToolStats;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 用 R196 工具模型覆盖现代 {@code ItemStack} 的采掘速度与掉落资格，使**等级阈值、速度、掉落资格**用同一判定
 * （{@code xj.isEffectiveAgainstBlock:139-150} / {@code xj.getStrVsBlock:152-155}）。
 *
 * <p>对{@link MiteToolStats#of}识别的R196工具生效，包括剑/刀/匕首；剑族按{@code zl:4/14-15}的有效材质与基础效率2处理。未识别物品保留宿主路径。
 *
 * <p>并替换**攻击耐久消耗**（{@code xj.getToolDecayFromAttackingEntity:171-173}）：现代非剑工具
 * {@code WEAPON(itemDamagePerAttack=2)}（{@code ToolMaterial:59}）/剑 1（{@code :94}），与 R196 差异大。
 */
@Mixin(ItemStack.class)
public class ItemStackToolMixin {
	@Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
	private void mite$destroySpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
		MiteToolStats.Tool tool = MiteToolStats.of((ItemStack) (Object) this);

		if (tool != null) {
			cir.setReturnValue(MiteToolStats.miningSpeed(tool, state));
		}
	}

	@Inject(method = "isCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
	private void mite$correctForDrops(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		MiteToolStats.Tool tool = MiteToolStats.of((ItemStack) (Object) this);

		if (tool != null) {
			cir.setReturnValue(MiteToolStats.isEffective(tool, state));
		}
	}

	/** Apply the R196 worn-item cap after enchantment processing and before the durability event. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
			method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;applyDamage(ILnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V"))
	private void mite$limitWornDamage(ItemStack stack, int damage, net.minecraft.server.level.ServerPlayer player,
			java.util.function.Consumer<ItemStack> onBreak,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		int capped = com.mite.content.MiteArmorDamage.capWornDamage(stack, damage);
		if (capped == damage || capped > stack.getDamageValue()) original.call(stack, capped, player, onBreak);
	}

	/** Explicit ItemInvocation only: observe the actual positive durability write, never a stack snapshot. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "applyDamage", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;setDamageValue(I)V"))
	private void mite$itemResultDurabilityWrite(ItemStack stack, int damage,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		var item = com.mite.content.R196DamageResults.currentItemFor(stack);
		if (item != null && damage > stack.getDamageValue()) item.lostDurability();
		original.call(stack, damage);
	}

	/** applyDamage reaches this shrink only on its real broken-item branch. Destruction is independent. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "applyDamage", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
	private void mite$itemResultDestruction(ItemStack stack, int count,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		var item = com.mite.content.R196DamageResults.currentItemFor(stack);
		if (item != null && count > 0) item.destroyed();
		original.call(stack, count);
	}

	/** R196 攻击耐久：{@code uf} 攻击命中时工具应扣 R196 值而非现代 {@code weapon.itemDamagePerAttack()}。 */
	@Redirect(method = "postHurtEnemy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
	private void mite$attackDecay(ItemStack stack, int amount, LivingEntity attacker, EquipmentSlot slot) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		stack.hurtAndBreak(tool != null ? MiteToolStats.attackDecayAmount(tool, stack) : amount, attacker, slot);
	}

	/** uf:2526-2535: sugar has ingestion priority; yw/zh try placement before ingestion. */
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$sugarFirst(net.minecraft.world.item.context.UseOnContext context,
			CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.is(net.minecraft.world.item.Items.SUGAR) && context.getPlayer() != null) {
			var result = stack.get(net.minecraft.core.component.DataComponents.CONSUMABLE)
					.startConsuming(context.getPlayer(), stack, context.getHand());
			if (result.consumesAction()) cir.setReturnValue(result);
		}
		boolean seed = stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.PUMPKIN_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.MELON_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.NETHER_WART);
		var clicked = context.getLevel().getBlockState(context.getClickedPos());
		if (seed && !mite$missingFarming(context, stack) && (clicked.getBlock() instanceof net.minecraft.world.level.block.CropBlock
				|| clicked.getBlock() instanceof net.minecraft.world.level.block.StemBlock
				|| (clicked.is(net.minecraft.world.level.block.Blocks.FARMLAND)
					&& context.getClickedFace() == net.minecraft.core.Direction.UP
					&& !context.getLevel().isEmptyBlock(context.getClickedPos().above())))) {
			cir.setReturnValue(net.minecraft.world.InteractionResult.CONSUME); // yw:40-45, no planting/no eating.
		}
	}

	@Inject(method = "useOn", at = @At("RETURN"), cancellable = true)
	private void mite$eatAfterFailedPlacement(net.minecraft.world.item.context.UseOnContext context,
			CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		ItemStack stack = (ItemStack) (Object) this;
		if (context.getPlayer() == null || cir.getReturnValue().consumesAction()) return;
		if (stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.PUMPKIN_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.MELON_SEEDS)
				|| stack.is(net.minecraft.world.item.Items.NETHER_WART)
				|| stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)
				|| stack.is(net.minecraft.world.item.Items.BROWN_MUSHROOM)) {
			boolean seed = !stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)
					&& !stack.is(net.minecraft.world.item.Items.BROWN_MUSHROOM);
			var clicked = context.getLevel().getBlockState(context.getClickedPos());
			if (seed && !mite$missingFarming(context, stack) && (clicked.getBlock() instanceof net.minecraft.world.level.block.CropBlock
					|| clicked.getBlock() instanceof net.minecraft.world.level.block.StemBlock
					|| (context.getClickedFace() == net.minecraft.core.Direction.UP
						&& clicked.is(net.minecraft.world.level.block.Blocks.FARMLAND)))) {
				cir.setReturnValue(net.minecraft.world.InteractionResult.CONSUME); // yw:40-45 cancels ingestion here.
				return;
			}
			var consumable = stack.get(net.minecraft.core.component.DataComponents.CONSUMABLE);
			if (consumable != null) cir.setReturnValue(consumable.startConsuming(context.getPlayer(), stack, context.getHand()));
		}
	}

	/** uf:2579-2582: the flint-and-steel helper awards only a real server-side held change. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "useOn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/stats/Stat;)V"))
	private void mite$noDuplicateFlintStat(net.minecraft.world.entity.player.Player player,
			net.minecraft.stats.Stat<?> stat, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
			@com.llamalad7.mixinextras.sugar.Local net.minecraft.world.item.Item usedItem) {
		if (usedItem != net.minecraft.world.item.Items.FLINT_AND_STEEL) original.call(player, stat);
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean mite$missingFarming(net.minecraft.world.item.context.UseOnContext context, ItemStack stack) {
		return context.getLevel() instanceof net.minecraft.server.level.ServerLevel server
				&& context.getPlayer() != null && stack.getItem() instanceof net.minecraft.world.item.BlockItem item
				&& com.mite.content.MiteFarmingGate.blocksPlanting(server, context.getPlayer(), item.getBlock(), item);
	}

	/**
	 * R196 {@code canPlayerEdit}（{@code uf:1990-1992}）：{@code bG.e ? true : (stack != null ? stack.z() : false)}；
	 * {@code ye:893-895 z()} 委托到物品、{@code yc:959-961 z()} 基类**恒 true**，且反编译树里没有任何 {@code z()} 覆写
	 * ⇒ 1.6.4 对**任意非空手持物品**都放行编辑。现代 {@code Abilities.mayBuild}（冒险模式门）在 1.6.4 不存在，
	 * 故此处只保留「空栈不放行」这一条（创造模式本来就走 {@code mayBuild==true} 分支）。
	 */
	@Redirect(method = "useOn", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/player/Abilities;mayBuild:Z", opcode = org.objectweb.asm.Opcodes.GETFIELD))
	private boolean mite$canPlayerEditAnyItem(net.minecraft.world.entity.player.Abilities abilities) {
		return abilities.mayBuild || !((ItemStack) (Object) this).isEmpty();
	}
}
