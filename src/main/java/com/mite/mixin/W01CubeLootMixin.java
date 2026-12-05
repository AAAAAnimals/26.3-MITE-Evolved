package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteLooting;
import com.mite.content.MiteGelatinousCube;
import com.mite.content.MiteGelatinousSpheres;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EntityGelatinousCube.s:445-448 and og.dropFewItems:251-271; includes native ts (Slime). */
@Mixin(LivingEntity.class)
public class W01CubeLootMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$spheres(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		if (!((Object) this instanceof Slime slime)) return;
		ci.cancel();
		if (Boolean.TRUE.equals(slime.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) return;
		int count = slime.getRandom().nextInt(3);
		int looting = MiteLooting.modifier(source);
		if (looting > 0) count += slime.getRandom().nextInt(looting + 1);
		if (count > 0 && !playerKilled) count -= slime.getRandom().nextInt(count + 1);
		// The dice precede s(): large cubes consume the same dice although s() returns zero.
		for (int i = 0; i < count; i++) {
			if (slime.getSize() != 1) continue;
			int subtype = slime instanceof MiteGelatinousCube gel ? gel.textureSlot() : 0;
			// EntityGelatinousCube.canCatchFire() is false, so nn.af() is false even with a fire flag.
			slime.spawnAtLocation(level, new ItemStack(MiteGelatinousSpheres.ITEMS.get(subtype)),
					slime.getBbHeight() * 0.5F);
		}
	}
}
