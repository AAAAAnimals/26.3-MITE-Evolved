package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.EmptyMapItem;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 xn.onItemRightClick:8-30 — the held empty map is converted into the filled map via
 * ud.convertOneOfCurrentItem (always --stack size, also in creative), no cartography sound.
 * Host consume(1, player) skips the shrink for creative players, which produced a second map.
 */
@Mixin(EmptyMapItem.class)
public abstract class R196EmptyMapConvertMixin {
	@Redirect(method = "use", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
	private void mite$alwaysConvert(ItemStack stack, int amount, LivingEntity owner) {
		stack.shrink(amount);
	}

	@Redirect(method = "use", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
	private void mite$noCartographySound(ServerLevel level, Entity except, Entity at, SoundEvent sound,
			SoundSource source, float volume, float pitch) {
	}
}
