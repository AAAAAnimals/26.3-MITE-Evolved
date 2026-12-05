package com.mite.mixin;

import com.mite.content.MiteItemEntityMotion;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-196：26.3 走 {@code applyGravity} 的物品实体（空中、或介质深度 &le; 0.1）在重力之后补
 * canonical {@code ss.l_():62-75} 的羽毛特例与介质阻尼。未游戏验证。
 */
@Mixin(Entity.class)
public abstract class R196ItemGravityMotionMixin {
	@Inject(method = "applyGravity", at = @At("TAIL"))
	private void mite$r196ItemAfterGravity(CallbackInfo ci) {
		if ((Object) this instanceof ItemEntity item) {
			MiteItemEntityMotion.r196AfterGravity(item);
		}
	}
}