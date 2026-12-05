package com.mite.mixin;

import com.mite.content.MiteEntityIdentity;
import com.mite.content.MiteSkeletonTypeHolder;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 骷髅类型（{@code tr.getRandomSkeletonType:202-208}）的持久化。
 *
 * <p>字段挂在 {@code Mob} 上（{@code addAdditionalSaveData}/{@code readAdditionalSaveData} 均由 {@code Mob} 声明），
 * 注入处以 **R196 {@code tr}**（{@code MiteEntityIdentity.isR196Tr} = {@code instanceof Skeleton}，canonical
 * {@code nt:177}）门限定，避免影响非骷髅生物；**且不得用 {@code AbstractSkeleton}**（其现代独有分支
 * wither_skeleton/stray/bogged 在 R196 无对应 ⇒ 过度授予）。类型值经
 * {@link MiteSkeletonTypeHolder} 供 {@code R196SkeletonEquipmentMixin}/{@code R196LongdeadEquipmentMixin} 读写。
 */
@Mixin(Mob.class)
public abstract class R196SkeletonTypeMixin extends net.minecraft.world.entity.LivingEntity implements MiteSkeletonTypeHolder {
	protected R196SkeletonTypeMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity> type,
			net.minecraft.world.level.Level level) { super(type, level); }

	@Unique private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> MITE_SKELETON_TYPE =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Mob.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineSkeletonType(net.minecraft.network.syncher.SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(MITE_SKELETON_TYPE, -1);
	}

	@Override public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (MITE_SKELETON_TYPE.equals(accessor) && MiteEntityIdentity.isR196Tr(this)) this.refreshDimensions();
	}

	@Override protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
		if (MiteEntityIdentity.isR196Tr(this)) {
			return this.mite$getSkeletonType() == 1
					? net.minecraft.world.entity.EntityDimensions.scalable(0.72F, 2.34F)
					: net.minecraft.world.entity.EntityDimensions.scalable(0.6F, 1.8F);
		}
		return super.getDefaultDimensions(pose);
	}

	@Override
	public int mite$getSkeletonType() {
		return this.entityData.get(MITE_SKELETON_TYPE);
	}

	@Override
	public void mite$setSkeletonType(int type) {
		this.entityData.set(MITE_SKELETON_TYPE, type);
		this.refreshDimensions();
	}

	@Unique private float mite$healthBeforeMelee;

	@Inject(method = "doHurtTarget", at = @At("HEAD"))
	private void mite$rememberMeleeHealth(net.minecraft.server.level.ServerLevel level, Entity target,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		this.mite$healthBeforeMelee = target instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0.0F;
	}

	/** tr.attackEntityAsMob:83-88: surviving living target must actually lose health. */
	@Inject(method = "doHurtTarget", at = @At("RETURN"))
	private void mite$typeOneWither(net.minecraft.server.level.ServerLevel level, Entity target,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (MiteEntityIdentity.isR196Tr(this) && this.mite$getSkeletonType() == 1
				&& Boolean.TRUE.equals(cir.getReturnValue()) && !target.isRemoved()
				&& target instanceof net.minecraft.world.entity.LivingEntity living
				&& living.getHealth() < this.mite$healthBeforeMelee) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 200));
		}
	}

	/** og.a(oi):1116-1119，按指派的僵尸/骷髅族收窄；出生加成走唯一入口 MiteSpawnBonus。 */
	@Inject(method = "finalizeSpawn", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalUndeadSpawnBonus(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.EntitySpawnReason reason,
			net.minecraft.world.entity.SpawnGroupData data,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.entity.SpawnGroupData> cir) {
		boolean zombie = this.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE
				|| (Object) this instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager
				|| (Object) this instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
				|| (Object) this instanceof com.mite.content.MiteRevenant;
		if (!zombie && !MiteEntityIdentity.isR196Tr(this)) return;
		// 本处 cancel 后 R196SpawnBonusMixin 的 finalizeSpawn HEAD 不会执行 ⇒ 显式调用同一入口一次：
		// canonical og:1117 = 一次实体 RNG `nextGaussian() * 0.05` 写 FOLLOW_RANGE 的 ADD_MULTIPLIED_BASE。
		com.mite.content.MiteSpawnBonus.applyR196((net.minecraft.world.entity.Mob) (Object) this);
		cir.setReturnValue(data);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSkeletonType(ValueOutput output, CallbackInfo ci) {
		// canonical tr 专属（nt:177；`getRandomSkeletonType`/`a(oi)` 均定义于 tr）⇒ 门收紧为 R196 tr。
		if (MiteEntityIdentity.isR196Tr((Entity) (Object) this) && this.mite$getSkeletonType() >= 0) {
			output.putInt("mite_skeleton_type", this.mite$getSkeletonType());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadSkeletonType(ValueInput input, CallbackInfo ci) {
		if (MiteEntityIdentity.isR196Tr((Entity) (Object) this)) {
			this.mite$setSkeletonType(input.getIntOr("mite_skeleton_type", -1));
		}
	}
}
