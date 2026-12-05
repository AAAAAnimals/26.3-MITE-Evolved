package com.mite.mixin;

import com.mite.content.MiteEntityIdentity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * MITE R177.5/R178.3：骷髅弓箭手预判 + 自瞄。
 *
 * <p>出处：{@code uh.java:61-67}（EntityArrow 构造，仅当发射者是骷髅 {@code tr} 时）
 * 与 {@code uh.java:89-100}（弹道抬升修正）。MITE 用
 * {@code lead = 水平距离²^0.44 * (0.5 + random)} 预测目标位置，
 * 再按目标当前动量修正瞄准；并按距离抬高弹道。
 *
 * <p><b>2026-10-16 roll14b（红线 1 收窄）</b>：{@code uh:61-67} 的条件是 **R196 {@code tr}**
 * （{@code nt:177 "Skeleton"}）⇒ 三处注入（预判射击、狂暴间隔 ×0.67、狂暴刷新）**均以
 * {@link MiteEntityIdentity#isR196Tr(net.minecraft.world.entity.Entity)} 门限定**，
 * 排除现代独有 wither_skeleton/stray/bogged；**挂点保留 `AbstractSkeleton`**（目标方法声明处）。
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonAimMixin {
	@Shadow
	protected abstract AbstractArrow getArrow(ItemStack projectile, float power, ItemStack firingWeapon);

	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void mite$predictiveShot(LivingEntity target, float power, CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;

		// canonical uh:61-67：仅当发射者为 R196 `tr`（nt:177）时才走 MITE 预判弹道 ⇒ 门收紧（非 tr 走现代）。
		if (!MiteEntityIdentity.isR196Tr(self)) {
			return;
		}

		// tr:248/258: all wp subclasses use the held (main-hand) bow, including ancient metal.
		ItemStack bow = self.getMainHandItem();
		String arrowKind = self instanceof com.mite.content.MiteLongdead ? "ancient_metal_arrow" : "rusted_iron_arrow";
		ItemStack projectile = new ItemStack(com.mite.content.MiteArrows.ARROWS.get(arrowKind));
		// tr:258 constructs the arrow directly; getMobArrow would consume a modern triangle damage draw.
		AbstractArrow arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(self.level(), self, projectile, bow);
		arrow.setPos(self.getX(), self.getEyeY() - 0.1F, self.getZ());
		double dx = target.getX() - self.getX();
		double dy = target.getBoundingBox().minY + target.getBbHeight() / 3.0F - arrow.getY();
		double dz = target.getZ() - self.getZ();
		float lead = (float) Math.pow(dx * dx + dz * dz, 0.44);
		lead *= 0.5F + arrow.getRandom().nextFloat();
		dx = com.mite.content.MiteLastReceivedMotion.predictedPosX(target, lead) - self.getX();
		dz = com.mite.content.MiteLastReceivedMotion.predictedPosZ(target, lead) - self.getZ();
		double distanceSq = dx * dx + dz * dz;
		double horizontalDistance = (float) Math.sqrt(distanceSq);
		if (horizontalDistance >= 1.0E-7) {
			arrow.setPos(self.getX() + dx / horizontalDistance, arrow.getY(), self.getZ() + dz / horizontalDistance);
			float uncertainty = (14 - self.level().getDifficulty().getId() * 4) * 1.5F;
			arrow.setDeltaMovement(com.mite.content.MiteProjectileFlight.r196ArrowMovement(arrow, dx,
					dy + (float) horizontalDistance * 0.2F, dz, 1.6F, uncertainty));
			var velocity = arrow.getDeltaMovement();
			arrow.setYRot((float) (Math.atan2(velocity.x, velocity.z) * 180.0 / Math.PI));
			arrow.setXRot((float) (Math.atan2(velocity.y, (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z)) * 180.0 / Math.PI));
			arrow.yRotO = arrow.getYRot();
			arrow.xRotO = arrow.getXRot();
		}
		double yCorrection = distanceSq * 5.0E-4F * (distanceSq * 5.0E-4F) - 0.05F;
		if (distanceSq > 576.0) yCorrection += 0.06F;
		arrow.setDeltaMovement(arrow.getDeltaMovement().add(0.0, yCorrection, 0.0));
		float heightDifference = (float) target.getY() - (float) self.getY();
		if (heightDifference > 5.0F) arrow.setDeltaMovement(arrow.getDeltaMovement().add(0.0,
				(heightDifference - 5.0F) * 0.025F * (1.2F - distanceSq * 5.0E-4F), 0.0));

		var enchantments = self.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		int flame = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
				enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FLAME), bow);
		int powerLevel = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
				enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), bow);
		// tr:261 consumes shooter Gaussian only after the projectile's prediction and spread draws.
		double damage = power * 2.0F + self.getRandom().nextGaussian() * 0.25 + self.level().getDifficulty().getId() * 0.11F;
		if (powerLevel > 0) damage = damage + powerLevel * 0.5 + 0.5;
		arrow.setBaseDamage(damage);
		int type = self instanceof com.mite.content.MiteSkeletonTypeHolder holder ? holder.mite$getSkeletonType() : -1;
		if (flame > 0 || type == 1 || self.isOnFire() && self.getRandom().nextInt(3) == 0) {
			// tr.java:271-272 `var3.d(100)`（var3 = 箭）：秒入口 ⇒ floor(100*20)+10 = 2010 刻。
			// 必须走 igniteForSeconds 归口（+10 与 abg.a 防火减时由 EntityFireProtectionMixin 统一承担，
			// 见 integration-notes I-010）；箭无护甲 ⇒ 减时自然为 0，数值与手写 2010 相同，但入口唯一。
			arrow.igniteForSeconds(100.0F);
		}
		self.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (self.getRandom().nextFloat() * 0.4F + 0.8F));
		if (self.level() instanceof ServerLevel server) server.addFreshEntity(arrow);
		ci.cancel();
	}

	// tr.bT:244-253 tests wp (BowItem), not the single vanilla bow registry entry.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "reassessWeaponGoal",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
	private boolean mite$allR196Bows(boolean original) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		return MiteEntityIdentity.isR196Tr(self)
				? self.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem : original;
	}

	@ModifyReturnValue(method = "canUseNonMeleeWeapon", at = @At("RETURN"))
	private boolean mite$canUseR196Bow(boolean original, ItemStack stack) {
		return MiteEntityIdentity.isR196Tr((AbstractSkeleton) (Object) this)
				? stack.getItem() instanceof net.minecraft.world.item.BowItem : original;
	}

	@Unique private com.mite.content.MiteR196SkeletonRangedGoal mite$r196BowGoal;

	@Inject(method = "reassessWeaponGoal", at = @At("HEAD"))
	private void mite$removeR196Bow(CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		if (this.mite$r196BowGoal != null)
			((MobGoalSelectorAccessor) self).mite$goalSelector().removeGoal(this.mite$r196BowGoal);
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "reassessWeaponGoal",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V"))
	private void mite$installR196Bow(net.minecraft.world.entity.ai.goal.GoalSelector selector, int priority,
			net.minecraft.world.entity.ai.goal.Goal goal) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		if (MiteEntityIdentity.isR196Tr(self) && goal instanceof net.minecraft.world.entity.ai.goal.RangedBowAttackGoal<?>) {
			if (this.mite$r196BowGoal == null) this.mite$r196BowGoal = new com.mite.content.MiteR196SkeletonRangedGoal(self);
			selector.addGoal(priority, this.mite$r196BowGoal);
		} else selector.addGoal(priority, goal);
	}
}
