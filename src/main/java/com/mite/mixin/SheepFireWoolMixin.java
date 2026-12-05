package com.mite.mixin;

import com.mite.content.MiteLivestock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 rz.onEntityDamaged():67-72, fire damage accumulates toward automatic shearing. */
@Mixin(LivingEntity.class)
public class SheepFireWoolMixin {
	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$fireWool(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		// Wool is now produced inside the actual health write (of:748-752/rz:67-72), never net hurt health.
		var invocation = com.mite.content.R196DamageResults.currentFor((LivingEntity) (Object) this);
		if (invocation == null || !((Object)this instanceof MiteLivestock livestock)) return;
		var result = invocation.observedResult();
		if (result.entityWasDestroyed() || !((Object)this instanceof Chicken chicken)
				|| chicken.isBaby() || !chicken.isAlive() || !result.entityWasKnockedBack()
				|| source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LAVA)
				|| com.mite.content.MiteDamageSources.hasMagicAspect(source)
				|| source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.STARVE)) return;
		for (int i = 0; i < (int) damage && livestock.mite$getFeathers() > 0; i++) {
			if (chicken.getRandom().nextFloat() < 0.2F && livestock.mite$tryDropFeather(false)) result.setEntityWasAffected();
		}
	}
}
