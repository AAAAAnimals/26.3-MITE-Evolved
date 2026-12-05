package com.mite.mixin;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;
import com.mite.content.MiteLevel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 uf.addExperience:1786,1807-1823: re-clamp on loss; healing is unconditionally suppressed. */
@Mixin(Player.class)
public class R196PlayerHealthLifecycleMixin {
	@Unique private int mite$levelBefore;
	@Unique private int mite$pointsLevelBefore;
	@Unique private int mite$lastHealthLevelSoundTick;
	@Unique private boolean mite$changingPoints;

	@Inject(method = "giveExperiencePoints", at = @At("HEAD"))
	private void mite$beginExperienceChange(int amount, CallbackInfo ci) {
		this.mite$pointsLevelBefore = ((Player) (Object) this).experienceLevel;
		this.mite$changingPoints = true;
	}

	@Inject(method = "giveExperiencePoints", at = @At("TAIL"))
	private void mite$endExperienceChange(int amount, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		this.mite$changingPoints = false;
		if (player.experienceLevel < this.mite$pointsLevelBefore) this.mite$reclampLevelLimits();
		// uf:1798-1818 compares the endpoints of one XP award, not intermediate levels.
		// Derive the endpoint from total XP so same-method TAIL injection order cannot expose the vanilla curve level.
		int levelAfter = MiteLevel.experienceLevel(player.totalExperience, player.isCreative());
		this.mite$playHealthLevelSound(this.mite$pointsLevelBefore, levelAfter);
	}

	@Inject(method = "giveExperienceLevels", at = @At("HEAD"))
	private void mite$rememberLevel(int amount, CallbackInfo ci) {
		this.mite$levelBefore = ((Player) (Object) this).experienceLevel;
	}

	@ModifyExpressionValue(method = "giveExperienceLevels", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/player/Player;lastLevelUpTime:I", opcode = 180))
	private int mite$suppressVanillaModuloLevelSound(int original) {
		// Make the vanilla cooldown test false; the canonical endpoint test below owns sound.
		return Integer.MAX_VALUE;
	}

	@Inject(method = "giveExperienceLevels", at = @At("TAIL"))
	private void mite$clampAfterLevelLoss(int amount, CallbackInfo ci) {
		// Point changes are normalized at their endpoint; temporary vanilla levels must not clamp health.
		if (amount < 0 && !this.mite$changingPoints) this.mite$reclampLevelLimits();
		if (!this.mite$changingPoints) {
			Player player = (Player) (Object) this;
			this.mite$playHealthLevelSound(this.mite$levelBefore, player.experienceLevel);
		}
	}

	@Unique
	private void mite$playHealthLevelSound(int before, int after) {
		Player player = (Player) (Object) this;
		// uf:1812 uses strict < and float subtraction: exactly 100 ticks is NOT enough.
		if (after > before
				&& MiteLevel.healthLimit(after) > MiteLevel.healthLimit(before)
				&& this.mite$lastHealthLevelSoundTick < player.tickCount - 100.0F) {
			float volume = after > 30 ? 1.0F : after / 30.0F;
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.PLAYER_LEVELUP, player.getSoundSource(), volume * 0.75F, 1.0F);
			this.mite$lastHealthLevelSoundTick = player.tickCount;
		}
	}

	@Inject(method = "onEnchantmentPerformed", at = @At("TAIL"))
	private void mite$clampAfterEnchanting(ItemStack stack, int cost, CallbackInfo ci) {
		if (cost > 0) this.mite$reclampLevelLimits();
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$restoreHealthWithLoadedLevel(ValueInput input, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		// LivingEntity reads Health before Player reads XpLevel. Restore from the saved value
		// after XpLevel is available, so a high-level player is not accidentally clamped to 6.
		player.setHealth(input.getFloatOr("Health", player.getMaxHealth()));
		this.mite$reclampLevelLimits();
	}

	@Unique
	private void mite$reclampLevelLimits() {
		Player player = (Player) (Object) this;
		player.setHealth(player.getHealth());
		if (player.getFoodData() instanceof MiteFoodData food) {
			MiteFoodStats stats = food.mite$stats();
			int limit = MiteFoodStats.nutritionLimitFor(player.experienceLevel);
			stats.addSatiation(0, limit);
			stats.addNutrition(0, limit);
		}
	}
}
