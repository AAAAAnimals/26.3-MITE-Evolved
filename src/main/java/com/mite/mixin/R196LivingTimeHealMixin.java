package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-292（FS-AI-09）：R196 的**全局自然回血**——每 1000 tick 回复 10% 最大生命。
 *
 * <pre>
 * of.c():2034-2037
 *   if (!this.q.I && this.getTicksExistedWithOffset() % 1000 == 0
 *       && !(this instanceof uf) && this.healsWithTime()) {
 *      this.healByPercentage(0.1F);
 *   }
 *
 * of.healsWithTime():2009-2011   return !this.aM();      // aM() = 生物属性 == UNDEAD
 * of.healByPercentage:2364-2374  !this.M && health &gt; 0 && health &lt; max → set(health + max*percentage)
 * nn.getTicksExistedWithOffset:308-310   return this.ac + this.k * 47;   // ticksExisted + entityId*47
 * </pre>
 *
 * <p>端口原先只有 {@code MiteEarthElemental} 自己实现了这一段（现已移除），其余非亡灵生物完全不回血。
 * 本 mixin 在 {@code LivingEntity.tick()} 尾部统一注入一次，相位与 canonical 一致
 * （{@code LivingEntity.tick()} 首行 {@code super.tick()} 已把 {@code tickCount} 加 1）。
 *
 * <p>排除项逐条对应 canonical：{@code q.I}（客户端）→ {@code level().isClientSide()}；
 * {@code instanceof uf}（玩家）→ {@code instanceof Player}；{@code healsWithTime()} → {@link com.mite.content.MiteHealsWithTime}
 * （未实现该接口的实体回落到 {@code !isInvertedHealAndHarm()}，等价 canonical {@code of:2009-2011} 的 {@code !aM()}）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(LivingEntity.class)
public abstract class R196LivingTimeHealMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196HealByPercentageOverTime(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (self.level().isClientSide() || self instanceof Player) {
			return;
		}

		// canonical nn:308-310 —— getTicksExistedWithOffset() = ticksExisted + entityId * 47
		if ((self.tickCount + self.getId() * 47) % 1000 != 0) {
			return;
		}

		// canonical of:2009-2011 healsWithTime() = !aM() = 非亡灵；
		// 但存在覆写：EntityFireElemental:155-157 false、sb:137-139 false、EntityEarthElemental:315-317 true
		// ⇒ 走 MiteHealsWithTime 覆写通道（未实现者等价于 !isInvertedHealAndHarm()）。
		boolean healsWithTime = self instanceof com.mite.content.MiteHealsWithTime heals
				? heals.mite$healsWithTime()
				: !self.isInvertedHealAndHarm();

		if (!healsWithTime || self.isDeadOrDying()) {
			return;
		}

		float health = self.getHealth();

		if (health <= 0.0F) {
			return;
		}

		float maxHealth = self.getMaxHealth();

		// canonical healByPercentage：只在未满血时 set(health + max*0.1)
		if (health < maxHealth) {
			self.setHealth(health + maxHealth * 0.1F);
		}
	}
}
