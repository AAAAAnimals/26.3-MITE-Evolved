package com.mite.mixin;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern /experience set levels writes the field directly; re-clamp after a reduction. */
@Mixin(ServerPlayer.class)
public class R196ServerPlayerHealthLevelMixin {
	@Inject(method = "setExperienceLevels", at = @At("HEAD"))
	private void mite$clampCommandLevelLoss(int level, CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (level < player.experienceLevel) {
			// The vanilla method has no other side effects depending on the old level.
			player.setHealth(Math.min(player.getHealth(), com.mite.content.MiteLevel.healthLimit(level)));
			if (player.getFoodData() instanceof MiteFoodData food) {
				MiteFoodStats stats = food.mite$stats();
				int limit = MiteFoodStats.nutritionLimitFor(level);
				stats.addSatiation(0, limit);
				stats.addNutrition(0, limit);
			}
		}
	}
}
