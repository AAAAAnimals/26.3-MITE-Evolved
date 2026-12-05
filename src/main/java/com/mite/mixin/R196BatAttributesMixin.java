package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 蝙蝠基类 {@code ro.az():36-38}：{@code maxHealth = 3.0 × getScaleFactor()}（非巨型 = 3）。
 *
 * <p>体积/音量/音调：{@code ro.updateSize:41-44}（0.5×0.9 ×scale）、{@code getSoundVolume:46-49}
 * （{@code super × 0.1 × scale}）、{@code getSoundPitch:51-54}（{@code super × 0.95 / scale}）。
 * 现代 {@code Bat.getSoundVolume()=0.1}、{@code getVoicePitch()=super×0.95} 与 scale=1 一致（{@code Bat:60-68}），
 * 故仅需覆写 maxHealth；巨型变体在 {@code MiteGiantVampireBat} 内按 ×2 覆写体积/音量/音调。
 */
@Mixin(Bat.class)
public abstract class R196BatAttributesMixin extends AmbientCreature implements com.mite.content.MiteBatHanging {
	@Shadow @Final private static EntityDataAccessor<Byte> DATA_ID_FLAGS;
	@Shadow public abstract boolean isResting();
	@Shadow public abstract void setResting(boolean value);
	@Shadow private BlockPos targetPosition;
	@Shadow private void setupAnimationStates() { }
	@Unique private static final EntityDataAccessor<Integer> MITE_HANG_Y = SynchedEntityData.defineId(Bat.class, EntityDataSerializers.INT);
	@Unique private boolean mite$initialHangAttempted;
	@Unique private int mite$preventHangCountdown;
	@Unique private float mite$waverX, mite$waverY, mite$waverZ;

	protected R196BatAttributesMixin(EntityType<? extends AmbientCreature> type, Level level) { super(type, level); }

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineHangY(SynchedEntityData.Builder builder, CallbackInfo ci) { builder.define(MITE_HANG_Y, 0); }

	@Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ambient/Bat;setResting(Z)V"))
	private void mite$startFlying(Bat self, boolean resting) { /* ro:19-23 default flags zero */ }

	@Unique private int mite$hangY() { return this.entityData.get(MITE_HANG_Y); }
	@Unique private void mite$setHangY(int y) {
		// ro:25-29: client calls do not mutate the synchronized hanging-block Y.
		if (!this.level().isClientSide()) this.entityData.set(MITE_HANG_Y, (int) (short) y);
	}
	@Unique private boolean mite$giant() { return (Object) this instanceof com.mite.content.MiteGiantVampireBat; }

	@Override
	public void mite$setBlockHangingFromY(int y) { this.mite$setHangY(y); }

	@Override
	public void mite$setInitialHangAttempted() { this.mite$initialHangAttempted = true; }

