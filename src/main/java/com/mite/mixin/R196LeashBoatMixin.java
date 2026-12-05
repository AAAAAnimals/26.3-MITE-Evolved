package com.mite.mixin;

import com.mite.content.MiteLeash;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import org.spongepowered.asm.mixin.Mixin;

/**
 * R196 拴绳：船侧（canonical {@code on.java:388-395} —— 带乘客的船（{@code oq.bU()}）只做 &gt;10 掉绳，不给弹簧推力；
 * 空船与陆生生物一样走 {@code :408-415} 的分量推力）。
 *
 * <p>现代 {@code AbstractBoat.java:55} 直接实现 {@code Leashable} 默认值（断裂 12 / 弹性 6 / 扳手力矩），
 * 与 R196 不同；这里覆写成 10 / 脚部距离 / 分量推力。
 */
@Mixin(AbstractBoat.class)
public abstract class R196LeashBoatMixin {
	public double leashSnapDistance() {
		return 10.0; // canonical on:417
	}

	public double leashDistanceTo(Entity entity) {
		return MiteLeash.feetDistance((Entity) (Object) this, entity);
	}

	public boolean checkElasticInteractions(Entity leashHolder, Leashable.LeashData leashData) {
		Entity self = (Entity) (Object) this;
		if (!self.getPassengers().isEmpty()) {
			return false; // canonical on:388-395：带乘客只允许 &gt;10 掉绳
		}

		MiteLeash.applyCanonicalPush(self, leashHolder, MiteLeash.feetDistance(self, leashHolder));
		return false;
	}

	public void leashTooFarBehaviour() {
		MiteLeash.snap((Entity) (Object) this);
	}
}
