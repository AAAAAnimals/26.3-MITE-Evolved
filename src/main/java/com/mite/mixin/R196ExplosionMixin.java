package com.mite.mixin;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteExplosionDropContext;
import com.mite.content.MiteExplosionSizes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.objectweb.asm.Opcodes;

/**
 * R196 爆炸等价（{@code abr}）：在 {@code ServerExplosion} 上复刻 R196 的**两趟**块破坏
 * （{@code abr.doPreExplosionA:33-86} 预趟 + {@code abr.a():88-206} 主趟）、**实体伤害式**
 * （{@code abr:147-192}）。
 *
 * <p>仅对 {@link MiteExplosionSizes} 中可定名的 R196 爆炸源生效（{@code mite$r196}），其余保持现代行为。
 *
 * <p><b>两趟（F-0335）</b>：
 * <ol>
 *   <li><b>预趟</b>（{@code abr:33-86}）：射线上限 {@code blockSize*(0.7+rand*0.6)*2.0F*1.25F}；
 *       阻力 = 方块硬度 {@code cG}，只有落在 {@code [0, 0.1]} 才继续（{@code var14 -= (res+0.3F)*0.3F}），
 *       否则该射线终止。命中且通过 {@code exploder.a(...)} 的方块**立刻掉落实体并置空**。
 *       本 mixin 在 {@code calculateExplodedPositions} 的 HEAD 处先跑完预趟（先于现代主趟的随机抽取）。</li>
 *   <li><b>主趟</b>（{@code abr:96-145}）：射线上限 {@code blockSize*(0.7+rand*0.6)}（**不再 ×2.5**）；
 *       阻力 = 硬度，负值 ⇒ 射线终止，凋灵之首对非豁免方块把阻力夹到 {@code 0.8F}；
 *       命中方块进入候选集，由现代 {@code interactWithBlocks} 结算（其掉落窗口已由
 *       {@code R196ExplosionDropContext} 表达 {@code BlockBreakInfo.setExploded}）。</li>
 * </ol>
 *
 * <p><b>实体</b>（{@code abr:147-192}）：{@code effective = entitySize*4.0F}；伤害
 * {@code effective*(1-dist)*exposure*4.0F*0.6666667F}，{@code < 0.5F} 不结算。
 *
 * <p><b>尚未覆盖（见 reviews/fix-20261026/FIX-LOG.tsv）</b>：主趟候选集的结算顺序
 * （canonical 按插入序掉落后置空，现代 {@code interactWithBlocks} 先 {@code Util.shuffle} 再逐块结算，
 * 会多消费世界随机）、预趟的落沙特例（{@code abr:73-76} {@code aqz.bD→aqz.A}）、
 * 凋灵之首豁免方块表（{@code aqz.E/bM/bN/mantleOrCore} 的端口映射）。
 */
@Mixin(ServerExplosion.class)
public abstract class R196ExplosionMixin implements com.mite.content.MiteR196ExplosionPush {
	@Shadow
	@Final
	private Entity source;

	@Shadow
	@Final
	@org.spongepowered.asm.mixin.Mutable
	private Vec3 center;

	@Shadow @Final @org.spongepowered.asm.mixin.Mutable
	private boolean fire;

	@Unique private final java.util.Random mite$fireRandom = new java.util.Random();
	@Unique private com.mite.content.MiteR196ExplosionOrder mite$destroyed;

	@Shadow
	@Final
	private float radius;

	@Shadow
	@Final
	private ServerLevel level;

	@Shadow
	@Final
	private ExplosionDamageCalculator damageCalculator;

	@Unique
	private boolean mite$r196;

	/** 主趟射线上限 = blockSize × 1.0（{@code abr:107}）。 */
	@Unique
	private float mite$blockRadius;

	/** 预趟射线上限 = blockSize × 2.0 × 1.25（{@code abr:45-47}）。 */
	@Unique
	private float mite$preBlockRadius;

	/** 现代 {@code doubleRadius = radius*2} 的替换值 = entitySize × 2，使 doubleRadius = entitySize × 4。 */
	@Unique
	private float mite$entityHalfRadius;
	private java.util.List<net.minecraft.world.entity.item.ItemEntity> mite$legacyItemSnapshot;

