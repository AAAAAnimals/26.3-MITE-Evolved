package com.mite.mixin;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-369：R196 sw.java:94-105 —— 手持煤(yc.o，煤/木炭子类型)才 +3600 且非创造扣 1，无 32000 上限；
 * 无论是否手持煤，都写推动向量 = 车坐标 - 玩家坐标（水平）。
 */
@Mixin(MinecartFurnace.class)
public abstract class R196MinecartFurnaceInteractMixin {
	@Shadow private int fuel;
	@Shadow public Vec3 push;

	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void mite$r196Interact(Player player, InteractionHand hand, Vec3 location,
			CallbackInfoReturnable<InteractionResult> cir) {
		MinecartFurnace self = (MinecartFurnace) (Object) this;
		ItemStack held = player.getItemInHand(hand);
		if (held.is(ItemTags.FURNACE_MINECART_FUEL)) {
			this.fuel += 3600;
			if (!player.level().isClientSide() && !player.getAbilities().instabuild) {
				held.shrink(1);
			}
		}
		this.push = new Vec3(self.getX() - player.getX(), 0.0, self.getZ() - player.getZ());
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
