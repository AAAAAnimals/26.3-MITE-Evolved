package com.mite.content;

import java.util.EnumSet;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * {@code EntityHellhound:8-18} 任务表里**没有现代一一对应物**的那一项的忠实移植载体。
 *
 * <p>{@code pw}（{@code pw.java:1-38}）是 R196 的**扑击** goal：地面、与目标平方距离
 * {@code [4.0, 16.0]}（{@code pw:19-20}，{@code og.e(nn) = nn:1569-1571} 的平方距离）、
 * {@code nextInt(5) == 0}（{@code pw:20}）时把**自身水平朝向目标的速度追加 0.4 倍**、竖直速度直接覆写为构造入参
 * （地狱犬 = 0.4F），并把 yaw 转向目标（{@code pw:36}）。
 *
 * <p><b>为什么不直接用 {@code LeapAtTargetGoal}</b>：26.3 的 {@code LeapAtTargetGoal:44-52} 用
 * {@code delta.normalize().scale(0.4).add(movement.scale(0.2))}（新速度 = 0.4·dir + 0.2·old），
 * 而 canonical 是 {@code x = x + (dir*0.4 + x*0.2)}（新速度 = 0.4·dir + **1.2**·old，{@code pw:33-34}）；
 * 且 canonical 在 {@code c()} 里还写 yaw（{@code pw:36}，{@code ls:235-244} 的
 * {@code atan2(dz,dx)*180/PI-90}，负值 +360），现代 goal 不写朝向。两处都是可见差异 ⇒ 单独实现。
 */
public final class W05R196HellhoundGoals {
	private W05R196HellhoundGoals() {}

	/** canonical {@code pw}（{@code pw.java:1-38}）。 */
	public static final class Leap extends Goal {
		private final Mob mob;
		/** canonical {@code pw.c}（地狱犬传 0.4F，{@code EntityHellhound:9}）。 */
		private final float verticalMotion;
		private LivingEntity target;

		public Leap(Mob mob, float verticalMotion) {
			this.mob = mob;
			this.verticalMotion = verticalMotion;
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));   // pw:9 `this.a(5)`
		}

		/** {@code pw:13-21}。 */
		@Override
		public boolean canUse() {
			this.target = this.mob.getTarget();                                   // pw:14

			if (this.target == null) {
				return false;                                                     // pw:15-17
			}

			double distanceSqr = this.mob.distanceToSqr(this.target);             // pw:19

			return distanceSqr >= 4.0 && distanceSqr <= 16.0
					&& this.mob.onGround()                                       // pw:20 `this.a.F`
					&& this.mob.getRandom().nextInt(5) == 0;
		}

		/** {@code pw:24-26}：{@code !this.a.F}（离地即继续）。 */
		@Override
		public boolean canContinueToUse() {
			return !this.mob.onGround();
		}

		/**
		 * {@code pw:29-37}。
		 *
		 * <p>注意 canonical 是**在原速度上追加**：{@code x = x + (dx/len*0.5*0.8 + x*0.2)}，
		 * 即新水平速度 = 0.4·dir + 1.2·旧速度；竖直速度被**覆写**为 {@code c}（不做叠加）。
		 * {@code len} 只取水平分量（{@code pw:32} 用 {@code ls.a(dx²+dz²)}）。
		 */
		@Override
		public void start() {
			double deltaX = this.target.getX() - this.mob.getX();                 // pw:30
			double deltaZ = this.target.getZ() - this.mob.getZ();                 // pw:31
			float horizontalLength = Mth.sqrt((float) (deltaX * deltaX + deltaZ * deltaZ));   // pw:32

			// pw:33-35：先算自身速度的 20% 追加项，再整体加到原速度上（canonical 的加法顺序）。
			double motionX = this.mob.getDeltaMovement().x
					+ (deltaX / horizontalLength * 0.5 * 0.8F + this.mob.getDeltaMovement().x * 0.2F);
			double motionZ = this.mob.getDeltaMovement().z
					+ (deltaZ / horizontalLength * 0.5 * 0.8F + this.mob.getDeltaMovement().z * 0.2F);

			this.mob.setDeltaMovement(motionX, this.verticalMotion, motionZ);    // pw:33-35

			// pw:36 `this.a.A = ls.getYawInDegrees(...)`（ls:235-244：atan2(dz,dx)*180/PI-90，负值 +360）
			double yaw = Math.atan2(deltaZ, deltaX) * 180.0 / Math.PI - 90.0;

			if (yaw < 0.0) {
				yaw += 360.0;
			}

			this.mob.setYRot((float) yaw);
		}
	}
}
