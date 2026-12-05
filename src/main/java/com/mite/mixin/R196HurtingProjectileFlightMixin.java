package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteProjectileFlight;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastCollision;

import java.util.function.Predicate;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 火球族飞行（canonical {@code uj.l_():126-186}；{@code uo}/{@code um}/{@code uv}）。
 *
 * <p>仅对实现 {@link MiteR196Projectile} 的投掷物（{@code SmallFireball}/{@code LargeFireball}/{@code WitherSkull}）生效。
 * 现代 {@code AbstractHurtingProjectile.tick:72-100} 的语义映射：
 * <ul>
 *   <li>{@code applyInertia():102-127}（前置：沿当前方向加速 {@code accelerationPower} 再 {@code *= 0.95/水 0.8}）置空 →
 *       延后到 {@code tick} 末，复刻 R196 {@code uj:144-184}「先位移、后 {@code x+=b} 加速、再 {@code *=c()=0.95}」次序；</li>
 *   <li>3 参 {@code ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity, this.getClipType())} 换成 R196 射线
 *       （{@link MiteProjectileFlight#raycastImpact}，发射者排除 25 tick = {@code uj.au<25}）：自行处理命中者返回 MISS，
 *       否则把命中转成现代 {@code HitResult} 交回 {@code hitTargetOrDeflectSelf}（保留现代爆炸等 {@code onHit}）；</li>
 *   <li>TAIL 施加 R196 加速 + 阻力（{@link MiteProjectileFlight#applyHurtingInertia}）。</li>
 * </ul>
 *
 * <p><b>登记（适配，最小续接点）</b>：① R196 {@code uj:96-98 cannotRaycastCollideWith} 的 {@code au<25} 以 {@code tickCount<25} 表达；
 * ② R196 实体射线**两端**（{@code uj:136} 无 {@code onServer()} 门）而端口射线需 {@code ServerLevel} ⇒ 客户端仅服务端权威同步；
 * ③ R196 加速度是**存储常量** {@code (b,c,d)}（{@code uj:87-89}，逐 tick 加到速度），端口存于唯一字段并随存档读写（{@code uj:205-206}/{@code uj:216-224}）；把它折成现代 {@code accelerationPower} 沿「当前速度方向」表达只在全程直线且未被击退时数值相近，不成立为一般等价（见 {@code W04/F0852-flight-chain.md}）；
 * ④ 阻力 {@code c()=0.95}/水中 0.8 硬编码（现代 {@code getInertia}/{@code getLiquidInertia} 同值）；⑤ 朝向插值沿用现代 {@code rotateTowardsMovement(0.2F)}（R196 {@code A/B} 为 +90/-90 坐标约定）；
 * ⑥ 策略 11/15 RNG 与命中面推断同前批登记。
 */
@Mixin(AbstractHurtingProjectile.class)
public abstract class R196HurtingProjectileFlightMixin implements com.mite.content.R196HurtingProjectileFlightMixinAccess {
	@Unique
	private static final EntityDataAccessor<Vector3fc> MITE_R196_ACCELERATION = SynchedEntityData.defineId(
			AbstractHurtingProjectile.class, EntityDataSerializers.VECTOR3);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineR196Acceleration(SynchedEntityData.Builder builder, CallbackInfo ci) {
		mite$defineAccelerationData(builder);
	}

	@Override
	public void mite$defineAccelerationData(SynchedEntityData.Builder builder) {
		builder.define(MITE_R196_ACCELERATION, new Vector3f());
	}

	@Unique
	private boolean mite$r196Flight;

	/** SF-0074：本次 tick 是否命中（未走 {@code onImpact} 自消化）——命中时**不移动**，爆炸取 tick 起始位置。 */
	@Unique
	private boolean mite$r196HitPending;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196Begin(CallbackInfo ci) {
		this.mite$r196Flight = (Object) this instanceof MiteR196Projectile;
	}

	/** {@code applyInertia} 置空（仅 R196 火球族）；交由 TAIL 以 R196 次序施加。 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/hurtingprojectile/AbstractHurtingProjectile;applyInertia()V"))
	private void mite$r196DeferInertia(AbstractHurtingProjectile self, Operation<Void> original) {
		if (this.mite$r196Flight) {
			return;
		}

		original.call(self);
	}

	/** 3 参 {@code getHitResultOnMoveVector} 换成 R196 射线（发射者排除 25 tick）。 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitResultOnMoveVector(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)Lnet/minecraft/world/phys/HitResult;"))
	private static HitResult mite$r196HitResult(Entity source, Predicate<Entity> matching, ClipContext.Block clipType,
			Operation<HitResult> original) {
		if (source instanceof MiteR196Projectile projectile) {
			MiteRaycastCollision collision = MiteProjectileFlight.raycastImpact(source, projectile, 25,
					MiteProjectileFlight.OwnerMatch.H);

			if (collision == null || projectile.mite$onImpact(collision)) {
				return MiteProjectileFlight.missHitResult(source);
			}

			// SF-0074（canonical `uj.java:126-146`）：R196 先 `onImpact`（爆炸在 tick 起始位置）再位移；
			// 现代 `tick:85` 先 `setPos(hitResult.getLocation())` 再 `hitTargetOrDeflectSelf` ⇒ 爆炸中心被推到碰撞点。
			// 这里标记“本 tick 命中”，由 {@code mite$r196SkipHitMove} 跳过该次 setPos。
			if (source instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile
					&& (Object) source instanceof com.mite.content.R196HurtingProjectileFlightMixinAccess access) {
				access.mite$setHitPending();
			}

			return MiteProjectileFlight.toHitResult(collision);
		}

		return original.call(source, matching, clipType);
	}

	@Override
	public void mite$setHitPending() {
		this.mite$r196HitPending = true;
	}

	/** SF-0074：命中当 tick 跳过现代 {@code setPos(hitResult.getLocation())}，保持爆炸中心为 tick 起始位置。 */
	// 调用点的 owner 是**接收者静态类型**：`setPos` 虽声明在 `Entity`，`AbstractHurtingProjectile.tick`
	// 里 `this.setPos(hitResult.getLocation())` 的常量池 owner = `AbstractHurtingProjectile`
	// （javap 对 owner == 当前类的调用省略 owner：`invokevirtual #169 // Method setPos:(L...Vec3;)V`）
	// ⇒ target 必须写 `AbstractHurtingProjectile`；写 `Entity` 会 0 命中（实测 11:50 启动崩溃）。
	// Handler 第 0 参必须与**注入点 receiver 的静态类型**一致（MixinExtras 会按目标签名校验）：
	// 目标现在是 `AbstractHurtingProjectile.setPos`，故第 0 参必须是 `AbstractHurtingProjectile`
	// （写成 `Entity` 会报 "Found unexpected argument type Entity at index 0, expected AbstractHurtingProjectile"）。
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/hurtingprojectile/AbstractHurtingProjectile;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
	private void mite$r196SkipHitMove(AbstractHurtingProjectile self, Vec3 position, Operation<Void> original) {
		if (this.mite$r196HitPending) {
			return;
		}

		original.call(self, position);
	}

	/** R196 {@code uj:169-184} 的加速 + 阻力，延后至此施加。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196End(CallbackInfo ci) {
		this.mite$r196HitPending = false;

		if (this.mite$r196Flight) {
			MiteProjectileFlight.applyHurtingInertia((AbstractHurtingProjectile) (Object) this,
					(MiteR196Projectile) (Object) this);
		}
	}

	/**
	 * canonical {@code uj:35-38/48-55}：火球**初速为 0**（{@code this.x = this.y = this.z = 0.0}），
	 * 仅存**加速度向量** {@code b,c,d = dir.normalize()*0.1}（有主构造器：方向先逐轴
	 * {@code += nextGaussian()*0.4}，见 {@code uj:49-51}）。
	 * 现代 {@code assignDirectionalMovement(direction, 0.1)} 改为**初速 = 0.1·dir**（无抖动）⇒ 本注入复刻 R196。
	 */
	@Unique
	private net.minecraft.world.phys.Vec3 mite$r196FlightAcceleration = Vec3.ZERO;

	/** uj:198-227: motion and acceleration are separate three-double lists. */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveDirection(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		AbstractHurtingProjectile self = (AbstractHurtingProjectile) (Object) this;
		if (!(self instanceof MiteR196Projectile)) {
			return;
		}
		Vec3 motion = self.getDeltaMovement();
		output.store("direction", com.mojang.serialization.Codec.DOUBLE.listOf(), java.util.List.of(motion.x, motion.y, motion.z));
		Vec3 acceleration = mite$r196FlightAcceleration;
		output.store("acceleration", com.mojang.serialization.Codec.DOUBLE.listOf(), java.util.List.of(acceleration.x, acceleration.y, acceleration.z));
	}

		/**
	 * canonical {@code uj:210-228}：读档时 {@code direction} 缺失 ⇒ {@code this.x()}（移除实体）；
	 * {@code acceleration} 缺失在 canonical 会 NPE（{@code getTagList} 返回 null 后直接 {@code b(0)}）。
	 *
	 * <p><b>确定性处置（登记为 knownDifference）</b>：畸形记录一律不抛异常 ——
	 * {@code direction} 缺失/非 3 元/非数值 ⇒ 丢弃实体（与 canonical「缺失即 x()」同口径）；
	 * {@code acceleration} 缺失/非 3 元/非有限数 ⇒ 加速度置零（canonical 为 NPE，等于拒绝读档）。
	 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readDirection(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		AbstractHurtingProjectile self = (AbstractHurtingProjectile) (Object) this;
		if (!(self instanceof MiteR196Projectile)) {
			return;
		}
		var direction = input.read("direction", com.mojang.serialization.Codec.PASSTHROUGH);
		if (direction.isEmpty()) {
			self.discard();
			return;
		}
		net.minecraft.nbt.ListTag motion = mite$asList(direction.get());
		Vec3 parsedMotion = mite$readVector(motion);
		if (parsedMotion == null) {
			self.discard();
			return;
		}
		self.setDeltaMovement(parsedMotion);
		net.minecraft.nbt.ListTag acceleration = input.read("acceleration", com.mojang.serialization.Codec.PASSTHROUGH)
				.map(value -> mite$asList(value)).orElseGet(net.minecraft.nbt.ListTag::new);
		Vec3 parsedAcceleration = mite$readVector(acceleration);
		this.mite$setR196Acceleration(parsedAcceleration != null ? parsedAcceleration : Vec3.ZERO);
	}

	@Unique
	private static net.minecraft.nbt.ListTag mite$asList(Object tag) {
		// A-405: Codec.PASSTHROUGH decodes to Dynamic<?> (DFU 10.0.21 Codec.java:706-710);
		// unwrap it so a normally saved three-double list restores as uj.java:198-227.
		if (tag instanceof com.mojang.serialization.Dynamic<?> dynamic) {
			tag = dynamic.getValue();
		}
		return tag instanceof net.minecraft.nbt.ListTag list ? list : new net.minecraft.nbt.ListTag();
	}

	/** 3 元数值列表 ⇒ Vec3；任何畸形（长度≠3、元素非数值、非有限数）返回 {@code null}（无异常、无默认值猜测）。 */
	@Unique
	private static Vec3 mite$readVector(net.minecraft.nbt.ListTag list) {
		if (list.size() != 3) {
			return null;
		}
		double[] values = new double[3];
		for (int i = 0; i < 3; i++) {
			if (!(list.get(i) instanceof net.minecraft.nbt.NumericTag numeric)) {
				return null;
			}
			double value = numeric.doubleValue();
			if (!Double.isFinite(value)) {
				return null;
			}
			values[i] = value;
		}
		return new Vec3(values[0], values[1], values[2]);
	}

	public Vec3 mite$r196Acceleration() {
		AbstractHurtingProjectile self = (AbstractHurtingProjectile) (Object) this;
		if (self.level().isClientSide()) {
			Vector3fc value = self.getEntityData().get(MITE_R196_ACCELERATION);
			return new Vec3(value.x(), value.y(), value.z());
		}
		return this.mite$r196FlightAcceleration;
	}

	/** uj:248-253: deflection changes acceleration as well as the current motion. */
	public void mite$setR196Acceleration(Vec3 acceleration) {
		this.mite$r196FlightAcceleration = acceleration;
		AbstractHurtingProjectile self = (AbstractHurtingProjectile) (Object) this;
		if (!self.level().isClientSide()) {
			// jx:387-406 sends the three acceleration components as floats, not the velocity.
			self.getEntityData().set(MITE_R196_ACCELERATION,
					new Vector3f((float) acceleration.x, (float) acceleration.y, (float) acceleration.z));
		}
	}

	/** 无主构造器（{@code uj:30-39}）：无抖动。 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;DDDLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/Level;)V",
			at = @At("TAIL"))
	private void mite$r196DirectionalLaunch(EntityType<?> type, double x, double y, double z, Vec3 direction,
			Level level, CallbackInfo ci) {
		if (!((Object) this instanceof MiteR196Projectile)) {
			return;
		}

		this.mite$setR196Acceleration(direction.normalize().scale(ACCELERATION_POWER));
		((AbstractHurtingProjectile) (Object) this).setDeltaMovement(Vec3.ZERO);
	}

	/** 有主构造器（{@code uj:41-56}）：方向逐轴 {@code += nextGaussian()*0.4}（**消费 3 次高斯**）。 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/Level;)V",
			at = @At("TAIL"))
	private void mite$r196OwnedDirectionalLaunch(EntityType<?> type, LivingEntity owner, Vec3 direction, Level level,
			CallbackInfo ci) {
		if (!((Object) this instanceof MiteR196Projectile)) {
			return;
		}

		Vec3 jittered = new Vec3(direction.x + this.mite$r196Random().nextGaussian() * 0.4,
				direction.y + this.mite$r196Random().nextGaussian() * 0.4,
				direction.z + this.mite$r196Random().nextGaussian() * 0.4);
		this.mite$setR196Acceleration(jittered.normalize().scale(ACCELERATION_POWER));
		((AbstractHurtingProjectile) (Object) this).setDeltaMovement(Vec3.ZERO);
	}

	@Unique
	private net.minecraft.util.RandomSource mite$r196Random() {
		return ((AbstractHurtingProjectile) (Object) this).getRandom();
	}

	/** canonical {@code uj:35-38/53-55} 的 {@code * 0.1}（现代 {@code accelerationPower} 默认 0.1）。 */
	@Unique
	private static final double ACCELERATION_POWER = 0.1;
}
