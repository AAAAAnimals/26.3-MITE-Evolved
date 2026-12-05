package com.mite.content;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.Vec3;

/**
 * R196 拴绳力学（canonical {@code on.java:382-426} 的 {@code bF()} 后段 + {@code og.java:1194-1202}）。
 *
 * <pre>
 * on:387  float var2 = this.d(var1);                    // nn:1527-1530 位置(脚部 posX/Y/Z)欧氏距离
 * on:404-406  if (var2 &gt; 4.0F) this.k().a(var1, 1.0)    // 寻路速度（端口由现代寻路承载，登记）
 * on:408-415  if (var2 &gt; 6.0F) { 每轴 x += (d/var2)*|d/var2|*0.4 }
 * on:417-420  if (var2 &gt; 10.0F) { 掉绳 this.a(true,true); 播 random.pop 于 holder 0.2/0.7 }
 * on:388-395  若为带乘客的船（oq.bU）：仅 &gt;10 掉绳，无弹簧
 * </pre>
 *
 * <p>现代 {@code Leashable} 默认是 bbox 中心距离、弹性 6（且按宽度扣减）、断裂 12、扳手力矩 + 0.11 速度传递
 * （{@code Leashable.java:158-225}）。本类把 R196 的三项（距离度量、&gt;10 断裂、&gt;6 分量推力）显式表达。
 * 寻路目标与 home 半径（canonical 每 tick {@code b(x,y,z,5)}，现代 {@code PathfinderMob:71} 一次设定）属同类差异，
 * 已在对应 finding 登记。
 */
public final class MiteLeash {
	private MiteLeash() {
	}

	/** canonical {@code nn.d(nn):1527-1530}：位置（脚部 {@code posX/Y/Z}）欧氏距离。 */
	public static double feetDistance(Entity self, Entity other) {
		double dx = self.getX() - other.getX();
		double dy = self.getY() - other.getY();
		double dz = self.getZ() - other.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** canonical {@code on:408-415}：分量归一后乘自身绝对值再乘 0.4 加到速度上。 */
	public static void applyCanonicalPush(Entity self, Entity holder, double distance) {
		if (distance <= 6.0) {
			return;
		}

		double dx = (holder.getX() - self.getX()) / distance;
		double dy = (holder.getY() - self.getY()) / distance;
		double dz = (holder.getZ() - self.getZ()) / distance;
		self.addDeltaMovement(new Vec3(dx * Math.abs(dx) * 0.4, dy * Math.abs(dy) * 0.4, dz * Math.abs(dz) * 0.4));
	}

	/** canonical {@code on:417-420}：断裂前在 holder 处播 {@code random.pop}（音量 0.2、音高 0.7）。 */
	public static void playPopSound(Entity holder) {
		holder.level()
			.playSound(null, holder.getX(), holder.getY(), holder.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.2F, 0.7F);
	}

	/** 断裂：先播 pop 再掉绳（canonical {@code this.a(true, true)}）。 */
	public static void snap(Entity self) {
		Entity holder = ((Leashable) self).getLeashHolder();
		if (holder != null) {
			playPopSound(holder);
		}

		((Leashable) self).dropLeash();
	}
}
