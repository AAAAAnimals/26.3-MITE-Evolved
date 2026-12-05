package com.mite.mixin;

import com.mojang.logging.LogUtils;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * <b>P0#5 ①（停用已移除实体的残留生成路径）</b>：**被端口物理注销的 entity_type 不得再被创建**（含生成器 / 读档）。
 *
 * <p><b>根因（C 的 r7 实测 + 本窗取证）</b>：崩溃链里的 `minecraft:phantom` 来自**现代 vanilla 的失眠生成器
 * {@code PhantomSpawner}**（`MinecraftServer.java:420` 注册为 {@code CustomSpawner}；
 * `ServerChunkCache:398 → ServerLevel.tickCustomSpawners`；`PhantomSpawner:51`
 * `EntityTypes.PHANTOM.create(level, EntitySpawnReason.NATURAL)`）——**端口从未替换/停用该路径**。
 * 同族残留路径另有：`PatrolSpawner:77`（`PILLAGER`，**亦在 `remove_entities.txt`**）、
 * `WanderingTraderSpawner`（`WANDERING_TRADER`，**亦已移除**）。
 * 玩家击杀 phantom ⇒ vanilla `Player.awardStat` 记入 `minecraft:killed` 统计 ⇒ 自动存档序列化时
 * `ServerStatsCounter.toJson` 的 `getOrThrow()` 抛（见 {@link R196StatsToleranceMixin} 的容忍修法）。
 *
 * <p><b>修法（通用 choke point）</b>：所有「创建实体」路径都汇聚到
 * {@code EntityType.create(Level, EntitySpawnRequest)}（`EntityType.java:310`）——
 * ① {@code create(Level, EntitySpawnReason)}:306 → 委托它；② 读档 `create(ValueInput, Level, EntitySpawnRequest):314`
 * → `type.create(level, request)`:316；③ `create(EntityType, ValueInput, Level, EntitySpawnReason):322`
 * → `type.create(level, reason)`:323。⇒ **在此处拒绝**「`BuiltInRegistries.ENTITY_TYPE.getResourceKey(self).isEmpty()`（= 已被物理注销）」
 * 的类型：**返回 null + 每种一次 WARN 显式登记**（禁 throw、禁静默吞）。
 *
 * <p><b>安全性</b>：调用方均 null-check ⇒ 生成器只会**跳过**（已核对
 * {@code PhantomSpawner:52-58} 与 {@code PatrolSpawner:77-78}）；已注册类型的 {@code getResourceKey} 为 present，包含真正的 pig；不得用默认键回退判断成员身份。
 */
@Mixin(EntityType.class)
public abstract class R196RemovedEntitySpawnGuardMixin {
	@Unique
	private static final Logger MITE$LOGGER = LogUtils.getLogger();

	/** WARN 去重（每类型一次，避免噪声；禁静默吞 ⇒ 至少登记一次）。 */
	@Unique
	private static final Set<EntityType<?>> MITE$WARNED = ConcurrentHashMap.newKeySet();

	@Inject(method = "create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnRequest;)Lnet/minecraft/world/entity/Entity;",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196RefuseRemovedType(Level level, EntitySpawnRequest request, CallbackInfoReturnable<Entity> cir) {
		EntityType<?> self = (EntityType<?>) (Object) this;

		// DefaultedMappedRegistry.getKey returns pig for removed values too.
		// getResourceKey checks actual byValue membership (MappedRegistry:130-131).
		if (BuiltInRegistries.ENTITY_TYPE.getResourceKey(self).isPresent()) {
			return;   // 已注册 ⇒ 正常创建
		}

		if (MITE$WARNED.add(self)) {
			MITE$LOGGER.warn("[MITE/P0H1] refusing to create removed entity type {} (unregistered; R196 has no such mob)"
					+ " - residual spawn/load path suppressed", self);
		}

		cir.setReturnValue(null);
	}
}
