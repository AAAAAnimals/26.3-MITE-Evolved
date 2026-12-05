package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteCanonicalArrowLaunch;
import com.mite.content.MiteProjectileFlight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * R196 弓箭散布（{@code uh:121-139}）：玩家射箭的 uncertainty 由现代常量 {@code 1.0F}
 * （{@code BowItem.releaseUsing:41} 的 {@code shoot(..., pow*3.0F, 1.0F, ...)}）替换为 R196 的
 * {@code wander}（含 ARCHERY 技能门与 {@code true_flight} 加成，见
 * {@link MiteProjectileFlight#r196ArrowWander}）。
 *
 * <p>玩家路径在 {@code BowItem.shootProjectile} 的唯一 {@code shootFromRotation} 调用点窄接：保留
 * {@code ProjectileWeaponItem.shoot} 的创建、生成、耐久、暴击与多箭角度流程，仅在 ThreadLocal 标记的
 * 玩家 {@code AbstractArrow} 上调用 {@link MiteCanonicalArrowLaunch}，复刻 {@code uh:172-189}。
 * 非该标记路径仍调用 host 原方法。 *
 * <p><b>2026-10-14 建类期崩溃修复（第 6 例）</b>：{@code @Redirect} 处理器**首参必须是「被重定向调用的 owner」**，
 * 而非其父类。字节码实证 {@code javap -p -c BowItem}：{@code releaseUsing} offset 131
 * {@code invokevirtual #47 // Method shoot:(...)V}（owner 省略 ⇒ owner == 当前类 {@code BowItem}）⇒ 首参由
 * {@code ProjectileWeaponItem} 改为 **{@code BowItem}**（原写父类 ⇒ Mixin {@code InvalidInjectionException:
 * Found unexpected argument type ProjectileWeaponItem at index 0, expected BowItem}）。{@code BowItem}
 * 非 final 且继承 {@code ProjectileWeaponItem}，故 {@code (ProjectileWeaponItemShootInvoker) self} 转换仍成立。
 */
@Mixin(BowItem.class)
public class R196ArrowWanderMixin {
	private static final ThreadLocal<Boolean> MITE_CANONICAL_ARROW_LAUNCH = ThreadLocal.withInitial(() -> false);
	@Redirect(require = 0, method = "releaseUsing", at = @At(value = "INVOKE",
			target = "shoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;Ljava/util/List;FFZLnet/minecraft/world/entity/LivingEntity;)V"))
	private void mite$r196ArrowWander(BowItem self, ServerLevel level, LivingEntity shooter,
			InteractionHand hand, ItemStack weapon, List<ItemStack> projectiles, float power, float uncertainty,
			boolean isCrit, LivingEntity targetOverride) {
		float wander = shooter instanceof Player player
				? MiteProjectileFlight.r196ArrowWander(player, weapon)
				: uncertainty;

		MITE_CANONICAL_ARROW_LAUNCH.set(shooter instanceof Player);
		try {
			((ProjectileWeaponItemShootInvoker) self).mite$shoot(level, shooter, hand, weapon, projectiles, power, wander,
					isCrit, targetOverride);
		} finally {
			MITE_CANONICAL_ARROW_LAUNCH.set(false);
		}
	}

	@WrapOperation(method = "shootProjectile", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/Projectile;shootFromRotation(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
	private void mite$r196CanonicalArrowSpread(net.minecraft.world.entity.projectile.Projectile projectile,
			net.minecraft.world.entity.Entity source, float xRot, float yRot, float yOffset, float power,
			float uncertainty, Operation<Void> original) {
		if (MITE_CANONICAL_ARROW_LAUNCH.get() && source instanceof Player
				&& projectile instanceof MiteCanonicalArrowLaunch arrow) {
			double x = -net.minecraft.util.Mth.sin(yRot * ((float) Math.PI / 180.0F))
					* net.minecraft.util.Mth.cos(xRot * ((float) Math.PI / 180.0F));
			double y = -net.minecraft.util.Mth.sin((xRot + yOffset) * ((float) Math.PI / 180.0F));
			double z = net.minecraft.util.Mth.cos(yRot * ((float) Math.PI / 180.0F))
					* net.minecraft.util.Mth.cos(xRot * ((float) Math.PI / 180.0F));
			arrow.mite$r196CanonicalShootFromDirection(new net.minecraft.world.phys.Vec3(x, y, z), power,
					uncertainty);
			return;
		}
		original.call(projectile, source, xRot, yRot, yOffset, power, uncertainty);
	}
}
