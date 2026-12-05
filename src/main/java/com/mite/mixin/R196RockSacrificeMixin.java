package com.mite.mixin;

import com.mite.content.MiteRockSacrifice;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/**
 * R196 宝石/岩块右键献祭（{@code ItemRock.java:29-56}）：
 * {@code use} 头部按物品 id 判定（钻石 500 / 绿宝石 250 / 下界石英 50 / 青金石 25 XP）→
 * 服务端给经验 + 消耗 1 + 破坏特效；客户端返回 SUCCESS（SwingSource.PREDICTED = {@code bobItem()}）。
 * 高级提示（{@code isAdvanced()}）追加灰色 {@code item.tooltip.XPEach}，对应
 * {@code ItemRock.addInformation:49-56 addInformation（extended_info）}。
 */
@Mixin(Item.class)
public abstract class R196RockSacrificeMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196Sacrifice(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (MiteRockSacrifice.sacrifice(level, player, hand)) {
			cir.setReturnValue(level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
		}
	}

	@Inject(method = "appendHoverText", at = @At("TAIL"))
	private void mite$r196SacrificeTooltip(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag, CallbackInfo ci) {
		if (flag.isAdvanced()) {
			MiteRockSacrifice.appendTooltip(stack, builder);
			if (stack.is(net.minecraft.world.item.Items.EXPERIENCE_BOTTLE)) {
				builder.accept(Component.translatable("item.tooltip.XP", com.mite.content.MiteEnchantments.experienceCost(2)));
			}
		}
	}
}
