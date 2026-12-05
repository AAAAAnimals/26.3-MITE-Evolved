package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 可掏空下落方块（{@code BlockUnderminable extends BlockFalling}）——泥土（{@code anx}，id3）与
 * 灵魂沙（{@code aqn}，id88）。
 *
 * <ul>
 *   <li>{@code BlockUnderminable:52-66} {@code onUnderminedByPlayer}：{@code player==null || !player.bG.d}
 *       （即非创造 instabuild）时 {@code tryToFall}；成功下落则对**四水平邻**的 {@code BlockUnderminable} 调
 *       {@code scheduleUndermine}（连锁）；</li>
 *   <li>{@code BlockFalling.tryToFall:34-67}：{@code canFallDownTo(下方) && y>=0} 时下落；
 *       {@code fallInstantly || 64³ 无玩家} → **瞬落**（移除后向下找到落点再放），否则生成 {@code sr} 下落实体，
 *       且若**上方**是 {@code BlockUnderminable} 也 {@code scheduleUndermine}；</li>
 *   <li>{@code BlockFalling.canFallDownTo:77-81} = {@code !below.isSolid(metadata) || sr.canDislodgeOrCrushBlockAt(...)}；
 *       {@code sr:54-56} → {@code aqz.isDislodgedOrCrushedByFallingBlock:1149} = {@code !below.isSolid() || falling.canReplaceBlock(...)}；</li>
 *   <li>触发点：{@code jw:179-193}（玩家破坏方块 → 上方 + 四水平邻 {@code onUnderminedByPlayer}）、
 *       {@code BlockUnderminable.b/a:86-95}（step/碰撞）、{@code onBlockPlacedMITE:82-84}（玩家放置）、
 *       {@code updateTick:38-49}（待掏空位 → 下落 + 清位）。</li>
 * </ul>
 *
 * <p><b>登记（差异/未做）</b>：
 * <ul>
 *   <li>R196 {@code atv.allow_new_sand_physics=false}（`atv:141`，全库无置真点）→ {@code uses_new_sand_physics}
 *       的**列合法性**检查（{@code BlockFalling.isLegalAt:89-104}/`onNotLegal:106-118`/`aqz:1123`）在 R196 中**不生效**
 *       → 端口不实现（记为死开关，与 skills 同类）。本类只实现不依赖该开关的掏空落下。</li>
 *   <li>{@code isSolid}（R196 全实心 {@code is_solid[metadata]}）已统一走 {@link MiteBlockSolidity}
 *       （B01 底座，替代原现代 {@code isCollisionShapeFullBlock} 近似）；
 *       {@code canReplaceBlock}（dislodge 分支）与瞬落 {@code fallInstantly} 全局标志未接。</li>
 * </ul>
 */
public final class MiteUnderminable {
	private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	private MiteUnderminable() {
	}

	/** R196 {@code anx}(泥土) / {@code aqn}(灵魂沙)。 */
	public static boolean isUnderminable(BlockState state) {
		return state.is(Blocks.DIRT) || state.is(Blocks.SOUL_SAND);
	}

	/** R196 {@code jw:179-193}：玩家破坏方块后掏空其**上方**与**四水平邻**。 */
	public static void undermineNeighbors(ServerLevel level, BlockPos pos) {
		undermine(level, pos.above());

		for (Direction direction : HORIZONTAL) {
			undermine(level, pos.relative(direction));
		}
	}

	/** R196 {@code BlockUnderminable.onUnderminedByPlayer:52-66}（{@code player=null} 分支）。 */
	public static void undermine(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (!isUnderminable(state)) {
			return;
		}

		if (tryToFall(level, pos, state)) {
			for (Direction direction : HORIZONTAL) {
				scheduleUndermine(level, pos.relative(direction));
			}
		}
	}

	/** R196 {@code BlockUnderminable.scheduleUndermine:68-79}：标记待掏空并调度；端口以「调度刻」表达。 */
	public static void scheduleUndermine(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (isUnderminable(state)) {
			level.scheduleTick(pos, state.getBlock(), 2);
		}
	}

	/** R196 {@code BlockFalling.tryToFall:34-67}。 */
	public static boolean tryToFall(ServerLevel level, BlockPos pos, BlockState state) {
		if (!(canFallDownTo(level, pos.below()) && pos.getY() >= 0)) {
			return false;
		}

		if (MiteFallingPhysics.isInstant() || !chunksExist(level, pos)) {
			// R196 :37-50 瞬落分支（fallInstantly || 64³ 无玩家）。
			level.removeBlock(pos, false);
			BlockPos target = pos;

			while (canFallDownTo(level, target.below()) && target.getY() > 0) {
				target = target.below();
			}

			if (target.getY() > 0) {
				level.setBlock(target, state, 2);
			}

			return true;
		}

		// R196 :52-62 下落实体分支（anx/aqn 未 setHurtsEntities → 不伤实体，与现代 FallingBlockEntity 默认一致）。
		FallingBlockEntity entity = FallingBlockEntity.fall(level, pos, state);
		scheduleUndermine(level, pos.above());
		return true;
	}

	/** R196 {@code BlockFalling.canFallDownTo:77-81} + {@code aqz.isDislodgedOrCrushedByFallingBlock:1149}。 */
	private static boolean canFallDownTo(ServerLevel level, BlockPos below) {
		BlockState belowState = level.getBlockState(below);
		return !MiteBlockSolidity.isSolid(belowState) || belowState.canBeReplaced();
	}

	/** BlockFalling:38 -> abw.checkChunksExist:977-1006; inclusive integer interval, empty chunks included. */
	private static boolean chunksExist(ServerLevel level, BlockPos pos) {
		if (pos.getY() + 32 < 0 || pos.getY() - 32 >= 256) return false;
		for (int x = (pos.getX() - 32) >> 4; x <= (pos.getX() + 32) >> 4; x++) {
			for (int z = (pos.getZ() - 32) >> 4; z <= (pos.getZ() + 32) >> 4; z++) {
				if (!level.hasChunk(x, z)) return false;
			}
		}
		return true;
	}
}
