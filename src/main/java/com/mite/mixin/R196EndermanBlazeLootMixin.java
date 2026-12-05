package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteLooting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 tg.dropFewItems:402-411 (enderman: nextInt(2+looting) x s()=yc.bp ender pearl) and
 * td.dropFewItems:148-156 (blaze: only when recently hit by player, nextInt(2+looting) x yc.bq blaze rod).
 * Replaces the modern loot tables.
 */
@Mixin(LivingEntity.class)
public class R196EndermanBlazeLootMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196Loot(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		boolean enderman = self.getClass() == Enderman.class;
		boolean blaze = self.getClass() == Blaze.class;
		if (!enderman && !blaze) return;
		ci.cancel();
		if (Boolean.TRUE.equals(self.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) return;
		if (blaze && !playerKilled) return;
		int n = self.getRandom().nextInt(2 + MiteLooting.modifier(source));
		for (int i = 0; i < n; i++) {
			var dropped = self.spawnAtLocation(level, new ItemStack(enderman ? Items.ENDER_PEARL : Items.BLAZE_ROD),
					self.getBbHeight() * 0.5F);
			if (dropped != null && self.isOnFire()) {
				// nn:1949-1950 draws before testing whether the dropped item can ignite.
				int fireSeconds = self.getRandom().nextInt(7) + 2;
				if (!blaze) dropped.igniteForSeconds(fireSeconds);
			}
		}
	}
}