	/**
	 * canonical {@code ro.java:157-168 canHangFromBlock(x, y, z)}，逐谓词对到宿主 API：
	 * <pre>
	 * block != null &amp;&amp; block != aqz.R                 // :159（aqz.java:54 R = glass，id 20 唯一的玻璃方块）
	 *   if (isGiantSized() &amp;&amp; !world.c(x, y-2, z)) return false;   // :160-161（abw.java:951-953 c = 该格为空气）
	 *   return (!block.isAlwaysSolidStandardFormCube() &amp;&amp; !block.isFaceFlatAndSolid(metadata, BOTTOM))
	 *          ? false : world.c(x, y-1, z);                         // :163
	 * </pre>
	 * 宿主对应（{@code reference/mc-26.3-src}）：
	 * <ul>
	 *   <li>{@code block != null} ⇒ {@code !state.isAir()}（1.6.4 的 air 走 id 0，现代走 {@code Blocks.AIR}）；
	 *       {@code block != aqz.R} ⇒ {@code !state.is(Blocks.GLASS)}（现代还有染色玻璃/遮光玻璃，
	 *       canonical 里只有 id 20 一种 ⇒ 不额外排除，属保持现状）；</li>
	 *   <li>{@code isGiantSized()} ⇒ {@code this instanceof MiteGiantVampireBat}（R196 的巨型蝙蝠变体）；</li>
	 *   <li>{@code world.c(x, y-2, z)} / {@code world.c(x, y-1, z)} ⇒ {@code level.isEmptyBlock(...)}
	 *       （{@code LevelReader.java:88-90} {@code getBlockState(pos).isAir()}，与 canonical「id==0」逐式等价）；</li>
	 *   <li>{@code isAlwaysSolidStandardFormCube()} ⇒
	 *       {@code MiteR196BlockFaces.isAlwaysSolidStandardFormCube(state)}（逐 state 复算 aqz.java:382-411 的
	 *       「全部 metadata 都 solid+standard」不变式）；</li>
	 *   <li>{@code isFaceFlatAndSolid(metadata, BOTTOM)} ⇒
	 *       {@code MiteR196BlockFaces.isFaceFlatAndSolid(state, Direction.DOWN)}（覆写族全表已逐类核对）。</li>
	 * </ul>
	 * 宿主无等价项：{@code isAlwaysStandardFormCube}（形状-only，{@code aqz.java:1027-1029}）在宿主没有独立
	 * 的 solidity 表，本仓只用组合标志；由于 always ⇒ 本 state 必然 solid+standard，按 state 判定时与
	 * canonical 的 {@code isFaceFlatAndSolid} 默认分支（{@code aqz.java:1080-1082}，含 always 项）逐价。
	 */
	@Override
	public boolean mite$canHangFromBlock(int x, int y, int z) {
		BlockPos support = new BlockPos(x, y, z);
		var state = this.level().getBlockState(support);
		if (state.isAir() || state.is(net.minecraft.world.level.block.Blocks.GLASS)) return false;
		if (this.mite$giant() && !this.level().isEmptyBlock(support.below(2))) return false;
		return (com.mite.content.MiteR196BlockFaces.isAlwaysSolidStandardFormCube(state)
				|| com.mite.content.MiteR196BlockFaces.isBottomFlatAndSolid(state))
				&& this.level().isEmptyBlock(support.below());
	}

	@Unique private int mite$newHangY() {
		int y = (int) (this.getY() + 0.12F + this.getBbHeight());
		return this.mite$canHangFromBlock(net.minecraft.util.Mth.floor(this.getX()), y,
				net.minecraft.util.Mth.floor(this.getZ())) ? y : -1;
	}

	@Unique private void mite$hangingPosition() {
		if (!this.isResting() || this.mite$hangY() < 0) return;
		this.setDeltaMovement(Vec3.ZERO);
		double y = this.mite$hangY() - this.getBbHeight();
		y -= this.mite$giant() ? 0.1175F : 0.00625F;
		this.setPosRaw(this.getX(), y, this.getZ());
	}

