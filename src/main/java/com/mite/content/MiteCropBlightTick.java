package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** anr.java:73-110：枯萎退化、邻株传播及每刻枯萎概率。 */
public final class MiteCropBlightTick {
	private MiteCropBlightTick() {}
	/** Returns true when anr.updateTick must return before growth. */
	public static boolean tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (MiteCropState.isDead(state)) return true;
		if (MiteCropState.isBlighted(state)) {
			if (random.nextInt(64) == 0 && state.hasProperty(CropBlock.AGE)) {
				int age = state.getValue(CropBlock.AGE);
				level.setBlock(pos, MiteCropState.deadState(state.setValue(CropBlock.AGE, age == 7 ? age - 1 : age)), 3);
				return true;
			}
			if (random.nextBoolean()) return true;
			BlockPos neighbor = pos.offset(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
			if (!level.hasChunkAt(neighbor)) return true; // anr checks world.f before reading neighbor.
			BlockState nearby = MiteCropState.migrate(level, neighbor, level.getBlockState(neighbor));
			if (!neighbor.equals(pos) && nearby.getBlock() instanceof CropBlock
					&& nearby.hasProperty(MiteCropState.BLIGHTED)
					&& !MiteCropState.isDead(nearby) && !MiteCropState.isBlighted(nearby)) {
				level.setBlock(neighbor, nearby.setValue(MiteCropState.BLIGHTED, true), 2);
			}
			return true;
		}

		// anr:98-104: sample before the dedicated-server gate; V() is true
		// in is (dedicated), false in bkz (integrated). Preserve that ordering.
		if (MiteMoon.isFrenzied(level) && random.nextFloat() < 0.25F
				&& !level.getServer().isDedicatedServer()
				&& (!hasOpaqueRoof(level, pos) || MiteOutdoors.isOutdoors(level, pos))) {
			level.setBlock(pos, state.setValue(MiteCropState.BLIGHTED, true), 2);
			return true;
		}
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		float delta = temperature < 1.0F ? 1.0F - temperature : temperature > 1.2F ? temperature - 1.2F : 0.0F;
		float modifier = Math.max((1.0F - delta)
				* (com.mite.content.MiteAgricultureClimate.isHumid(level, pos) ? 1.5F : 1.0F), 0.0F);
		float base = state.is(Blocks.POTATOES) ? 5.0E-4F * 2.0F : 5.0E-4F;
		// anr:107 `int blv = world.n(x, y+1, z)` = b(...,true) ⇒ abw:1404-1413 的 BLV
		// 会按 `this.j`（sky darken，夜/雨/雷）从天光里扣减；传 0 等于用了"未减暗"的原始亮度。
		float chance = base * modifier
				* (1.0F - level.getRawBrightness(pos.above(), level.getSkyDarken()) / 16.0F);
		if (random.nextFloat() < chance) {
			level.setBlock(pos, state.setValue(MiteCropState.BLIGHTED, true), 2);
			return true; // anr:109-110 returns immediately; newly infected crops cannot grow this tick.
		}
		return false;
	}

	/**
	 * canonical {@code abw.hasStandardFormOpaqueBlockAbove:6328-6338}：
	 * {@code int hmv = this.f(x,z); while (++y < hmv) if (this.isBlockStandardFormOpaqueCube(x,y,z)) return true; return false;}
	 *
	 * <p>谓词逐式对齐：{@code abw.isBlockStandardFormOpaqueCube:3214-3216} = {@code aqz.isBlockOpaqueStandardFormCube}；
	 * {@code aqz:2242-2256} = block {@code isOpaqueStandardFormCube(block_access,x,y,z)}
	 * = {@code isAlwaysOpaqueStandardFormCube() ? true : (isNeverOpaqueStandardFormCube() ? false : metadata 版)}，
	 * 而 metadata 版 {@code aqz:1014-1017} 是显式未实现 stub（直接报错并 return false），
	 * 且 {@code aqz:632-634} 的 validate 保证每个方块非 always 即 never ⇒ 实际取值就是方块级常量
	 * {@code aqz.t[id] = isAlwaysOpaqueStandardFormCube()}（{@code aqz:440-441,460}），
	 * 宿主侧即 {@link MiteR196BlockFaces#isAlwaysOpaqueStandardFormCube}（含树叶/活塞基座恒 false）。
	 * 此前用 {@code BlockState.isSolidRender()} 是「整格碰撞 + 遮挡」的近似，口径不对。
	 *
	 * <p>上界：canonical 用区块高度图 {@code abw.f(x,z)}，即
	 * {@code adr.calcHeightMapValue:437-448} = 「最高 {@code aqz.u[id] > 0} 的 y」+1（{@code aqz:461} 把
	 * {@code u[id]} 设为 255 当且仅当 {@code t[id]}；{@code adr:440-443}）。故 {@code hmv-1} 恰为整列最高的
	 * t 方块，扫描区间 {@code [y+1, hmv-1]} 内的 t 方块集合 == 该列 y 上方全部 t 方块。现代无此高度图，
	 * 用 {@code Heightmap.Types.WORLD_SURFACE}（最高非空气 + 1）作上界：t 方块必为非空气且其上界只排除空气，
	 * 故扫描集合与 canonical 相同（早退点也相同）。
	 */
	private static boolean hasOpaqueRoof(ServerLevel level, BlockPos pos) {
		int x = pos.getX();
		int z = pos.getZ();
		int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
		for (int y = pos.getY() + 1; y < top; y++) {
			if (MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(level.getBlockState(new BlockPos(x, y, z)))) {
				return true;
			}
		}
		return false;
	}
}
