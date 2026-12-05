package com.mite.content;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * A-196：canonical {@code ss.l_():61-78} 的物品实体运动前缀。
 *
 * <pre>
 * ss:61   this.y -= 0.04F;                                   // 每 tick 恒定重力
 * ss:62-69 if (item == yc.N（羽毛）) { if (y &lt; -0.1F) y = -0.1F; x *= 0.95F; z *= 0.95F; }
 * ss:71-75 if ((inWater || inLava) &amp;&amp; y &lt; 0) { y *= (feather ? 0.4F : 0.7F); x *= 0.9F; z *= 0.9F; }
 * ss:85-106 落地/空气阻力 *_= 0.98（地面 0.588 或 block friction×0.98）、落地 y *= -0.5 —— 由宿主 tick 承担
 * </pre>
 *
 * <p>26.3 对应行为分散在 {@code ItemEntity.tick}（{@code ItemEntity.java:132-138} 的介质分支）与
 * {@code Entity.applyGravity}（{@code Entity.java:1570-1575}）：介质够深（fluidHeight &gt; 0.1）时
 * 走 {@code setFluidMovement(0.99/0.95)} 且**不加重力**，否则才 applyGravity。R196 没有深度门，
 * 且重力恒定。故此处按入口替换：深介质经 {@link #r196FluidStep}，其余经 {@link #r196AfterGravity}。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteItemEntityMotion {
	private MiteItemEntityMotion() {}

	/** ss:61-75：深度介质分支（替换 26.3 的 setUnderwaterMovement / setUnderLavaMovement）。 */
	public static void r196FluidStep(ItemEntity item) {
		Vec3 dm = item.getDeltaMovement();
		boolean feather = item.getItem().is(Items.FEATHER);
		double x = dm.x;
		double y = dm.y - 0.04D;
		double z = dm.z;
		if (feather) {
			if (y < -0.1D) {
				y = -0.1D;
			}
			x *= 0.95D;
			z *= 0.95D;
		}
		if (y < 0.0D) {
			y *= feather ? 0.4D : 0.7D;
			x *= 0.9D;
			z *= 0.9D;
		}
		item.setDeltaMovement(x, y, z);
	}

	/** ss:61-75：空中与浅介质（26.3 会走 applyGravity 的那一支）。 */
	public static void r196AfterGravity(ItemEntity item) {
		boolean feather = item.getItem().is(Items.FEATHER);
		boolean inFluid = item.isInWater() || item.isInLava();
		if (!feather && !inFluid) {
			return;
		}
		Vec3 dm = item.getDeltaMovement();
		double x = dm.x;
		double y = dm.y;
		double z = dm.z;
		if (feather) {
			if (y < -0.1D) {
				y = -0.1D;
			}
			x *= 0.95D;
			z *= 0.95D;
		}
		if (inFluid && y < 0.0D) {
			y *= feather ? 0.4D : 0.7D;
			x *= 0.9D;
			z *= 0.9D;
		}
		item.setDeltaMovement(x, y, z);
	}
}