package com.mite.mixin;

import com.mite.content.MitePeerWarning;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * F-0769：受伤示警收窄到 canonical 覆写了 {@code considerFleeing} 的那一族（{@code rp} 家畜 + {@code rs} 马）。
 *
 * <pre>
 * rp.attackEntityFrom(damage):146-168
 *   if (result.entityWasNegativelyAffected()) {
 *      if (!(this instanceof oq) || !((oq)this).bT()) this.warnPeersOfAttacker(this.getClass(), damage.getResponsibleEntity());
 * </pre>
 *
 * <p>宿主注入点：{@code LivingEntity.hurtServer}（26.3 Animal 继承此方法，无本类声明；下方保留 Animal 类型门），返回 {@code true} 对应
 * canonical 的 {@code entityWasNegativelyAffected()}（见 F-0954 的等价性证明）。
 *
 * <p><b>收窄依据</b>：canonical 只有 {@code EntityLivestock.java:344-349}（{@code rp}）与
 * {@code rs.java:1445-1449}（马）覆写了 {@code considerFleeing}；其它 Animal 走 {@code of.java:2487-2493}
 * 的通用式（带 {@code ab.nextInt(2)}），不进入 {@code warnPeersOfAttacker} 的家庭示警链。因此本 mixin 只在
 * 这两族上注入，wolf/ocelot 的 Entity 级示警不在 Animal 层重复。
 *
 * <p><b>未游戏验证</b>（{@code runtime=NOT_TESTED}）。
 */
@Mixin(net.minecraft.world.entity.LivingEntity.class)
public abstract class R196AnimalFleeWarningMixin {
	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$warnPeersOfAttacker(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof Animal self)) {
			return;
		}
		if (!(com.mite.content.MiteLivestock.isR196Livestock(self)
				|| self instanceof net.minecraft.world.entity.animal.equine.AbstractHorse)) {
			return;
		}
		if (!Boolean.TRUE.equals(cir.getReturnValue())) {
			return;
		}
		if (self instanceof TamableAnimal tame && tame.isTame()) {
			return;
		}
		@SuppressWarnings({"unchecked", "rawtypes"})
		Class<? extends Animal> peerClass = (Class) self.getClass();
		if (self.getType() == net.minecraft.world.entity.EntityTypes.COW) {
			peerClass = net.minecraft.world.entity.animal.cow.AbstractCow.class;
		} else if (self instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) {
			peerClass = net.minecraft.world.entity.animal.equine.AbstractHorse.class;
		}
		MitePeerWarning.warnPeersOfAttacker(self, peerClass, source.getEntity());
	}
}