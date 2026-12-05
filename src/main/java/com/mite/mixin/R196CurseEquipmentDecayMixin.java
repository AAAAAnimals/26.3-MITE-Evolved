package com.mite.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 {@code Curse.equipment_decays_faster}：受诅咒玩家的装备损伤 ×2（{@code ye.java:325-333}——
 * {@code if (owner instanceof uf) { if (creative) return null; if (hasCurse(equipment_decays_faster, true)) damage *= 2; }}）。
 * 端口在 {@code ItemStack.hurtAndBreak(int,LivingEntity,EquipmentSlot)} 的 {@code amount} 参数处加倍（仅非创造玩家）。
 */
@Mixin(ItemStack.class)
public class R196CurseEquipmentDecayMixin {
	@ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V",
			at = @At("HEAD"), argsOnly = true, index = 1)
	private int mite$equipmentDecay(int amount, @Local(argsOnly = true) LivingEntity owner) {
		if (owner instanceof Player player && !player.isCreative()
				&& ((MitePlayerData) player).mite$hasCurse(MiteCurse.EQUIPMENT_DECAYS_FASTER, true)) {
			return amount * 2;
		}

		return amount;
	}
}
