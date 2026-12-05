package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 末影龙清方块（{@code sk.a(asx):365-398}）：体积内**非空气**方块，若既不是
 * **黑曜石 {@code aqz.au}**、**末地石 {@code aqz.bO}**、**基岩 {@code aqz.E}**，且 {@code mobGriefing}
 * 开启 → 破坏；否则（含三种免疫方块）置 {@code hitWall=true}。
 *
 * <p>现代 {@code EnderDragon.checkWalls:413-445} 用 {@code BlockTags.DRAGON_IMMUNE} + 额外排除
 * {@code DRAGON_TRANSPARENT}，且**不免疫末地石**（会破坏）。此处在 HEAD 覆写为 R196 语义。
 *
 * <p><b>免疫集合已逐项核实</b>：canonical {@code sk.java:380} 三个方块 id 分别是 {@code aqz.au} = obsidian
 * （{@code aqz.java:89}）、{@code aqz.bO} = end_stone（{@code aqz.java:160}）、{@code aqz.E} = bedrock（{@code aqz.java:34}）；
 * 末地石确在免疫集合内，故本文件 {@code Blocks.END_STONE} 的免疫是 canonical 行为，不是近似。破坏发生在
 * {@code sk:381}（{@code world.i} 无掉落），粒子在 {@code sk:390-395}。
 *
 * <p><b>登记（差异）</b>：破坏后的随机粒子以现代 {@code levelEvent(2008, 随机点, 0)} 表达（R196 为
 * {@code largeexplode} 粒子）；{@code world.i(x,y,z)} 与 {@code level.removeBlock(pos,false)} 的掉落语义按现代。
 */
@Mixin(EnderDragon.class)
public abstract class R196EnderDragonMixin {
	@org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
	private net.minecraft.world.entity.boss.enderdragon.EnderDragonPart body;
	/** sk:315-336: wing push never deals damage; head contact deals exactly 15. */
	@Inject(method = "knockBack", at = @At("HEAD"), cancellable = true)
	private void mite$r196WingPush(ServerLevel level, java.util.List<net.minecraft.world.entity.Entity> entities,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		EnderDragon self = (EnderDragon) (Object) this;
		double xm = (body.getBoundingBox().minX + body.getBoundingBox().maxX) / 2.0;
		double zm = (body.getBoundingBox().minZ + body.getBoundingBox().maxZ) / 2.0;
		this.mite$knockBackCalls++;
		for (var entity : entities) {
			if (entity instanceof net.minecraft.world.entity.LivingEntity) {
				double xd = entity.getX() - xm;
				double zd = entity.getZ() - zm;
				double dd = xd * xd + zd * zd;
				entity.push(xd / dd * 4.0, 0.2F, zd / dd * 4.0);
			}
		}
		ci.cancel();
	}

	@Inject(method = "hurt(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V", at = @At("HEAD"), cancellable = true)
	private void mite$r196HeadContact(ServerLevel level, java.util.List<net.minecraft.world.entity.Entity> entities,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		EnderDragon self = (EnderDragon) (Object) this;
		this.mite$hurtListCalls++;
		for (var entity : entities) if (entity instanceof net.minecraft.world.entity.LivingEntity)
			entity.hurtServer(level, self.damageSources().mobAttack(self), 15.0F);
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;hurt(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V", ordinal = 1))
	private void mite$noNeckContact(EnderDragon self, ServerLevel level, java.util.List<net.minecraft.world.entity.Entity> entities) {
		// sk has only head contact; the modern second neck call has no canonical counterpart.
	}

	@Inject(method = "checkWalls", at = @At("HEAD"), cancellable = true)
	private void mite$r196CheckWalls(ServerLevel level, AABB bb, CallbackInfoReturnable<Boolean> cir) {
		int x0 = Mth.floor(bb.minX);
		int y0 = Mth.floor(bb.minY);
		int z0 = Mth.floor(bb.minZ);
		int x1 = Mth.floor(bb.maxX);
		int y1 = Mth.floor(bb.maxY);
		int z1 = Mth.floor(bb.maxZ);
		boolean hitWall = false;
		boolean destroyedBlock = false;
		boolean mobGriefing = level.getGameRules().get(GameRules.MOB_GRIEFING);

		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockState state = level.getBlockState(pos);

					if (state.isAir()) {
						continue;
					}

					boolean immune = state.is(Blocks.OBSIDIAN) || state.is(Blocks.END_STONE) || state.is(Blocks.BEDROCK);

					if (!immune && mobGriefing) {
						destroyedBlock = level.removeBlock(pos, false) || destroyedBlock;
					} else {
						hitWall = true;
					}
				}
			}
		}