	@Inject(method = "<init>", require = 0, at = @At("TAIL"))
	private void mite$initProfile(CallbackInfo ci) {
		MiteExplosionSizes.Size size = MiteExplosionSizes.of(this.source, this.radius);
		if (size != null) {
			if (this.source instanceof net.minecraft.world.entity.monster.Creeper creeper) {
				this.center = new Vec3(creeper.getX(), creeper.getY() + creeper.getBbHeight() / 4.0F, creeper.getZ());
			}
			this.mite$r196 = true;
			this.mite$blockRadius = size.blocks();
			this.mite$preBlockRadius = size.blocks() * 2.0F * 1.25F;
			this.mite$entityHalfRadius = size.entity() * 2.0F;
			// canonical abr:20/94/135/148：预趟把被摧毁坐标按射线遍历顺序塞进 HashSet<aco>，
			// 主趟与火循环按该集合的桶序迭代（aco.java:27-29 的 hashCode 公式）。
			this.mite$destroyed = new com.mite.content.MiteR196ExplosionOrder();
		}
	}

	/**
	 * 预趟（{@code abr.doPreExplosionA:33-86}）：位于主趟之前、现代 {@code calculateExplodedPositions}
	 * 任何随机抽取之前执行，保证世界随机的消费次序为「预趟 1352 次 nextFloat → 主趟 1352 次 nextFloat」。
	 */
	@Inject(method = "calculateExplodedPositions", at = @At("HEAD"))
	private void mite$r196PrePass(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<java.util.List<BlockPos>> cir) {
		if (!this.mite$r196) {
			return;
		}

		ServerLevel world = this.level;
		double cx = this.center.x;
		double cy = this.center.y;
		double cz = this.center.z;

		for (int sx = 0; sx < 16; sx++) {
			for (int sy = 0; sy < 16; sy++) {
				for (int sz = 0; sz < 16; sz++) {
					if (sx != 0 && sx != 15 && sy != 0 && sy != 15 && sz != 0 && sz != 15) {
						continue;
					}

					double dx = sx / 15.0F * 2.0F - 1.0F;
					double dy = sy / 15.0F * 2.0F - 1.0F;
					double dz = sz / 15.0F * 2.0F - 1.0F;
					double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
					dx /= len;
					dy /= len;
					dz /= len;

					// canonical tc.java:67-70 的 TNT 强度 = 2.0F（`var1 = 4.0F;` 后被覆盖成 `var1 = 2.0F;`，再传
					// createExplosion(this, u, v, w, var1, var1, true)），由 MiteExplosionSizes.java:68-70 映射成
					// blocks/entity = 2.0F，并在 :115 写入 mite$blockRadius —— 所以 TNT 的 2.0F 在下面这一行首次参与
					// 射线步进；are.java:34-46 只负责引爆（中心 int+0.5F、引信 nextInt(fuse/4)+fuse/8、random.fuse 音），
					// 不含强度，勿与这里的 2.0F 混淆。
					float power = this.mite$blockRadius * (0.7F + world.getRandom().nextFloat() * 0.6F);
					power *= 2.0F;
					power *= 1.25F;
					double px = cx;
					double py = cy;
					double pz = cz;

					while (power > 0.0F) {
						BlockPos pos = BlockPos.containing(px, py, pz);
						if (!world.isInWorldBounds(pos)) {
							break;
						}

						BlockState state = world.getBlockState(pos);
						if (!state.isAir()) {
							// R196 aqz.getExplosionResistance:1406-1408 = 注册方块硬度；端口使用 R196 硬度表。
							float resistance = com.mite.content.MiteStartingBlockHardness.explosionResistance(state,
									state.getDestroySpeed(world, pos));
							if (!(resistance < 0.0F) && !(resistance > 0.1F)) {
								power -= (resistance + 0.3F) * 0.3F;
							} else {
								power = 0.0F;
							}
						}

						if (power > 0.0F
								&& this.damageCalculator.shouldBlockExplode(this.asExplosion(), world, pos, state, power)) {
							// abr:69-72（doPreExplosionA）：dropBlockAsEntityItem + world.i 置空，掉落顺序 = 射线遍历顺序。
							this.mite$dropAndClear(world, pos, state);
							// abr:135：var2.add(new aco(...))，插入顺序同射线遍历序，供主趟/火循环按 aco 桶序迭代。
							this.mite$destroyed.add(pos);
						} else if (power >= 0.0F && cy > pos.getY() && world.getBlockState(pos).is(Blocks.MYCELIUM)) {
							// abr:73-76: aqz.bD is mycelium, aqz.A is dirt (not sand).
							world.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
							com.mite.content.MiteUnderminable.undermine(world, pos);
						}

						px += dx * 0.3F;
						py += dy * 0.3F;
						pz += dz * 0.3F;
						power -= 0.22500001F;
					}
				}
			}
		}
		// abr:89-92 sets the source-specific flag after the entire pre-pass.
		if (this.source instanceof com.mite.content.MiteInfernalCreeper
				|| this.source instanceof com.mite.content.MiteNetherspawn) this.fire = true;
	}

