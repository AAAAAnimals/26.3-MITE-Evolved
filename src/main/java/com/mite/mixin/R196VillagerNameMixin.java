package com.mite.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ub:113-116 / jv:1251-1257 / axw:13-16: default merchant name is generic, not its career. */
@Mixin(Villager.class)
public abstract class R196VillagerNameMixin {
	@Inject(method = "getTypeName", at = @At("HEAD"), cancellable = true)
	private void mite$r196GenericName(CallbackInfoReturnable<Component> cir) {
		cir.setReturnValue(Component.translatable("entity.Villager.name"));
	}
}
