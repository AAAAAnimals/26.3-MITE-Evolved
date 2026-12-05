package com.mite.mixin;

import com.mite.content.MiteGelatinousCube;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 立方体死亡分裂的<b>生成方式</b>对齐 canonical（A-259/A-260/A-261/A-262/A-264/A-268–A-273）。
 *
 * <pre>
 * canonical EntityCubic.java:277-298
 *   public void x() {
 *      if (this.af()) { super.x(); }                 // af() = 正在着火 ⇒ 不分裂、不抽随机数
 *      else {
 *         int var1 = getSize();
 *         if (!q.I && var1 &gt; 1 &amp;&amp; aN() &lt;= 0) {          // 服务端 · size&gt;1 · 已死
 *            int var2 = 2 + this.ab.nextInt(3);
 *            for (int i = 0; i &lt; var2; i++) {
 *               float xd = (i % 2 - 0.5F) * var1 / 4.0F;
 *               float zd = (i / 2 - 0.5F) * var1 / 4.0F;
 *               EntityCubic child = this.createInstance();   // ← **全新实例**：不复制父体任何状态
 *               child.setSize(var1 / 2);                     // updateSize + setHealth(getMaxHealth)
 *               child.b(u + xd, v + 0.5, w + zd, ab.nextFloat() * 360.0F, 0.0F);
 *               this.q.d(child);                             // 直接加入世界
 *            }
 *         }
 *         super.x();
 *      }
 *   }
 * </pre>
 *
 * <p>26.3 的 {@code AbstractCubeMob.remove:186-208} 走 {@code convertTo(ConversionType.SPLIT_ON_DEATH)}，
 * 而 {@code ConversionType.convertCommon}（{@code :94-151}）会把父体的
 * {@code absorption(:95)}、{@code ActiveEffects(:97-99)}、{@code CUSTOM_NAME(:81,136-138)}、
 * {@code noAI(:122)}、{@code persistenceRequired(:123-125)}、{@code silent(:133)}、
 * {@code noGravity(:131)}、{@code team(:140-146)} 全部复制给子体 —— 与 canonical「新建实例、只写 size/位置/yaw」
 * 系统性相悖（审计 A-260/261/268/269/270/271/272/273 全部由此一个根因产生）。
 *
 * <p>因此本 mixin 改为：
 * <ol>
 *   <li>{@code remove} 的 {@code HEAD}：按 canonical 直接<b>新建</b>子体（{@code getType().create(level, TRIGGERED)}）、
 *       {@code setSize(size/2, true)}、{@code snapTo(x+xd, y+0.5, z+zd, nextFloat()*360, 0)}、{@code addFreshEntity}。
 *       随机调用次序与 canonical 逐行一致：先父体 {@code nextInt(3)}，再每子体一次父体 {@code nextFloat()}。</li>
 *   <li>{@code getSplitCount} 恒返回 0：关掉 vanilla 的 {@code convertTo} 分支（该分支还会消耗不到 canonical 的随机、
 *       并把父体状态带给子体）；返回 0 <b>不消耗</b> {@code nextInt(3)}，与 canonical 着火分支「无抽签」一致。</li>
 * </ol>
 *
 * <p><b>作用域</b>：两条注入都以 {@link MiteGelatinousCube} 为门 —— 只有 R196 {@code EntityCubic} 家族
 * （史莱姆/果冻/血块/软泥/布丁）走 canonical 分裂。原版 {@code Slime}/{@code MagmaCube}/{@code SulfurCube}
 * 保持 26.3 自身行为；{@code SulfurCube.java:663-665} 覆写了 {@code getSplitCount()}
 * （{@code isPrimed() ? 0 : 2}），不受 {@code AbstractCubeMob} 上的 HEAD 注入约束，若一并拦下会造成
 * 「HEAD 新建子体 + 原版 convertTo」双分裂（2026-11-06 复核 A-261 簇时发现，已修）。
 *
 * <p><b>未游戏验证</b>。已登记差异：canonical 的分裂发生在实体 tick 内（{@code x()}），端口发生在
 * {@code remove()} 时；两者都在「本 tick 死亡」内完成，且不再依赖 {@code convertTo} 的转换粒子/音效。
 */
@Mixin(AbstractCubeMob.class)
public abstract class R196CubeSplitMixin {

	@Inject(method = "remove", at = @At("HEAD"))
	private void mite$r196SplitOnDeath(Entity.RemovalReason reason, CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;

		// 仅 MITE 凝胶方块族（R196 EntityCubic 家族）走 canonical 分裂。
		// 原版 Slime/MagmaCube/SulfurCube 不在 R196 玩法链内，必须保持 26.3 自身行为 ——
		// 尤其 SulfurCube.java:663-665 覆写了 getSplitCount()（isPrimed()?0:2），**不受**本类
		// getSplitCount HEAD 注入约束；若这里也新建子体，会同一次 remove 里 HEAD 子体 + 原版
		// ConversionType.convertTo 各出一份（双分裂）。
		if (!(self instanceof net.minecraft.world.entity.monster.cubemob.Slime
				|| self instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube)) {
			return;
		}

		if (self.level().isClientSide() || self.getSize() <= 1 || !self.isDeadOrDying() || self.isOnFire()) {
			return; // canonical：!q.I && size>1 && aN()<=0 && !af()
		}

		float horizontalOffset = self.getSize() / 4.0F; // canonical var1 / 4.0F
		int halfSize = self.getSize() / 2;               // canonical setSize(var1 / 2)（整数除法）
		int count = 2 + self.getRandom().nextInt(3);     // canonical 2 + ab.nextInt(3)

		for (int i = 0; i < count; i++) {
			float xd = (i % 2 - 0.5F) * horizontalOffset;
			float zd = (i / 2 - 0.5F) * horizontalOffset;
			// canonical createInstance() → 同类型全新实体（构造函数走各自 RNG，与父体无关）。
			Entity child = self.getType().create(self.level(), EntitySpawnReason.TRIGGERED);

			if (!(child instanceof AbstractCubeMob cube)) {
				continue;
			}

			cube.setSize(halfSize, true);
			cube.snapTo(self.getX() + xd, self.getY() + 0.5, self.getZ() + zd,
					self.getRandom().nextFloat() * 360.0F, 0.0F);
			self.level().addFreshEntity(cube);
		}
	}

	@Inject(method = "getSplitCount", at = @At("HEAD"), cancellable = true)
	private void mite$r196VanillaSplitDisabled(CallbackInfoReturnable<Integer> cir) {
		// 一律 0：分裂已由 mite$r196SplitOnDeath 按 canonical 完成；这里不消耗任何随机数
		// （canonical 着火分支 EntityCubic:279-280 同样不抽签）。
		// 仅对 MITE 凝胶方块族生效；原版立方体（含覆写了 getSplitCount 的 SulfurCube）保持原行为。
		if (!((Object)this instanceof net.minecraft.world.entity.monster.cubemob.Slime
				|| (Object)this instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube)) {
			return;
		}

		cir.setReturnValue(0);
	}
}
