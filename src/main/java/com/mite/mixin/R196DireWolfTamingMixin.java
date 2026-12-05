package com.mite.mixin;

import com.mite.content.MiteEntities;
import com.mite.content.MiteMoon;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 狼族驯服判定接入现代 {@code Wolf}（现代为固定 {@code random.nextInt(3) == 0}）。
 *
 * <pre>
 * // 原版狼 sf.getTamingOutcome:350-365
 * float roll = rand.nextFloat();
 * if (roll &lt; 0.05F) return -1;
 * if (roll &lt; 0.10F) return 0;
 * if (roll &gt; 0.90F) return 1;
 * roll += rand.nextFloat() * player.getExperienceLevel() * 0.02F;
 * return roll &lt; 0.2F ? -1 : (roll &lt; 0.8F ? 0 : 1);
 *
 * // 恐狼 EntityDireWolf.getTamingOutcome:42-59
 * if (roll &lt; 0.2F) return -1;
 * if (roll &lt; 0.4F) return 0;
 * if (roll &gt; 0.95F) return 1;
 * roll += rand.nextFloat() * player.getExperienceLevel() * 0.02F;
 * return roll &lt; 0.5F ? -1 : (roll &lt; 1.0F ? 0 : 1);
 * </pre>
 *
 * <p>消费点 {@code sf.onEntityRightClicked:397-420}：{@code taming_cooldown == 0} 才判定；
 * {@code outcome &lt;= 0} → 失败（{@code < 0} 且非蓝月夜 → 激怒玩家）并置 {@code taming_cooldown = 100}；
 * 否则驯服（坐姿 + 主人 + 清目标）并播放 {@code nextInt(2) == 0 ? mob.wolf.bark : mob.wolf.panting}；
 * 非创造模式消耗 1 个手持物。冷却递减见 {@code oq.l_():246-250}。
 *
 * <p><b>登记（未完成）</b>：R196 {@code isAttacking()} 以现代 {@code !isAngry()} 近似；
 * 实体事件用现代 {@code 6/7}（烟雾/爱心）近似 R196 {@code EnumEntityState.tame_failure/tame_success}；
 * R196 的「激怒」为攻击目标，现代额外设置持久愤怒（{@code setPersistentAngerTarget}）作为近似。
 */
@Mixin(Wolf.class)
public class R196DireWolfTamingMixin {
	/** R196 {@code oq.taming_cooldown}（{@code oq.java:5}）。 */
	@Unique
	private int mite$tamingCooldown;

	/** R196 {@code oq.l_():246-250}：每 tick 递减。 */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$tickTamingCooldown(CallbackInfo ci) {
		if (this.mite$tamingCooldown > 0) {
			this.mite$tamingCooldown--;
		}
	}

	/**
	 * R196 {@code sf:397-400}：{@code taming_cooldown != 0} 时不判定、**不消耗**物品
	 * （现代 {@code Wolf.mobInteract} 会先 {@code itemStack.consume(1, player)} 再 {@code tryToTame}）。
	 */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$tamingCooldownGate(Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Wolf self = (Wolf) (Object) this;

		var state = (com.mite.content.MiteWitchAlly) self;
		if (state.mite$looksAngry() || state.mite$isHostileToPlayers()
				|| (!self.isTame() && player.getItemInHand(hand).is(Items.BONE) && state.mite$isAttacking())) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (this.mite$tamingCooldown > 0 && !self.isTame() && !self.level().isClientSide()
				&& player.getItemInHand(hand).is(Items.BONE)) {
			cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
		}
	}

	@Inject(method = "tryToTame", at = @At("HEAD"), cancellable = true)
	private void mite$r196Tame(Player player, CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;

		var state = (com.mite.content.MiteWitchAlly) self;
		if (state.mite$looksAngry() || state.mite$isHostileToPlayers() || state.mite$isAttacking()) {
			ci.cancel();
			return;
		}

		// canonical EntityHellhound：`bT():83-85` **恒 false**（永不「已驯服」）、`isFoodItem:98-100` 恒 false（不可喂食）
		// ⇒ 地狱犬**不可驯服**。R196 的骨头点击虽会走 `sf.onEntityRightClicked:397-424`，但即便成功也因 `bT()` 恒 false
		// 而永不成为驯服宠物 ⇒ 总经理裁决：统一按**失败**处理（烟 + `taming_cooldown=100`），不置驯服/不置主人。
		if (self.getType() == MiteEntities.HELLHOUND) {
			self.setInSittingPose(false);
			this.mite$tamingCooldown = 100;
			self.level().broadcastEntityEvent(self, (byte) 6);
			ci.cancel();
			return;
		}

		boolean direWolf = self.getType() == MiteEntities.DIRE_WOLF;

		if (!direWolf && self.getType() != EntityTypes.WOLF) {
			return;
		}

		float roll = self.getRandom().nextFloat();
		int outcome;

		if (direWolf) {
			if (roll < 0.2F) {
				outcome = -1;
			} else if (roll < 0.4F) {
				outcome = 0;
			} else if (roll > 0.95F) {
				outcome = 1;
			} else {
				roll += self.getRandom().nextFloat() * player.experienceLevel * 0.02F;
				outcome = roll < 0.5F ? -1 : (roll < 1.0F ? 0 : 1);
			}
		} else {
			if (roll < 0.05F) {
				outcome = -1;
			} else if (roll < 0.1F) {
				outcome = 0;
			} else if (roll > 0.9F) {
				outcome = 1;
			} else {
				roll += self.getRandom().nextFloat() * player.experienceLevel * 0.02F;
				outcome = roll < 0.2F ? -1 : (roll < 0.8F ? 0 : 1);
			}
		}

		if (outcome <= 0) {
			self.setInSittingPose(false);
			this.mite$tamingCooldown = 100;
			self.level().broadcastEntityEvent(self, (byte) 6);

			if (outcome < 0 && !MiteMoon.isBlueMoon(self.level().getOverworldClockTime())) {
				// J10-03: sf.d(player) = setTarget + startTargetCountdown + setHostileToPlayers (not modern persistent anger)
				self.setTarget(player);
				state.mite$startTargetCountdown();
				state.mite$setHostileToPlayers(true);
			}
		} else {
			self.tame(player);
			self.setOrderedToSit(true);
			self.setTarget(null);
			self.getNavigation().stop();
			self.level().broadcastEntityEvent(self, (byte) 7);
			// R196：`this.makeSound(this.ab.nextInt(2) == 0 ? "mob.wolf.bark" : "mob.wolf.panting")`
			// 现代 `LivingEntity.makeSound(SoundEvent)` = playSound(sound, getSoundVolume(), getVoicePitch())
			// —— 与 R196 的 getSoundVolume/getSoundPitch（含 2 次 nextFloat 的 pitch 抽取）同构。
			self.makeSound(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",
					self.getRandom().nextInt(2) == 0 ? "entity.wolf.bark" : "entity.wolf.pant")));
		}

		ci.cancel();
	}
}