	@Unique private boolean mite$preventedFromHanging(ServerLevel level) {
		if (this.mite$preventHangCountdown > 0 || this.getTarget() != null || this.damageCooldownTime > 0) return true;
		// abw:4923-4942 uses feet coordinates (center is only the different :4945 API).
		for (var player : level.players()) {
			if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(this.getX(), this.getY(), this.getZ()) < 16.0) return true;
		}
		return false;
	}

	@Inject(method = "setResting", at = @At("HEAD"), cancellable = true)
	private void mite$restingState(boolean value, CallbackInfo ci) {
		byte flags = this.entityData.get(DATA_ID_FLAGS);
		if (value) {
			this.entityData.set(DATA_ID_FLAGS, (byte) (flags | 1));
			this.mite$hangingPosition();
		} else {
			if (this.isResting()) this.mite$preventHangCountdown = 60;
			this.entityData.set(DATA_ID_FLAGS, (byte) (flags & -2));
		}
		ci.cancel();
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ambient/AmbientCreature;tick()V", shift = At.Shift.AFTER), cancellable = true)
	private void mite$batTick(CallbackInfo ci) {
		if (this.mite$preventHangCountdown > 0) this.mite$preventHangCountdown--;
		if (!this.level().isClientSide() && this.damageCooldownTime > 0 && this.isResting() && this.mite$hangY() >= 0) {
			this.setResting(false);
			this.level().levelEvent(null, 1025, new BlockPos((int) this.getX(), (int) this.getY(), (int) this.getZ()), 0);
			this.setPos(this.getX(), this.mite$hangY() - this.getBbHeight() - 0.01F, this.getZ());
		}
		if (this.isResting() && this.mite$hangY() >= 0) this.mite$hangingPosition();
		else this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.6F, 1.0));
		this.setupAnimationStates();
		ci.cancel();
	}

	@Inject(method = "customServerAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ambient/AmbientCreature;customServerAiStep(Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER), cancellable = true)
	private void mite$batAi(ServerLevel level, CallbackInfo ci) {
		if (this.isResting()) {
			int y = this.mite$newHangY();
			this.mite$setBlockHangingFromY(y);
			if (y < 0) {
				this.setResting(false);
				level.levelEvent(null, 1025, new BlockPos((int) this.getX(), (int) this.getY(), (int) this.getZ()), 0);
			} else {
				if (this.random.nextInt(200) == 0) this.yHeadRot = this.random.nextInt(360);
				if (this.mite$preventedFromHanging(level) || this.random.nextInt(1000) == 0) {
					this.setResting(false);
					level.levelEvent(null, 1025, new BlockPos((int) this.getX(), (int) this.getY(), (int) this.getZ()), 0);
					this.setPos(this.getX(), y - this.getBbHeight() - 0.01F, this.getZ());
				}
			}
		} else {
			if (this.targetPosition != null && (!level.isEmptyBlock(this.targetPosition) || this.targetPosition.getY() < 1)) this.targetPosition = null;
			int x = net.minecraft.util.Mth.floor(this.getX()), z = net.minecraft.util.Mth.floor(this.getZ());
			if (this.targetPosition == null || this.random.nextInt(30) == 0 || this.targetPosition.distSqr(new BlockPos(x, (int) this.getY(), z)) < 4.0F) {
				int range = this.mite$giant() ? 14 : 7;
				this.targetPosition = new BlockPos(x + this.random.nextInt(range) - this.random.nextInt(range),
						(int) this.getY() + this.random.nextInt(6) - 2, z + this.random.nextInt(range) - this.random.nextInt(range));
			}
			if (this.targetPosition.getY() < 1) this.targetPosition = new BlockPos(this.targetPosition.getX(), 1, this.targetPosition.getZ());
			double dx = this.targetPosition.getX() + 0.5 - this.getX();
			double dy = this.targetPosition.getY() + 0.1 - this.getY();
			double dz = this.targetPosition.getZ() + 0.5 - this.getZ();
			var target = this.getTarget();
			if (target != null) {
				if (target.getEyeY() + this.mite$waverY >= 0.5) {
					dx = target.getX() + this.mite$waverX - this.getX();
					dy = target.getEyeY() + this.mite$waverY - this.getY();
					dz = target.getZ() + this.mite$waverZ - this.getZ();
				}
				if ((this.tickCount + this.getId() * 47) % 20 == 0) {
					this.mite$waverX = this.random.nextFloat() - 0.5F;
					this.mite$waverY = this.random.nextFloat() - 0.5F;
					this.mite$waverZ = this.random.nextFloat() - 0.5F;
				}
			}
			Vec3 motion = this.getDeltaMovement();
			Vec3 next = motion.add((Math.signum(dx) * 0.5 - motion.x) * 0.1F,
					(Math.signum(dy) * 0.7F - motion.y) * 0.1F, (Math.signum(dz) * 0.5 - motion.z) * 0.1F);
			this.setDeltaMovement(next);
			float rotation = (float) (Math.atan2(next.z, next.x) * 180.0 / Math.PI) - 90.0F;
			this.zza = 0.5F;
			this.setYRot(this.getYRot() + net.minecraft.util.Mth.wrapDegrees(rotation - this.getYRot()));
			if (!this.mite$preventedFromHanging(level) && this.random.nextInt(this.mite$initialHangAttempted ? 10 : 1) == 0) {
				int y = this.mite$newHangY();
				if (y >= 0) { this.mite$setBlockHangingFromY(y); this.setResting(true); }
			}
			this.mite$setInitialHangAttempted();
		}
		ci.cancel();
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readHang(ValueInput input, CallbackInfo ci) { this.mite$initialHangAttempted = input.getBooleanOr("initial_hang_attempted", false); }

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$writeHang(ValueOutput output, CallbackInfo ci) { output.putBoolean("initial_hang_attempted", this.mite$initialHangAttempted); }

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196BatAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.MAX_HEALTH, 3.0);
	}
}
