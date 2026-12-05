package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * R196 abn.g spawner behavior for every configured block spawner, plus MITE's shared
 * fifteen-player-kill exhaustion state. Each block's native SpawnData and SpawnPotentials
 * remain authoritative; MITE supplies the spawn algorithm and eligibility rules.
 */
@Mixin(BaseSpawner.class)
public abstract class MiteBlazeSpawnerMixin {
	@Shadow private int spawnDelay;
	@Shadow private double spin;
	@Shadow private double oSpin;
	@Shadow private int spawnCount;
	@Shadow private int maxNearbyEntities;
	@Shadow private int requiredPlayerRange;
	@Shadow private int spawnRange;
	@Shadow private @Nullable SpawnData nextSpawnData;
	@Invoker("getOrCreateNextSpawnData")
	public abstract SpawnData mite$getOrCreateNextSpawnData(net.minecraft.world.level.Level level,
			RandomSource random, BlockPos pos);
	@Invoker("delay")
	public abstract void mite$delay(net.minecraft.world.level.Level level, BlockPos pos);

	@Inject(method = "clientTick", at = @At("HEAD"), cancellable = true)
	private void mite$freezeExhaustedClientSpawner(Level level, BlockPos pos, CallbackInfo ci) {
		BlockEntity blockEntity = level.getBlockEntity(pos);
		if (blockEntity != null && blockEntity.getAttachedOrElse(
				com.mite.content.MiteAttachments.SPAWNS_KILLED, 0) >= com.mite.content.MiteSpawnBlockLifetime.MAX_SPAWNS_KILLED) {
			this.oSpin = this.spin;
			ci.cancel();
		}
	}

	@Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
	private void mite$serverTick(ServerLevel level, BlockPos pos, CallbackInfo ci) {
		// ask.f / api.incrementSpawnsKilled apply to every block spawner, not only fortress mobs.
		if (com.mite.content.MiteSpawnBlockLifetime.isExhausted(level, pos)) {
			ci.cancel();
			return;
		}
		if (!level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, this.requiredPlayerRange)) return;
		ci.cancel();
		SpawnData data = this.nextSpawnData;
		if (this.spawnDelay == -1) {
			this.mite$resetDelay(level, pos); // selects from this spawner's configured SpawnPotentials.
			data = this.mite$getOrCreateNextSpawnData(level, level.getRandom(), pos);
		} else if (data == null) {
			data = this.mite$getOrCreateNextSpawnData(level, level.getRandom(), pos);
		}
		if (data == null) return;
		if (this.spawnDelay > 0) {
			this.spawnDelay--;
			return;
		}

		RandomSource random = level.getRandom();
		boolean spawned = false;
		int attempts = this.spawnCount; // abn.i (default 4), persisted SpawnCount.
		for (int i = 0; i < attempts; i++) {
			Entity entity = MiteBlazeSpawnerMixin.mite$load(data, level, random, pos);
			if (entity == null) return;
			int nearby = level.getEntities(EntityTypeTest.forClass(entity.getClass()),
					new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1)
							.inflate(this.spawnRange * 2, 4.0, this.spawnRange * 2), // abn.m*2,4,m*2 (default 8,4,8)
					EntitySelector.NO_SPECTATORS).size();
			if (nearby >= this.maxNearbyEntities) { // abn.k (default 6)
				this.mite$resetDelay(level, pos);
				return;
			}
			entity.snapTo(pos.getX() + (random.nextDouble() - random.nextDouble()) * this.spawnRange,
					pos.getY() + random.nextInt(3) - 1,
				pos.getZ() + (random.nextDouble() - random.nextDouble()) * this.spawnRange,
					random.nextFloat() * 360.0F, 0.0F);
			// abn.g:84-89 marks every EntityMob as spawner-origin before its virtual R196 eligibility check.
			if (entity instanceof Mob mob) {
				// R196 abn.g:82-91 marks every og candidate before its virtual getCanSpawnHere(true).
				mob.setAttached(com.mite.content.MiteAttachments.SPAWNER_ORIGIN, pos.immutable());
				if (!com.mite.content.MiteWorldGenSpawning.canR196SpawnerMobSpawn(level, mob)) continue;
				// R196 abn.a(nn):161-163 calls the virtual spawn initializer for a plain EntityId.
				// Modern spawners encode that case as {id: ...}; explicit SpawnData must keep its equipment.
				if (data.getEntityToSpawn().size() == 1 && data.getEntityToSpawn().contains("id")) {
					mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
							EntitySpawnReason.SPAWNER, null);
				}
			}

			if (!level.tryAddFreshEntityWithPassengers(entity)) return;
			level.levelEvent(2004, pos, 0);
			if (entity instanceof Mob mob) mob.spawnAnim();
			spawned = true;
		}
		if (spawned) this.mite$resetDelay(level, pos);
		else this.spawnDelay += 10; // R196 abn.g:102-106
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean mite$rememberOrdinarySpawnOrigin(ServerLevel level, Entity entity,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original,
			ServerLevel tickLevel, BlockPos pos) {
		// abn.g:84-88: record the source before adding the entity; og.a consumes it on player kills.
		if (entity instanceof Mob mob) mob.setAttached(com.mite.content.MiteAttachments.SPAWNER_ORIGIN, pos.immutable());
		return original.call(level, entity);
	}

	@Unique
	private static @Nullable Entity mite$load(SpawnData data, ServerLevel level, RandomSource random, BlockPos pos) {
		try (ProblemReporter.ScopedCollector ignored = new ProblemReporter.ScopedCollector(() -> "MITE spawner", org.slf4j.LoggerFactory.getLogger("mite-spawner"))) {
			var input = TagValueInput.create(ignored, level.registryAccess(), data.getEntityToSpawn());
			return EntityType.loadEntityRecursive(input, level, EntitySpawnReason.SPAWNER, entity -> entity);
		}
	}

	@Unique
	private void mite$resetDelay(ServerLevel level, BlockPos pos) { this.mite$delay(level, pos); }
}
