package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 蜘蛛**扑击**（canonical {@code EntityArachnid.a(nn, float):164-181}，O-243 第 2 条）。
 *
 * <pre>
 * EntityArachnid:164-181
 *   protected void a(nn par1Entity, float par2) {
 *      if (!(par2 &gt; 2.0F) || !(par2 &lt; 6.0F) || !this.canJump() || this.ab.nextInt(10) != 0) {
 *         super.a(par1Entity, par2);                       // 普通近战（tm:173-182：par2 &lt; 1.75F 才真正打）
 *      } else if (this.F) {                                // onGround
 *         double var4 = par1Entity.u - this.u;
 *         double var6 = par1Entity.w - this.w;
 *         float var8 = ls.a(var4 * var4 + var6 * var6);
 *         this.x = var4 / var8 * 0.5 * 0.8F + this.x * 0.2F;
 *         this.z = var6 / var8 * 0.5 * 0.8F + this.z * 0.2F;
 *         this.y = 0.4F;
 *         this.A = (float)ls.getYawInDegrees(this.u, this.w, par1Entity.u, par1Entity.w);
 *         alf path = this.q.a(this, par1Entity, 8.0F, true, false, this.avoidsPathingThroughWater(), true);
 *         if (path != null) this.a(path);
 *      }
 *   }
 * </pre>
 *
 * <p><b>映射</b>：{@code on.a(nn,float):301} 是近战钩子，调用方传**双方距离**（{@code tm:174} 用 {@code par2 < 1.75F}
 * 当攻击距离） ⇒ 现代 {@code Spider.doHurtTarget(ServerLevel, Entity)}（{@code Mob:1380}）里取 {@code distanceTo(target)}。
 * 分支语义逐条保留：
 * <ul>
 *   <li>距离不在 (2,6) ⇒ 放行普通近战；</li>
 *   <li>{@code canJump()}（{@code EntityArachnid:160-162} 恒 true，**无子类覆写**）⇒ 放行；</li>
 *   <li>{@code nextInt(10) != 0}（**1/10 成功**）⇒ 放行普通近战；</li>
 *   <li>门全过 ⇒ **不造成近战伤害**（无论是否在地面），仅在地面时起跳/冲刺/转向/寻路 8 格。</li>
 * </ul>
 *
 * <p><b>RNG 顺序（最敏感）</b>：距离 → canJump → **nextInt(10)** → onGround。即**空中时 RNG 也已消耗**，
 * 不能把 {@code nextInt} 挪到 onGround 之后；本 mixin 用 {@code mob.getRandom()}（canonical {@code this.ab}）。
 *
 * <p><b>登记</b>：① canonical 用 {@code world.a(entity, target, 8.0F, true, false, avoidsWater, true)} 生成路径，现代用
 * {@code PathNavigation.createPath(target, 8)}（等价参数：8 格、可穿门/不穿水由 nav 策略决定），待上机对照；
 * ② {@code this.a(path)} = 立即 setPath，现代 {@code moveTo(path, 1.0)}（速度 1.0 来自 R196 {@code qn}/{@code qm} 的常见值，
 * canonical 扑击路径未显式给速度 ⇒ 以 1.0 传达「全速」，登记待测）。
 */
@Mixin(Mob.class)
public abstract class R196SpiderPounceMixin {
	@Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
	private void mite$r196Pounce(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		// 现代 Spider 不覆写 doHurtTarget（声明在 Mob:1380）⇒ 注入 Mob 并以 instanceof 收窄到蜘蛛族
		if (!((Object) this instanceof Spider self) || true) {
			// AI-A13：扑击已移入 MiteArachnidLegacyAiGoal#attack（EntityArachnid.a(nn,float):164-181，于 on.bl:121 调用点），本注入停用。
			return;
		}

		float distance = self.distanceTo(target);   // canonical par2

		// canonical: !(par2 > 2.0F) || !(par2 < 6.0F)
		if (!(distance > 2.0F) || !(distance < 6.0F)) {
			return;   // 走普通近战
		}

		// canonical: !this.canJump() —— EntityArachnid:160-162 恒 true 且无子类覆写，故不设端口开关。

		// canonical: this.ab.nextInt(10) != 0（1/10 才扑击；**在 onGround 之前**消耗）
		if (self.getRandom().nextInt(10) != 0) {
			return;   // 走普通近战
		}

		// 门全过 ⇒ 本 tick 不造成近战伤害（canonical 的 else-if 没有 super 调用）
		if (self.onGround()) {   // canonical `else if (this.F)`
			double dx = target.getX() - self.getX();
			double dz = target.getZ() - self.getZ();
			float horizontal = (float) Math.sqrt(dx * dx + dz * dz);   // ls.a(var4*var4 + var6*var6)
			Vec3 motion = self.getDeltaMovement();

			self.setDeltaMovement(
					dx / horizontal * 0.5 * 0.8F + motion.x * 0.2F,
					0.4F,
					dz / horizontal * 0.5 * 0.8F + motion.z * 0.2F);

			self.setYRot((float) mite$yawInDegrees(self.getX(), self.getZ(), target.getX(), target.getZ()));

			Path path = self.getNavigation().createPath(target, 8);   // canonical 8.0F 半径

			if (path != null) {
				self.getNavigation().moveTo(path, 1.0);
			}
		}

		cir.setReturnValue(false);
	}

	/** canonical {@code ls.getYawInDegrees}：{@code atan2(dz, dx) * 180/PI - 90}，负值 +360。 */
	private static double mite$yawInDegrees(double origin_x, double origin_z, double target_x, double target_z) {
		double delta_x = target_x - origin_x;
		double delta_z = target_z - origin_z;
		double yaw = Math.atan2(delta_z, delta_x) * 180.0 / Math.PI - 90.0;

		if (yaw < 0.0) {
			yaw += 360.0;
		}

		return yaw;
	}
}
