package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * MITE R196/R178.5：蜘蛛投掷的网（canonical {@code EntityWeb.java}，继承 {@code uq}）。
 *
 * <p><b>飞行为 R196 射线</b>（工单 #40）：{@code R196ThrowableFlightMixin} 把命中判定换成
 * {@code uq.l_():152-176}，命中结果经 {@link #mite$onImpact} 交给本类的 canonical
 * {@code EntityWeb.onImpact(RaycastCollision)}：
 * <ul>
 *   <li><b>实体命中</b>（{@code EntityWeb:53-58}）：仅服务端、且命中者为生物时，先按
 *       {@code onImpact(LivingEntity, burning)} 试放网；放成则投掷物消失，否则继续飞行；</li>
 *   <li><b>方块命中</b>（{@code EntityWeb:59-79}）：邻块为火 / 命中或邻块为岩浆 → 焚毁消失；命中为水
 *       （或邻块为水）→ 溅水消失；否则在命中方块（不可替换则取邻块，再不行 y+1）放网后消失。</li>
 * </ul>
 *
 * <p>着火的网（恶魔蜘蛛或着火的蜘蛛投出，{@code this.af()} 即实体着火状态）会让命中生物着火 5 秒，
 * 并在放网处点火、让网内生物着火 5 秒（{@code EntityWeb:14-16/139-140}，{@code d(int)} 为秒数）。
 */
public class MiteThrownWeb extends ThrowableItemProjectile implements MiteR196Projectile {
	public MiteThrownWeb(EntityType<? extends MiteThrownWeb> type, Level level) {
		super(type, level);
	}

	public MiteThrownWeb(Level level, LivingEntity owner) {
		super(MiteEntities.THROWN_WEB, owner, level, new ItemStack(MiteMisc.THROWN_WEB));
	}

	@Override
	protected Item getDefaultItem() {
		return MiteMisc.THROWN_WEB;
	}

	/** canonical {@code uq.l_():156 EntityWeb → setForThrownWeb(this)}。 */
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS;
	}

	/** canonical {@code EntityWeb.onImpact(RaycastCollision):53-81}。 */
	@Override
	public boolean mite$onImpact(MiteRaycastCollision rc) {
		if (!(this.level() instanceof ServerLevel level)) {
			// R196 EntityWeb.onImpact 客户端分支（统筹验收 #5）：方块/水/岩浆分支仍 `this.x()`（仅不放置方块）；
			// 实体分支 `isEntityLivingBase() && onServer() && …` ⇒ 客户端不 `x()`。
			if (!rc.isEntity()) {
				this.discard();
			}

			return true;
		}

		if (rc.isEntity()) {
			if (rc.entityHit() instanceof LivingEntity living
					&& mite$onImpact(level, living, this.isOnFire())) {
				this.discard();
			}

			return true;
		}

		BlockPos hit = rc.blockHit();

		if (hit == null) {
			this.discard();
			return true;
		}

		BlockPos neighbor = rc.neighbor();
		BlockState hitState = level.getBlockState(hit);
		BlockState neighborState = neighbor == null ? null : level.getBlockState(neighbor);
		boolean neighborFire = neighborState != null && neighborState.is(Blocks.FIRE);
		boolean hitLava = mite$isLava(hitState);
		boolean neighborLava = neighborState != null && mite$isLava(neighborState);

		if (neighborFire || hitLava || neighborLava) {
			// canonical EntityWeb:76-79：邻块着火/命中或邻块为岩浆 → burned_up_in_lava
			// （R196 `spawnSmokeParticles(10)` + `random.fizz` 0.4/2.0+rand*0.4；端口以现代 SMOKE/FIRE_EXTINGUISH 近似，登记）。
			mite$burnedUpInLavaFX(level);
			this.discard();
			return true;
		}

		if (!hitState.getFluidState().isEmpty() || (neighborState != null && mite$isWater(neighborState))) {
			// canonical EntityWeb:70-75：命中为液体或邻块为水 → 满水则 splash
			// （R196 `spawnSplashParticles()`（bubble+splash，数量 1+O*20）+ `liquid.splash`；端口以现代 SPLASH/BUBBLE/GENERIC_SPLASH 近似，登记）。
			if (mite$isFullWater(hitState)) {
				mite$splashFX(level);
			}

			this.discard();
			return true;
		}

		// canonical EntityWeb:62-68：命中方块可替换则就地放网，否则退到邻块，再不行 y+1。
		int x = hit.getX();
		int y = hit.getY();
		int z = hit.getZ();

		if (!mite$canReplaceBlockAt(level, x, y, z) && neighbor != null) {
			x = neighbor.getX();
			y = neighbor.getY();
			z = neighbor.getZ();
		}

		if (!mite$setBlockToWebIfEmpty(level, x, y, z, this.isOnFire())) {
			mite$setBlockToWebIfEmpty(level, x, y + 1, z, this.isOnFire());
		}

		this.discard();
		return true;
	}

	/** canonical {@code EntityWeb.onImpact(of elb_hit, boolean burning):14-51}。 */
	private static boolean mite$onImpact(ServerLevel level, LivingEntity hit, boolean burning) {
		if (burning) {
			hit.igniteForSeconds(5.0F);
		}

		int x = net.minecraft.util.Mth.floor(hit.getX());
		int y = net.minecraft.util.Mth.floor(hit.getY());
		int z = net.minecraft.util.Mth.floor(hit.getZ());
		// canonical nn:3100-3119：服务端玩家逐轴使用最近收到的网络位移，其它情况用实体动量。
		int predictedX = net.minecraft.util.Mth.floor(MiteR196Prediction.predictedX(hit, 4.0F));
		int predictedZ = net.minecraft.util.Mth.floor(MiteR196Prediction.predictedZ(hit, 4.0F));

		if ((predictedX != x || predictedZ != z) && mite$setBlockToWebIfEmpty(level, predictedX, y, predictedZ, burning)) {
			return true;
		}

		if (mite$setBlockToWebIfEmpty(level, x, y, z, burning)) {
			return true;
		}

		AABB box = hit.getBoundingBox();

		for (int by = net.minecraft.util.Mth.floor(box.minY); by <= net.minecraft.util.Mth.floor(box.maxY); by++) {
			for (int bx = net.minecraft.util.Mth.floor(box.minX); bx <= net.minecraft.util.Mth.floor(box.maxX); bx++) {
				for (int bz = net.minecraft.util.Mth.floor(box.minZ); bz <= net.minecraft.util.Mth.floor(box.maxZ); bz++) {
					if (mite$setBlockToWebIfEmpty(level, bx, by, bz, burning)) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/** canonical {@code EntityWeb.canReplaceBlockAt:83-91}：空气或雪层（{@code aqz.aX} meta 0）。 */
	private static boolean mite$canReplaceBlockAt(Level level, int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		return state.isAir() || (state.is(Blocks.SNOW)
				&& state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1);
	}

	/** canonical {@code EntityWeb.setBlockToWebIfEmpty:93-146}。 */
	private static boolean mite$setBlockToWebIfEmpty(Level level, int x, int y, int z, boolean burning) {
		BlockPos pos = new BlockPos(x, y, z);

		if (!mite$canReplaceBlockAt(level, x, y, z) || !level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState())) {
			return false;
		}

		if (burning) {
			Direction[] directions = new Direction[6];
			int index = 0;

			if (level.getBlockState(pos.above()).isAir()) {
				directions[index++] = Direction.UP;
			}

			if (level.getBlockState(pos.below()).isAir()) {
				directions[index++] = Direction.DOWN;
			}

			if (level.getBlockState(pos.south()).isAir()) {
				directions[index++] = Direction.SOUTH;
			}

			if (level.getBlockState(pos.north()).isAir()) {
				directions[index++] = Direction.NORTH;
			}

			if (level.getBlockState(pos.east()).isAir()) {
				directions[index++] = Direction.EAST;
			}

			if (level.getBlockState(pos.west()).isAir()) {
				directions[index++] = Direction.WEST;
			}

			if (index > 0) {
				Direction direction = directions[level.getRandom().nextInt(index)];
				BlockPos firePos = pos.relative(direction);
				level.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());

				for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class,
						new AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0))) {
					entity.igniteForSeconds(5.0F);
				}
			}
		}

		return true;
	}

	/** canonical {@code akc.i}（岩浆材质）。端口无材质层 ⇒ 以方块近似（登记）。 */
	private static boolean mite$isLava(BlockState state) {
		return state.is(Blocks.LAVA);
	}

	/** canonical {@code akc.h}（水材质）。端口无材质层 ⇒ 以方块近似（登记）。 */
	private static boolean mite$isWater(BlockState state) {
		return state.is(Blocks.WATER);
	}

	/** canonical {@code RaycastCollision.isBlockHitFullWaterBlock(true)}：满（源）水方块。 */
	private static boolean mite$isFullWater(BlockState state) {
		return state.is(Blocks.WATER) && state.getFluidState().isSource();
	}

	/**
	 * canonical {@code bcw.handleEntityFX:1787-1789} {@code burned_up_in_lava}：
	 * {@code spawnSmokeParticles(10)} + fizz {@code 0.4, 2.0+f*0.4}。
	 *
	 * <p>第45批：改走 {@link MiteR196EntityFxPayload}（客户端按 {@code nn.spawnParticles:654-688} 逐颗抽实体 RNG、
	 * 音高抽连接 RNG），不再用服务端近似粒子 + 固定音高。
	 */
	private void mite$burnedUpInLavaFX(ServerLevel level) {
		MiteR196EntityFxPayload.send(level, this, MiteR196EntityFxClientFX.BURNED_UP_IN_LAVA);
	}

	/**
	 * canonical {@code zh:28-48} 的 creative+ctrl 支（{@code player.inCreativeMode() && ctrl_is_down && this.cv == aqz.ab.cF}）：
	 * 服务端侧先按 {@code zh:37} 播 {@code random.bow}（音高 {@code 0.4F / (yc.f.nextFloat() * 0.4F + 0.8F)}，
	 * 用共享物品随机流 {@code MiteR196ItemRandom}（= {@code yc:11 protected static Random f}）），
	 * 再按 {@code zh:38} {@code world.d(new EntityWeb(world, player))} 生成并加入世界。
	 *
	 * <p>交付边界：本方法只做「声音 + 实体」；<b>物品交互门</b>（谁在什么条件下调用它）属
	 * {@code BlockItem.use} 的 mixin，见 {@code reviews/offline-fix-20261026/W10/results-031.json} 的 PROPOSALS。
	 */
	public static MiteThrownWeb r196PlayerCreativeThrow(ServerLevel level, Player player) {
		// zh:37 world.a(player, "random.bow", 0.5F, 0.4F / (yc.f.nextFloat() * 0.4F + 0.8F))
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT,
				SoundSource.PLAYERS, 0.5F, 0.4F / (MiteR196ItemRandom.RANDOM.nextFloat() * 0.4F + 0.8F));
		MiteThrownWeb web = new MiteThrownWeb(level, player);
		web.mite$r196ThrowFrom(web, player);
		// zh:38 `world.d(new EntityWeb(world, player))`：`js.d(nn)` 是「加入世界」，
		// 与构造（`uq:29-61` 定位/初速，已由上面两行复刻）分离。缺这一行实体只被构造、
		// 永不入世界 ⇒ 创造+Ctrl 投网 100% 无效果（2026-10-28 实机 NT-WEB-THROW-001）。
		level.addFreshEntity(web);

		return web;
	}

	/**
	 * canonical {@code uq:29-61}（{@code EntityWeb(world, thrower)} 构造器）的定位与初速：
	 * {@code b(u, v+f(), w, A, B)} → 沿朝向后退 0.16 → {@code v -= 0.1F} → {@code N = 0} →
	 * {@code c(x, y, z, c(), wander)}（{@code c() = 0.8F}，{@code uq:71-77}；{@code wander} 见 {@code uq:43-59}）。
	 */
	private static void mite$r196ThrowFrom(MiteThrownWeb web, LivingEntity thrower) {
		float yaw = thrower.getYRot() * (float) (Math.PI / 180.0);
		// uq:33 v = thrower.v + thrower.f()：uf.f() = 潜行 -0.1185F / 否则 0.12F（uf:1038-1040）；非玩家取视高
		double eyeOffset = thrower instanceof Player player ? (player.isShiftKeyDown() ? -0.1185F : 0.12F)
				: (double) thrower.getEyeHeight();
		double x = thrower.getX() - (double) net.minecraft.util.Mth.sin(yaw) * 0.16F; // uq:34
		double y = thrower.getY() + eyeOffset - 0.1; // uq:33 + uq:35
		double z = thrower.getZ() - (double) net.minecraft.util.Mth.cos(yaw) * 0.16F; // uq:36
		web.setPos(x, y, z); // uq:37 b(u, v, w)
		web.setYRot(thrower.getYRot());
		web.setXRot(thrower.getXRot());
		web.resetFallDistance(); // uq:38 N = 0
		// uq:60 c(this.x, this.y, this.z, this.c() = 0.8F（EntityWeb）, wander)
		MiteProjectileFlight.r196Launch(web, thrower.getViewVector(1.0F), 0.8F,
				MiteProjectileFlight.r196ThrowerWander(thrower));
	}
	/** canonical {@code bcw.handleEntityFX:1817-1831} {@code splash}（近似：BUBBLE+SPLASH + `liquid.splash`）。 */
	private void mite$splashFX(ServerLevel level) {
		level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.5, this.getZ(), 4, 0.125, 0.125, 0.125,
				0.0);
		level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.5, this.getZ(), 4, 0.125, 0.125, 0.125,
				0.0);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL,
				0.5F, 1.0F + (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.4F);
	}
}
