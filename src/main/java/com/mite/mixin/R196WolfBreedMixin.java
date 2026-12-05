package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 **普通狼**（{@code sf}）的繁殖：canonical {@code sf.b(nk):504-520}（幼体）+ {@code sf.a(rp):530-542}（配对）。
 *
 * <pre>
 * sf:504-520  var2 = (sf)this.getClass().getConstructor(abw.class).newInstance(this.q);   // 幼体 = 父体运行期实际类
 *             if (this.h_() 非空) { var2.b(名字); var2.j(true); }                        // 复制主人 + 置驯服（重跑 az()）
 *             // **全程不消费随机数**（R196 无变种/项圈/声音变体）
 * sf:530-542  非自身 + getClass() 同类 + 对方不 bU()（坐姿）+ 双方 bY()（求偶）——**无**驯服门
 * </pre>
 *
 * 现代 {@code Wolf.getBreedOffspring:592-612} 固定创建普通狼后还会 {@code nextBoolean()}（变种）、
 * {@code DyeColor.getMixedColor}（**消费世界随机**）、{@code WolfSoundVariants.pickRandomSoundVariant}
 * （**消费实体随机**）⇒ 随机调用顺序与次数都与 R196 不符，必须改写；{@code Wolf.canMate:620-631} 额外要求双方**已驯服**。
 *
 * <p>只处理 {@code EntityTypes.WOLF}；{@code MiteDireWolf}/{@code MiteHellhound} 各自覆写（不经此处）。
 */
@Mixin(Wolf.class)
public abstract class R196WolfBreedMixin {
	@Inject(method = "getBreedOffspring", at = @At("HEAD"), cancellable = true)
	private void mite$r196WolfOffspring(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<Wolf> cir) {
		Wolf self = (Wolf) (Object) this;

		if (self.getType() != EntityTypes.WOLF) {
			return;
		}

		Wolf baby = EntityTypes.WOLF.create(level, EntitySpawnReason.BREEDING);

		if (baby == null) {
			cir.setReturnValue(null);
			return;
		}

		// canonical sf:513-517 + oq:78-84：仅复制主人名并置驯服；j(true) 会重跑 az()
		// （属性由 R196WolfTamedAttributeMixin 接管 ⇒ 狼 12/32），**不消费任何随机**。
		if (self.isTame() && self.getOwnerReference() != null) {
			baby.setOwnerReference(self.getOwnerReference());
			baby.setTame(true, true);
		}

		cir.setReturnValue(baby);
	}

	/** canonical {@code sf.a(rp):530-542}：非自身、同类、对方不在坐姿、双方求偶；**无**驯服门。 */
	@Inject(method = "canMate", at = @At("HEAD"), cancellable = true)
	private void mite$r196WolfMate(Animal partner, CallbackInfoReturnable<Boolean> cir) {
		Wolf self = (Wolf) (Object) this;

		if (self.getType() != EntityTypes.WOLF) {
			return;
		}

		cir.setReturnValue(partner != null && partner != self && partner.getClass() == self.getClass()
				&& !((Wolf) partner).isInSittingPose() && self.isInLove() && partner.isInLove());
	}
}
