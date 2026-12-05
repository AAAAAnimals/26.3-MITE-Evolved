package com.mite.mixin;

import java.util.ArrayList;

import com.mite.content.MiteGhoul;

import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 狼（{@code sf}）未驯服的猎物目标（canonical 构造期 `sf:28-35`，逐行）：
 *
 * <pre>
 * sf:30  this.d.a(4, new rb(this, rq.class,  200, false));   // 鸡  (rq, 间隔 200)
 * sf:31  this.d.a(5, new rb(this, rz.class,  400, false));   // 羊  (rz, 间隔 400)
 * sf:32  this.d.a(6, new rb(this, ry.class,  600, false));   // 猪  (ry, 间隔 600)
 * sf:33  this.d.a(7, new rb(this, rr.class,  800, false));   // 牛  (rr, 间隔 800)
 * sf:34  this.d.a(5, new rb(this, tw.class, 3200, true));    // 僵尸（mustSee）
 * sf:35  this.d.a(5, new rb(this, EntityGhoul.class, 3200, true));
 * </pre>
 *
 * <p><b>O-154 / 06-07 收窄</b>：现代 {@code Wolf} 自带**一个** {@code NonTameRandomTargetGoal<Animal>}（比 canonical
 * **更宽**：任何 {@code Animal} 且间隔默认）⇒ 本 mixin 先把它**移除**（R196 没有这个宽目标），再按上表注册**四类**
 * 精确目标（鸡/羊/猪/牛 + 间隔 200/400/600/800，canonical 优先级 4/5/6/7）与僵尸/食尸鬼（3200、mustSee）。
 * <p>**随机消费不变**：`rb` 的间隔参数即「每 N tick 才重扫一次」的随机门，四类各自独立 ⇒ 次数与顺序逐字来自
 * `sf:30-33`；本 mixin 不新增任何随机调用（`NearestAttackableTargetGoal` 的随机重扫由该间隔参数决定）。
 * <p><b>登记（差异）</b>：① 现代目标类的随机门实现（`reducedTickDelay`）与 R196 `rb` 内部计数器非同一实现（间隔数值一致）；
 * ② R196 `rb` 带 {@code canEat()}（狼饥饿/血月）门，端口未建模；③ 兔（rabbit）在 R196 **不在**狼猎物表内（`sf:30-33` 只有鸡/羊/猪/牛），端口同样不列。
 */
@Mixin(Wolf.class)
public class R196WolfPreyMixin {
	/** rb:10-16 -> rp:254-256 -> og:1308-1310; canEat precedes every random target gate. */
	private static final class PreyGoal<T extends net.minecraft.world.entity.LivingEntity> extends NearestAttackableTargetGoal<T> {
		private final Wolf wolf;
		PreyGoal(Wolf wolf, Class<T> target, int interval, boolean mustSee, boolean mustReach,
				net.minecraft.world.entity.ai.targeting.TargetingConditions.Selector selector) {
			super(wolf, target, interval, mustSee, mustReach, selector);
			this.wolf = wolf;
		}
		private boolean canEat() {
			return !this.wolf.isInLove() && this.wolf.getAge() == 0 && !this.wolf.isBaby()
					&& this.wolf.isAlive();
		}
		@Override public boolean canUse() {
			return this.canEat() && !this.wolf.isTame() && super.canUse();
		}
		@Override public boolean canContinueToUse() {
			return this.canEat() && super.canContinueToUse();
		}
	}

	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196WolfPrey(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;
		GoalSelector targets = ((MobGoalSelectorAccessor) self).mite$targetSelector();

		// O-154：移除现代「Animal 宽容默认」猎食目标（R196 无此目标）—— 只按类移除，不依赖 targetType 取值。
		for (WrappedGoal wrapped : new ArrayList<>(targets.getAvailableGoals())) {
			if (wrapped.getGoal().getClass() == NonTameRandomTargetGoal.class) {
				targets.removeGoal(wrapped.getGoal());
			}
		}

		// canonical sf:30-33 —— 四类精确猎物 + 各自的间隔（优先级逐字 4/5/6/7）。
		// O-246 A.2：R196 qy 的 b 是 nextInt(b)（每扫描一次）。现代 NearestAttackableTargetGoal 构造时把
		// randomInterval 过一遍 Goal.reducedTickDelay(i) = Mth.positiveCeilDiv(i, 2)，canUse 再 nextInt(那个值)
		// ⇒ 传 b 实际只有 ceil(b/2)，触发率是 R196 的两倍。故这里一律传 2*b（ceil(2b/2)=b 恒等）。
		targets.addGoal(4, new PreyGoal<>(self, Chicken.class, 2 * 200, false, false, null));
		targets.addGoal(5, new PreyGoal<>(self, Sheep.class, 2 * 400, false, false, null));
		targets.addGoal(6, new PreyGoal<>(self, Pig.class, 2 * 600, false, false, null));
		targets.addGoal(7, new PreyGoal<>(self, Cow.class, 2 * 800, false, false, null));

		// canonical sf:34-35 —— 僵尸 / 食尸鬼（3200、mustSee=true）。
		targets.addGoal(5, new PreyGoal<>(self, Zombie.class, 2 * 3200, true, false, null));
		targets.addGoal(5, new PreyGoal<>(self, MiteGhoul.class, 2 * 3200, true, false, null));
	}
}
