package com.mite.mixin;

import com.mite.content.R196SilverfishLegacyAiBridge;

import com.mite.content.MiteSilverfish;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Silverfish;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 蠹虫基类 {@code tq.az():10-15}（{@code tq extends tm}）：maxHealth 8、movementSpeed 0.6、
 * attackDamage 3；followRange 承 {@code tm:237-240} = 32。R196 无护甲属性 → {@code ARMOR 0}。
 *
 * <p>端口 MITE 蠹虫系（`MiteCopperspine`/`MiteHoarySilverfish`/`MiteNetherspawn`）覆写自身 R196 值。
 */
@Mixin(Silverfish.class)
public abstract class R196SilverfishAttributesMixin extends Monster {
	@Unique
	private int mite$hurtCounter;

	protected R196SilverfishAttributesMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	@Inject(method = "registerGoals", at = @At("RETURN"))
	private void mite$removeModernInfestation(CallbackInfo ci) {
		// AI-A20：自定义蠹虫（tq 子类）同走 tq/on.bl 旧链（tq.e_():23-25 子类不覆写），不再跳过。
		// tq:115-167 only wakes existing hosts after damage; it never actively merges into stone.
		this.goalSelector.removeAllGoals(goal -> goal.getClass().getSimpleName().contains("MergeWithStone")
				|| goal.getClass().getSimpleName().contains("WakeUpFriends"));
	}

	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$armCanonicalFriends(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		// AI-A20：自定义蠹虫（tq 子类）同走 tq/on.bl 旧链（tq.e_():23-25 子类不覆写），不再跳过。
		// tq:59-69: only a successful entity/magic hit arms the counter, without extending it.
		if (cir.getReturnValueZ() && this.mite$hurtCounter <= 0
				&& (source.getEntity() != null || source.is(DamageTypes.MAGIC))) {
			this.mite$hurtCounter = 20;
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		// AI-A20：自定义蠹虫同走旧链（tq 子类不覆写 e_/bl/a(nn,float)），不再跳过。
		// canonical tq.bl:117-157：受击唤醒计数递减，归零时扫描并还原 infested stone。
		if (this.mite$hurtCounter > 0 && --this.mite$hurtCounter == 0) {
			MiteSilverfish.revertInfestedStone((Silverfish) (Object) this, level);
		}
		// canonical tq.bl:159-165：收尾必须在「递减 + 扫描」之后（同 tick 次序红线）。
		// 普通蠹虫的 goal 只在 goalSelector.tick()（Mob:730）里跑，本方法在其后（Mob:738），
		// 故此处回调即 canonical 的 super.bl → 扫描 → 尾巴 次序。
		((R196SilverfishLegacyAiBridge) (Object) this).mite$runLegacyAiTail();
	}

	@Inject(method = "getWalkTargetValue", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalStonePreference(BlockPos pos, LevelReader level,
			CallbackInfoReturnable<Float> cir) {
		// AI-A20：自定义蠹虫（tq 子类）同走 tq/on.bl 旧链（tq.e_():23-25 子类不覆写），不再跳过。
		// tq:169-172 + tm:185-187: stone only; inherit spawner origin and R196 brightness.
		Silverfish self = (Silverfish) (Object) this;
		cir.setReturnValue(level.getBlockState(pos.below()).is(Blocks.STONE) ? 10.0F
				: com.mite.content.W07R196GoalSupport.walkTargetWeight(self, pos.getX(), pos.getY(), pos.getZ()));
	}

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196SilverfishAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.MAX_HEALTH, 8.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.MOVEMENT_SPEED, 0.6)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