		if (destroyedBlock) {
			EnderDragon self = (EnderDragon) (Object) this;
			BlockPos randomPos = new BlockPos(
					x0 + self.getRandom().nextInt(x1 - x0 + 1),
					y0 + self.getRandom().nextInt(y1 - y0 + 1),
					z0 + self.getRandom().nextInt(z1 - z0 + 1));
			level.levelEvent(2008, randomPos, 0);
		}

		cir.setReturnValue(hitWall);
	}
	/** sk:284-313 的 bJ：进入 tick 时的水晶链接（`nearestCrystal` 是宿主同义字段，见 EnderDragon.java:81）。 */
	@org.spongepowered.asm.mixin.Unique
	private EndCrystal mite$crystalAtTickStart;

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$captureLinkedCrystal(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		this.mite$crystalAtTickStart = ((EnderDragon) (Object) this).nearestCrystal;
	}

	/**
	 * sk:284-291：链接水晶被移除的那一 tick，服务端立刻以 10.0F 打头部部件
	 * （canonical {@code attackEntityFromPart(this.bq, new Damage(nb.a((abr)null), 10.0F))}）。
	 *
	 * <p>宿主 {@code EnderDragon.checkCrystals:353-359} 只把 {@code nearestCrystal} 置 null、不造成伤害，
	 * 故这里在 checkCrystals 之后补这一击；canonical 的伤害发生在回血/重链<b>之前</b>，
	 * 由于该分支与回血互斥、且 {@code hurtServer} 不消耗龙自身 RNG，等价性不受调用点后移影响。
	 */
	@Inject(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;checkCrystals()V", shift = At.Shift.AFTER))
	private void mite$crystalRemovalDamage(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		EnderDragon self = (EnderDragon) (Object) this;
		EndCrystal linked = this.mite$crystalAtTickStart;
		if (linked != null && linked.isRemoved() && self.level() instanceof ServerLevel level) {
			self.head.hurtServer(level, self.damageSources().generic(), 10.0F);
		}
	}
	@org.spongepowered.asm.mixin.Shadow
	private net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager phaseManager;

	@org.spongepowered.asm.mixin.Unique private double mite$targetX;
	@org.spongepowered.asm.mixin.Unique private double mite$targetY = 100.0;
	@org.spongepowered.asm.mixin.Unique private double mite$targetZ;
	@org.spongepowered.asm.mixin.Unique private net.minecraft.world.entity.Entity mite$flightTarget;
	@org.spongepowered.asm.mixin.Shadow private float yRotA;
	@org.spongepowered.asm.mixin.Shadow private boolean inWall;

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "aiStep", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/entity/boss/enderdragon/phases/DragonPhaseInstance;doServerTick(Lnet/minecraft/server/level/ServerLevel;)V"))
	private void mite$useLegacyFlight(net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance phase,
			ServerLevel level, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (phase.getPhase() == net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING) {
			original.call(phase, level);
			return;
		}
		mite$fly((EnderDragon)(Object)this, level);
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/phases/DragonPhaseInstance;getFlyTargetLocation()Lnet/minecraft/world/phys/Vec3;"))
	private net.minecraft.world.phys.Vec3 mite$skipHostFlight(net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance phase,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.world.phys.Vec3> original) {
		return phase.getPhase() == net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING ? original.call(phase) : null;
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/phases/DragonPhaseInstance;doClientTick()V"))
	private void mite$skipHostPhaseEffects(net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance phase,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (phase.getPhase() == net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING) original.call(phase);
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$fly(EnderDragon dragon, ServerLevel level) {
		// sk:132-155: steering deltas are sampled before changing the target for the next tick.
		double dx = this.mite$targetX - dragon.getX();
		double dy = this.mite$targetY - dragon.getY();
		double dz = this.mite$targetZ - dragon.getZ();
		double distanceSq = dx * dx + dy * dy + dz * dz;
		if (this.mite$flightTarget != null) {
			this.mite$targetX = this.mite$flightTarget.getX();
			this.mite$targetZ = this.mite$flightTarget.getZ();
			double range = Math.hypot(this.mite$targetX - dragon.getX(), this.mite$targetZ - dragon.getZ());
			this.mite$targetY = this.mite$flightTarget.getBoundingBox().minY + Math.min(10.0, 0.4F + range / 80.0 - 1.0);
		} else {
			this.mite$targetX += dragon.getRandom().nextGaussian() * 2.0;
			this.mite$targetZ += dragon.getRandom().nextGaussian() * 2.0;
		}
		if (distanceSq < 100.0 || distanceSq > 22500.0 || dragon.horizontalCollision || dragon.verticalCollision) {
			mite$pickFlightTarget(dragon, level);
		}

		double horizontal = (float)Math.sqrt(dx * dx + dz * dz);
		double climb = dy == 0.0 ? 0.0 : Mth.clamp(dy / horizontal, -0.6F, 0.6F);
		dragon.setDeltaMovement(dragon.getDeltaMovement().add(0.0, climb * 0.1F, 0.0));
		float yaw = Mth.wrapDegrees(dragon.getYRot());
		double turn = Mth.clamp(Mth.wrapDegrees(180.0 - Math.atan2(dx, dz) * 180.0 / Math.PI - yaw), -50.0, 50.0);
		float radians = yaw * (float)Math.PI / 180.0F;
		var aim = new net.minecraft.world.phys.Vec3(this.mite$targetX - dragon.getX(),
				this.mite$targetY - dragon.getY(), this.mite$targetZ - dragon.getZ()).normalize();
		var motion = dragon.getDeltaMovement();
		var direction = new net.minecraft.world.phys.Vec3(Mth.sin(radians), motion.y, -Mth.cos(radians)).normalize();
		float alignment = Math.max((float)(direction.dot(aim) + 0.5) / 1.5F, 0.0F);
		double horizontalSquare = motion.x * motion.x + motion.z * motion.z;
		float floatSpeed = (float)Math.sqrt(horizontalSquare) + 1.0F;
		double speed = Math.min(Math.sqrt(horizontalSquare) + 1.0, 40.0);
		this.yRotA *= 0.8F;
		this.yRotA = (float)(this.yRotA + turn * (0.7F / speed / floatSpeed));
		dragon.setYRot(yaw + this.yRotA * 0.1F);
		float span = (float)(2.0 / (speed + 1.0));
		dragon.moveRelative(0.06F * (alignment * span + (1.0F - span)), new net.minecraft.world.phys.Vec3(0.0, 0.0, -1.0));
		motion = dragon.getDeltaMovement();
		dragon.move(net.minecraft.world.entity.MoverType.SELF, this.inWall ? motion.scale(0.8F) : motion);
		motion = dragon.getDeltaMovement();
		float slide = 0.8F + 0.15F * ((float)(motion.normalize().dot(direction) + 1.0) / 2.0F);
		dragon.setDeltaMovement(motion.multiply(slide, 0.91F, slide));
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$pickFlightTarget(EnderDragon dragon, ServerLevel level) {
		var random = dragon.getRandom();
		if (random.nextInt(2) == 0 && !level.players().isEmpty()) {
			this.mite$flightTarget = level.players().get(random.nextInt(level.players().size()));
			return;
		}
		do {
			this.mite$targetY = 70.0F + random.nextFloat() * 50.0F;
			this.mite$targetX = random.nextFloat() * 120.0F - 60.0F;
			this.mite$targetZ = random.nextFloat() * 120.0F - 60.0F;
		} while (dragon.distanceToSqr(this.mite$targetX, this.mite$targetY, this.mite$targetZ) <= 100.0);
		this.mite$flightTarget = null;
	}

	@org.spongepowered.asm.mixin.Shadow
	private float sittingDamageReceived;

	/**
	 * 宿主 {@code EnderDragon.reallyHurt:481} 的 {@code protected void reallyHurt(ServerLevel, DamageSource, float)}。
	 * 按 Mixin 约定，{@code @Shadow} 方法必须是 abstract 或「只抛 Error 的空体」，否则 javac 会报
	 * 「缺少方法主体」——这里用后一种写法，运行期调用会被重定向到目标类字节码。
	 */
	@org.spongepowered.asm.mixin.Shadow
	protected void reallyHurt(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float damage) {
		throw new IllegalStateException("shadow");
	}

	/**
	 * sk:398-414 的 attackEntityFromPart：先按部位换算伤害（非本体部件且 &gt; 1.0F 时
	 * {@code scaleAmount(0.25F, 1.0F)}，即 {@code max(amount * 0.25F, 1.0F)}；本体部件不缩放），
	 * 再按 sk:406-412 重置飞行目标，然后走『责任者是玩家 或 爆炸』的真扣血分支。
	 */
	@Inject(method = "hurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196PartDamage(ServerLevel level, net.minecraft.world.entity.boss.enderdragon.EnderDragonPart part,
			net.minecraft.world.damagesource.DamageSource source, float damage,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		EnderDragon self = (EnderDragon) (Object) this;
		if (this.phaseManager.getCurrentPhase().getPhase() == net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING) {
			cir.setReturnValue(false);
			return;
		}
		if (part != self.head && damage > 1.0F) {
			damage = Math.max(damage * 0.25F, 1.0F);
		}
		// sk:406-412 draws all three offsets even when the source cannot damage the dragon.
		float yaw = self.getYRot() * (float)Math.PI / 180.0F;
		var random = self.getRandom();
		this.mite$targetX = self.getX() + Mth.sin(yaw) * 5.0F + (random.nextFloat() - 0.5F) * 2.0F;
		this.mite$targetY = self.getY() + random.nextFloat() * 3.0F + 1.0;
		this.mite$targetZ = self.getZ() - Mth.cos(yaw) * 5.0F + (random.nextFloat() - 0.5F) * 2.0F;
		this.mite$flightTarget = null;
		if (damage < 0.01F) {
			cir.setReturnValue(false);
			return;
		}
		if (source.getEntity() instanceof net.minecraft.world.entity.player.Player
				|| source.is(net.minecraft.tags.DamageTypeTags.ALWAYS_HURTS_ENDER_DRAGONS)) {
			float healthBefore = self.getHealth();
			this.reallyHurt(level, source, damage);
			if (this.phaseManager.getCurrentPhase().isSitting()) {
				this.sittingDamageReceived = this.sittingDamageReceived + healthBefore - self.getHealth();
				if (this.sittingDamageReceived > 0.25F * self.getMaxHealth()) {
					this.sittingDamageReceived = 0.0F;
					this.phaseManager.setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.TAKEOFF);
				}
			}
		}
		cir.setReturnValue(true);
	}

	// ---- F-0883 相位调用频率计数（仅在服务端计数；判据 knockBackCalls == hurtListCalls == ticks）----
	@org.spongepowered.asm.mixin.Unique
	private int mite$knockBackCalls;
	@org.spongepowered.asm.mixin.Unique
	private int mite$hurtListCalls;
	@org.spongepowered.asm.mixin.Unique
	private int mite$ticks;

	/** 每 200 tick 打一行；判据见 reviews/offline-fix-20261026/W04/runtime-checks.md 的 F-0883 节。 */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$logPhaseCalls(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (!(((EnderDragon) (Object) this).level() instanceof ServerLevel)) {
			return;
		}
		if (++this.mite$ticks % 200 == 0) {
			org.slf4j.LoggerFactory.getLogger("MITE-DragonPhaseCalls").info(
					"[F-0883] ticks={} knockBack={} hurtList={}",
					this.mite$ticks, this.mite$knockBackCalls, this.mite$hurtListCalls);
		}
	}

	// F-0258 ④ 的龙死亡经验改由 W01DragonDeathXpMixin 承担（同点双 Redirect 会冲突）：
	// canonical sk:436-444/453-460 的 10×100+200、MOB_DROPS 门与 oa.a 分片（oa.java:235-251）
	// 都在 W01DragonDeathXpMixin.mite$dropXp 落地，且 orb 值经 W01ExperienceOrbValueAccess
	// 写入以避开现代构造器的实体 RNG 抽取 —— 本文件的 mite$r196DeathXp/mite$r196XpOrbSplit
	// 已删除，勿在此处再挂 tickDeath 的 ExperienceOrb.award Redirect。
}