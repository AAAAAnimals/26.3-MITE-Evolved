package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteLooting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** tl.dropFewItems:60-68: one entity-RNG die, no host loot table or frog replacement. */
@Mixin(LivingEntity.class)
public class R196MagmaCubeLootMixin {
	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196MagmaCream(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		if (!((Object) this instanceof MagmaCube cube)) return;
		ci.cancel();
		if (Boolean.TRUE.equals(cube.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED)) || cube.getSize() <= 1) return;
		int count = cube.getRandom().nextInt(4 + MiteLooting.modifier(source)) - 2;
		for (int i = 0; i < count; i++) {
			// tl.af():72-74 returns false, so canonical drops do not inherit fire.
			cube.spawnAtLocation(level, new ItemStack(Items.MAGMA_CREAM), cube.getBbHeight() * 0.5F);
		}
	}
}
