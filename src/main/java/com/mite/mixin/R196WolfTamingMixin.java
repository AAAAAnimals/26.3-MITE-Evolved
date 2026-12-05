package com.mite.mixin;

import com.mite.content.MiteMoon;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.TamableAnimal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code sf.getTamingOutcome:350-366} + {@code sf.onEntityRightClicked:397-423}。
 *
 * <p>驯服判定照抄三段式：
 * <ol>
 *   <li>{@code roll = nextFloat()}；{@code <0.05 → -1}（失败且 {@code d(player)} 变敌对）、
 *       {@code <0.1 → 0}（普通失败）、{@code >0.9 → 1}（成功）；</li>
 *   <li>否则 {@code roll += nextFloat() * player.getExperienceLevel() * 0.02F}，
 *       {@code <0.2 → -1}、{@code <0.8 → 0}、否则 {@code 1}；</li>
 *   <li>失败置 {@code taming_cooldown = 100} 刻并广播失败粒子；成功播 bark/panting（{@code nextInt(2)==0}）。</li>
 * </ol>
 * 现代 {@code Wolf.mobInteract:452-489} 用 {@code nextInt(3)==0}、无冷却、无 hostility 分支。
 */
@Mixin(Wolf.class)
public abstract class R196WolfTamingMixin {
	/** canonical {@code sf.taming_cooldown}（:398/:403）：仅内存，不持久化。 */
	@Unique
	private int mite$tamingCooldown;

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196TamingCooldownTick(CallbackInfo ci) {
		if (this.mite$tamingCooldown > 0) {
			this.mite$tamingCooldown--;
		}
	}

	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$r196WolfTaming(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		Wolf self = (Wolf) (Object) this;
		ItemStack stack = player.getItemInHand(hand);

		var state = (com.mite.content.MiteWitchAlly) self;
		if (state.mite$looksAngry() || state.mite$isHostileToPlayers() || self instanceof com.mite.content.MiteHellhound) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (self.isTame()) {
			net.minecraft.world.item.DyeColor aliasColor = com.mite.content.R196EntityDyeBridge.materialColor(stack);
			if (stack.getItem() instanceof net.minecraft.world.item.DyeItem || aliasColor != null) {
				// 26.3：染料颜色是数据组件（DyeItem.java:23 同法取值），DyeItem 上已无 getDyeColor()。
				net.minecraft.world.item.DyeColor dyeColor = aliasColor != null ? aliasColor : stack.get(net.minecraft.core.component.DataComponents.DYE);
				if (dyeColor != null && dyeColor != self.getCollarColor()) {
					if (!self.level().isClientSide()) {
						this.setCollarColor(dyeColor);
						stack.consume(1, player);
					}
					cir.setReturnValue(InteractionResult.SUCCESS);
				}
				if (cir.isCancelled()) return;
			}
			if (self.isFood(stack) && !self.isBaby() && self.getAge() == 0 && !self.isInLove() && self.isAlive()) {
				if (self.getHealth() + 1.0F < self.getMaxHealth()) {
					if (!self.level().isClientSide()) {
						var food = com.mite.food.MiteFoodValues.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
						if (food != null) self.heal(food.nutrition());
						self.makeSound(this.mite$soundSet().ambientSound().value());
						stack.consume(1, player);
					}
					cir.setReturnValue(InteractionResult.SUCCESS);
				} else {
					// sf:427 -> rp:259-281: a rejected wolf-specific heal still feeds through the parent.
					if (!self.level().isClientSide()) {
						if (!stack.is(Items.ROTTEN_FLESH) && !(self.getHealth() < self.getMaxHealth())) {
							// rp.bX:289-295: love, clear attack target, then broadcast -- before healing.
							self.setInLoveTime(600);
							self.setTarget(null);
							self.level().broadcastEntityEvent(self, (byte) 18);
						}
						// og:1316-1319 -> of:2364-2373: heal half max only below full health.
						if (!self.isInvertedHealAndHarm() && self.getHealth() < self.getMaxHealth()) {
							self.heal(self.getMaxHealth() * 0.5F);
						}
						stack.consume(1, player);
					}
					cir.setReturnValue(InteractionResult.SUCCESS);
				}
			}
			return;
		}
		if (!stack.is(Items.BONE)) return;
		if (state.mite$isAttacking()) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}

		if (!(self.level() instanceof ServerLevel level)) {
			cir.setReturnValue(InteractionResult.SUCCESS);
			return;
		}

