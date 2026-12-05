package com.mite.mixin;

import com.mite.content.R196EntityDyeBridge;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** xl.tryEntityInteraction -> rz.tryDyeing for the four surviving material identities. */
@Mixin(Item.class)
public abstract class R196SheepDyeMaterialMixin {
	@Inject(
			method = "interactLivingEntity(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196SheepDyeMaterial(ItemStack stack, Player player, LivingEntity target,
			InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		DyeColor color = R196EntityDyeBridge.materialColor(stack);
		if (color != null && target instanceof Sheep sheep && sheep.isAlive() && !sheep.isSheared()
				&& sheep.getColor() != color) {
			if (!player.level().isClientSide()) {
				sheep.setColor(color);
				stack.consume(1, player);
			}
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}
}
