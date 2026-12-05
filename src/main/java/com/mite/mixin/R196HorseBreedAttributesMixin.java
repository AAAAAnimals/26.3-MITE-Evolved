package com.mite.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-365：R196 {@code rs.java:1289-1294} 繁殖属性写到调用亲马（this.setEntityAttribute，javap 已核 aload_0），
 * 不写幼驹；公式 (亲A + 亲B + cP/cQ/cR) / 3（rs.java:1423-1433）。顺序：生命、跳跃、速度。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseBreedAttributesMixin {
	@Inject(method = "setOffspringAttributes", at = @At("HEAD"), cancellable = true)
	private void mite$r196BreedWritesParent(AgeableMob partner, AbstractHorse baby, CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		RandomSource r = self.getRandom();
		double hp = self.getAttributeBaseValue(Attributes.MAX_HEALTH) + partner.getAttributeBaseValue(Attributes.MAX_HEALTH)
				+ (double) (15.0F + r.nextInt(8) + r.nextInt(9));
		self.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp / 3.0);
		double jump = self.getAttributeBaseValue(Attributes.JUMP_STRENGTH) + partner.getAttributeBaseValue(Attributes.JUMP_STRENGTH)
				+ ((double) 0.4F + r.nextDouble() * 0.2 + r.nextDouble() * 0.2 + r.nextDouble() * 0.2);
		self.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(jump / 3.0);
		double speed = self.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) + partner.getAttributeBaseValue(Attributes.MOVEMENT_SPEED)
				+ ((double) 0.45F + r.nextDouble() * 0.3 + r.nextDouble() * 0.3 + r.nextDouble() * 0.3) * 0.25;
		self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed / 3.0);
		ci.cancel();
	}
}
