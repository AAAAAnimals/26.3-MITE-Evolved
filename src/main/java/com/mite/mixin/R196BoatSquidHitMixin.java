package com.mite.mixin;

import com.mite.content.MiteSquidPrey;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 鱿鱼撞船六次破船链（SF-0059；canonical {@code sq.java:163-168,407-417,475-500}、
 * {@code of.java:2171-2173}、{@code sc.java:286-288}）。
 *
 * <pre>
 * sq:476-497  f(entity)（碰撞回调）：
 *     if (onServer &amp;&amp; !dead &amp;&amp; entity instanceof sc) {
 *        if (sc.canDestroyBoatOnCollision(this)) {           // 即 sc.target == this 船
 *           if (++recent_hits_from_squid &gt;= 6) { 播 1012 (=mob.zombie.woodbreak 2.0/随机音高)、
 *              this.x() 自杀、掉 3 木板(aqz.C) + 2 木棍(yc.F) at 0.0 偏移、return（不再走 super.f）}
 *           播 1010 (=mob.zombie.wood 2.0/随机音高)
 *        }
 *     }
 *     super.f(entity)                                        // 常规推挤
 * sq:166-168  l_()（每 tick）：onServer &amp;&amp; recent_hits&gt;0 &amp;&amp; getTicksExistedWithOffset()%200==0 ⇒ 计数减一
 *             （nn:308-310 getTicksExistedWithOffset = ticksExisted + entityId*47）
 * sq:409-416  NBT：byte 存 "recent_hits_from_squid"
 * </pre>
 *
 * <p>现代 {@code AbstractBoat} 只有常规推挤（{@code push(Entity):178-186}），没有鱿鱼合格计数、没有 200 tick
 * 相位衰减、没有该 byte 持久化。这里把三段补齐；命中声用现代等价音（{@code entity.zombie.attack_wooden_door}
 * / {@code entity.zombie.break_wooden_door}），音量/音高与 canonical 一致（2.0 / (r1-r2)*0.2+1，{@code bfl:2539/2545}），
 * 声源取方块角 +0.5（{@code nn:2569-2579} 的 {@code getBlockPosX/Y/Z} = 向下取整）。
 *
 * <p><b>登记</b>：① 1.6.4 的 {@code mob.zombie.wood/woodbreak} 属 hostile 音类，现代 {@code playSound} 需显式
 * 源类别，这里用 {@code NEUTRAL}（只影响客户端音类滑块，不影响可听性/数值）；② 现代 {@code AbstractBoat.push}
 * 自身对「实体足部高于船底」的情况不再调 {@code super.push}（船体物理门），而 canonical {@code sq.f} 无高度门：
 * 本注入在 HEAD，故<b>计数/音效</b>不受该门影响，只有船体被推的位移量在现代门内才会为 0。
 */
@Mixin(AbstractBoat.class)
public abstract class R196BoatSquidHitMixin {
	@Unique
	private int mite$squidHits;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$decaySquidHits(CallbackInfo ci) {
		AbstractBoat self = (AbstractBoat) (Object) this;

		if (!self.level().isClientSide() && this.mite$squidHits > 0
				&& (self.tickCount + self.getId() * 47) % 200 == 0) {
			this.mite$squidHits--;
		}
	}

	@Inject(method = "push", at = @At("HEAD"), cancellable = true)
	private void mite$squidCollision(Entity entity, CallbackInfo ci) {
		AbstractBoat self = (AbstractBoat) (Object) this;

		if (self.level().isClientSide() || self.isRemoved() || !(entity instanceof Squid squid)) {
			return;
		}

		if (!(squid instanceof MiteSquidPrey prey) || prey.mite$getPrey() != self.getFirstPassenger()) {
			return; // canonical sc.canDestroyBoatOnCollision：仅当鱿鱼目标就是这条船
		}

		float pitch = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2F + 1.0F;

		if (++this.mite$squidHits >= 6) {
			self.level()
				.playSound(null, mite$soundPos(self.getX()), mite$soundPos(self.getY()), mite$soundPos(self.getZ()),
					SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.NEUTRAL, 2.0F, pitch);
			self.discard();

			com.mite.content.MiteBoatLifecycle.dropBrokenHull(self);

			ci.cancel();
			return;
		}

		self.level()
			.playSound(null, mite$soundPos(self.getX()), mite$soundPos(self.getY()), mite$soundPos(self.getZ()),
				SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.NEUTRAL, 2.0F, pitch);
	}

	/**
	 * canonical {@code sq:481/495} 以 {@code getBlockPosX/Y/Z()}（{@code nn.java:2569-2579}，{@code ls.c} =
	 * 向下取整）取声源，世界音再各 +0.5（{@code bfl.java:2539/2545}）⇒ 声源是<b>方块角</b>+0.5，不是实体浮点坐标+0.5。
	 */
	@Unique
	private static double mite$soundPos(double coord) {
		return Math.floor(coord) + 0.5;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSquidHits(ValueOutput output, CallbackInfo ci) {
		output.putByte("recent_hits_from_squid", (byte) this.mite$squidHits);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readSquidHits(ValueInput input, CallbackInfo ci) {
		this.mite$squidHits = input.getByteOr("recent_hits_from_squid", (byte) 0);
	}
}
