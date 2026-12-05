package com.mite.mixin;

import com.mite.content.MiteMobEquipment;
import com.mite.content.MiteQuality;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 tn.addRandomEquipment:165-169; the host piglin overrides Zombie's equipment method. */
@Mixin(ZombifiedPiglin.class)
public abstract class R196ZombifiedPiglinEquipmentMixin {
	@Inject(method = "populateDefaultEquipmentSlots", at = @At("HEAD"), cancellable = true)
	private void mite$r196PiglinEquipment(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		Item battleaxe = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getOptional(net.minecraft.resources.Identifier.parse("mite:gold_battleaxe")).orElse(null);
		Item[] items = { Items.GOLDEN_SWORD, Items.GOLDEN_SWORD, battleaxe, Items.GOLDEN_PICKAXE };
		Item chosen = items[random.nextInt(items.length)];
		if (chosen != null) {
			ItemStack stack = new ItemStack(chosen);
			MiteQuality.set(stack, MiteQuality.POOR);
			stack = MiteMobEquipment.randomizeForMob((ZombifiedPiglin) (Object) this, stack, false);
			((ZombifiedPiglin) (Object) this).setItemSlot(EquipmentSlot.MAINHAND, stack);
		}
		ci.cancel();
	}
}
