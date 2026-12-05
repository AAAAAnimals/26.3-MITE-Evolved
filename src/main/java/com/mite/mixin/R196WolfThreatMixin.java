package com.mite.mixin;

import com.mite.content.MiteWolfThreat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code oq.c():190-222} 的接线：狼的威胁察觉 + 冷却 + 追击（O-287 第 2 半）。
 *
 * <p>R196 里这段在 {@code oq.c()}（实体每 tick 更新，**不是 goal**）⇒ 按每 tick 结算，
 * 内部再用 {@code getTicksExistedWithOffset() % 10} 每 10 tick 才尝试一次。因此本 mixin 注入
 * {@code tick} 的 TAIL，并且<b>不要</b>套用 goal 的 3 tick 扫描口径。
 *
 * <p>{@code warnOwner()} 在基类 {@code oq:184-186} 是空的，真正的实现是 {@code sf:592-594}
 * （{@code nextInt(8)==0 ? mob.wolf.growl : mob.wolf.bark}）——端口用现代音效常量同序实现。
 */
@Mixin(Wolf.class)
public abstract class R196WolfThreatMixin {
	@Unique
	private LivingEntity mite$threateningEntity;

	@Unique
	private int mite$threateningCountdown;

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196ThreatTick(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;
		Level level = self.level();

		if (level.isClientSide() || !self.isAlive()) {
			return;
		}

		// oq.c():194-208
		if (self.isTame()
				&& (self.isOrderedToSit() || self.getTarget() == null)
				&& MiteWolfThreat.threatTick(self)
				&& MiteWolfThreat.threatRoll()
				&& MiteWolfThreat.hasPlayerWithin16(self)) {
			LivingEntity owner = self.getOwner() instanceof LivingEntity living ? living : null;

			for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class,
					MiteWolfThreat.threatSearchBox(self))) {
				if (MiteWolfThreat.isAThreat(self, candidate, owner)) {
					this.mite$r196WarnOwner(self);
					this.mite$r196SetThreatening(candidate);
					break;
				}
			}
		}

		// oq.c():210-216
		if (this.mite$threateningCountdown > 0) {
			this.mite$threateningCountdown--;
		}

		if (this.mite$threateningCountdown == 0) {
			this.mite$threateningEntity = null;
		}

		// oq.c():218-220 + pe:51-59
		LivingEntity threat = this.mite$r196GetThreatening();

		if (threat != null) {
			self.getLookControl().setLookAt(threat, 10.0F, self.isInSittingPose() ? 20.0F : 40.0F);
		}
	}

	/** {@code sf:592-594} {@code warnOwner()}：{@code nextInt(8)==0} 才是 growl，否则 bark（消耗实体随机）。 */
	@Unique
	private void mite$r196WarnOwner(Wolf self) {
		boolean growl = self.getRandom().nextInt(8) == 0;
		// 登记：现代 1.21.4 把狼声拆到 WolfSoundVariant（DataComponents.WOLF_SOUND_VARIANT）；
		// growl = growlSound()，bark = 该变体的 ambientSound()（现代无独立 bark 常量）。
		net.minecraft.core.Holder<net.minecraft.world.entity.animal.wolf.WolfSoundVariant> sounds =
				self.get(net.minecraft.core.component.DataComponents.WOLF_SOUND_VARIANT);

		if (sounds == null) {
			return;
		}

		var set = sounds.value().adultSounds();
		self.makeSound(growl ? set.growlSound().value() : set.ambientSound().value());
	}

	/** {@code oq:224-233}。 */
	@Unique
	private void mite$r196SetThreatening(LivingEntity candidate) {
		LivingEntity target = candidate != null && candidate.isAlive() ? candidate : null;
		this.mite$threateningEntity = target;

		if (target != null) {
			this.mite$threateningCountdown = MiteWolfThreat.threateningCountdown((Wolf) (Object) this);
		}
	}

	/** {@code oq:235-243}：死亡 / 冷却为 0 / 已有 getTarget() 时清空。 */
	@Unique
	private LivingEntity mite$r196GetThreatening() {
		Wolf self = (Wolf) (Object) this;

		if (this.mite$threateningEntity != null && !this.mite$threateningEntity.isAlive()) {
			this.mite$threateningEntity = null;
		} else if (this.mite$threateningCountdown == 0 || (self instanceof Mob mob && mob.getTarget() != null)) {
			this.mite$threateningEntity = null;
		}

		return this.mite$threateningEntity;
	}
}