	/** 预趟落块：{@code dropBlockAsEntityItem(new BlockBreakInfo(...).setExploded(this))} + 置空。 */
	@Unique
	private void mite$dropAndClear(ServerLevel world, BlockPos pos, BlockState state) {
		var blockEntity = world.getBlockEntity(pos);
		var previous = MiteExplosionDropContext.setMotion(new MiteExplosionDropContext.Motion(
				this.center.x, this.center.y, this.center.z, this.mite$blockRadius));
		MiteExplosionDropContext.enter();
		MiteExplosionDropContext.enterPendingSpawnWindow();
		try {
			// abr:67-72 drops first, then abw.i:1182-1183 clears with flags3.
			if (!state.isAir()) Block.dropResources(state, world, pos, blockEntity, this.source, ItemStack.EMPTY);
			world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		} finally {
			MiteExplosionDropContext.exitPendingSpawnWindow();
			MiteExplosionDropContext.exit();
			MiteExplosionDropContext.setMotion(previous);
		}
	}

	/**
	 * A-402, R196 abr.java:147-155: the item snapshot is taken before the living-entity loop.
	 * Loot spawned by a death inside that loop is therefore absent from the snapshot and must
	 * not be destroyed by the same explosion. The host runs hurtEntities before
	 * interactWithBlocks, so take the snapshot at hurtEntities HEAD instead.
	 */
	@Inject(method = "hurtEntities", at = @At("HEAD"))
	private void mite$legacyItemsBeforeLivingDamage(CallbackInfo callback) {
		if (!this.mite$r196) {
			return;
		}
		this.mite$legacyItemSnapshot = this.level.getEntitiesOfClass( // OPT-37: already a fresh list
				net.minecraft.world.entity.item.ItemEntity.class, this.mite$legacyItemBox());
	}

