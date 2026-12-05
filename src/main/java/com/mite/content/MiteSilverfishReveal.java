package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.LivingEntity;

/**
 * R196 玩家探索时的蠹虫宿主揭露链（A-97）。
 *
 * <p>canonical {@code jv.java:648-716}（{@code EntityPlayer.onUpdate}）：
 * <pre>
 * if (this.ac % 1000 == 0) {                       // 玩家 tick 计数，无偏移
 *    for (dx=-5..5) for (dz=-5..5) for (dy=-5..5) {
 *       若宿主四水平邻之一 isAirOrPassableBlock(...,false)
 *       &amp;&amp; 从 ±X/±Y/±Z 六个中心点任一 canEntityBeSeenFrom(...,25)
 *       &amp;&amp; block instanceof aqs
 *       &amp;&amp; (!isOverworld || 五邻 ach.a(Block) 光照 &lt;= 7)  ⇒ 收集
 *    }
 *    for (pos : 收集) if (!doesQueuedBlockOperationExist(...,spawn_silverfish)) {
 *       fake_id = nn.obtainNextEntityID();
 *       watchAnimal(fake_id, x, y, z, 4);            // = 方块破坏进度动画（实体 id 载体）
 *       world.e(2001, x, y, z, block_id + (meta &lt;&lt; 12));
 *       addScheduledBlockOperation(spawn_silverfish, x, y, z, world_time + 20, false, this);
 *    }
 * }
 * </pre>
 *
 * <p>端口映射：
 * <ul>
 *   <li>{@code watchAnimal} = {@code abw.java:5850-5855} 逐 tracker 转发 {@code b(id,x,y,z,progress)}，
 *       语义即 26.3 的 {@link Level#destroyBlockProgress(int, BlockPos, int)}（{@code ClientboundBlockDestructionPacket}）；
 *       进度 4 显示裂纹，{@code -2} 清除（canonical {@code BlockOperation.java:39}）。</li>
 *   <li>{@code world.e(2001, …, block_id + (meta &lt;&lt; 12))} 在 26.3 的载荷是**方块状态 id**
 *       （{@code LevelEventHandler.java:293-301}），故按当前状态发送，语义同为「该方块的破坏音 + 破坏粒子」。</li>
 *   <li>{@code nn.obtainNextEntityID()} 在 26.3 是 {@code Entity} 内部 AtomicInteger，未公开；此处用专用递减计数
 *       保证伪造 id 永不与真实实体冲突（R196 消耗全局计数同样是为了独占一个 id）。</li>
 * </ul>
 */
public final class MiteSilverfishReveal {
	/** canonical {@code jv.java:661-662}。 */
	private static final int RANGE = 5;

	/** 伪造实体 id：负数递减，避免与真实实体 id（正数）碰撞。 */
	private static final AtomicInteger FAKE_ID = new AtomicInteger(-1_000_000);

	private MiteSilverfishReveal() {
	}

