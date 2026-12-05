package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 狼基类 {@code sf.az():43-49}（{@code sf extends oq}）：movementSpeed 0.4、maxHealth 未驯服 8、
 * attackDamage 3、followRange 未驯服 16。R196 无护甲属性 → {@code ARMOR 0}。
 *
 * <p>R196 驯服态（{@code bT()}）为 maxHealth 12 / followRange 32——现代 Wolf 的驯服生命修饰符语义不同，
 * 该项登记待核。端口地狱犬 {@code MiteHellhound} 覆写自身 R196 值。
 */
@Mixin(Wolf.class)
public class R196WolfAttributesMixin {
	/**
	 * sf.isFoodItem:471-474 accepts exactly the 15 ItemMeat registrations in yc.
	 * yc:60-61 pork; :90-91 small fish (port cod/cooked_cod, ids 93/94);
	 * :104-111 beef, chicken and rotten flesh; :399-400 lamb (port mutton);
	 * :499-500 large fish (MiteFoods' fish_large_raw/cooked, not removed salmon);
	 * :512-513 worms. No modern WOLF_FOOD additions or historical registry aliases.
	 */
	@org.spongepowered.asm.mixin.injection.Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$r196Meat(net.minecraft.world.item.ItemStack stack,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		cir.setReturnValue(!stack.isEmpty() && switch (id) {
			case "minecraft:porkchop", "minecraft:cooked_porkchop", "minecraft:cod", "minecraft:cooked_cod",
					"minecraft:beef", "minecraft:cooked_beef", "minecraft:chicken", "minecraft:cooked_chicken",
					"minecraft:rotten_flesh", "minecraft:mutton", "minecraft:cooked_mutton",
					"mite:fish_large_raw", "mite:fish_large_cooked", "mite:worm_raw", "mite:worm_cooked" -> true;
			default -> false;
		});
	}

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196WolfAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.MAX_HEALTH, 8.0)
				.add(Attributes.FOLLOW_RANGE, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.4)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
