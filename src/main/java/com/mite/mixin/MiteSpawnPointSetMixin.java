package com.mite.mixin;

import com.mite.content.MiteSpawnPoint;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code abw:1956-1958}（{@code spawnEntityInWorld} 成功后
 * {@code spawn_x/y/z = floor(pos)}）→ 现代 {@code ServerLevel.addFreshEntity(Entity)}。
 */
@Mixin(ServerLevel.class)
public abstract class MiteSpawnPointSetMixin {
	@Inject(method = "addFreshEntity", at = @At("RETURN"))
	private void mite$setSpawnPoint(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(cir.getReturnValue()) && entity instanceof MiteSpawnPoint spawn) {
			spawn.mite$setSpawnPoint(Mth.floor(entity.getX()), Mth.floor(entity.getY()), Mth.floor(entity.getZ()));
		}
	}
}
