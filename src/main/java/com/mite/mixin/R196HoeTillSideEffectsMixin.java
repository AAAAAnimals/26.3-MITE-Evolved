package com.mite.mixin;

import com.mite.content.MiteEnchantments;
import com.mite.content.MiteFarmland;
import com.mite.content.MiteManureFX;
import com.mite.content.MiteStartingBlockHardness;
import com.mite.food.MiteActivityHunger;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 锄翻土的**服务端侧效**（canonical {@code yb.tryTillSoil:61-71}）——26.3 锄翻土本体由数据驱动
 * {@code BlockTransformer}（{@code data/minecraft/block_transformer/hoe.json}）承载，**无 {@code HoeItem} 类**可注入，
 * 故在此补 R196 的饥饿与 fertility 附魔侧效。
 *
 * <p>canonical 顺序：{@code 音效 → player.tryDamageHeldItem(nb.j, 50) → addHungerServerSide(getBlockHardness/2 * endurance) →
 * 置 farmland → Math.random() < getEnchantmentLevelFraction(aau.fertility, held) 则 setFertilized}。
 * 其中耐久 50 已由 {@code hoe.json} 的 {@code item_damage_per_use}=50 表达（{@code yb:66}）；本 mixin 补饥饿（{@code yb:67}）与
 * fertility（{@code yb:69-71}）。
 *
 * <p>挂钩点：{@code Item.useOn}（{@code Item.java:192-196}：读 {@code DataComponents.BLOCK_TRANSFORMER} 并 {@code transformBlock}）。
 * 判定「刚发生一次翻土」= 返回 {@code consumesAction()}（未命中规则时为 {@code PASS} ⇒ 例如对**已是 farmland**的方块再点锄不会误触发）
 * 且命中格现为 {@code farmland}。
 *
 * <p>数值：R196 {@code getBlockHardness(x,y,z)}（{@code yb:67}）在 {@code yb:68} 置农田**之前**取值 ⇒ 取的是**翻土前**
 * 那格的硬度（草/土）。端口逐次在 {@code useOn} HEAD 记录命中格的 R196 硬度（{@link MiteStartingBlockHardness}），
 * 于 RETURN 处以 {@code hardness / 2} 计入（{@link MiteActivityHunger#add} 内部再乘 endurance 修正，与
 * {@code aaw.getEnduranceModifier} 一致）；草/土皆 {@code 0.5F} ⇒ 数值与硬编码 {@code 0.5F/2} 相同，但不再是常数假设。
 *
 * <p><b>登记（近似）</b>：本 mixin 不区分具体锄物（数据驱动层只认 BLOCK_TRANSFORMER；端口 **hoe 与 mattock**
 * 走 {@code hoe.json} transformer（canonical {@code yb.tryTillSoil} 与 {@code ItemMattock.onItemRightClick} 共用），
 * 二者均产出 farmland；{@code axe}/{@code shovel} 走各自 transformer，不产出 farmland ⇒ 不会误触发）。
 */
@Mixin(Item.class)
public class R196HoeTillSideEffectsMixin {
	/** 翻土**前**命中格硬度（canonical {@code yb:67} 于置农田前取值）；仅服务端线程内单次使用。 */
	private static final ThreadLocal<Float> PRE_TILL_HARDNESS = new ThreadLocal<>();

	@Inject(method = "useOn", at = @At("HEAD"))
	private void mite$capturePreTillHardness(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		Level level = context.getLevel();

		if (level instanceof ServerLevel) {
			PRE_TILL_HARDNESS.set(MiteStartingBlockHardness.of(level.getBlockState(context.getClickedPos()), 0.0F));
		}
	}

	@Inject(method = "useOn", at = @At("RETURN"))
	private void mite$r196TillSideEffects(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		Float capturedHardness = PRE_TILL_HARDNESS.get();
		PRE_TILL_HARDNESS.remove();

		InteractionResult result = cir.getReturnValue();

		if (result == null || !result.consumesAction()) {
			return;
		}

		Level level = context.getLevel();

		if (!(level instanceof ServerLevel server)) {
			return;
		}

		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);

		if (!state.is(Blocks.FARMLAND)) {
			return; // 只有翻土产出 farmland（hoe 与 mattock）；axe/shovel 的 transformer 不产出 farmland
		}

		Player player = context.getPlayer();

		if (player == null) {
			return;
		}

		// yb:67：addHungerServerSide(getBlockHardness/2 * endurance) —— getBlockHardness 取**翻土前**那格
		// （草/土 = 0.5F）；MiteActivityHunger.add 内部再乘 endurance 修正。
		float preTillHardness = capturedHardness == null ? 0.5F : capturedHardness;

		MiteActivityHunger.add(player, preTillHardness / 2.0F);

		// yb:69-71：Math.random() < getEnchantmentLevelFraction(aau.fertility, held) 则 setFertilized。
		ItemStack held = context.getItemInHand();

		if (Math.random() < MiteEnchantments.levelFraction(held, "mite:fertility", 5)) {
			// canonical aof.setFertilized:190-196：**先 blockFX(manure) 再置 bit8**。
			MiteManureFX.broadcast(server, pos);
			level.setBlock(pos, MiteFarmland.setFertilized(state, true), 2);
		}
	}
}
