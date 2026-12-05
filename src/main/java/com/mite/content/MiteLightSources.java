package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 暗影系生物的「光源」处理。
 *
 * <ul>
 *   <li>{@code og.tryDisableNearbyLightSource:1388-1418}：服务端 + 最近玩家伤害记忆为0（{@code aT == 0}）+
 *       最近玩家距离 &gt; 4.0 时，扫描自身 3×(1+高度)×3 范围：
 *       <br>· 火把/红石火把（{@code aqz.av}/{@code aqz.aV}）→ 破坏并掉落（无 mobGriefing 附加门），
 *       播放 {@code random.pop}（音量 0.05，音高 {@code ((nextFloat()-nextFloat())*0.7+1.0)*2.0}）；
 *       <br>· 南瓜灯（{@code aqz.bk}）→ 变为南瓜（{@code aqz.bf}）并掉落 1 个火把、拾取延迟10刻（{@code new ss(...new ye(aqz.av))}），同音效。</li>
 *   <li>{@code EntityAISeekLitTorch}：每 tick 以 {@code nextInt(40)}(Shadow) / {@code nextInt(200)}(其它) &lt;= 0 触发，
 *       按螺旋枚举顺序最多取 8 个候选（16×4，不按距离排序），逐候选取路径并用路径终点 3×(3+身高)×3 邻灯检查验证。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：现代火把/红石火把为独立方块（含墙式变体）→ 以 {@code TORCH/WALL_TORCH/REDSTONE_TORCH/REDSTONE_WALL_TORCH}
 * 集合近似 R196 单一 id + 元数据；{@code candidate_distance_sq} 数组在 canonical 中仅写未读，移植省略。
 */
public final class MiteLightSources {
	private MiteLightSources() {
	}

	/** 是否为 R196 认定的光源方块（火把/红石火把/南瓜灯）。 */
	public static boolean isLightSource(BlockState state) {
		return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
				|| state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)
				|| state.is(Blocks.JACK_O_LANTERN);
	}

	/** R196 {@code og.tryDisableNearbyLightSource:1388-1418}。 */
	public static void tryDisableNearby(Mob mob) {
		if (!(mob.level() instanceof ServerLevel level) || mob.getLastHurtByPlayerMemoryTime() != 0) {
			return;
		}

		if (level.getNearestPlayer(mob, 4.0) != null) {
			return;
		}

		BlockPos origin = mob.blockPosition();
		int height = (int) mob.getBbHeight();

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1 + height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					BlockState state = level.getBlockState(pos);

					if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
							|| state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)) {
						if (level.destroyBlock(pos, true, mob)) {
							playPop(level, mob);
							return;
						}
					} else if (state.is(Blocks.JACK_O_LANTERN) && level.setBlock(pos,
							Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(
									net.minecraft.world.level.block.CarvedPumpkinBlock.FACING,
									state.getValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING)), Block.UPDATE_ALL)) {
						net.minecraft.world.entity.item.ItemEntity torch = new net.minecraft.world.entity.item.ItemEntity(
								level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.TORCH));
						torch.setPickUpDelay(10);
						level.addFreshEntity(torch);
						playPop(level, mob);
						return;
					}
				}
			}
		}
	}

	private static void playPop(ServerLevel level, Mob mob) {
		float pitch = ((mob.getRandom().nextFloat() - mob.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
				SoundEvents.ITEM_PICKUP, SoundSource.HOSTILE, 0.05F, pitch);
	}

	/**
	 * R196 {@code abw.getNearestBlockCandidates:823-947}（经 double overload {@code abw.java:808-820} 转 float）的忠实移植。
	 *
	 * <p>原点为实体精确坐标（y = y + 身高×0.75，{@code EntityAISeekLitTorch.java:29-33}），内部取 floor 后减 0.5；
	 * 先扫中心列 y 低→高，再 x+/z+/x-/z- 螺旋推进、每列再扫 y，<b>满 max_candidates 立即返回，不按距离排序</b>。
	 * {@code candidate_distance_sq} 在 canonical 中写但 EntityAISeekLitTorch 未读，此处省略该数组；枚举顺序完全保留。
	 */
	public static List<BlockPos> getNearestBlockCandidates(Mob mob, int horizontalRadius, int verticalRadius,
			int maxCandidates) {
		Level level = mob.level();
		float originX = (float) mob.getX();
		float originY = (float) (mob.getY() + mob.getBbHeight() * 0.75F);
		float originZ = (float) mob.getZ();
		int x = Mth.floor(originX);
		int y = Mth.floor(originY);
		int z = Mth.floor(originZ);
		originX -= 0.5F;
		originY -= 0.5F;
		originZ -= 0.5F;
		int width = horizontalRadius * 2 + 1;
		int height = verticalRadius * 2 + 1;
		int run = 1;
		int minY = y - verticalRadius;
		int maxY = y + verticalRadius;
		List<BlockPos> candidates = new ArrayList<>(maxCandidates);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int cy = minY; cy <= maxY; cy++) {
			if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
				candidates.add(new BlockPos(x, cy, z));
				if (candidates.size() == maxCandidates) {
					return candidates;
				}
			}
		}

		while (run < width) {
			for (int i = 1; i <= run; i++) {
				x++;

				for (int cy = minY; cy <= maxY; cy++) {
					if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
						candidates.add(new BlockPos(x, cy, z));
						if (candidates.size() == maxCandidates) {
							return candidates;
						}
					}
				}
			}

			for (int i = 1; i <= run; i++) {
				z++;

				for (int cy = minY; cy <= maxY; cy++) {
					if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
						candidates.add(new BlockPos(x, cy, z));
						if (candidates.size() == maxCandidates) {
							return candidates;
						}
					}
				}
			}

			run++;

			for (int i = 1; i <= run; i++) {
				x--;

				for (int cy = minY; cy <= maxY; cy++) {
					if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
						candidates.add(new BlockPos(x, cy, z));
						if (candidates.size() == maxCandidates) {
							return candidates;
						}
					}
				}
			}

			for (int i = 1; i <= run; i++) {
				z--;

				for (int cy = minY; cy <= maxY; cy++) {
					if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
						candidates.add(new BlockPos(x, cy, z));
						if (candidates.size() == maxCandidates) {
							return candidates;
						}
					}
				}
			}

			run++;
		}

		for (int i = 1; i < run; i++) {
			x++;

			for (int cy = minY; cy <= maxY; cy++) {
				if (isLightSource(level.getBlockState(cursor.set(x, cy, z)))) {
					candidates.add(new BlockPos(x, cy, z));
					if (candidates.size() == maxCandidates) {
						return candidates;
					}
				}
			}
		}

		return candidates;
	}

	/**
	 * R196 {@code og.isNearLitTorch:1359-1372}：3×(3+int身高)×3 邻域内任一
	 * 火把/红石火把/南瓜灯（现代含墙式变体近似，见类头登记）即 true。
	 */
	public static boolean isNearLitTorch(Mob mob, int x, int y, int z) {
		Level level = mob.level();
		int height = (int) mob.getBbHeight();

		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1 + height; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (isLightSource(level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)))) {
						return true;
					}
				}
			}
		}

		return false;
	}
}
