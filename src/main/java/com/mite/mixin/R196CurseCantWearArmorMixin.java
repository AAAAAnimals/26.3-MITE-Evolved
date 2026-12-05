package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code Curse.cannot_wear_armor}：受诅咒玩家不能穿护甲。
 * canonical 落点：{@code wh.onItemRightClick:175-179}（护甲物品右键直接返回 false，拒绝穿戴）、
 * {@code vw.a(ye):17-19}（护甲槽 {@code mayPlace} 拒绝）、{@code vv:62}（背包换装拒绝）。
 *
 * <p>现代护甲为数据驱动的 {@code Equippable} 组件，右键穿戴经
 * {@code Equippable.swapWithEquipmentSlot(ItemStack, Player)}（{@code Equippable.java:129}）。
 * 在此处只对 {@code W07R196ArmorIdentity} 的 68 个原版 wh 对象拦截并返回 {@code InteractionResult.FAIL}，
 * 不把南瓜、头颅或其它现代 Equippable 当成 wh 以免提前学习。
 *
 * <p>护甲槽的 vw 前置查询与 vv 快捷换装的 wh→空槽→查询顺序分别在
 * {@code W07CurseArmorSlotMixin} 与 {@code W07CurseArmorQuickMoveMixin} 维护。
 */
@Mixin(Equippable.class)
public class R196CurseCantWearArmorMixin {
	@Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
	private void mite$curseCantWearArmor(ItemStack inHand, Player player,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (com.mite.content.W07R196ArmorIdentity.isArmor(inHand)
				&& ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_WEAR_ARMOR, true)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