	private net.minecraft.world.phys.AABB mite$legacyItemBox() {
		// A-400: abr.java:147-155 uses livingSize*4 and floor(center - eff - 1).
		float itemEffective = this.mite$entityHalfRadius * 2.0F;
		return new net.minecraft.world.phys.AABB(
				Mth.floor(this.center.x - (double) itemEffective - 1.0),
				Mth.floor(this.center.y - (double) itemEffective - 1.0),
				Mth.floor(this.center.z - (double) itemEffective - 1.0),
				Mth.floor(this.center.x + (itemEffective + 1.0F)),
				Mth.floor(this.center.y + (itemEffective + 1.0F)),
				Mth.floor(this.center.z + (itemEffective + 1.0F)));
	}

	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "interactWithBlocks")
	private void mite$dropMotionScope(java.util.List<BlockPos> blocks,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (this.mite$r196) {
			// canonical abr:147-148：主趟 this.h = 预趟 var2 的 HashSet 迭代序（此处已由专用集合承担，
			// 宿主 blocks 是 HashSet<BlockPos> 的桶序，不能直接当 canonical 顺序用）。
			// 预趟已在 calculateExplodedPositions:HEAD 之前把方块置空 ⇒ 宿主主趟集合通常为空，
			// 与 canonical「主趟读到空气即跳过（abr:221/246）」等价。
		}
		var previous = MiteExplosionDropContext.setMotion(this.mite$r196
				? new MiteExplosionDropContext.Motion(this.center.x, this.center.y, this.center.z, this.mite$blockRadius) : null);
		try {
			if (!this.mite$r196) {
				original.call(blocks);
				return;
			}

			// canonical abr.java:147-192（a() 的实体循环）里掉落物走**自己的**分支 ss.handleExplosion:655-750：
			// 速度用 3 次实体自身 Random（nn.java:54/104 的 `ab`，不是世界随机），随后是免疫 → 空栈 →
			// 方块物品掉落 → 耐久折减 → 床/门 → 燧石/绿宝石/钻石碎片，最后统一销毁。现代 hurtEntities 把
			// ItemEntity 当普通实体处理（ItemEntity.ignoreExplosion 默认 true 因而整个跳过），故这里按
			// canonical 的盒（abr:149-154：effective = explosion_size_vs_blocks * 4.0F，负向边界窄 3 格、
			// 正向边界宽 3 格，六轴 floor）单独跑一遍。盒内每个掉落物在本链固定消费 3 次 nextFloat（实体随机）。
			// A-402: reuse the snapshot taken at hurtEntities HEAD, matching abr.java:147-155
			// (one copy before the living loop). Do not requery after deaths spawn loot.
			java.util.List<net.minecraft.world.entity.item.ItemEntity> itemSnapshot = this.mite$legacyItemSnapshot;
			this.mite$legacyItemSnapshot = null;
			if (itemSnapshot == null) {
				itemSnapshot = this.level.getEntitiesOfClass(
						net.minecraft.world.entity.item.ItemEntity.class, this.mite$legacyItemBox());
			}
			for (net.minecraft.world.entity.item.ItemEntity item : itemSnapshot) {
				com.mite.content.MiteItemExplosion.apply(item, this.level, this.source,
						this.center.x, this.center.y, this.center.z, this.mite$blockRadius);
			}

			// canonical abr.java:213-215：a(boolean) 的**开头**先用世界 RNG 两次 nextFloat 算出爆炸音高
			// （(1.0F + (nextFloat() - nextFloat()) * 0.2F) * 0.7F，音量固定 4.0F），再进粒子/逐块结算。
			// 现代把这个抽取搬到了客户端（ClientPacketListener.handleExplosion:1350），故这里在服务端补回
			// 两次世界 RNG 消费，并通过 R196ExplosionPitchPayload 把结果下发给 64 格内玩家（与
			// ServerLevel.java:1243 爆炸包收件人同一集合）。调用点 = interactWithBlocks 入口，早于
			// ServerLevel.explode 构造爆炸包 ⇒ 同一连接上本包必先到。
			com.mite.content.R196ExplosionPitchPayload.send(this.level, this.center,
					com.mite.content.R196ExplosionPitchPayload.r196Pitch(this.level.getRandom()));

			// canonical abr.java:216-258（a(boolean) 的破坏循环）：迭代 this.h，逐块读**当前**方块
			// （abr:221 var7 = world.a(...)），非空气才 aboutToBreak → dropBlockAsEntityItem → 置空 flags3。
			// 本端口的掉落与置空已在预趟完成（abr:69-72 doPreExplosionA，掉落顺序 = 射线遍历序，
			// 与 canonical 的 HashSet 桶序**不同但都立即发生**，见 F-0341 回执的 knownDifferences），
			// 因此主趟读到的方块已是空气 ⇒ 该循环在 canonical 与端口两侧都**不产生任何世界变更**
			// （canonical 亦如此：预趟清过的坐标 main loop 命中 var7==0 直接跳过）。这里保留循环只为
			// 兼容「预趟因 shouldBlockExplode 门未清、主趟门放行」的边角情况，不做 shuffle、不调 original。
			for (BlockPos pos : blocks) {
				this.level.getBlockState(pos).onExplosionHit(this.level, pos, this.asExplosion(),
						(stack, position) -> Block.popResource(this.level, position, stack));
			}
		} finally {
			MiteExplosionDropContext.setMotion(previous);
		}
	}

	@Inject(method = "createFire", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalFireDrawOrder(java.util.List<BlockPos> blocks, CallbackInfo ci) {
		if (!this.mite$r196) return;
		// 顺序：canonical abr:261 迭代 this.h（= HashSet<aco> 桶序，aco.java:27-29）；
		// 宿主的 HashSet<BlockPos> 桶序与之不同，故用 MiteR196ExplosionOrder 还原（见该类 javadoc）。
		java.util.List<BlockPos> targets = this.mite$destroyed != null && !this.mite$destroyed.isEmpty()
				? this.mite$destroyed.ordered() : blocks;
		for (BlockPos pos : targets) {
			BlockPos below = pos.below();
			// abr.java:267：var7==0（当前格空气） && aqz.t[var24]（下方格 opaque-standard-form，aqz.java:460）
			// 都通过后**才**抽私有 Random（abr.java:12 this.j）的 nextInt(3)——失败位置零随机消费。
			// t[] 是**方块级常量**（aqz.java:460 在方块注册时一次写入）：leaves / piston 恒 false
			// （aqz.java:432-438），其余 = isAlwaysStandardFormCube && !neverHidesAdjacentFaces（aqz.java:440）。
			// canonical 的 per-state 版本 isOpaqueStandardFormCube(metadata) 本身未实现（aqz.java:1013-1017 直接报错），
			// 故此处必须用 isAlwaysOpaqueStandardFormCube（方块级复算 + 按 Block 缓存），不能用 per-state 近似。
			if (this.level.getBlockState(pos).isAir()
					&& com.mite.content.MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(this.level.getBlockState(below))
					&& this.mite$fireRandom.nextInt(3) == 0) {
				this.level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
			}
		}
		ci.cancel();
	}

	@Inject(method = "isSmall", at = @At("HEAD"), cancellable = true)
	private void mite$blockSizeParticleThreshold(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (this.mite$r196) cir.setReturnValue(this.mite$blockRadius < 2.0F
				|| this.asExplosion().getBlockInteraction() == Explosion.BlockInteraction.KEEP);
	}

	@Unique
	private Explosion asExplosion() {
		return (Explosion) (Object) this;
	}

	/** 主趟射线上限：{@code this.radius} → R196 {@code blockSize×1.0}（{@code abr:107}）。 */
	@ModifyExpressionValue(method = "calculateExplodedPositions", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/level/ServerExplosion;radius:F", opcode = Opcodes.GETFIELD))
	private float mite$blockPower(float original) {
		return this.mite$r196 ? this.mite$blockRadius : original;
	}

	/**
	 * 主趟阻力（{@code abr:116-132}）：阻力 = 硬度；负值 ⇒ 射线终止；凋灵之首对非豁免方块夹到 0.8F。
	 * 与预趟不同，主趟**没有** 0.1F 上限门。
	 */
	@Redirect(method = "calculateExplodedPositions", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/ExplosionDamageCalculator;getBlockExplosionResistance(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Ljava/util/Optional;"))
	private Optional<Float> mite$r196Resistance(ExplosionDamageCalculator calculator, Explosion explosion,
			BlockGetter level, BlockPos pos, BlockState block, FluidState fluid) {
		Optional<Float> original = calculator.getBlockExplosionResistance(explosion, level, pos, block, fluid);
		if (!this.mite$r196 || original.isEmpty()) {
			return original;
		}

		float resistance = com.mite.content.MiteStartingBlockHardness.explosionResistance(block,
				block.getDestroySpeed(level, pos));
		if (!(resistance >= 0.0F)) {
			return Optional.of(Float.MAX_VALUE); // var14 = 0 → 射线终止
		}

		if (resistance > 0.8F && this.source instanceof WitherSkull skull && skull.isDangerous()
				&& !block.is(Blocks.BEDROCK) && !block.is(Blocks.END_PORTAL) && !block.is(Blocks.END_PORTAL_FRAME)
				&& !block.is(com.mite.content.MiteBlocks.MANTLE) && !block.is(com.mite.content.MiteBlocks.CORE)) {
			// abr:120-125：凋灵之首推开除 aqz.E/bM/bN/mantleOrCore 之外的高阻方块。
			resistance = 0.8F;
		}
		return Optional.of(resistance);
	}

	/**
	 * A-401, R196 abr.java:158-177: an item entity only reaches the generic hurt when
	 * ss.handleExplosion returns false. A resistant block item returns true first
	 * (ss.java:655-688), so the host must not kill it before the dedicated item pass.
	 */
	@WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$legacySkipItemHurt(Entity entity, ServerLevel level, DamageSource source, float damage,
			Operation<Boolean> original) {
		if (this.mite$r196 && entity instanceof net.minecraft.world.entity.item.ItemEntity) {
			return false;
		}
		// abr:173-176 omits the entire damage entry below half a point. A zero-damage
		// host call still sets cooldown/hurt state, so returning a zero amount is insufficient.
		if (this.mite$r196 && damage < 0.5F) return false;
		// A-403, R196 uj.java:241-260: any non-destroying damage whose responsible entity is a
		// living entity rewrites a fireball onto that attacker's look before the radial push.
		if (this.mite$r196 && entity instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile fireball
				&& entity instanceof com.mite.content.MiteR196Projectile projectile
				&& source.getEntity() instanceof LivingEntity attacker) {
			net.minecraft.world.phys.Vec3 look = attacker.getViewVector(1.0F);
			fireball.setDeltaMovement(look);
			projectile.mite$setR196Acceleration(look.scale(0.1));
			fireball.setOwner(attacker);
		}
		return original.call(entity, level, source, damage);
	}

	/**
	 * A-404, R196 abr.java:158-183 and uj.java:243-254: an anonymous explosion never clears an
	 * existing owner. The host setOwner(damageSource.getEntity()) writes null unconditionally.
	 */
	@WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/Projectile;setOwner(Lnet/minecraft/world/entity/Entity;)V"))
	private void mite$legacyKeepRedirectedOwner(net.minecraft.world.entity.projectile.Projectile projectile,
			Entity owner, Operation<Void> original) {
		if (this.mite$r196) {
			return;
		}
		original.call(projectile, owner);
	}

	/** 实体包围盒/距离除数：{@code doubleRadius = radius*2} → {@code entitySize*4}。 */
	@ModifyExpressionValue(method = "hurtEntities", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/level/ServerExplosion;radius:F", opcode = Opcodes.GETFIELD, ordinal = 1))
	private float mite$entityRadius(float original) {
		return this.mite$r196 ? this.mite$entityHalfRadius : original;
	}

	/** R196 实体伤害式（{@code abr:166-177}）：{@code eff*(1-dist)*exposure*4*2/3}，{@code <0.5} 不结算。 */
	@Redirect(method = "hurtEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/ExplosionDamageCalculator;getEntityDamageAmount(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/entity/Entity;F)F"))
	private float mite$r196EntityDamage(ExplosionDamageCalculator calculator, Explosion explosion, Entity entity,
			float exposure) {
		if (!this.mite$r196) {
			return calculator.getEntityDamageAmount(explosion, entity, exposure);
		}

		double effective = (double) this.mite$entityHalfRadius * 2.0; // entitySize * 4
		double dist = Math.sqrt(entity.distanceToSqr(this.center)) / effective;
		double factor = (1.0 - dist) * (double) exposure;
		float damage = (this.mite$entityHalfRadius * 2.0F) * (float) factor * 4.0F;
		damage *= 0.6666667F;
		return damage >= 0.5F ? damage : 0.0F;
	}

	/**
	 * 爆炸击退：R196 没有原版的 {@code EXPLOSION_KNOCKBACK_RESISTANCE} 属性（canonical
	 * {@code abr.java:179-184} 只用一个折减后的标量 {@code var36}），故 R196 分支把属性值归零。
	 */
	@ModifyExpressionValue(method = "hurtEntities",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double mite$r196NoExplosionKnockbackResistance(double original) {
		return this.mite$r196 ? 0.0 : original;
	}

	/**
	 * 玩家击退表：canonical {@code abr.java:186-188} 是**无条件**
	 * {@code if (var32x instanceof uf) this.l.put((uf)var32x, ...)} —— 1.6.4 里创造模式玩家照样被爆炸击退。
	 * 宿主 {@code ServerExplosion.java:203-205} 的条件是
	 * {@code !player.isSpectator() && (!player.isCreative() || !player.getAbilities().flying)}，
	 * 多排除了「创造模式飞行」的玩家。R196 没有 spectator 概念，去掉 spectator 排除不构成保真问题；
	 * 但创造飞行被排除属于真实偏差，故 R196 分支把 {@code isCreative()} 的读值改为 false，
	 * 使整条条件退化为 {@code !isSpectator()}（短路后也不会再读 {@code getAbilities()}）。
	 */
	@ModifyExpressionValue(method = "hurtEntities",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isCreative()Z"))
	private boolean mite$r196CreativePlayersStillGetKnockback(boolean original) {
		return this.mite$r196 ? false : original;
	}

	/**
	 * 爆炸击退倍率：canonical {@code abr.java:180-184} 直接 {@code var32x.x += var15 * var36}，
	 * 没有 per-entity 倍率；R196 分支固定为 1.0（击退抗性由 {@code getKnockbackMultiplier} 承担）。
	 */
	@Redirect(method = "hurtEntities",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/level/ExplosionDamageCalculator;getKnockbackMultiplier(Lnet/minecraft/world/entity/Entity;)F"))
	private float mite$r196KnockbackMultiplier(ExplosionDamageCalculator calculator, Entity entity) {
		return this.mite$r196 ? 1.0F : calculator.getKnockbackMultiplier(entity);
	}

	/**
	 * 爆炸击退量：canonical {@code abr.java:179-188}。
	 *
	 * <pre>
	 * double var36 = abg.a(var32x, var35);              // abg.java:155-162 = 爆炸防护附魔折减
	 * if (!(var32x instanceof ss)) {                    // ss = 掉落物：其 motion 由 applyExplosionMotion(ss:756-775) 负责
	 *    var32x.x += var15 * var36;                     // var15/17/19 = 归一化方向
	 *    var32x.y += var17 * var36;
	 *    var32x.z += var19 * var36;
	 * }
	 * if (var32x instanceof uf) this.l.put(...);        // uf = 玩家：击退表（原版 pushFromExplosion 同路径）
	 * </pre>
	 *
	 * <p>{@code abg.java:155-162}：
	 * {@code int lvl = 爆炸防护等级; if (lvl > 0) 击退量 -= floor(击退量 * (lvl * 0.15F));}
	 *
	 * <p>宿主 {@code ServerExplosion.hurtEntities:195-200} 已算出
	 * {@code (1-dist)*exposure} 的原始击推量（本 mixin 已把属性与倍率归 1，故其长度即 canonical
	 * {@code var35}），这里只需按爆炸防护等级折减。掉落物在 canonical 里根本到不了这一步
	 * （{@code ss.handleExplosion} 所有分支都返回 true，{@code ss.java:657/708/712/726/749}），故跳过。
	 */
	/**
	 * R196 击退（{@code abr:179-184} 标量 + {@code abg.java:155-162} 爆炸防护折减）。
	 *
	 * <p>历史：本方法曾是 {@code @Redirect(pushFromExplosion)}，与 {@code ServerExplosionKnockbackMixin}
	 * 的同点 {@code @Redirect} 冲突（同一注入点两个裸 Redirect = 应用期失败）。2026-10-27 改为：
	 * {@code pushFromExplosion} 的唯一申明者 = {@code ServerExplosionKnockbackMixin} 的
	 * {@code @WrapOperation}，非 R196 分支走其 abg 缩减；本方法仅在 {@code mite$r196} 时被其
	 * {@code instanceof} 委托调用（公共实例方法，两个 mixin 同合入 {@code ServerExplosion}）。</p>
	 */
	public void mite$r196ExplosionPush(Entity entity, Vec3 knockback) {
		if (entity instanceof net.minecraft.world.entity.item.ItemEntity) {
			return; // ss = 掉落物：motion 由 applyExplosionMotion(ss:756-775) 单独给出
		}

		double magnitude = knockback.length();

		if (magnitude <= 0.0) {
			return;
		}

		double factor = magnitude;
		int protectionLevel = 0;

		if (entity instanceof LivingEntity living) {
			for (net.minecraft.world.entity.EquipmentSlot slot : mite$armorSlots()) {
				protectionLevel += com.mite.content.MiteEnchantments.itemLevel(living.getItemBySlot(slot),
						"mite:explosion_protection");
			}
		}

		if (protectionLevel > 0) {
			factor -= Mth.floor(factor * (protectionLevel * 0.15F));
		}

		entity.pushFromExplosion(knockback.normalize().scale(factor));
	}

	/** {@code wh.getArmorInventoryContents}/{@code aaw.a(aau.g.z, entity)} 统计的四件护甲。 */
	@Unique
	private static net.minecraft.world.entity.EquipmentSlot[] mite$armorSlots() {
		return new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS,
				net.minecraft.world.entity.EquipmentSlot.FEET
		};
	}
}
