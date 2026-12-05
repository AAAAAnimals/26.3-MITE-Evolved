package com.mite.client;

import com.mite.content.MiteParticleRng;

/**
 * R196 合成台粒子的**位置/速度**与**RNG 尺寸环**（canonical {@code bcw:1844-1852} + {@code bfl:2439-2445}）
 * 在客户端的纯函数适配。
 *
 * <p>canonical（逐行）：
 * <pre>
 * atc a(float angle) {                       // 绕 X 轴（R196 atc.java:167-176）
 *    float c = cos(angle), s = sin(angle);
 *    d = d*c + e*s;  e = e*c - d_old*s;      // a 不变
 * }
 * atc b(float angle) {                       // 绕 Y 轴（R196 atc.java:178-187）
 *    float c = cos(angle), s = sin(angle);
 *    a = a*c + e*s;  e = e*c - a_old*s;      // b 不变
 * }
 * var4 = (rand()-0.5)*0.1, Math.random()*0.1+0.1, 0.0 ;  var4.a(-pitch*π/180); var4.b(-yaw*π/180);   // 速度基
 * var5 = (rand()-0.5)*0.3, -rand()*0.6-0.3, 0.6     ;  var5.a(-pitch*π/180); var5.b(-yaw*π/180);   // 位置基
 * var5 = var5 + (entity.x, entity.eyePosY, entity.z);
 * spawnParticleEx(crafting, itemId, 0, var5, var4.x, var4.y+0.05, var4.z);
 *
 * // bfl:2439-2445（**构造该粒子时**，客户端、共享静态索引序列）
 * var21.h = 1.0F;
 * while (var21.h &gt; 0.7F) { var21.h = (RNG.float_1[++RNG.random_number_index &amp; 32767] + 1.0F) * 0.5F; }
 * </pre>
 * 本类只做**旋转**与**RNG 读序消费**，供 `MiteModClient` 的收端使用；R196 的 float/double 运算顺序逐句保留
 * （角度为 float ⇒ 复用 {@code MiteR196Math} 的 canonical {@code ls} 65536 项表查询，
 * 再以所得 float 与 double 分量相乘；不能用 {@code (float)Math.cos/sin} 代替表查询）。
 *
 * <p><b>登记</b>：① `entity.A/B` = 实体 yaw/pitch（度）⇒ 端口 `Entity.getYRot()/getXRot()`；`eyePosY` =
 * `y + 眼睛高度` ⇒ `getY() + getEyeHeight()`；② **尺寸环的值被丢弃**（26.3 `ItemParticleOption` 无尺寸入参）
 * —— 但**读序照 R196 消费**（见下），否则后续粒子（sacred / 枯萎木等）在共享静态索引上的取值会漂移。
 */
public final class MiteCraftingFx {
	private MiteCraftingFx() {
	}

	/** 按 R196 {@code atc.a}/{@code atc.b}（先绕 X 再绕 Y，角度取负的 pitch/yaw 弧度）旋转向量。 */
	public static double[] spawnOffset(double x, double y, double z, float pitchDegrees, float yawDegrees) {
		float angleX = -pitchDegrees * (float) Math.PI / 180.0F; // canonical `-entity.B * π / 180`
		float cosX = com.mite.content.MiteR196Math.cos(angleX);
		float sinX = com.mite.content.MiteR196Math.sin(angleX);
		double newY = y * cosX + z * sinX;
		double newZ = z * cosX - y * sinX;
		y = newY;
		z = newZ;

		float angleY = -yawDegrees * (float) Math.PI / 180.0F; // canonical `-entity.A * π / 180`
		float cosY = com.mite.content.MiteR196Math.cos(angleY);
		float sinY = com.mite.content.MiteR196Math.sin(angleY);
		double newX = x * cosY + z * sinY;
		z = z * cosY - x * sinY;
		x = newX;

		return new double[] { x, y, z };
	}

	/**
	 * canonical {@code bfl:2439-2445} 的 RNG **尺寸环**：{@code h = 1.0F; while (h > 0.7F)
	 * h = (RNG.float_1[++random_number_index & 32767] + 1.0F) * 0.5F;}（值为 [0.5,1.0) ⇒ 命中率约 2/3 继续）。
	 *
	 * <p><b>必须照序消费（GM roll13 裁决）</b>：R196 的 {@code float_1} 读的是**全局共享静态索引**；跳过该读会让
	 * 整条粒子序列错位（后续 sacred / 枯萎木等取值漂移）。26.3 无尺寸入参 ⇒ **值丢弃、读照序**。
	 *
	 * <p>种子未绑定（多人）时**不消费**（表为零、端口其它消费者亦不读表）⇒ 与「多人不绑种子」的既有登记一致。
	 *
	 * @return 环末值（端口仅用于目视/调试；粒子尺寸仍为现代默认 —— 登记偏差①）
	 */
	public static float consumeR196SizeRoll() {
		if (!MiteParticleRng.isInitialized()) {
			return 1.0F;
		}

		float h = 1.0F;

		while (h > 0.7F) {
			h = (MiteParticleRng.nextFloat1() + 1.0F) * 0.5F;
		}

		return h;
	}
}
