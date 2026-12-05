package com.mite.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** tl.getAttackStrengthMultiplierForType:96-97; EntityCubic:382-383; tl.getExperienceValue:151-153. */
@Mixin(MagmaCube.class)
public abstract class W01MagmaCubeSizeMixin extends AbstractCubeMob {
	protected W01MagmaCubeSizeMixin(EntityType<? extends AbstractCubeMob> type, Level level) {
		super(type, level);
	}

	@Inject(method = "setSize", at = @At("TAIL"))
	private void mite$r196MagmaSize(int size, boolean updateHealth, CallbackInfo ci) {
		int actualSize = this.getSize();
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(actualSize * 2);
		this.xpReward = actualSize * 3;
	}
}
