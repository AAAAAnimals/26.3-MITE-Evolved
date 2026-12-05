package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.feline.Ocelot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * rx:20-21 / rb:10-16: chicken then bat, canEat before the random draw or candidate scan.
 * Only this gate and the literal 750 draw are ported here. Modern candidate selection, qy's
 * retarget/tick behavior and the extra native turtle task remain PARTIAL.
 */
@Mixin(Ocelot.class)
public abstract class R196OcelotPreyMixin {
	@Shadow
	private boolean isTrusting() { throw new AssertionError(); }

	/** Actual host registerGoals: eighth addGoal (offset 164) registers the native chicken goal. */
	@WrapOperation(method = "registerGoals", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V",
			ordinal = 7), require = 1)
	private void mite$r196OcelotPrey(GoalSelector selector, int priority, Goal unusedNativeChicken,
			Operation<Void> original) {
		Ocelot self = (Ocelot) (Object) this;
		BooleanSupplier untamed = () -> !this.isTrusting();
		original.call(selector, priority, new PreyGoal<>(self, Chicken.class, untamed));
		original.call(selector, priority, new PreyGoal<>(self, Bat.class, untamed));
	}

	private static final class PreyGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
		private final Ocelot ocelot;
		private final BooleanSupplier untamed;

		PreyGoal(Ocelot ocelot, Class<T> target, BooleanSupplier untamed) {
			// Host halves nonzero constructor intervals. Own canUse makes the exact single draw instead.
			super(ocelot, target, 0, false, false, null);
			this.ocelot = ocelot;
			this.untamed = untamed;
		}

		private boolean canEat() {
			// rp:254-255 -> og:1308-1313; server AI owns the real signed age.
			return !this.ocelot.isInLove() && this.ocelot.getAge() == 0 && !this.ocelot.isBaby()
					&& !this.ocelot.isRemoved() && this.ocelot.getHealth() > 0.0F;
		}

		@Override
		public boolean canUse() {
			if (!this.canEat() || !this.untamed.getAsBoolean()) return false;
			if (this.ocelot.getRandom().nextInt(750) != 0) return false;
			return super.canUse(); // interval zero: no second draw before the candidate scan.
		}

		@Override
		public boolean canContinueToUse() {
			return this.canEat() && super.canContinueToUse(); // rb:15-16 has no extra untamed gate.
		}
	}
}
