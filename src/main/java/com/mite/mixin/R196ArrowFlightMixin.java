package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteDamageImmunity;
import com.mite.content.MiteDamageSources;
import com.mite.content.MiteEntityFX;
import com.mite.content.MiteEntityIdentity;
import com.mite.content.MiteProjectileFlight;
import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycast;
import com.mite.content.MiteRaycastCollision;
import com.mite.content.MiteRaycastPolicies;
import com.mite.content.MiteWorldBurning;

import java.util.Collection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40：R196 箭飞行（canonical {@code uh.l_():305-316}，箭基类 {@code uh extends nn}）。
 *
 * <p>R196 箭与 {@code uq}/{@code uj} 同构：`new Raycast(...).setForPiercingProjectile(this).performVsBlocks()` +
 * 方块命中截断 + `performVsEntities()`（**无 {@code onServer()} 门**）→ `getNearestCollision` + `onImpact`。
 * 现代 {@code AbstractArrow.tick:252-255} 的方块裁剪是
 * `this.level().clipIncludingBorder(new ClipContext(..., ClipContext.Block.COLLIDER, Fluid.NONE, this))`
 * ⇒ 本 mixin 把**方块裁剪**换成 R196 piercing 射线（`for_piercing_projectile`：叶片 11 / 甘蔗 0 / 藤 0 /
 * 金属栏杆 0 / 高草 0 / 液体 0），并把**实体选择**换成 R196「方块截断后 {@code getNearestCollision()}
 * + {@code calcEntityBiasMethod2} 偏置后的最近单个实体」（{@code findHitEntities} 整体取代）；**位置推进**（阶段①）
 * 亦已整段取代（见下），其余（移动/嵌入/拾取/`ProjectileDeflection`）保持现代。
 *
 * <p><b>登记（适配，最小续接点）**：
 * <ul>
 *   <li><b>阶段①（2026-10-14 落码）</b>：{@code stepMoveAndHit} **已整段取代**（{@link #mite$r196StepMoveAndHit}）——
 *       单轮、无 {@code sort}、无现代 {@code pierceLevel} 重入；位置推进改为 R196 {@code uh:486-488} 的显式
 *       {@code pos+movement}（不再 {@code setPos} 到最近命中点）；方块命中按 {@code uh:531-557} 逐轴 float +
 *       **单位向量**回退 0.05、速度 = 命中点−位置（现代为 {@code signum}×0.05 且速度归零）。</li>
 *   <li><b>阶段③-a（2026-10-16 roll13b 落码）</b>：**近邻仲裁 + 玩家门 + 低速反弹** ——
 *       ① {@link #mite$r196NearestCollision}（方块 vs 实体，{@code getNearestCollision} 的 {@code calcEntityBiasMethod2}
 *       偏置；旧端口是「实体优先」）；② 玩家门（{@code uh:318-323}）置 {@code var4=null} ⇒ **连带抑制方块段**
 *       （旧端口只置空候选 ⇒ 落到方块分支误嵌块；已纠正，见 {@link #mite$r196CanArrowHurtPlayer}）；
 *       ③ 低速（{@code getVelocity() < 1.0F}，{@code uh:410}）⇒ {@link #mite$r196BounceBack}（{@code uh:221-230}）。
 *       **残留**：{@code entity_immune_to_arrow}
 *       （{@code :408}）、{@code bounceBack} 的 yaw/prevYaw {@code += 180}（{@code :225-226}）、
 *       方块命中末 {@code y-=0.05}、现代 {@code crit} 粒子/旋转插值的先后
 *       （{@code tick:226-250} vs {@code uh:471-510}）。（伤害**数值**已由 {@code ArrowHitDamageMixin}/
 *       {@code ArrowBaseDamageMixin} 落 R196 公式。）</li>
 *   <li><b>阶段③-b（2026-10-16 roll14b 落码）</b>：{@code last_entity_harmed}（{@code uh:12/325-327/409/417-418}）——
 *       本箭**上次造成负效果**的实体；无实体命中（{@code var4 == null}/方块命中）时重置、命中同一实体时
 *       **整段跳过伤害与反弹**。单一真源 = {@link MiteR196Projectile#mite$r196LastEntityHarmed()}（本类 {@code @Unique} 字段 +
 *       {@link ArrowHitDamageMixin} 以 {@code Entity.hurtOrSimulate(...) == true} 置位）。**登记（适配）**：
 *       ① 「负效果」以「{@code hurtOrSimulate} 返回 true」近似 canonical
 *       {@code EntityDamageResult.entityWasNegativelyAffected()}；② 命中前副作用（{@code :379-405}）中
 *       {@code :395-401} 酸害箭已归 A2、{@code :403-405} 骷髅互射现于 {@code ArrowHitDamageMixin}（门**之内**，与 canonical
 *       门**之前**有差 ⇒ 覆盖节点极小，登记）；③ 现代 {@code onHitEntity} 成功后 {@code discard()}（箭移除）⇒
 *       本门仅在**未移除**路径可见（{@code bounceBack}/免疫/相位蜘蛛）；**波及全部箭 ⇒ 须实测**。</li>
 *   <li>未接 R196 {@code uh} 专属：`isBoundingBoxBurning` 点燃（{@code uh:296-303}）、
 *       {@code entity_immune_to_arrow}（{@code :408}）；
 *       伤害**数值**已由 {@code ArrowHitDamageMixin}/{@code ArrowBaseDamageMixin} 落（方块命中
 *       {@code handleCollisionWithBlock} 已于阶段①落码）；</li>
 *   <li>策略 11（叶片 {@code TERMINATE_10_PERCENT}）的发起实体 RNG 分支未接 ⇒ 端口的 {@code ignoreBlock}
 *       在 {@code terminateChance=null} 下**始终忽略叶片**（R196 约 10% 概率被叶片挡下）；</li>
 *   <li>客户端（非 {@code ServerLevel}）回退现代 clip（端口射线需 {@code ServerLevel}）。</li>
 * </ul>
 */
@Mixin(AbstractArrow.class)
public abstract class R196ArrowFlightMixin implements MiteR196Projectile, com.mite.content.MiteCanonicalArrowLaunch {
	@Shadow
	private int life;

	@Override
	public void mite$r196CanonicalShootFromDirection(Vec3 direction, float speed, float wander) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		Vec3 movement = MiteProjectileFlight.r196ArrowMovement(self, direction.x, direction.y, direction.z, speed, wander);
		self.setDeltaMovement(movement);
		self.needsSync = true;
		double horizontal = movement.horizontalDistance();
		self.setYRot((float) (Math.atan2(movement.x, movement.z) * 180.0 / Math.PI));
		self.setXRot((float) (Math.atan2(movement.y, horizontal) * 180.0 / Math.PI));
		self.yRotO = self.getYRot();
		self.xRotO = self.getXRot();
		this.life = 0;
	}


	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_PIERCING_PROJECTILE;
	}

	/** canonical {@code uh.au}（{@code uh:14/288-295}）：脱地归零、空中每 tick ++ 的「飞行 tick 数」。 */
	@Unique
	private int mite$r196FlightTicks;
	/** canonical {@code uh:12 last_entity_harmed}：本箭上次**造成负效果**的实体（`entityWasNegativelyAffected`）。 */
	@Unique
	private Entity mite$r196LastEntityHarmed;

	/** canonical {@code uh:12}（{@link MiteR196Projectile} 接入点；{@link ArrowHitDamageMixin} 置位）。 */
	@Override
	public Entity mite$r196LastEntityHarmed() {
		return this.mite$r196LastEntityHarmed;
	}

	@Override
	public void mite$setR196LastEntityHarmed(Entity entity) {
		this.mite$r196LastEntityHarmed = entity;
	}
	/** uh:372-377: one captured source is shared by the early immunity gate and actual hit. */
	@Unique
	private net.minecraft.world.damagesource.DamageSource mite$r196ImpactSource;
	@Unique
	private Entity mite$r196EarlyFireTarget;

	/** uh:449-451: a successful hit removes the arrow except when the target is tg (Enderman). */
	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;discard()V", ordinal = 1))
	private void mite$r196RetainEndermanArrow(AbstractArrow arrow, Operation<Void> original,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) EntityHitResult hit) {
		if (!(hit.getEntity() instanceof net.minecraft.world.entity.monster.Enderman)) {
			original.call(arrow);
		}
	}

	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
	private void mite$r196ArrowIgnition(Entity entity, float seconds, Operation<Void> original) {
		if (entity == this.mite$r196EarlyFireTarget
				|| entity.getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN
				|| entity instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
			return;
		}
		original.call(entity, seconds);
	}

	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"))
	private void mite$r196SkipEarlyFireRollback(Entity entity, int ticks, Operation<Void> original) {
		if (entity != this.mite$r196EarlyFireTarget) {
			original.call(entity, ticks);
		}
	}

	/** uh:391, nn:618-627. Only use the early path for verified ordinary target identities. */
	@Unique
	private static boolean mite$r196HandleOrdinaryArrowFire(Entity target) {
		var type = target.getType();
		if (type == net.minecraft.world.entity.EntityTypes.IRON_GOLEM) {
			return true; // sd:228-234: never catches fire.
		}
		if (!(target instanceof net.minecraft.world.entity.LivingEntity living)
				|| !(type == net.minecraft.world.entity.EntityTypes.PLAYER
						|| type == net.minecraft.world.entity.EntityTypes.PIG
						|| type == net.minecraft.world.entity.EntityTypes.COW
						|| type == net.minecraft.world.entity.EntityTypes.SHEEP
						|| type == net.minecraft.world.entity.EntityTypes.SNOW_GOLEM)) {
			return false;
		}
		int ticks = com.mite.content.MiteArmorProtection.reduceFireDuration(living, 5 * 20 + 10);
		if (target.getRemainingFireTicks() < ticks) {
			target.setRemainingFireTicks(ticks); // nn.d only updates the timer, not frozen state.
		}
		return true;
	}

	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/DamageSources;arrow(Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/damagesource/DamageSource;"))
	private net.minecraft.world.damagesource.DamageSource mite$r196ArrowSource(
			net.minecraft.world.damagesource.DamageSources sources, AbstractArrow arrow, Entity owner,
			Operation<net.minecraft.world.damagesource.DamageSource> original) {
		return this.mite$r196ImpactSource != null ? this.mite$r196ImpactSource : MiteDamageSources.arrow(arrow);
	}

	/** 上一 tick 的卡地态（识别 {@code inGround} true→false 的脱卡沿）。 */
	@Unique
	private boolean mite$r196WasInGround;
	/** canonical {@code uh.was_burning}（{@code uh:20/260/276}）：上一 tick 结束时箭是否在燃烧。 */
	@Unique
	private boolean mite$r196WasBurning;
	/** canonical {@code uh.ticks_until_next_fizz_sound}（{@code uh:21/270-272}）：雨中单颗蒸汽 + 嘶声的倒计时。 */
	@Unique
	private int mite$r196FizzTimer;
	/** canonical {@code uh:260-274} 是**单一 else 链**：冻结方块分支命中时，{@code H()}/{@code G()} 两分支本 tick 不执行。
	 * 端口把两条注入拆到了 tick HEAD / TAIL，故用本 per-tick 标志把链还原。 */
	@Unique
	private boolean mite$r196FreezingQuenchFired;

	/** canonical {@code uh.g}/{@code uh.h}：卡地时记录的命中方块；现代 {@code lastState} 私有，故自备。 */
	@Unique
	private net.minecraft.world.level.block.state.BlockState mite$r196StuckState;
	@Unique
	private BlockPos mite$r196StuckPos;
	@Shadow
	private net.minecraft.world.level.block.state.BlockState lastState;

	/** canonical {@code uh.j}：卡在**同一方块同一 metadata** 上的累计 tick。 */
	@Unique
	private int mite$r196StuckTicks;

	@Shadow
	protected abstract void setInGround(boolean inGround);

	@Unique private float mite$r196SpeedBeforeCollisionSq;
	@Override public float mite$r196SpeedBeforeCollisionSq() { return this.mite$r196SpeedBeforeCollisionSq; }

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$captureCollisionSpeed(CallbackInfo ci) {
		this.mite$r196SpeedBeforeCollisionSq = (float)((AbstractArrow)(Object)this).getDeltaMovement().lengthSqr();
	}

	/** uh:248 checks the recorded hit tile, never the block currently traversed by an airborne arrow. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
	private net.minecraft.world.phys.shapes.VoxelShape mite$onlyRecordedHitTile(
			net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level,
			BlockPos pos, Operation<net.minecraft.world.phys.shapes.VoxelShape> original) {
		if (this.mite$r196StuckPos == null || !this.mite$r196StuckPos.equals(pos)) return net.minecraft.world.phys.shapes.Shapes.empty();
		return original.call(state, level, pos);
	}

	/** uh:277-293. One unsaved j counter, tested after the host's containment check. */
	@Inject(method = "tick", at = @At(value = "INVOKE", ordinal = 0, target = "isInGround()Z"))
	private void mite$r196StuckLifecycle(CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		if (!this.isInGround()) {
			return;
		}
		BlockPos pos = this.mite$r196StuckPos == null ? self.blockPosition() : this.mite$r196StuckPos;
		net.minecraft.world.level.block.state.BlockState state = self.level().getBlockState(pos);
		if (this.mite$r196StuckState == null) {
			this.mite$r196StuckState = this.lastState == null ? state : this.lastState;
		}
		boolean sameBlock = state.getBlock() == this.mite$r196StuckState.getBlock();
		boolean sameMetadata = state == this.mite$r196StuckState
				|| state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
		if (sameBlock && sameMetadata) {
			this.mite$r196StuckTicks++;
			if (this.mite$r196StuckTicks >= (self.getOwner() instanceof Player ? 24000 : 1000)) {
				self.discard();
			}
		} else {
			this.setInGround(false);
			java.util.Random random = new java.util.Random(self.getId());
			Vec3 movement = self.getDeltaMovement();
			self.setDeltaMovement(movement.x * (random.nextFloat() * 0.2F),
					movement.y * (random.nextFloat() * 0.2F), movement.z * (random.nextFloat() * 0.2F));
			this.mite$r196StuckTicks = 0;
			this.mite$r196FlightTicks = 0;
		}
	}

	@Inject(method = "tickDespawn", at = @At("HEAD"), cancellable = true)
	private void mite$singleStuckCounter(CallbackInfo ci) {
		ci.cancel();
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "shouldFall()Z"))
	private boolean mite$canonicalUnstickGate(AbstractArrow self, Operation<Boolean> original) {
		return false; // The canonical id/metadata gate above has already made this decision.
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private void mite$preserveEmbeddedVelocity(AbstractArrow self, Vec3 movement, Operation<Void> original) {
		// uh:248-253 only sets i=true; it does not zero the saved impact velocity.
	}

	@WrapOperation(method = "addAdditionalSaveData", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/ValueOutput;putShort(Ljava/lang/String;S)V"))
	private void mite$doNotPersistLife(net.minecraft.world.level.storage.ValueOutput output, String key,
			short value, Operation<Void> original) {
		if (!"life".equals(key)) {
			original.call(output, key, value);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveStuckPosition(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		BlockPos pos = this.mite$r196StuckPos == null ? new BlockPos(-1, -1, -1) : this.mite$r196StuckPos;
		output.putShort("xTile", (short) pos.getX());
		output.putShort("yTile", (short) pos.getY());
		output.putShort("zTile", (short) pos.getZ());
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$resetUnsavedCounters(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		this.mite$r196StuckTicks = 0;
		this.mite$r196FlightTicks = 0;
		this.mite$r196StuckState = this.lastState;
		this.mite$r196StuckPos = new BlockPos(input.getShortOr("xTile", (short) -1),
				input.getShortOr("yTile", (short) -1), input.getShortOr("zTile", (short) -1));
		// uh:560-595 does not save shooter c; canonical reloaded arrows have no shooter.
		((AbstractArrow) (Object) this).setOwner((Entity) null);
	}

	/**
	 * canonical {@code uh:260-267}：箭**卡在冻结材质方块**（{@code akc.isFreezing()} = {@code akc.w}(ice) /
	 * {@code akc.x}(snow layer) / {@code akc.y}(crafted snow)，见 {@code aof:119}）时熄火；
	 * 非湿（{@code !H()}，{@code nn:1368-1370}）时先播 {@code causeQuenchEffect()}（{@code nn:1231-1233}
	 * → {@code EnumEntityFX.steam_with_hiss}），再 {@code B()}（熄火）。
	 *
	 * <p><b>2026-10-25 落地</b>：此条原登记为「未接（现代无对应材质门）」，现以本注入补齐；{@code B()} 在
	 * {@code uh} 中无独立声明（继承自 {@code nn}），端口以 {@code Entity.clearFire()} 对应；
	 * {@code was_burning}（上一 tick 燃烧态）以「本 tick 开始时仍在燃烧」近似（{@code getRemainingFireTicks() > 0}）。
	 */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$r196FreezingBlockQuench(CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;

		if (!(self.level() instanceof ServerLevel server) || !this.isInGround()) {
			return;
		}

		if (self.getRemainingFireTicks() <= 0) {
			return;                                        // uh:260 was_burning 门
		}

		// canonical uh:261 `aqz block = aqz.getBlock(this.g)` —— `g` 是**命中时记录的方块 id**（uh:535），不是当前坐标方块。
		// 端口同源：`mite$r196StuckState`（命中写入 / NBT 载入由 lastState 复原）；仅其在位缺失时退回坐标查询。
		BlockPos pos = this.mite$r196StuckPos != null ? this.mite$r196StuckPos : self.blockPosition();
		net.minecraft.world.level.block.state.BlockState stuck =
				this.mite$r196StuckState != null ? this.mite$r196StuckState : server.getBlockState(pos);
		if (!mite$r196IsFreezingBlock(stuck)) {
			return;
		}

		this.mite$r196FreezingQuenchFired = true;

		if (!self.isInWaterOrRain()) {                     // uh:263 `!G()`（G = 水中 或 雨中，nn:1364-1366）才播熄灭特效
			MiteEntityFX.steamWithHiss(server, self);
		}

		self.clearFire();                                  // uh:267 B()
	}

	/** canonical {@code akc.isFreezing():670-672}：{@code akc.w}=ice、{@code akc.x}=snow、{@code akc.y}=crafted_snow。 */
	@Unique
	private static boolean mite$r196IsFreezingBlock(net.minecraft.world.level.block.state.BlockState state) {
		return state.is(net.minecraft.world.level.block.Blocks.ICE)
				|| state.is(net.minecraft.world.level.block.Blocks.SNOW)
				|| state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK);
	}

	/** uh:486-525: movement/collision first, then water or air inertia and float gravity. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "applyInertia(F)V"))
	private void mite$deferInertia(AbstractArrow self, float factor, Operation<Void> original) {
		if (self.isNoPhysics()) {
			original.call(self, factor);
		}
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "applyGravity()V"))
	private void mite$deferGravity(AbstractArrow self, Operation<Void> original) {
		// Canonical gravity also executes on the airborne tick that hits a block.
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "addBubbleParticles(Lnet/minecraft/world/phys/Vec3;)V"))
	private void mite$deferBubbles(AbstractArrow self, Vec3 position, Operation<Void> original) {
		if (self.isNoPhysics()) {
			original.call(self, position);
		}
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "stepMoveAndHit(Lnet/minecraft/world/phys/BlockHitResult;)V", shift = At.Shift.AFTER))
	private void mite$r196PostMoveInertia(CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		Vec3 movement = self.getDeltaMovement();
		float inertia = 0.99F;
		if (self.isInWater()) {
			for (int i = 0; i < 4; i++) {
				self.level().addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE,
						self.getX() - movement.x * 0.25F, self.getY() - movement.y * 0.25F,
						self.getZ() - movement.z * 0.25F, movement.x, movement.y, movement.z);
			}
			inertia = 0.8F;
		}
		self.setDeltaMovement(movement.x * inertia, movement.y * inertia - (double) 0.05F, movement.z * inertia);
	}

	@Shadow
	protected abstract boolean isInGround();

	/** 现代 {@code AbstractArrow.findHitEntities:584-588}：实体候选（端口已由 {@link #mite$r196FindHitEntities} 换成 R196 最近单个）。 */
	@Shadow
	protected abstract Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to);

	/** 现代 {@code AbstractArrow.onHitBlock:526-546}：方块命中副作用（{@code lastState}/方块{@code onProjectileHit}/附魔/音效/inGround/shake/crit/pierce）。 */
	@Shadow
	protected abstract void onHitBlock(BlockHitResult hitResult);

	/**
	 * 现代 {@code AbstractArrow.hitTargetsOrDeflectSelf:308-317}：实体命中分发（伤害式仍现代 ⇒ 阶段③）。
	 *
	 * <p><b>⚠ P0 教训（2026-10-14 实测崩溃）</b>：本 mixin **不得** `@Shadow handlePortal()` —— 它声明在**超类
	 * {@code Entity}**（`Entity.java:2706`，`javap` 实证），`@Shadow` **只解析目标类自身声明的成员** ⇒
	 * `InvalidMixinException: @Shadow method handlePortal()V was not located in the target class ... AbstractArrow`（启动期
	 * `Blocks.<clinit>` 崩）。**替代**：传送门处理本就由 `Entity.baseTick():548 this.handlePortal()` 每 tick 执行，
	 * 而 `AbstractArrow.tick()` → `super.tick()`（`Projectile.tick:137`）→ `Entity` ⇒ **无需在 {@code stepMoveAndHit} 内重复调用**。
	 */
	@Shadow
	private ProjectileDeflection hitTargetsOrDeflectSelf(Collection<EntityHitResult> entityHitResults) {
		throw new AssertionError("shadow");
	}

	/**
	 * canonical {@code uh:288-295}：卡地时不加；脱卡沿 {@code au = 0}。
	 * （{@code uh.au} 会因卡地→脱卡而归零，**不等于** {@code tickCount}，故箭自备该字段。）
	 *
	 * <p>{@code au++}（{@code uh:295}）**不在此处** —— canonical 在**射线之前**自增（见
	 * {@link #mite$r196StepMoveAndHit} 的 HEAD），否则发射者 5 tick 排除门（{@code uh:228-236}）会晚 1 tick。
	 * 本注入只保留「脱卡归零」沿。
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196FlightTicks(CallbackInfo ci) {
		boolean inGround = this.isInGround();

		if (!inGround && this.mite$r196WasInGround) {
			this.mite$r196FlightTicks = 0;   // uh:292 脱卡归零
		}

		this.mite$r196WasInGround = inGround;
	}

	/**
	 * canonical {@code uh:260-276}：现代 {@code AbstractArrow.tick:197-199} 对 {@code isInWaterOrRain()} **直接
	 * {@code clearFire()}}，而 R196 只把**水**（{@code H() = nn:1368-1370 this.ae}）当熄火条件；**雨中**（{@code G() =
	 * nn:1364-1366 ae || 降雨}）**不熄火**，改为每 {@code nextInt(17)+3} tick 一颗蒸汽 + 嘶声（{@code uh:270-273}）。
	 * ⇒ 本注入把熄火条件收紧为「仅水中」，雨中一律放行 clearFire。
	 *
	 * <p><b>已接（2026-10-25）</b>：R196 {@code uh:262-267}「箭卡在**冻结材质**方块时熄火、非湿时先 quench」
	 * 由 {@link #mite$r196FreezingBlockQuench} 承载（{@code akc.isFreezing()} = ice / snow / crafted_snow，
	 * 见 {@code aof:119}）；原「未接」登记已撤销。
	 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;isInWaterOrRain()Z"))
	private boolean mite$r196ArrowFireCondition(AbstractArrow self, Operation<Boolean> original) {
		return self.isInWater();   // R196 H()（nn:1368-1370）；雨中 G() 时不熄火
	}

	/**
	 * canonical {@code uh:260-276}（服务端）：
	 * <pre>
	 * if (!world.isRemote && was_burning) {
	 *    if (H())              causeQuenchEffect();               // 在水中 → steam_with_hiss（5/10）
	 *    else if (G() && --ticks_until_next_fizz_sound <= 0) {
	 *       spawnSingleSteamParticle(true);                       // 雨中 → 1 蒸汽 + 嘶声 0.4
	 *       ticks_until_next_fizz_sound = rand.nextInt(17) + 3;
	 *    }
	 * }
	 * was_burning = af();                                          // isOnFire()
	 * </pre>
	 * 与 {@link #mite$r196ArrowFireCondition} 配合：水中现代已 clearFire（本注入再补 quench 音/粒子）；
	 * 雨中不熄火、仅周期性单颗蒸汽 + 嘶声。{@code was_burning} 与倒计时按 R196 语义（上一 tick 结束态 + 世界随机）。
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196ArrowWetHiss(CallbackInfo ci) {
		AbstractArrow self = (AbstractArrow) (Object) this;

		if (!(self.level() instanceof ServerLevel serverLevel)) {
			return;   // canonical uh:260 的 !world.isRemote 门
		}

		if (this.mite$r196WasBurning && !this.mite$r196FreezingQuenchFired) {
			if (self.isInWater()) {
				MiteEntityFX.steamWithHiss(serverLevel, self);              // uh:268-269 H()
			} else if (self.isInWaterOrRain() && --this.mite$r196FizzTimer <= 0) {
				MiteEntityFX.singleSteamParticleWithHiss(serverLevel, self); // uh:271
				this.mite$r196FizzTimer = self.getRandom().nextInt(17) + 3;  // uh:272
			}
		}

		this.mite$r196FreezingQuenchFired = false;
		this.mite$r196WasBurning = self.getRemainingFireTicks() > 0;     // uh:276 af()
	}

	/**
	 * canonical {@code uh.l_():305-316}：方块裁剪后（限制到方块命中点）跑 R196 实体射线，取「偏置后的最近」单个实体
	 * ——箱 0.1F、`calcEntityBiasMethod2` 的 `-cbs*3` 均由 {@link MiteRaycast} 忠实实现。现代
	 * `getManyEntityHitResult`（中心距排序 + 0→0.3 边距）由本注入整体取代；返回**原始最近**（**不含**玩家门 / 低速门）。
	 *
	 * <p>谓词只含 R196 {@code cannotRaycastCollideWith}（{@code uh:234-236}：{@code entity == c && au < 5}）；
	 * {@code entity.L()} 由 {@link MiteRaycast} 内部 {@code r196IsPickable} 施加、自身排除由 {@code getEntities} 的
	 * {@code originator} 参数施加。**两门（玩家门/低速门）不在此谓词内** —— canonical 是在
	 * {@code getNearestCollision()} **选出最近整体之后**才处理（{@code uh:318-323} 置 {@code var4 = null}；
	 * {@code uh:409-410} 走 {@code bounceBack}），由 {@link #mite$r196StepMoveAndHit} 施加。
	 */
	@Inject(method = "findHitEntities", at = @At("HEAD"), cancellable = true)
	private void mite$r196FindHitEntities(Vec3 from, Vec3 to, CallbackInfoReturnable<Collection<EntityHitResult>> cir) {
		AbstractArrow self = (AbstractArrow) (Object) this;

		if (!(self.level() instanceof ServerLevel serverLevel)) {
			return;   // 客户端：R196 实体段无 onServer 门，但端口射线需 ServerLevel（登记）
		}

		Entity owner = self.getOwner();
		MiteRaycastCollision entityHit = MiteRaycast.nearestEntityCollision(serverLevel, self, from, to,
				MiteRaycastPolicies.FOR_PIERCING_PROJECTILE,
				entity -> !(owner != null && entity == owner && this.mite$r196FlightTicks < 5));

		if (entityHit == null) {
			cir.setReturnValue(java.util.List.of());
			return;
		}

		cir.setReturnValue(java.util.List.of(new EntityHitResult(entityHit.entityHit(), entityHit.positionHit())));
	}

	/**
	 * canonical {@code uh:318-323}（玩家门）：{@code var4.getEntityHit() instanceof uf} 且
	 * {@code var21.bG.a}（{@code PlayerCapabilities.disableDamage} = 创造/无敌）或
	 * {@code this.c instanceof uf && !((uf)this.c).a(var21)}（发射者是玩家且不能攻击该玩家 = 友军/同队规则）
	 * ⇒ {@code var4 = null}（**连带抑制方块段**：箭继续飞、本 tick 不嵌入方块）。
	 *
	 * <p><b>注意</b>：canonical 的「速度 &lt; 1.0」门不在本处 —— 它位于伤害路径（{@code uh:410}），
	 * 后果是 {@code bounceBack()} 而非 {@code var4 = null}（见 {@link #mite$r196StepMoveAndHit} 实体分支）。
	 */
	@Unique
	private boolean mite$r196CanArrowHurtPlayer(AbstractArrow self, Player target) {
		if (target.isCreative() || target.isInvulnerable()) {          // uh:320 var21.bG.a
			return false;
		}

		return !(self.getOwner() instanceof Player shooter && !shooter.canHarmPlayer(target));   // uh:320 后半
	}

	/** 现代 {@code Level.clipIncludingBorder} 换成 R196 箭的 piercing 方块射线（R196 方块段两端都跑）。 */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;clipIncludingBorder(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
	private BlockHitResult mite$r196ArrowBlockClip(Level level, ClipContext context, Operation<BlockHitResult> original) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		MiteRaycastCollision collision = MiteProjectileFlight.raycastBlocks(self, this);

		if (collision == null) {
			Vec3 end = self.position().add(self.getDeltaMovement());
			return BlockHitResult.miss(end, Direction.UP, BlockPos.containing(end));
		}

		Direction face = collision.faceHit() == null ? Direction.UP : collision.faceHit();
		return new BlockHitResult(collision.positionHit(), face, collision.blockHit(), false);
	}

	/**
	 * canonical {@code uh:307-467}（**阶段②/③-a：近邻仲裁 + 玩家门 + 低速反弹**）与 {@code uh:486-488} 的位置推进。
	 *
	 * <p>R196 每 tick **一次**射线：方块段（{@code performVsBlocks}）→ 以方块命中点为限的实体段
	 * （{@code performVsEntities}）→ {@code getNearestCollision()}（方块 vs 实体，含 {@code calcEntityBiasMethod2}
	 * 的 {@code -cbs*3} **偏置**）→ 玩家门（{@code uh:318-323}：置 {@code var4=null} ⇒ **连带抑制方块段**）→
	 * 实体分支（低速 {@code bounceBack} + 伤害式）/ 方块分支（{@code handleCollisionWithBlock}）。命中处理完在
	 * {@code uh:486-488} 显式 {@code u += x; v += y; w += z} 按当前速度整体推进（**不回写命中点**）。
	 *
	 * <p>现代 {@code stepMoveAndHit:278-306} 相反：{@code setPos(最近命中点)} + 速度归零 + {@code signum}×0.05
	 * 回退，并带 {@code sort} 与 {@code pierceLevel} 重入循环 ⇒ 本注入**整段取代**（单轮、无排序、无穿刺重入）：
	 * <ol>
	 *   <li><b>近邻仲裁</b>：{@link #mite$r196NearestCollision}（{@link MiteRaycast#nearestCollision} ≡
	 *       canonical {@code getNearestCollision}：{@code distanceToEntity - entityBias <= distanceToBlock ? entity : block}）；</li>
	 *   <li><b>玩家门</b>（{@code uh:318-323}）：最近整体是「不可攻击玩家」⇒ {@code var4=null} ⇒ 本 tick **不处理方块**
	 *       （旧端口只把候选置空 ⇒ 落到方块分支 ⇒ 误嵌块；已纠正）；</li>
	 *   <li><b>实体分支</b>：低速（{@code getVelocity() < 1.0F}，{@code uh:410}）⇒ {@link #mite$r196BounceBack}
	 *       （{@code uh:461/465} → {@code :221-230}）后按**反弹后**速度推进；否则交回现代 {@code hitTargetsOrDeflectSelf}
	 *       （**伤害式 {@code uh:333-460} 仍现代 ⇒ 登记**）；</li>
	 *   <li><b>方块分支</b>：{@link #mite$r196HandleBlockCollision}（{@code uh:531-557} 逐轴 float + 单位向量回退）；</li>
	 *   <li><b>未命中</b>：按速度推进 {@code uh:486-488}。</li>
	 * </ol>
	 * <p>空气阻力/重力仍由现代 {@code tick:261-267} 承担（R196 {@code :522-525} 同式：0.99 缩放；方块命中置
	 * {@code inGround} ⇒ 现代跳过重力，仅差 R196 的 {@code y-=0.05}）。
	 *
	 * <p><b>登记（未做，最小续接点）</b>：① {@code bounceBack} 的 {@code uh:225-226}（{@code A/C} = yaw/prevYaw
	 * {@code += 180}）未做 —— 需 R196 旋转模型，端口用现代旋转；② {@code entity_immune_to_arrow}（{@code uh:408}：
	 * {@code ar() || isImmuneTo(damage)}）未建模 ⇒ 免疫实体走现代分发；③ ~~{@code last_entity_harmed}（{@code uh:325-327}，
	 * 「同一实体不二次命中」）未建模~~ ⇒ **已落（roll14b，见类注释阶段③-b；门位于 canonical :409 位置）**（伤害**数值**已由 {@code ArrowHitDamageMixin}/{@code ArrowBaseDamageMixin} 落 R196 公式）；
	 * ④ 命中前副作用（{@code uh:379-405}：命中前点燃 / 软泥 {@code steam_with_hiss} / 骷髅互射 {@code this.x()}）与伤害后附加
	 * （{@code uh:431-436} 击退·毒附魔、{@code uh:356-366} 最小伤害 {@code av*2+2}）未逐式对齐。
	 */
	@Inject(method = "stepMoveAndHit", at = @At("HEAD"), cancellable = true)
	private void mite$r196StepMoveAndHit(BlockHitResult blockHitResult, CallbackInfo ci) {
		ci.cancel();
		AbstractArrow self = (AbstractArrow) (Object) this;

		this.mite$r196FlightTicks++;               // uh:295（canonical 在**射线之前**自增；脱卡归零在 tick TAIL）

		if (!self.isAlive()) {
			return;   // 对应现代 while(isAlive()) 空转
		}

		Vec3 pos0 = self.position();
		Vec3 movement = self.getDeltaMovement();
		Vec3 advanced = pos0.add(movement);        // canonical uh:486-488（显式位移）

		// canonical uh:296-303（**服务端**）：箭自身 AABB（±0.001）或**半速度偏移后**的 AABB 处于火/熔岩环境
		// ⇒ {@code this.d(8)}（**秒**入口 ⇒ floor(8*20)+10 = 170 tick）。时序：`au++`（:295）之后、射线（:305）之前。
		// 必须走秒入口 igniteForSeconds：nn.d(int):612-627 只在秒入口 +10，防火减时由
		// EntityFireProtectionMixin 统一挂在 igniteForTicks 上；手写刻数会漏掉这两层。
		if (self.level() instanceof ServerLevel burningLevel) {
			AABB arrowBox = self.getBoundingBox().inflate(0.001);   // uh:297/300 `bb.e(0.001,0.001,0.001)`
			if (MiteWorldBurning.isBoundingBoxBurning(burningLevel, arrowBox, true)   // uh:298
					|| MiteWorldBurning.isBoundingBoxBurning(burningLevel,
							arrowBox.move(movement.x / 2.0, movement.y / 2.0, movement.z / 2.0), true)) {   // uh:300
				self.igniteForSeconds(8.0F);   // uh:299/301 `this.d(8)` = nn.d(int):612-613 (floor(seconds*20)+10)
			}
		}

		Collection<EntityHitResult> entitiesHit =
				this.findHitEntities(pos0, blockHitResult.getLocation());
		MiteRaycastCollision nearest = this.mite$r196NearestCollision(self, pos0, blockHitResult, entitiesHit);

		// canonical uh:318-323：最近整体为「不可攻击玩家」⇒ var4 = null ⇒ 整段（含方块段）跳过、箭继续飞。
		if (nearest != null && nearest.entityHit() instanceof Player target
				&& !this.mite$r196CanArrowHurtPlayer(self, target)) {
			nearest = null;
		}

		if (nearest == null) {                     // canonical uh:325-329（var4 == null）
			this.mite$r196LastEntityHarmed = null;  // canonical uh:325-327
			self.setPos(advanced);
			this.mite$r196ApplyEffectsAndPortal(self, pos0, advanced);
			return;
		}

		if (!nearest.isEntity()) {                 // canonical uh:329-331 → uh:531-557
			this.mite$r196LastEntityHarmed = null;  // canonical uh:325-327（非实体 ⇒ 重置）
			this.mite$r196HandleBlockCollision(self, blockHitResult, pos0);
			return;
		}

		Entity entityHit = nearest.entityHit();
		float velocity = (float) Math.sqrt(movement.x * movement.x + movement.y * movement.y + movement.z * movement.z);  // uh:210 getVelocity

		// uh:372-377 / nc:18-29: capture before the burning-arrow side effects at uh:379.
		net.minecraft.world.damagesource.DamageSource arrowSource = MiteDamageSources.arrow(self);

		// canonical uh:379-390（火焰箭 ↦ 凝胶族；`!(entity_hit instanceof tg)` 对凝胶族恒真）：速度<1 ⇒ 1.0 伤害 + 熄火；
		// 否则 steam FX（伤害 +1 由 ArrowHitDamageMixin 依同条件同序施加）。须在 bounce（:465）**之前**（canonical :382 < :407）。
		// ⚠ 时序：canonical :379-393 位于 `last_entity_harmed` 门（:409）**之前** ⇒ 该分支**不受门抑制**（已据此先置）。
		boolean handledEarlyFire = false;
		if (self.getRemainingFireTicks() > 0 && self.level() instanceof ServerLevel flameLevel) {
			if (entityHit instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
				if (velocity < 1.0F) {
					entityHit.hurtServer(flameLevel, self.damageSources().inFire(), 1.0F); // uh:383, nb:2
					MiteEntityFX.steamWithHiss(flameLevel, self); // nn:629-632, forced even when dry
					self.setRemainingFireTicks(-1); // nn:634,2795-2797
				} else {                               // uh:386-388
					MiteEntityFX.steamWithHiss(flameLevel, entityHit);
				}
			} else {
				handledEarlyFire = mite$r196HandleOrdinaryArrowFire(entityHit);
			}
		}

		// uh:394-401 is before velocity, immunity and damage gates. Removal does not end this tick.
		if (entityHit instanceof com.mite.content.MiteGelatinousCube cube && cube.isAcidic()
				&& com.mite.content.MiteItemDissolve.isHarmedBy(self.getPickupItemStackOrigin(), true)) {
			if (self.level() instanceof ServerLevel acidLevel) MiteEntityFX.steamWithHiss(acidLevel, self);
			self.discard();
		}

		// canonical uh:403-405：**命中骷髅（`tr`）且发射者亦为 `tr`** ⇒ `this.x()`（移除箭）。
		// ⚠ 时序：canonical 位于 `:407-409`（伤害源/免疫/门）**之前**；且 `tr` 对「骷髅射出的箭」**免疫**
		//（`tr.isImmuneTo:356-358`）⇒ 若把 `this.x()` 留在伤害分发之内（现代 `onHitEntity`），免疫短路时它**永不执行**
		// ⇒ 箭残留（回退）。故必须在免疫判定之前先移除（本窗 roll14b 从 `ArrowHitDamageMixin` 前移至此）。
		if (MiteEntityIdentity.isR196Tr(self.getOwner()) && MiteEntityIdentity.isR196Tr(entityHit)) {
			self.discard();   // uh:404 this.x()
		}

		// canonical uh:407-408：
		//   Damage damage = new Damage(var22, var24);
		//   boolean entity_immune_to_arrow = entity_hit.ar() || entity_hit.isImmuneTo(damage.getSource());
		// 端口等价物：`ar()`（`nn:2375-2377` = 字段 `h` / `setEntityInvulnerable`）→ 现代 `isInvulnerable()`；
		//   `M`（`nn:182` 由 `x()` 置位 = 已死/已移除；`nn:2409` 复位）→ 现代 `!isAlive() || isRemoved()`；
		//   实体族覆写 `of.isImmuneTo` → 端口既有 `MiteDamageImmunity.isImmune`（含 `tr` 对骷髅箭免疫）。
		// 伤害源 = canonical `nb.a(this, this.c)`（投射物/发射者）→ 现代 `damageSources().arrow(...)`。
		boolean entityImmuneToArrow = entityHit.isInvulnerable() || !entityHit.isAlive() || entityHit.isRemoved()
				|| (entityHit instanceof net.minecraft.world.entity.LivingEntity livingHit
						&& MiteDamageImmunity.isImmune(livingHit, arrowSource));

		// canonical uh:407-409：**同一实体不二次处理**（`entity_hit == last_entity_harmed` ⇒ 整段跳过：不伤害/不反弹，仅推进）。
		// 门覆盖 canonical :410 低速 `bounceBack`（:465）与 :411-463 伤害分发两者（两者本就在门内）。
		if (entityHit == this.mite$r196LastEntityHarmed) {
			self.setPos(advanced);
			this.mite$r196ApplyEffectsAndPortal(self, pos0, advanced);
			return;
		}

		// canonical uh:410：`!(this.getVelocity() < 1.0F) && !entity_immune_to_arrow` 才进伤害；
		// 否则（低速 **或** 免疫）⇒ `:465 bounceBack`（`uh:221-230`）。
		if (velocity < 1.0F || entityImmuneToArrow) {   // uh:410 → uh:465
			this.mite$r196BounceBack(self);        // uh:461/465 → uh:221-230
			Vec3 bounced = pos0.add(self.getDeltaMovement());   // uh:486-488（按反弹后速度推进）
			self.setPos(bounced);
			this.mite$r196ApplyEffectsAndPortal(self, pos0, bounced);
			return;
		}

		if (!self.noPhysics) {   // uh:394 discard does not skip the same impact's subsequent damage
			var previousImpactSource = this.mite$r196ImpactSource;
			Entity previousEarlyFireTarget = this.mite$r196EarlyFireTarget;
			this.mite$r196ImpactSource = arrowSource;
			this.mite$r196EarlyFireTarget = handledEarlyFire ? entityHit : null;
			try {
				this.hitTargetsOrDeflectSelf(java.util.List.of(new EntityHitResult(entityHit, nearest.positionHit())));
			} finally {
				this.mite$r196EarlyFireTarget = previousEarlyFireTarget;
				this.mite$r196ImpactSource = previousImpactSource;
			}
			self.needsSync = true;
		}

		self.setPos(advanced);
		this.mite$r196ApplyEffectsAndPortal(self, pos0, advanced);
	}

	/**
	 * canonical {@code Raycast.getNearestCollision():472-490}（工单 #40 阶段③-a 近邻仲裁）：
	 * 先取方块命中（{@code blockHitResult} 已由 {@link #mite$r196ArrowBlockClip} 换成 R196 piercing 射线）与
	 * R196 偏置前最近实体，再按 {@code distanceToEntity - calcEntityBiasMethod2 <= distanceToBlock} 取整体最近。
	 * <p>实体段**以方块命中点为限**（{@code raycast.setLimitToBlockCollisionPoint()}，{@code Raycast:87-90}）——
	 * 端口以 {@code findHitEntities(pos0, blockHitResult.getLocation())} 表达（其 {@code to} 即方块命中点）。
	 */
	@Unique
	private MiteRaycastCollision mite$r196NearestCollision(AbstractArrow self, Vec3 origin, BlockHitResult blockHitResult,
			Collection<EntityHitResult> entitiesHit) {
		MiteRaycastCollision blockCollision = null;

		if (blockHitResult.getType() != HitResult.Type.MISS) {
			blockCollision = MiteRaycastCollision.forBlock(blockHitResult.getBlockPos(), 0.0F, 0.0F, 0.0F, 0,
					blockHitResult.getDirection(), blockHitResult.getLocation());
		}

		MiteRaycastCollision entityCollision = null;

		if (!entitiesHit.isEmpty()) {
			EntityHitResult first = entitiesHit.iterator().next();
			entityCollision = MiteRaycastCollision.forEntity(first.getEntity(), null, first.getLocation());
		}

		if (blockCollision == null) {
			return entityCollision;
		}

		if (entityCollision == null) {
			return blockCollision;
		}

		return MiteRaycast.nearestCollision(self.level(), self, origin, blockHitResult.getLocation(), blockCollision,
				entityCollision);
	}

	/**
	 * canonical {@code uh.bounceBack():221-230}（工单 #40 阶段③-a 低速反弹）：
	 * <pre>
	 * x *= -0.1F;  y *= -0.1F;  z *= -0.1F;   // double *= (double)-0.1F
	 * A += 180.0F; C += 180.0F;               // yaw / prevYaw
	 * au = 0;
	 * x /= 4.0;    y /= -4.0;   z /= 4.0;
	 * </pre>
	 * <p><b>登记（适配）</b>：{@code au}（端口 = {@link #mite$r196FlightTicks}）已落；{@code A/C += 180}（`uh:225-226`）
	 * 见下方实现 —— 现代同型为 {@code Entity.turn}（`Entity.java:499-514`：`setYRot(yRot+d); yRotO += d;`）
	 * ⇒ 端口直接写两字段（R196 亦**不**归一化）。
	 */
	@Unique
	private void mite$r196BounceBack(AbstractArrow self) {
		Vec3 m = self.getDeltaMovement();
		double x = m.x * (double) -0.1F;           // uh:222（double *= float ⇒ 提升为 double）
		double y = m.y * (double) -0.1F;           // uh:223
		double z = m.z * (double) -0.1F;           // uh:224
		// canonical uh:225-226：yaw/prevYaw **同时** +180（现代同式 = `Entity.turn` 的 `setYRot(+d); yRotO += d`）
		self.setYRot(self.getYRot() + 180.0F);
		self.yRotO += 180.0F;
		this.mite$r196FlightTicks = 0;             // uh:227 au = 0
		self.setDeltaMovement(x / 4.0, y / -4.0, z / 4.0);   // uh:228-230
	}

	/**
	 * canonical {@code uh:531-557 handleCollisionWithBlock}：方块命中。
	 *
	 * <pre>
	 * x = (float)(position_hit.c - u); y = (float)(position_hit.d - v); z = (float)(position_hit.e - w)   // 逐轴先转 float
	 * var20 = ls.a(x*x + y*y + z*z)
	 * u -= x/var20*0.05F; v -= y/var20*0.05F; w -= z/var20*0.05F                                        // 单位向量回退 0.05
	 * random.bowhit 音高（ab.nextFloat() 一次）; i=true; b=7; a(false)=crit 关; aqz.s[g].a(world,d,e,f,this)
	 * </pre>
	 *
	 * <p>随后 {@code uh:486-488} 仍按改写后的速度推进 ⇒ 本 tick 末位置 = 命中点 − 0.05·normalize(命中点 − 位置)。
	 * 端口把「副作用/音效（消费 1 次实体随机）/inGround/shake/crit/pierce 清理」交现代 {@link #onHitBlock}
	 * （{@code lastState} 亦由其写入，避免 {@code shouldFall()} 误回收），再把**位置与速度覆盖回 R196 值**。
	 * <p><b>登记</b>：① {@code var20<=0}（零速退化）时 R196 得 NaN，端口以不改位置兜底；② R196 在此消费
	 * {@code ab.nextFloat()} 一次，现代 {@code onHitBlock} 亦消费 {@code this.random.nextFloat()} 一次，**次数相同**，
	 * 但相对方块副作用 {@code onProjectileHit} 的先后不同。
	 */
	@Unique
	private void mite$r196HandleBlockCollision(AbstractArrow self, BlockHitResult blockHitResult, Vec3 pos0) {
		this.mite$r196StuckPos = blockHitResult.getBlockPos().immutable();
		this.mite$r196StuckState = self.level().getBlockState(this.mite$r196StuckPos);
		Vec3 hit = blockHitResult.getLocation();
		float vx = (float) (hit.x - pos0.x);       // uh:537-539（逐轴先转 float）
		float vy = (float) (hit.y - pos0.y);
		float vz = (float) (hit.z - pos0.z);
		float len = Mth.sqrt(vx * vx + vy * vy + vz * vz);   // uh:540

		double bx = pos0.x;
		double by = pos0.y;
		double bz = pos0.z;
		if (len > 0.0F) {                          // uh:541-543（单位向量回退 0.05）
			bx -= (double) (vx / len * 0.05F);
			by -= (double) (vy / len * 0.05F);
			bz -= (double) (vz / len * 0.05F);
		}

		// 现代 onHitBlock：lastState / block.onProjectileHit / 附魔块效果 / 音效（1 次随机）/ inGround/shake/crit/pierce
		this.onHitBlock(blockHitResult);

		// 覆盖为 R196 状态：速度 = 命中点 − 位置；位置 = 回退 0.05 再 uh:486-488 推进（终点 = 命中点 − 0.05·单位向量）
		Vec3 finalPos = new Vec3(bx + (double) vx, by + (double) vy, bz + (double) vz);
		self.setDeltaMovement((double) vx, (double) vy, (double) vz);
		self.setPos(finalPos);
		this.mite$r196ApplyEffectsAndPortal(self, pos0, finalPos);
		self.needsSync = true;
	}

	/**
	 * 现代 {@code stepMoveAndHit:286-289} 的 {@code applyEffectsFromBlocks(prev,next)}。
	 *
	 * <p><b>传送门</b>：现代 {@code stepMoveAndHit:287-289} 另调 {@code handlePortal()}；端口**不**在此重复 ——
	 * 见 {@link #hitTargetsOrDeflectSelf} 的 P0 说明（`Entity.baseTick():548` 每 tick 已调，且 `AbstractArrow.tick` 末尾
	 * `super.tick()` 会走到；R196 的传送门处理同样在实体级 `nn.l_()`，箭自身并不做）。
	 */
	@Unique
	private void mite$r196ApplyEffectsAndPortal(AbstractArrow self, Vec3 from, Vec3 to) {
		self.applyEffectsFromBlocks(from, to);
	}
}
