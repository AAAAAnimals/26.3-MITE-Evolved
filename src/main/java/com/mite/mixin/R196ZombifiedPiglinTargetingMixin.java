package com.mite.mixin;

import com.mite.content.MiteEntityIdentity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** tn:7-9,29-47,56-80,93-124: one anger state, no modern periodic propagation. */
@Mixin(ZombifiedPiglin.class)
public abstract class R196ZombifiedPiglinTargetingMixin extends Zombie implements MiteEntityIdentity.PigmanAngerState, net.minecraft.world.entity.NeutralMob {
	@Unique private int mite$anger;
	@Unique private int mite$angerSoundDelay;

	protected R196ZombifiedPiglinTargetingMixin(EntityType<? extends Zombie> type, Level level) { super(type, level); }

	@Override public void mite$angerAt(LivingEntity target) {
		this.setTarget(target);
		this.mite$anger = 400 + this.random.nextInt(400);
		this.mite$angerSoundDelay = this.random.nextInt(40);
	}

	@Override public void mite$tickAngerSound() {
		if (this.mite$angerSoundDelay > 0 && --this.mite$angerSoundDelay == 0) {
			this.playSound(SoundEvents.ZOMBIFIED_PIGLIN_ANGRY, this.getSoundVolume() * 2.0F,
					((this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F) * 1.8F);
		}
	}

	@Override public int mite$anger() { return this.mite$anger; }

	/** setTarget alone is not tn.c: do not sample modern sound/alert timers here. */
	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void mite$plainTarget(LivingEntity target, CallbackInfo ci) {
		super.setTarget(target);
		ci.cancel();
	}

	@Override public boolean isAngry() {
		return this.mite$anger > 0;
	}

	@Inject(method = "getPersistentAngerEndTime", at = @At("HEAD"), cancellable = true)
	private void mite$nonDecrementingAnger(CallbackInfoReturnable<Long> cir) {
		// tn:58-65 stores a short duration but never decrements it; modern NeutralMob's
		// absolute end-time view must therefore remain active until a new R196 target replaces it.
		cir.setReturnValue(this.mite$anger > 0 ? Long.MAX_VALUE : 0L);
	}

	@Inject(method = "startPersistentAngerTimer", at = @At("HEAD"), cancellable = true)
	private void mite$noModernTimer(CallbackInfo ci) { ci.cancel(); }

	@Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
	private void mite$normalAmbient(CallbackInfoReturnable<net.minecraft.sounds.SoundEvent> cir) {
		cir.setReturnValue(SoundEvents.ZOMBIFIED_PIGLIN_AMBIENT);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("HEAD"), cancellable = true)
	private void mite$saveAnger(ValueOutput output, CallbackInfo ci) {
		super.addAdditionalSaveData(output);
		output.putShort("Anger", (short) this.mite$anger);
		ci.cancel();
	}

	@Inject(method = "readAdditionalSaveData", at = @At("HEAD"), cancellable = true)
	private void mite$loadAnger(ValueInput input, CallbackInfo ci) {
		super.readAdditionalSaveData(input);
		this.mite$anger = input.getShortOr("Anger", (short) 0);
		ci.cancel();
	}

	/** tn.bf()=false：猪人走旧 AI（on.bl），不跑 goal 表。索敌/攻击/寻路由 MiteZombifiedPiglinLegacyAiGoal 承载。 */
	@Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
	private void mite$r196PigmanTargeting(ServerLevel level, CallbackInfo ci) {
		LivingEntity target = this.getTarget();
		if (target != null && !target.isAlive()) this.setTarget(null);
		super.customServerAiStep(level);
		ci.cancel();
	}

	@Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		float health = this.getHealth();
		var motion = this.getDeltaMovement();
		ItemStack[] before = new ItemStack[net.minecraft.world.entity.EquipmentSlot.values().length];
		for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) before[slot.ordinal()] = this.getItemBySlot(slot).copy();
		boolean result = super.hurtServer(level, source, amount);
		boolean affected = this.getHealth() < health || !this.isAlive() || !this.getDeltaMovement().equals(motion);
		for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
			ItemStack old = before[slot.ordinal()], now = this.getItemBySlot(slot);
			if (!old.isEmpty() && (now.isEmpty() || now.getDamageValue() > old.getDamageValue())) affected = true;
		}
		// tm.attackEntityFrom:23-31（tn:95 super 先行）：未被打死且负伤 ⇒ j = 责任实体（非自身/骑乘关系）。
		// 旧 AI 无 HurtByTargetGoal，这里承载 on.j 的受击写入。
		if (result && affected && this.isAlive() && source.getEntity() instanceof LivingEntity responsible
				&& responsible != (Object) this && !this.hasPassenger(responsible) && this.getVehicle() != responsible) {
			super.setTarget(responsible);
		}
		if (result && affected && source.getEntity() instanceof Player player) {
			// tn:103-113: actual entity-list order, a 32-block expansion in all three axes, others before self.
			for (var other : level.getEntities(this, this.getBoundingBox().inflate(32.0, 32.0, 32.0))) {
				if (other instanceof ZombifiedPiglin) ((MiteEntityIdentity.PigmanAngerState) other).mite$angerAt(player);
			}
			this.mite$angerAt(player);
		}
		return result;
	}
}
