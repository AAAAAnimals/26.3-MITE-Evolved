package com.mite.mixin;

import com.mite.content.MiteSeekFiringPositionGoal;

import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-262(1)：R196 {@code tr.bT():244-254} —— 骷髅**持弓**时把
 * {@code EntityAISeekFiringPosition} 装到 **priority 3**，非持弓时只装近战 AI。
 *
 * <pre>
 * tr:244  public void bT() {
 * tr:245     this.c.a(this.bq);                                   // 移除远程弓 AI
 * tr:246     this.c.a(this.bp);                                   // 移除近战 AI
 * tr:247     ye var1 = this.getHeldItemStack();
 * tr:248     if (var1 != null &amp;&amp; var1.b() instanceof wp) {           // 主手持弓（wp = ItemBow）
 * tr:249        this.c.a(4, this.bp);                             //   远程弓 AI → priority 4
 * tr:250        this.c.a(3, new EntityAISeekFiringPosition(this, 1.0F, true));
 * tr:251     } else {
 * tr:252        this.c.a(4, this.bq);                             //   近战 AI → priority 4
 * tr:253     }
 * tr:254  }
 * </pre>
 *
 * <p>现代 {@code AbstractSkeleton.reassessWeaponGoal():132-149} 就是 {@code bT()} 的等价点：
 * {@code :134-135} 先移除 meleeGoal/bowGoal（＝canonical 245-246 的 bq/bp），{@code :136-144} 持弓时把
 * 远程 AI 装到 priority 4（bq→{@code bowGoal}，已由 W06 的 {@code AbstractSkeletonAimMixin} 在同 priority
 * 替换为单一 {@code MiteR196SkeletonRangedGoal}＝canonical bp），{@code :145-147} 否则装近战 AI 到 4
 * （＝canonical 252）。本 mixin 只负责 canonical :250 那一条 **priority-3** 目标。
 *
 * <p><b>每次 reassess 都 {@code new} 一个新实例</b>（canonical :250 逐字 {@code new}），不做「只建一次并复用」
 * 的缓存，也不在装载前移除旧实例：
 * <ul>
 *   <li>canonical {@code EntityAITasks.addTask(par1, par2)} 只是把条目 {@code add} 进列表、按**实例身份**移除
 *       （{@code removeTask(EntityAIBase)}），而 {@code bT()} 只移除 bq/bp、从不移除旧的
 *       {@code EntityAISeekFiringPosition} ⇒ 每次 {@code bT()} 都会再挂一个新实例，旧实例继续留在选择器里。
 *       忠实复制即「新实例 + 不移除旧实例」。</li>
 *   <li>canonical {@code EntityAIMovementTask:18} 构造函数里有
 *       {@code this.random_number_index = task_owner.ab.nextInt();} ——<b>每 new 一次就消耗实体 RNG 的一个
 *       nextInt()</b>；且 {@code EntityAIMovementTask:11 protected int random_number_index;} 是**实例字段**
 *       （{@code EntityAISeekFiringPosition.a():16} / {@code :47-49} 用 {@code ++this.random_number_index}）。
 *       若改成缓存单例，则只有第一次 reassess 消耗这一次 nextInt()，且索引永不复位 ⇒ 随机数序列与
 *       canonical 不同。故这里必须逐次 new。</li>
 * </ul>
 *
 * <p>持弓判定用 {@code getMainHandItem().is(Items.BOW)}：R196 {@code getHeldItemStack()} 只看**主手**
 * （端口已按 R196 禁用副手，见 {@code R196NoOffhand*}），故与 canonical 同义。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractSkeleton.class)
public abstract class R196SkeletonFiringPositionMixin {
	@Inject(method = "reassessWeaponGoal", at = @At("TAIL"))
	private void mite$r196SeekFiringPosition(CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;

		// canonical bT() 只在服务端 AI 语义下有意义；现代 reassessWeaponGoal 自身已有
		// `level != null && !level.isClientSide()`（AbstractSkeleton.java:133）门，这里照同一门。
		if (self.level() == null || self.level().isClientSide()) {
			return;
		}

		if (!com.mite.content.MiteEntityIdentity.isR196Tr(self)) {
			return;
		}

		if (self.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem) {
			// canonical tr:250 `this.c.a(3, new EntityAISeekFiringPosition(this, 1.0F, true))`
			self.getGoalSelector().addGoal(3, new MiteSeekFiringPositionGoal(self, 1.0F, true));
		}
	}
}