	/** canonical {@code jv.java:656-716}：扫描 + 排程。 */
	public static void scan(ServerLevel level, Player player) {
		BlockPos origin = player.blockPosition();
		int x = origin.getX();
		int y = origin.getY();
		int z = origin.getZ();
		int rangedSquared = RANGE * RANGE;
		List<BlockPos> found = null;

		for (int dx = -RANGE; dx <= RANGE; dx++) {
			for (int dz = -RANGE; dz <= RANGE; dz++) {
				for (int dy = -RANGE; dy <= RANGE; dy++) {
					int blockX = x + dx;
					int blockY = y + dy;
					int blockZ = z + dz;

					if (!MiteAiWorld.isAirOrPassableBlock(level, blockX - 1, blockY, blockZ, false)
							&& !MiteAiWorld.isAirOrPassableBlock(level, blockX + 1, blockY, blockZ, false)
							&& !MiteAiWorld.isAirOrPassableBlock(level, blockX, blockY, blockZ - 1, false)
							&& !MiteAiWorld.isAirOrPassableBlock(level, blockX, blockY, blockZ + 1, false)) {
						continue;
					}

					double centerX = blockX + 0.5D;
					double centerY = blockY + 0.5D;
					double centerZ = blockZ + 0.5D;

					if (!MiteRaycast.canEntityBeSeenFrom(level, player, centerX - 1.0D, centerY, centerZ, rangedSquared, false)
							&& !MiteRaycast.canEntityBeSeenFrom(level, player, centerX + 1.0D, centerY, centerZ, rangedSquared, false)
							&& !MiteRaycast.canEntityBeSeenFrom(level, player, centerX, centerY - 1.0D, centerZ, rangedSquared, false)
							&& !MiteRaycast.canEntityBeSeenFrom(level, player, centerX, centerY + 1.0D, centerZ, rangedSquared, false)
							&& !MiteRaycast.canEntityBeSeenFrom(level, player, centerX, centerY, centerZ - 1.0D, rangedSquared, false)
							&& !MiteRaycast.canEntityBeSeenFrom(level, player, centerX, centerY, centerZ + 1.0D, rangedSquared, false)) {
						continue;
					}

					BlockPos pos = new BlockPos(blockX, blockY, blockZ);
					BlockState state = level.getBlockState(pos);

					if (!MiteSilverfishHost.isHost(state)) {
						continue;
					}

					// canonical :686-692 —— 仅主世界加光照门；五邻各自的方块光 <= 7。
					if (level.dimension() == Level.OVERWORLD && !isDarkAroundHost(level, blockX, blockY, blockZ)) {
						continue;
					}

					if (found == null) {
						found = new ArrayList<>();
					}

					found.add(pos);
				}
			}
		}

		if (found == null) {
			return;
		}

		for (BlockPos pos : found) {
			if (MiteBlockOperationQueue.doesQueuedOperationExist(level, pos.getX(), pos.getY(), pos.getZ(),
					MiteBlockOperationQueue.Type.spawn_silverfish)) {
				continue;
			}

			// canonical :708-710。顺序即 watchAnimal(4) → 2001。
			level.destroyBlockProgress(FAKE_ID.getAndDecrement(), pos, 4);
			level.levelEvent(2001, pos, Block.getId(level.getBlockState(pos)));
			// canonical :711-713：world time + 20，allow_duplicates=false，object=玩家。
			MiteBlockOperationQueue.add(level, MiteBlockOperationQueue.Type.spawn_silverfish,
					pos.getX(), pos.getY(), pos.getZ(), level.getGameTime() + 20L, false, player);
		}
	}

	/** canonical {@code jv.java:687-691}：-X/+X/+Y/-Z/+Z 五处的方块光均 &lt;= 7。 */
	private static boolean isDarkAroundHost(ServerLevel level, int x, int y, int z) {
		return level.getBrightness(LightLayer.BLOCK, new BlockPos(x - 1, y, z)) <= 7
				&& level.getBrightness(LightLayer.BLOCK, new BlockPos(x + 1, y, z)) <= 7
				&& level.getBrightness(LightLayer.BLOCK, new BlockPos(x, y + 1, z)) <= 7
				&& level.getBrightness(LightLayer.BLOCK, new BlockPos(x, y, z - 1)) <= 7
				&& level.getBrightness(LightLayer.BLOCK, new BlockPos(x, y, z + 1)) <= 7;
	}

	/** canonical {@code BlockOperation.java:38-46}：到期执行（由 {@link MiteBlockOperationQueue} 调用）。 */
	public static void perform(ServerLevel level, BlockPos pos, Object object) {
		BlockState state = level.getBlockState(pos);
		if (!MiteSilverfishHost.isHost(state)) {
			return;
		}

		LivingEntity responsible = object instanceof LivingEntity living ? living : null;
		int metadata = MiteSilverfishHost.metadataOf(state);

		// canonical :39 watchAnimal(-1, x, y, z, -2) —— 清除伪造 id 留下的裂纹动画。
		level.destroyBlockProgress(-1, pos, -2);
		// canonical :41 destroyBlock(info.setSilverfish(player), false)：2001 + 静默置空、无掉落。
		level.levelEvent(2001, pos, Block.getId(state));
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		// canonical :42 aqs.spawnSilverfishEntity(..., metadata, object)。
		MiteSilverfishHost.spawnAfterBreak(level, pos, metadata, responsible);

		// canonical :43-46：上方可掏空方块尝试下落。
		BlockPos above = pos.above();
		BlockState aboveState = level.getBlockState(above);
		if (MiteUnderminable.isUnderminable(aboveState)) {
			MiteUnderminable.tryToFall(level, above, aboveState);
		}
	}
}