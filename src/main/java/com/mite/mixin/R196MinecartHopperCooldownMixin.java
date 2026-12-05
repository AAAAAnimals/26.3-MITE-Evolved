package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 漏斗矿车搬运冷却 **4 刻**（{@code sx:96-107}）：
 *
 * <pre>
 * tick(): this.b--;                                   // TransferCooldown
 *         if (!this.aE()) { this.l(0); if (this.aD()) { this.l(4); this.e(); } }   // aE() = b &gt; 0
 * </pre>
 *
 * <p>NBT：{@code sx:129-139} 以 {@code TransferCooldown} 存取。
 *
 * <p>现代 {@code MinecartHopper} 没有冷却字段：{@code tick:84-102} 每帧
 * {@code tryConsumeItems()} 且仅靠 {@code consumedItemThisFrame} 去重 ⇒ **每 tick** 都能搬一件
 * （R196 的普通容器吸取成功后等 4 刻）。这里只驱动 super.tick 后的一次真实尝试；
 * 宿主早期/实验多次入口被封锁。sx:115-120 地面回退只试首项且永不 arm；
 * 这里只接该矿车短体，不声称共享 HopperBlockEntity 吸取/经验/阻挡算法已完整移植。
 * NBT 只保存 TransferCooldown；旧 Enabled 被忽略，新建读回为 true。
 */
@Mixin(MinecartHopper.class)
public abstract class R196MinecartHopperCooldownMixin {
	@Shadow
	private boolean consumedItemThisFrame;

	@Shadow
	private void tryConsumeItems() { throw new AssertionError(); }

	@Unique
	private int mite$transferCooldown = -1; // sx:5, including a fresh entity saved before its first tick.
	@Unique
	private boolean mite$allowCanonicalAttempt;

	/** Block the host's super/makeStep and tick-tail attempts; consume the one post-super permit. */
	@Inject(method = "tryConsumeItems()V", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196CooldownGate(CallbackInfo ci) {
		if (!this.mite$allowCanonicalAttempt) ci.cancel();
		else this.mite$allowCanonicalAttempt = false; // Also blocks a nested/re-entrant host attempt.
	}

	/** sx:96-107: after the real super.tick, guard, decrement once, then try on the zero frame. */
	@Inject(method = "tick()V", at = @At("RETURN"), require = 1)
	private void mite$r196PostSuperTick(CallbackInfo ci) {
		MinecartHopper self = (MinecartHopper) (Object) this;
		if (self.level().isClientSide() || !self.isAlive() || !self.isEnabled()) return;
		this.mite$transferCooldown--;
		if (this.mite$transferCooldown > 0) return;
		this.mite$transferCooldown = 0;
		this.mite$allowCanonicalAttempt = true;
		try {
			this.tryConsumeItems();
		} finally {
			this.mite$allowCanonicalAttempt = false;
		}
	}

	/** sx:102-104: arm before the successful private helper invokes its dirty notification. */
	@WrapOperation(method = "tryConsumeItems()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/vehicle/minecart/MinecartHopper;setChanged()V"), require = 1)
	private void mite$r196ArmBeforeDirty(MinecartHopper self, Operation<Void> original) {
		this.mite$transferCooldown = 4;
		original.call(self);
	}

	/** sx:110-120: the fallback tries only the first entity and never reports a cooldown success. */
	@Inject(method = "suckInItems()Z", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196SuckInItems(CallbackInfoReturnable<Boolean> cir) {
		MinecartHopper self = (MinecartHopper) (Object) this;
		if (net.minecraft.world.level.block.entity.HopperBlockEntity.suckInItems(self.level(), self)) {
			cir.setReturnValue(true);
			return;
		}
		var items = self.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				self.getBoundingBox().inflate(0.25, 0.0, 0.25), net.minecraft.world.entity.EntitySelector.ENTITY_STILL_ALIVE);
		if (!items.isEmpty()) net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(self, items.get(0));
		cir.setReturnValue(false);
	}

	/** sx:130-133: inherited inventory data remains, but Enabled is not part of hopper-cart NBT. */
	@WrapOperation(method = "addAdditionalSaveData", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/ValueOutput;putBoolean(Ljava/lang/String;Z)V"), require = 1)
	private void mite$omitSavedEnabled(ValueOutput output, String name, boolean value, Operation<Void> original) {
		if (!"Enabled".equals(name)) original.call(output, name, value);
	}

	/** sx:136-138 does not touch enabled: preserve this object's current value without decoding NBT. */
	@WrapOperation(method = "readAdditionalSaveData", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/ValueInput;getBooleanOr(Ljava/lang/String;Z)Z"), require = 1)
	private boolean mite$ignoreSavedEnabled(ValueInput input, String name, boolean fallback, Operation<Boolean> original) {
		return "Enabled".equals(name) ? ((MinecartHopper) (Object) this).isEnabled()
				: original.call(input, name, fallback);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"), require = 1)
	private void mite$saveCooldown(ValueOutput output, CallbackInfo ci) {
		output.putInt("TransferCooldown", this.mite$transferCooldown);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"), require = 1)
	private void mite$loadCooldown(ValueInput input, CallbackInfo ci) {
		this.mite$transferCooldown = input.getIntOr("TransferCooldown", 0);
	}
}