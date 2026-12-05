package com.mite.mixin;

import com.mite.content.MiteEntities;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.storage.ValueInput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 狼族**驯服/野生属性重算**（canonical {@code sf.az():43-49}、{@code EntityDireWolf.az():7-12}、
 * {@code EntityHellhound.az():22-27}）：
 *
 * <pre>
 * sf:336-347   j(par1)  {                      // = 现代 setTame(bool, sideEffects)
 *                 super.j(par1);               // 只改驯服标志
 *                 before = maxHealth; az(); after = maxHealth;
 *                 if (after &gt; before) heal(after - before);   // 上限变大 ⇒ 当前生命同增
 *                 else if (current &gt; after) setHealth(after); // 上限变小 ⇒ 夹取
 *              }
 * sf:43-49     az(): speed 0.4; maxHealth = tamed ? 12 : 8; attackDamage 3; followRange = tamed ? 32 : 16
 * DireWolf:7-12 az(): super.az(); maxHealth = tamed ? 24 : 16; attackDamage 5
 * Hellhound:22-27 az(): super.az(); speed 0.4; maxHealth 20; attackDamage 4（{@code bT()} 恒 false ⇒ 无驯服态）
 * </pre>
 *
 * 现代 {@code Wolf.applyTamingSideEffects:432-439} 把驯服态 maxHealth 直接置 **40**、未驯服置 8，且不按差值调当前生命
 * ⇒ 与本族 R196 值（狼 12 / 恐狼 24 / 地狱犬 20）全部不符。本 mixin 接管该副作用。
 *
 * <p>另：现代 NBT 载入走 {@code TamableAnimal.readAdditionalSaveData:72} 的 {@code setTame(true, false)}
 * （**不**触发副作用）⇒ 已驯服个体载入后 maxHealth 停在野生值；canonical 载入后直接重跑 {@code az()}
 * （{@code of:109}）。故在 {@code Wolf.readAdditionalSaveData} 末重算 base（**只重算、不做差值调整**：
 * 当前生命来自存档，与 canonical 一致）。
 *
 * <p>表外 Wolf 子类不做处理（保留现代行为）。
 */
@Mixin(Wolf.class)
public abstract class R196WolfTamedAttributeMixin {
	/** canonical {@code sf:336-347}：改驯服标志后重算并**按差值**调整当前生命。 */
	@Inject(method = "applyTamingSideEffects", at = @At("HEAD"), cancellable = true)
	private void mite$r196TamingSideEffects(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;

		if (!this.mite$isR196WolfFamily(self)) {
			return;
		}

		float before = (float) self.getAttributeValue(Attributes.MAX_HEALTH);
		this.mite$applyR196Base(self);
		float after = (float) self.getAttributeValue(Attributes.MAX_HEALTH);

		if (after > before) {
			self.setHealth(self.getHealth() + after - before);
		} else if (self.getHealth() > after) {
			self.setHealth(after);
		}

		ci.cancel();
	}

	/** canonical 载入后重跑 {@code az()}（{@code of:109}）：只重算 base，不动存档生命值。 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$r196LoadBase(ValueInput input, CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;

		if (this.mite$isR196WolfFamily(self)) {
			this.mite$applyR196Base(self);
		}
	}

	/** {@code Wolf.getSoundSet():174}（私有）：26.3 已删除 {@code SoundEvents.WOLF_GROWL/WHINE/PANT} 常量，
	 *  成年狼声音改由 variant 声音集提供；R196 {@code sf.r():119-127} 只是选「叫/呜咽/喘」语义，故取同一集合里的对应成员。 */
	@org.spongepowered.asm.mixin.Shadow
	abstract net.minecraft.world.entity.animal.wolf.WolfSoundVariant.WolfSoundSet getSoundSet();

	@Unique
	private net.minecraft.world.entity.animal.wolf.WolfSoundVariant.WolfSoundSet mite$soundSet() {
		return this.getSoundSet();
	}

	@Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
	private void mite$r196Ambient(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.sounds.SoundEvent> cir) {
		Wolf self = (Wolf) (Object) this;
		if (!mite$isR196WolfFamily(self)) return;
		// sf.r():119-127: no ambient nextInt(3); anger, fleeing, then tame health fraction.
		if (((com.mite.content.MiteWitchAlly) self).mite$looksAngry()) cir.setReturnValue(this.mite$soundSet().growlSound().value());
		else if (((com.mite.content.MiteLivestock) self).mite$isFleeing()
				|| self.isTame() && self.getHealth() / self.getMaxHealth() < 0.5F)
			cir.setReturnValue(this.mite$soundSet().whineSound().value());
		else cir.setReturnValue(this.mite$soundSet().pantSound().value());
	}

	@Unique
	private boolean mite$isR196WolfFamily(Wolf self) {
		var type = self.getType();
		return type == EntityTypes.WOLF || type == MiteEntities.DIRE_WOLF || type == MiteEntities.HELLHOUND;
	}

	/** canonical {@code az()}：重算与驯服态相关的 base 值（maxHealth / followRange）。 */
	@Unique
	private void mite$applyR196Base(Wolf self) {
		boolean tamed = self.isTame();
		var type = self.getType();
		double maxHealth;
		double followRange;

		if (type == MiteEntities.DIRE_WOLF) {
			maxHealth = tamed ? 24.0 : 16.0;   // EntityDireWolf.az():9
			followRange = tamed ? 32.0 : 16.0; // sf.az():48
		} else if (type == MiteEntities.HELLHOUND) {
			maxHealth = 20.0;                  // EntityHellhound.az():25
			followRange = 16.0;                // sf.az():48（bT() 恒 false）
		} else {
			maxHealth = tamed ? 12.0 : 8.0;    // sf.az():46
			followRange = tamed ? 32.0 : 16.0; // sf.az():48
		}

		AttributeInstance health = self.getAttribute(Attributes.MAX_HEALTH);

		if (health != null) {
			health.setBaseValue(maxHealth);
		}

		AttributeInstance follow = self.getAttribute(Attributes.FOLLOW_RANGE);

		if (follow != null) {
			follow.setBaseValue(followRange);
		}
	}
}
