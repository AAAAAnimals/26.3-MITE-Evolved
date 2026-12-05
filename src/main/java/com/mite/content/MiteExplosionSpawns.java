package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * R196 爆炸的**第二条通道**：被炸方块在「破坏那一刻」除了掉落（{@link MiteExplosionConversions}）之外，
 * 还可能有**副作用实体**。canonical 里这条通道和方法体同处 {@code aqz.dropBlockAsEntityItem}
 * （所以掉落与生成天然分开：本类只做生成，绝不往掉落链路里塞实体）。
 *
 * <p>canonical 依据（唯一两处会在 drop 时生成实体）：
 *
 * <pre>
 * api:14-17   刷怪笼：this.j(info.world, info.x, info.y, info.z,
 *                        15 + info.world.s.nextInt(15) + info.world.s.nextInt(15));
 *            return 0;                                  // 0 件物品
 * aqz:1396-1404  protected void j(world, x, y, z, amount) {
 *                  if (!world.I) { while (amount &gt; 0) { int split = oa.a(amount); amount -= split;
 *                     world.d(new oa(world, x + 0.5, y + 0.5, z + 0.5, split)); } } }
 * aqs:122-128  蠹虫块：if (info.wasSilverfish() || info.getResponsiblePlayer() != null)
 *                        spawnSilverfishEntity(info.world, info.x, info.y, info.z,
 *                                              info.getMetadata(), info.getResponsiblePlayer());
 *            return 0;
 * </pre>
 *
 * <p><b>随机消耗（本批要求点①）</b>：
 * <ul>
 *   <li>刷怪笼：**恰好 2 次** {@code nextInt(15)}，RNG = {@code level.getRandom()}
 *       （canonical {@code info.world.s}，即世界/维度随机源，与掉落转换同一个游标）。
 *       后续的拆分（{@code oa.a:235-251} 的 2477/1237/617/307/149/73/37/17/7/3/1 阈值表）
 *       与 26.3 {@code ExperienceOrb.award}（ExperienceOrb.java:326-351）用的是**同一张表**，
 *       纯确定性 ⇒ **不**再消耗随机。</li>
 *   <li>蠹虫块：爆炸时 **0 次**随机 —— 因为 {@code BlockBreakInfo.setExploded:128-132} 只写
 *       {@code reason}/{@code explosion}，**不写 {@code responsible_entity}**，所以
 *       {@code getResponsiblePlayer()} 恒为 {@code null}（BlockBreakInfo:281-283），
 *       {@code wasSilverfish()} 也恒为 false（:249-251）⇒ {@code aqs:123} 的两个条件都不成立
 *       ⇒ 爆炸**不会**生成蠹虫（掉落同样是 0 件：{@code aqs:127}）。这也解释了为什么这里只能
 *       注册「不生成」：canonical 的生成条件是「玩家破坏 / 蠹虫破坏」，爆炸不满足。</li>
 * </ul>
 *
 * <p>本类只被 {@code R196ExplosionConversionMixin} 在 {@code BlockBehaviour.onExplosionHit} 入口调用，
 * 与掉落通道互不干扰（掉落仍走 {@code Block.getDrops} 的转换链）。
 */
public final class MiteExplosionSpawns {
	private MiteExplosionSpawns() {
	}

	/**
	 * canonical 「破坏那一刻」的实体副作用入口。只在爆炸通道被调用，因此入参即
	 * {@code BlockBehaviour.onExplosionHit(BlockState, ServerLevel, BlockPos, Explosion, BiConsumer)} 的前三者。
	 */
	public static void onBlockDestroyedAt(ServerLevel level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		if (level == null || pos == null || state == null || state.isAir()) {
			return;
		}

		// canonical api:14-17：刷怪笼 ⇒ 0 件物品 + 15..43 点经验的掉落物实体（2 次 nextInt(15)）。
		if (state.is(Blocks.SPAWNER)) {
			int experience = 15 + level.getRandom().nextInt(15) + level.getRandom().nextInt(15);

			ExperienceOrb.award(level, Vec3.atCenterOf(pos), experience);
			return;
		}

		// canonical aqs:122-128：爆炸不满足「wasSilverfish() || getResponsiblePlayer() != null」
		// ⇒ 不生成蠹虫（0 次随机）。此处显式留出分支只为「已核对过、不是漏项」，不做任何生成。
		if (isSilverfishBlock(state)) {
			return;
		}
	}

	/** R196 蠹虫块 id 97 的五个子类型；端口用 {@code minecraft:infested_*} + 两个自造变体承载。 */
	private static boolean isSilverfishBlock(BlockState state) {
		if (state.getBlock() instanceof InfestedBlock) {
			return true;
		}

		return (MiteBlocks.INFESTED_NETHERRACK != null && state.is(MiteBlocks.INFESTED_NETHERRACK))
				|| (MiteBlocks.INFESTED_COPPERSPINE != null && state.is(MiteBlocks.INFESTED_COPPERSPINE));
	}
}