		if (this.mite$tamingCooldown == 0) {
			int outcome = this.mite$tamingOutcome(self, player);

			if (outcome <= 0) {
				level.broadcastEntityEvent(self, (byte) 6); // tame_failure 烟粒子
				this.mite$tamingCooldown = 100;

				if (outcome < 0 && !MiteMoon.isBlueMoon(level.getGameTime(), true)) {
					self.setTarget(player);
				}
			} else {
				self.tame(player);
				self.getNavigation().stop();
				self.setTarget(null);
				self.setOrderedToSit(true);
				level.broadcastEntityEvent(self, (byte) 7); // tame_success 心形粒子
				// canonical sf:415：nextInt(2)==0 → mob.wolf.bark，否则 mob.wolf.panting（均按当前声音变体）
				var sounds = ((R196WolfTamingMixin) (Object) self).mite$soundSet();
				var pick = self.getRandom().nextInt(2) == 0 ? sounds.ambientSound() : sounds.pantSound();
				self.playSound(pick.value(), 1.0F, 1.0F);
			}

			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
		}

		cir.setReturnValue(InteractionResult.SUCCESS);
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "mobInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/wolf/Wolf;setOrderedToSit(Z)V"))
	private void mite$r196SitSound(Wolf self, boolean sit) {
		if (!self.level().isClientSide() && Math.random() < 0.5D) {
			self.makeSound(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
					net.minecraft.resources.Identifier.withDefaultNamespace(self.isOrderedToSit() ? "entity.wolf.bark" : "entity.wolf.pant")));
		}
		self.setOrderedToSit(sit);
	}

	/** A358: the one native wolf heal gate; rejecting food must still reach the owner sit fallback. */
	@WrapOperation(method = "mobInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/wolf/Wolf;isFood(Lnet/minecraft/world/item/ItemStack;)Z"), require = 1)
	private boolean mite$gateNativeWolfFeed(Wolf self, ItemStack stack, Operation<Boolean> original) {
		return original.call(self, stack) && mite$canEat(self);
	}

	/** Actual host bytecode: two INVOKESPECIAL calls, both owned by TamableAnimal (offsets 262/373). */
	@WrapOperation(method = "mobInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/TamableAnimal;mobInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"), require = 2)
	private InteractionResult mite$gateParentFood(Wolf receiver, Player player, InteractionHand hand,
			Operation<InteractionResult> original) {
		Wolf self = (Wolf) (Object) this;
		if (self.isFood(player.getItemInHand(hand)) && !mite$canEat(self)) return InteractionResult.PASS;
		return original.call(receiver, player, hand);
	}

	/** rp:254-255 -> og:1308-1313. Client only knows +/-1 age; its adult cooldown prediction remains partial. */
	@Unique
	private static boolean mite$canEat(Wolf self) {
		boolean ageAllows = self.level().isClientSide() ? !self.isBaby() : self.getAge() == 0;
		return !self.isInLove() && ageAllows && !self.isBaby() && !self.isRemoved() && self.getHealth() > 0.0F;
	}

	/** {@code Wolf.getSoundSet():174-176}（私有）——取当前（幼/成）声音集以播 bark/panting。 */
	@Shadow
	abstract net.minecraft.world.entity.animal.wolf.WolfSoundVariant.WolfSoundSet getSoundSet();

	/** {@code Wolf.setCollarColor(DyeColor):583-585}（26.3 为 private）——R196 染料换项圈色需要写入口。 */
	@Shadow
	abstract void setCollarColor(net.minecraft.world.item.DyeColor color);

	@Unique
	private net.minecraft.world.entity.animal.wolf.WolfSoundVariant.WolfSoundSet mite$soundSet() {
		return this.getSoundSet();
	}

	/** canonical {@code sf.getTamingOutcome:350-366}（同一 {@code RandomSource} 上两次 {@code nextFloat}）。 */
	@Unique
	private int mite$tamingOutcome(Wolf self, Player player) {
		float roll = self.getRandom().nextFloat();
		if (self instanceof com.mite.content.MiteDireWolf) {
			if (roll < 0.2F) return -1;
			if (roll < 0.4F) return 0;
			if (roll > 0.95F) return 1;
			roll += self.getRandom().nextFloat() * player.experienceLevel * 0.02F;
			return roll < 0.5F ? -1 : (roll < 1.0F ? 0 : 1);
		}

		if (roll < 0.05F) {
			return -1;
		}

		if (roll < 0.1F) {
			return 0;
		}

		if (roll > 0.9F) {
			return 1;
		}

		roll += self.getRandom().nextFloat() * player.experienceLevel * 0.02F;
		return roll < 0.2F ? -1 : (roll < 0.8F ? 0 : 1);
	}
}
