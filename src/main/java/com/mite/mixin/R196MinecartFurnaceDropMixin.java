package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-373：R196 st.java:127-170 + sw.java:45-50 —— 动力矿车击破先掉基础矿车，
 * 非爆炸伤害(nb.c()==false)再额外掉 1 圆石熔炉；不掉复合动力矿车物品。
 */
@Mixin(VehicleEntity.class)
public abstract class R196MinecartFurnaceDropMixin {
	@Inject(method = "destroy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196SplitFurnaceCart(ServerLevel level, DamageSource source, CallbackInfo ci) {
		VehicleEntity self = (VehicleEntity) (Object) this;
		if (!(self instanceof MinecartFurnace)) {
			return;
		}
		self.destroy(level, Items.MINECART);
		if (!source.is(DamageTypeTags.IS_EXPLOSION) && level.getGameRules().get(GameRules.ENTITY_DROPS)) {
			self.spawnAtLocation(level, new ItemStack(Items.FURNACE));
		}
		ci.cancel();
	}
}
