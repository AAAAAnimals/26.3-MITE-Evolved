package com.mite.mixin;

import com.mite.content.MiteArrows;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 箭伤害 = {@code ItemArrow.getDamage()}（{@code uh.av = item_arrow.getDamage():35/88/144}，
 * 命中时 {@code damage = velocity × av × multiplier:335-364}）；现代 {@code AbstractArrow.baseDamage}
 * 默认 2.0 且与箭物品无关。此处把 MITE 箭材质的伤害写回 {@code baseDamage}，使
 * {@code onHitEntity:427-434} 的 {@code ceil(velocity × baseDamage)} 使用 R196 的箭伤害。
 *
 * <p>本类只负责「箭材质 → baseDamage」这一段。同一链的其余语义已在别处接线，勿重复实现：
 * <ul>
 *   <li>命中重算（下限 {@code av*2+2}（Longdead +2 / LongdeadGuardian +3）、银箭×亡灵 {@code ×1.25}、
 *       上古之民 {@code ×0.25}、暴击 {@code 1.5+rand×0.5}、燃烧箭对凝胶族 {@code +1}）→
 *       {@link ArrowHitDamageMixin}（canonical {@code uh:334-370}）；</li>
 *   <li>箭回收概率（{@code of:1331-1341} 的 {@code nextInt(5) < arrow_recovery} 与
 *       {@code ItemArrow.addToEntityContainedItemsWithChance}，数据见 {@link MiteArrows#recoveryChance}）→
 *       {@code com.mite.content.MiteArrowRecovery} + {@link R196ArrowRecoveryMixin}。</li>
 * </ul>
 */
@Mixin(ProjectileWeaponItem.class)
public class ArrowBaseDamageMixin {
	@Inject(method = "createProjectile", at = @At("RETURN"))
	private void mite$miteArrowDamage(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile,
			boolean isCrit, CallbackInfoReturnable<Projectile> cir) {
		float damage = MiteArrows.arrowDamage(projectile);

		if (damage > 0.0F && cir.getReturnValue() instanceof AbstractArrow arrow) {
			arrow.setBaseDamage(damage);
		}
	}
}
