package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteArrows;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** uh:162-170 changes launch speed; wp:61-63 / uh:623-628 changes av, not speed. */
@Mixin(ProjectileWeaponItem.class)
public class BowPowerEnchantMixin {
	@ModifyVariable(method = "shoot", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float mite$bowFamilyVelocity(float power, ServerLevel level, LivingEntity shooter, InteractionHand hand,
			ItemStack weapon, List<ItemStack> projectiles, float uncertainty, float unusedSeventh, boolean isCrit,
			LivingEntity targetOverride) {
		return shooter instanceof Player && weapon.getItem() instanceof BowItem
				? power * com.mite.content.MiteBows.launchVelocityMultiplier(weapon) : power;
	}

	// The invocation result is observed after createProjectile's material-damage RETURN
	// injector, so Power is never overwritten by ArrowBaseDamageMixin's initialization.
	@ModifyExpressionValue(method = "shoot", at = @At(value = "INVOKE",
			target = "createProjectile(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/projectile/Projectile;"))
	private Projectile mite$powerDamageCoefficient(Projectile created, ServerLevel level, LivingEntity shooter,
			InteractionHand hand, ItemStack weapon, List<ItemStack> projectiles, float power, float uncertainty,
			boolean isCrit, LivingEntity targetOverride) {
		if (weapon.getItem() instanceof BowItem && created instanceof AbstractArrow arrow
				&& MiteArrows.arrowDamage(arrow.getPickupItemStackOrigin()) > 0.0F) {
			int enchantLevel = EnchantmentHelper.getItemEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.POWER), weapon);
			if (enchantLevel > 0) {
				// 26.3 has no getBaseDamage(); read the private field through the plain view interface
				// implemented by ArrowHitDamageMixin's @Shadow (read-only, no RNG, no other write here).
				arrow.setBaseDamage(((com.mite.content.MiteArrowDamageView) arrow).mite$baseDamage()
						+ enchantLevel * 0.5F + 0.5);
			}
		}
		return created;
	}
}
