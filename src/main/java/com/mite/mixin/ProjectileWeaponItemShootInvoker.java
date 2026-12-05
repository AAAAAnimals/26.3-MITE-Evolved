package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** {@code ProjectileWeaponItem.shoot(...)}（protected）的 invoker，供 {@link R196ArrowWanderMixin} 重放调用。 */
@Mixin(ProjectileWeaponItem.class)
public interface ProjectileWeaponItemShootInvoker {
	@Invoker("shoot")
	void mite$shoot(ServerLevel level, LivingEntity shooter, InteractionHand hand, ItemStack weapon,
			List<ItemStack> projectiles, float power, float uncertainty, boolean isCrit,
			LivingEntity targetOverride);
}
