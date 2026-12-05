package com.mite.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** yc.U/bi/bj/bt/ba与yw extends xx：原种子、糖可吃且使用32tick。 */
@Mixin(Item.Properties.class)
public class OriginalEdibleItemsMixin {
	@Inject(method = "setId", at = @At("RETURN"))
	private void mite$edible(ResourceKey<Item> key, CallbackInfoReturnable<Item.Properties> cir) {
		String id = key.identifier().toString();
		if (id.equals("minecraft:milk_bucket")) {
			((Item.Properties)(Object)this).food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.0F).build(),
					net.minecraft.world.item.component.Consumables.MILK_BUCKET);
			return;
		}
		// zh:91-121：蘑菇方块物品（brown/red mushroom）均可食用，营养值为0；
		// 红蘑菇的 onEaten 副作用由 MiteFoodApplication 按 zh:106-110 处理。
		if (id.equals("minecraft:brown_mushroom") || id.equals("minecraft:red_mushroom")) {
			((Item.Properties)(Object)this).food(new FoodProperties.Builder()
					.nutrition(1).saturationModifier(0.0F).build());
			return;
		}
		int nutrition = switch (id) {
			case "minecraft:wheat_seeds", "minecraft:sugar" -> 0;
			case "minecraft:pumpkin_seeds" -> 2;
			case "minecraft:melon_seeds", "minecraft:nether_wart" -> 1;
			default -> -1;
		};
		if (nutrition >= 0) ((Item.Properties)(Object)this).food(new FoodProperties.Builder()
				.nutrition(nutrition).saturationModifier(0.0F).build());
	}
}
