package com.mite.mixin;

import com.mite.content.MiteSpawnBuckets;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * aci.trySpawningHostileMobs:110-123: only a bucket below its own canonical limit may spawn.
 * Uses the same canonical eligible-chunk-backed buckets as R196SpawnBucketStateMixin, so
 * these pure RETURN handlers agree regardless of mixin order. No modern chunk count or
 * modern category total can overwrite the split-bucket decision.
 */
@Mixin(NaturalSpawner.SpawnState.class)
public abstract class R196SpawnBucketCapMixin {
	@ModifyReturnValue(method = "canSpawnForCategoryGlobal", at = @At("RETURN"))
	private boolean mite$r196HostileTotalAllowance(boolean original, MobCategory category) {
		if (category != MobCategory.MONSTER) return original;
		MiteSpawnBuckets buckets = (MiteSpawnBuckets) this;
		return buckets.mite$monstersBelow60() < buckets.mite$monsterLimit(true)
				|| buckets.mite$monstersAt60OrHigher() < buckets.mite$monsterLimit(false);
	}
}
