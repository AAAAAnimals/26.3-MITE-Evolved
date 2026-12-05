package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteSpawnBuckets;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 敌对刷怪「按 y=60 分桶」上限（{@code aci.trySpawningHostileMobs:110-142}）。
 *
 * <p>R196 分两趟调用（{@code deep_only=true}: y&lt;60、上限 {@code *=2}；{@code false}: y≥60、普通上限），
 * 且上限比较用**分桶计数**（{@code countMobs(deep, !deep)}）。现代 {@code NaturalSpawner.SpawnState}
 * 只有单一全局 {@code mobCategoryCounts}。本 mixin 为 MONSTER 维护两个桶计数：
 * <ul>
 *   <li>{@code canSpawnForCategoryGlobal}：MONSTER 改为「任一桶未满」；</li>
 *   <li>{@code canSpawn}（逐候选点谓词）：按 {@code testPos.getY()}&lt;60 归桶并与该桶上限比较；</li>
 *   <li>{@code afterSpawn}：按新生成生物 y 递增对应桶。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：初始化桶计数由 {@code R196SpawnBucketInitMixin} 在 {@code createState} 末尾
 * 额外遍历一次实体得到；除数 {@code 256} 与 {@code R196MobCapDivisorMixin} 对 {@code MAGIC_NUMBER} 的补丁一致
 * （R196 {@code aci:110} 为 {@code /256}）。
 */
@Mixin(NaturalSpawner.SpawnState.class)
public abstract class R196SpawnBucketStateMixin implements MiteSpawnBuckets {
	@Unique
	private int mite$eligibleChunkCount;

	@Override
	public void mite$setEligibleChunkCount(int count) {
		this.mite$eligibleChunkCount = count;
	}

	@Unique
	private int mite$monstersBelow60;

	@Unique
	private int mite$monstersAt60OrHigher;

	@Override
	public int mite$monstersBelow60() {
		return this.mite$monstersBelow60;
	}

	@Override
	public int mite$monstersAt60OrHigher() {
		return this.mite$monstersAt60OrHigher;
	}

	@Override
	public void mite$setMonsterBuckets(int below60, int at60OrHigher) {
		this.mite$monstersBelow60 = below60;
		this.mite$monstersAt60OrHigher = at60OrHigher;
	}

	@Override
	public void mite$incrementMonsterBucket(int y) {
		if (y < 60) {
			this.mite$monstersBelow60++;
		} else {
			this.mite$monstersAt60OrHigher++;
		}
	}

	@Override
	public int mite$monsterLimit(boolean deepOnly) {
		// aci:110-113：creature_limit = oh.a(50) * eligibleChunks / 256；deep_only 时 *=2。
		int base = com.mite.content.MiteSpawnCap.HOSTILE_CHUNK_CAP * this.mite$eligibleChunkCount / 256;
		return deepOnly ? base * 2 : base;
	}

	/** aci:142：候选点按 y 归桶，桶计数达到该桶上限则拒绝。 */
	@Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
	private void mite$bucketGate(EntityType<?> type, Level level, BlockPos testPos, ChunkAccess chunk,
			CallbackInfoReturnable<Boolean> cir) {
		if (type.getCategory() != MobCategory.MONSTER) {
			return;
		}

		boolean deep = testPos.getY() < 60;
		int count = deep ? this.mite$monstersBelow60 : this.mite$monstersAt60OrHigher;
		if (count >= this.mite$monsterLimit(deep)) {
			cir.setReturnValue(false);
		}
	}

	/** aci:271-282：生成后按 y 计入对应桶。 */
	@Inject(method = "afterSpawn", at = @At("TAIL"))
	private void mite$bucketAfterSpawn(Mob mob, ChunkAccess chunk, CallbackInfo ci) {
		if (com.mite.content.MiteWolfThreat.isMiteNative(mob)) {
			this.mite$incrementMonsterBucket(mob.blockPosition().getY());
		}
	}

	/** aci:121,142：MONSTER 的类别级上限改为「任一桶未满」。 */
	@ModifyReturnValue(method = "canSpawnForCategoryGlobal", at = @At("RETURN"))
	private boolean mite$categoryGlobal(boolean original, MobCategory category) {
		if (category != MobCategory.MONSTER) {
			return original;
		}

		return this.mite$monstersBelow60 < this.mite$monsterLimit(true)
				|| this.mite$monstersAt60OrHigher < this.mite$monsterLimit(false);
	}
}
