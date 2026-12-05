package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * R196 祛魔瓶（{@code ItemBottleOfDisenchanting}，id 958；{@code yc.bottleOfDisenchanting}）。
 *
 * <pre>
 * ItemBottleOfDisenchanting:10-17 onItemUseFinish:
 *    if (player.onServer()) {
 *       player.aK();                                   // 清空全部状态效果
 *       ((js)world).removeCursesFromPlayer((jv)player); // 移除该玩家诅咒
 *    }
 *    super.onItemUseFinish(...);                       // 产物 = bv（玻璃瓶）
 * </pre>
 *
 * <p>端口映射：{@code aK()}（清效果）由 {@code CONSUMABLE} 的 {@code ClearAllStatusEffectsConsumeEffect} 承接
 * （见 {@link MiteMisc} 注册）；产物瓶由 {@code USE_REMAINDER}（{@code usingConvertsTo(glass_bottle)}）承接；
 * 本类只补**诅咒移除**（{@code js.removeCursesFromPlayer:1660-1671}）。使用时长 32 tick = {@code consumeSeconds 1.6F}。
 */
public class MiteBottleOfDisenchantingItem extends Item {
	public MiteBottleOfDisenchantingItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (level instanceof ServerLevel && user instanceof ServerPlayer player) {
			// R196 js.removeCursesFromPlayer:1660-1671。
			MiteCurses.removeForPlayer(player);
		}

		// super：CONSUMABLE 的 ClearAllStatusEffects（aK()）+ USE_REMAINDER（玻璃瓶）。
		return super.finishUsingItem(stack, level, user);
	}
}
