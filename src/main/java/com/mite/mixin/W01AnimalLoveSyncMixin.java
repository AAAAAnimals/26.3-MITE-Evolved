package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.W01AnimalLovePayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 动物发情链：canonical {@code rp.java}（EntityAnimal）三段，逐条对照宿主 {@code Animal.java}。
 *
 * <p>1) 状态设置 {@code rp:190-203 setInLove(int, boolean)}：只写 {@code bp}，并向追踪者发
 * {@code Packet85SimpleSignal(in_love)}，不产生任何粒子。</p>
 *
 * <p>2) 触发 {@code rp:289-297 bX()}：仅当血量不低于上限时 {@code bp = 600}、{@code j = null}，
 * 并 {@code setEntityState(in_love)} 通知客户端。</p>
 *
 * <p>3) 收到该状态 {@code rp:311-330 handleHealthUpdate(in_love)}：客户端连发 7 颗心，单颗公式即
 * {@code of.java:1993-2007 spawnInLoveHeartParticle()}——先连吃 3 个 {@code nextGaussian()} 乘 0.02
 * 作速度，再按 x（{@code nextFloat()} 乘宽度乘 2 再减宽度）、y（脚部 Y 加 0.5 再加 {@code nextFloat()} 乘高度）、
 * z（同 x）各吃 1 个 {@code nextFloat()}；随后 {@code bX()} 在客户端把 {@code bp} 置 600。</p>
 *
 * <p>宿主对应实现：{@code Animal.java:174-181 setInLove} 写 {@code inLove = 600} 并
 * {@code broadcastEntityEvent(18)}；{@code Animal.java:237-248 handleEntityEvent(18)} 发 7 颗心，
 * 但位置用 {@code getRandomX(1.0)}、{@code getRandomY()}、{@code getRandomZ(1.0)}——即
 * {@code Entity.java:3901/3917/3941} 的 {@code nextDouble()} 与固定 spread 1.0，既与 canonical 的
 * {@code nextFloat()} 加宽度与高度不等，又比 canonical 多消耗 3 个 double；并且宿主这条路径
 * 不设置客户端 inLove，客户端 {@code Animal.java:76-83} 的每 10 tick 单颗心永不触发。
 * {@code Animal.java:76-83} 的周期心同样是 {@code getRandomX/Y/Z} 公式。</p>
 *
 * <p>本 mixin 因此做三件事：把 {@code handleEntityEvent(18)} 整体换成本 mixin 的 canonical 7 颗心 +
 * {@code bX()} 的客户端置位；把 {@code aiStep} 里周期心的 3 个位置抽取换成 canonical 的
 * {@code nextFloat()} 公式（{@code @WrapOperation} 不调用 {@code original}，所以不会多消耗
 * {@code nextDouble()}，随机序列与 canonical 完全一致）。</p>
 */
@Mixin(Animal.class)
public abstract class W01AnimalLoveSyncMixin {
	@Shadow
	public abstract void setInLoveTime(int time);

	/** canonical {@code of.java:1993-2007 spawnInLoveHeartParticle()}，一颗心。 */
	@Unique
	private static void mite$canonicalLoveHeart(Animal self) {
		double vx = self.getRandom().nextGaussian() * 0.02;
		double vy = self.getRandom().nextGaussian() * 0.02;
		double vz = self.getRandom().nextGaussian() * 0.02;
		float width = self.getBbWidth();
		float height = self.getBbHeight();
		// 抽取顺序固定为 x -> y -> z（canonical 同一实参列表内自左向右求值）。
		double px = self.getX() + self.getRandom().nextFloat() * width * 2.0F - width;
		double py = self.getY() + 0.5 + self.getRandom().nextFloat() * height;
		double pz = self.getZ() + self.getRandom().nextFloat() * width * 2.0F - width;
		self.level().addParticle(ParticleTypes.HEART, px, py, pz, vx, vy, vz);
	}

	/** canonical {@code rp:311-330}：7 颗心后 {@code bX()}（{@code rp:289-297}）。 */
	@Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalLoveHearts(byte id, CallbackInfo ci) {
		if (id != 18) {
			return;
		}
		Animal self = (Animal) (Object) this;
		for (int i = 0; i < 7; i++) {
			mite$canonicalLoveHeart(self);
		}
		// bX(): 只有未受伤（血量不低于上限）才转入发情；客户端只做本地置位，不再广播。
		if (self.getHealth() >= self.getMaxHealth()) {
			self.setInLoveTime(600);
		}
		ci.cancel();
	}

	/** 周期心 x 抽取：canonical 用 {@code nextFloat()} 乘宽度乘 2 再减宽度。 */
	@WrapOperation(
			method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Animal;getRandomX(D)D"))
	private double mite$canonicalHeartX(Animal self, double spread, Operation<Double> original) {
		float width = self.getBbWidth();
		return self.getX() + self.getRandom().nextFloat() * width * 2.0F - width;
	}

	/** 周期心 y 抽取：canonical 为脚部 Y 之上再加 {@code nextFloat()} 乘高度（宿主的加 0.5 保留在原处）。 */
	@WrapOperation(
			method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Animal;getRandomY()D"))
	private double mite$canonicalHeartY(Animal self, Operation<Double> original) {
		return self.getY() + self.getRandom().nextFloat() * self.getBbHeight();
	}

	/** 周期心 z 抽取，同 x。 */
	@WrapOperation(
			method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Animal;getRandomZ(D)D"))
	private double mite$canonicalHeartZ(Animal self, double spread, Operation<Double> original) {
		float width = self.getBbWidth();
		return self.getZ() + self.getRandom().nextFloat() * width * 2.0F - width;
	}

	/** rp.c:42-50 -> jm.b:163-167 -> jx.b:217-221：每 10 tick 向 16 格内每个玩家重发一次剩余值。 */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$periodicLoveCounter(CallbackInfo ci) {
		Animal self = (Animal) (Object) this;
		int remaining = self.getInLoveTime();
		if (!(self.level() instanceof ServerLevel level) || remaining <= 0 || remaining % 10 != 0) return;
		for (ServerPlayer near : level.players()) {
			double dx = near.getX() - self.getX();
			// R196 uf.v is the eye-origin position; uf.getFootPosY subtracts this exact float constant.
			double dy = near.getY() + (double) 1.62F - self.getY();
			double dz = near.getZ() - self.getZ();
			if (dx * dx + dy * dy + dz * dz < 256.0) {
				// canonical world_server.h 是该维度的玩家列表：只给「该维度且 16 格内」的玩家，各发一次。
				ServerPlayNetworking.send(near, new W01AnimalLovePayload(self.getId(), remaining));
			}
		}
	}
}
