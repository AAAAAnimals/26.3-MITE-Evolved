package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * canonical {@code apy.java:48-118} —— 南瓜灯（{@code apy}，R196 里点亮 {@code aqz.bk} 与未点亮
 * {@code aqz.bf} 同属该方块类）放置时造雪/铁傀儡。
 *
 * <p>R196 的判定与顺序（逐行）：
 * <ul>
 *   <li><b>雪</b>{@code :50-73}：下方两层 == {@code aqz.aZ}（id80 snow block）；<b>仅服务端</b>{@code :51}
 *       清 3 格（{@code f(x,y,z,0,0,2)} = 置空气 flag 2）→ {@code new sb(world)} 雪傀儡
 *       {@code b(x+0.5, y-1.95, z+0.5, 0, 0)} → {@code d(entity)} 加入世界 → {@code d(x,y,z,0)} 逐格通知；
 *       随后<b>双端无条件</b>{@code :63-73} 120 次 {@code spawnParticle(snowshovel, x+nextDouble(),
 *       y-2+nextDouble()*2.5, z+nextDouble())}。</li>
 *   <li><b>铁</b>{@code :74-117}：下方两层 == {@code aqz.an}（id42 iron_block），且 x±1 或 z±1 两格也是铁
 *       （手臂）；<b>无服务端判定</b>（客户端也执行，R196 原样）：清 3 格 + 手臂 2 格 → {@code new sd(world)} 铁傀儡
 *       {@code i(true)}（playerCreated）→ {@code b(x+0.5, y-1.95, z+0.5, 0, 0)} → {@code d(entity)} →
 *       120 次 {@code spawnParticle(snowballpoof, x+nextDouble(), y-2+nextDouble()*3.9, z+nextDouble())}
 *       → 最后才逐格 {@code d(...)} 通知。</li>
 * </ul>
 *
 * <p><b>RNG 红线</b>：每造一只傀儡 = <b>120 × 3 = 360 次世界 RNG 抽取</b>（{@code abw.java:33}
 * {@code public Random s}，即世界自身的随机源；不是方块 tick 的 {@code Random}）。固定序列为
 * {@code nextDouble(x), nextDouble(y), nextDouble(z)} 逐次重复，顺序见上。<b>两个分支互斥</b>
 * （雪命中即不再判铁），因此单次事件恰好 360 次。现代 {@code CarvedPumpkinBlock.trySpawnGolem}
 * 为 0 次 ⇒ 本类负责补齐这 360 次。
 *
 * <p><b>登记（适配，非近似）</b>：
 * <ol>
 *   <li>{@code d(x,y,z,0)} 在 1.6.4 是"让 6 个邻块做渲染更新"（{@code abw.d→f→g→IWorldAccess.a}）；
 *       现代区块网格由 {@code Level.setBlock} 自动标脏，无对应 API ⇒ {@link #notify(Level, BlockPos)}
 *       为<b>有意空实现</b>（仅保留 canonical 调用点与顺序，见该方法注释）。</li>
 *   <li>{@code spawnParticle} 在 R196 双端都调用（服务端只为推进 RNG，不渲染）；现代等价 =
 *       <b>双端各抽 3 次</b>、仅在 {@code isClientSide} 时 {@code addParticle}。</li>
 *   <li>粒子映射：{@code snowshovel}（{@code bfl:2400-2401} = {@code bem}）→ {@code ParticleTypes.SNOWFLAKE}；
 *       {@code snowballpoof}（{@code bfl:2390-2391} = {@code bdo(yc.aF)} 破坏雪球）→
 *       {@code ParticleTypes.ITEM_SNOWBALL}。</li>
 *   <li>现代 {@code CarvedPumpkinBlock} 另有 <b>铜傀儡</b> pattern（R196 无）⇒ 由 mixin 一律取消原版
 *       pattern 生成，只走本类的 R196 两条规则。</li>
 * </ol>
 */
public final class MitePumpkinGolem {
	/** canonical {@code apy.java:63 / :94}：{@code var10/var8 < 120}。 */
	static final int PARTICLE_COUNT = 120;

	private MitePumpkinGolem() {
	}

	/**
	 * canonical {@code apy.java:48-118}。返回 true 表示 R196 的某个分支成立（调用方据此取消原版 pattern 生成）。
	 */
	public static boolean trySpawn(Level level, BlockPos pos) {
		BlockPos below = pos.below();
		BlockPos below2 = below.below();

		// apy.java:50 —— aZ = aqm(80) snow block
		if (level.getBlockState(below).is(Blocks.SNOW_BLOCK) && level.getBlockState(below2).is(Blocks.SNOW_BLOCK)) {
			snowGolem(level, pos);
			return true;
		}

		// apy.java:74 —— an = aph(42) iron_block
		if (!level.getBlockState(below).is(Blocks.IRON_BLOCK)
				|| !level.getBlockState(below2).is(Blocks.IRON_BLOCK)) {
			return false;
		}

		// apy.java:75-76 —— 手臂在 x±1 或 z±1（两个方向都必须两格）
		boolean armX = level.getBlockState(below.west()).is(Blocks.IRON_BLOCK)
				&& level.getBlockState(below.east()).is(Blocks.IRON_BLOCK);
		boolean armZ = level.getBlockState(below.north()).is(Blocks.IRON_BLOCK)
				&& level.getBlockState(below.south()).is(Blocks.IRON_BLOCK);

		if (!armX && !armZ) {
			return false;
		}

		ironGolem(level, pos, armX);
		return true;
	}

	/** apy.java:50-73 雪傀儡分支。 */
	private static void snowGolem(Level level, BlockPos pos) {
		if (!level.isClientSide()) {
			// apy.java:52-54 —— 三格置空气（flag 2 = 仅通知客户端）
			clear(level, pos);
			clear(level, pos.below());
			clear(level, pos.below(2));

			// apy.java:55-57 —— new sb(world) + b(x+0.5, y-1.95, z+0.5, 0, 0) + world.d(entity)
			SnowGolem golem = new SnowGolem(EntityTypes.SNOW_GOLEM, level);
			golem.snapTo(pos.getX() + 0.5D, pos.getY() - 1.95D, pos.getZ() + 0.5D, 0.0F, 0.0F);
			level.addFreshEntity(golem);

			// apy.java:58-60
			notify(level, pos);
			notify(level, pos.below());
			notify(level, pos.below(2));
		}

		// apy.java:63-73 —— 120 次，每次 3 次世界 RNG（x, y, z 固定顺序）；双端都抽
		RandomSource random = level.getRandom();
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			double x = pos.getX() + random.nextDouble();
			double y = pos.getY() - 2 + random.nextDouble() * 2.5D;
			double z = pos.getZ() + random.nextDouble();
			emit(level, ParticleTypes.SNOWFLAKE, x, y, z);
		}
	}

	/** apy.java:74-117 铁傀儡分支（R196 原样：无 isClientSide 判定）。 */
	private static void ironGolem(Level level, BlockPos pos, boolean armX) {
		BlockPos below = pos.below();

		// apy.java:78-87 —— 三格 + 手臂两格
		clear(level, pos);
		clear(level, below);
		clear(level, pos.below(2));
		if (armX) {
			clear(level, below.west());
			clear(level, below.east());
		} else {
			clear(level, below.north());
			clear(level, below.south());
		}

		// apy.java:89-92 —— new sd(world) + i(true) + b(...) + world.d(entity)
		IronGolem golem = new IronGolem(EntityTypes.IRON_GOLEM, level);
		golem.setPlayerCreated(true);
		golem.snapTo(pos.getX() + 0.5D, pos.getY() - 1.95D, pos.getZ() + 0.5D, 0.0F, 0.0F);
		level.addFreshEntity(golem);

		// apy.java:94-104 —— 120 次 × 3 次世界 RNG；注意 y 展开是 *3.9
		RandomSource random = level.getRandom();
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			double x = pos.getX() + random.nextDouble();
			double y = pos.getY() - 2 + random.nextDouble() * 3.9D;
			double z = pos.getZ() + random.nextDouble();
			emit(level, ParticleTypes.ITEM_SNOWBALL, x, y, z);
		}

		// apy.java:106-115 —— 通知在粒子之后（与雪分支的次序不同，按原样保留）
		notify(level, pos);
		notify(level, below);
		notify(level, pos.below(2));
		if (armX) {
			notify(level, below.west());
			notify(level, below.east());
		} else {
			notify(level, below.north());
			notify(level, below.south());
		}
	}

	/** apy.java:52-54 `world.f(x,y,z,0,0,2)`：置空气，flag 2 = 仅同步客户端、不触发邻块更新。 */
	private static void clear(Level level, BlockPos pos) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
	}

	/**
	 * apy.java:58-60 / :106-115 `world.d(x,y,z,0)`：1.6.4 中让 6 个邻块做**渲染更新**
	 * （{@code abw.d→f→g→IWorldAccess.a}），不改变方块、不触发物理。
	 *
	 * <p>现代没有对应 API（区块网格由 {@code setBlock} 自动标脏），故为<b>有意空实现</b>；
	 * 保留调用点是为了让 canonical 的调用位置/顺序在端口里仍可逐行对照。**不是遗漏**。
	 */
	private static void notify(Level level, BlockPos pos) {
		// 见 javadoc：现代无渲染更新 API。
	}

	/** apy.java:64-72 / :95-103 `world.spawnParticle(...)`：RNG 已在调用点抽取，这里只负责客户端显示。 */
	private static void emit(Level level, net.minecraft.core.particles.ParticleOptions particle,
			double x, double y, double z) {
		if (level.isClientSide()) {
			level.addParticle(particle, x, y, z, 0.0D, 0.0D, 0.0D);
		}
	}
}
