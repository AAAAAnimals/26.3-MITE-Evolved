package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * MITE R196 {@code nn.pushOutOfBlocks()}（{@code nn.java:2231-2322}）的忠实移植。
 *
 * <p>canonical 原文的关键分支与端口映射逐条对应：
 * <ul>
 * <li>{@code :2232} {@code if (!world.isRemote && ticksExisted >= 2)} ⇒
 * {@code level.isClientSide()} / {@code entity.tickCount >= 2}（26.3 {@code tickCount} 即 1.6.4 {@code ticksExisted}）；</li>
 * <li>{@code :2233} {@code original_center_y = (bbox.minY + bbox.maxY) / 2.0} ⇒ {@code (box.minY + box.maxY) / 2.0}；</li>
 * <li>{@code :2237-2239} {@code c < 0.0 ? (int)c - 1 : (int)c} ⇒ {@link Mth#floor(double)}（负值向零截断后减 1 等价于向下取整）；</li>
 * <li>{@code :2240} {@code !isBlockFullSolidCube(x,y,z) || getBlock(x,y,z) == aqz.bL}
 * ⇒ {@link #isBlockFullSolidCube(Level, int, int, int)} + {@link AbstractCauldronBlock}
 * （canonical {@code aqz:157} {@code bL = new anj(118)...cauldron}；1.6.4 炼药锅是单方块多 metadata，
 * 26.3 拆成 {@code CauldronBlock}/{@code LayeredCauldronBlock}/{@code LavaCauldronBlock} ⇒ 取共同父类）；</li>
 * <li>{@code :2241} {@code getCollidingBlockBounds(bbox, this)} ⇒ {@link net.minecraft.world.level.CollisionGetter#getBlockCollisions(Entity, AABB)}
 * （只取方块碰撞，不含实体，与 canonical 的 getCollidingBlockBounds 同域）；空表判定用 {@code !iterator.hasNext()}；</li>
 * <li>{@code :2247} {@code this instanceof ss && getBlock(x,y,z) instanceof aoz} ⇒ {@link ItemEntity} + {@link LeavesBlock}
 * （canonical {@code aoz} = {@code BlockLeavesBase} 族，oak/spruce/birch/jungle）；</li>
 * <li>{@code :2254-2257} {@code max_escape_range}：{@code oa}(经验球) 2、{@code EntityLivestock}/玩家 3、其余 1
 * ⇒ {@link ExperienceOrb} / {@link MiteLivestock} / {@link Player}；</li>
 * <li>{@code :2264-2273} 候选格矩阵 {@code matrix_size = 2r+1}、索引 {@code dx+r + (dy+r)*matrix_size + (dz+r)*matrix_size²}；</li>
 * <li>{@code :2280} {@code random_number_index = (int)(Math.random() * 2.147483647E9)}（**一次 Math.random**，非 world RNG）；</li>
 * <li>{@code :2283-2289} {@code while ((range += 0.001F) < r + 1)}，每次 {@code random_number_index++} 后取
 * {@code RNG.double_1[index & 32767] * range * 2.0 - range}（canonical {@code RNG.java:126-127} {@code double_1[i] = rand.nextDouble()}
 * ⇒ 端口 {@link MiteRngTables#double1}，{@code MiteRngTables.java:151} 同为 {@code rand.nextDouble()}）；</li>
 * <li>{@code :2306} {@code trial_bounding_box.b(minX+dx, minY+dy, minZ+dz, maxX+dx, maxY+dy, maxZ+dz)}；</li>
 * <li>{@code :2309-2312} 成功后 {@code b(u+dPosX, v+dPosY, w+dPosZ)} + 立即位置同步 + 速度归零 + 上一 tick 位置同步；</li>
 * <li>{@code :2318} 遍历结束仍未逃出 ⇒ -1；{@code :2319-2321} 前置门不成立 ⇒ 0。</li>
 * </ul>
 *
 * <p><b>接口适配（非行为改写，逐条登记）</b>：
 * <ol>
 * <li>{@code send_position_update_immediately}（{@code nn:2310}）⇒ {@code entity.needsSync = true}
 * （{@code Entity.java:282}；{@code ServerEntity.sendChanges:132} 当 tick 立即下发、{@code :186-188} 在带位置包后重设
 * {@code positionCodec} 基准，等价「跳过一帧插值」的即时同步）。</li>
 * <li>{@code sync_last_tick_pos_on_next_update}（{@code nn:2312}）⇒ {@link Entity#setOldPosAndRot()}（{@code Entity.java:1859}），
 * 语义同为「把上一 tick 位置重置为当前位置」，避免客户端插值抖动；canonical 该标志改走完整 teleport
 * {@code gb}（{@code jx:128-136}），26.3 由 {@code ServerEntity.createMovePacket} 按 delta 编码结果自行选择
 * （超范围 delta 无法编码时即发绝对位置包）。</li>
 * <li>{@code jv:439-443} 玩家覆写成功后再发一次位置+朝向包 ⇒ {@code ServerPlayer.connection.teleport(...)}
 * （服务端权威位置同步，客户端硬对齐）。</li>
 * <li>{@code nn:2311} {@code this.x = this.y = this.z = 0.0} ⇒ {@code setDeltaMovement(Vec3.ZERO)}。</li>
 * <li>{@code world.f(x,y,z)}（{@code abw:965-967} = {@code y >= 0 && y < 256 ? hasChunk(x>>4, z>>4) : false}）⇒
 * 高度门取 26.3 该世界的构建高度（{@code level.getMinY()/getMaxY()}）而不是写死 0..255；chunk 判定用
 * {@code level.hasChunkAt(BlockPos)}（{@code LevelReader.java:187-194}）。</li>
 * <li>{@code isBlockFullSolidCube}（{@code abw:3232-3246}）⇒ {@code isAlwaysSolid} ? true
 * : ({@code isNeverSolid} ? false : {@code isSolid && standardFormCube})，全部复用端口既有投影
 * {@link MiteBlockSolidity#isAlwaysSolid}/{@link MiteBlockSolidity#isNeverSolid}/{@link MiteBlockSolidity#isSolid} 与
 * {@link MiteBlockProperties#standardFormCube}（口径已与 {@code aqz:1043-1055} 对齐）。</li>
 * </ol>
 *
 * <p><b>调用点（canonical 四处，均由各族 owner 在自己的 tick 顺序里调用）</b>：
 * {@code oa.java:83}（经验球，磁吸之前）、{@code of.java:1917}（生物，AI 之后）、{@code og.java:1681}、
 * {@code ss.java:77}（掉落物）。本类只提供实现，不自行注册任何 mixin。
 */
public final class R196PushOutOfBlocks {

	/** canonical {@code nn:2313}：成功挤出一格。 */
	public static final int RESULT_PUSHED = 1;

	/** canonical {@code nn:2319-2321}：前置门不成立（客户端 / 太新）或本来就没有碰撞。 */
	public static final int RESULT_NO_NEED = 0;

	/** canonical {@code nn:2276/2318}：被方块困住，无候选或无空位。 */
	public static final int RESULT_TRAPPED = -1;

	private R196PushOutOfBlocks() {
	}

	/**
	 * canonical {@code nn.pushOutOfBlocks()}（{@code nn.java:2231-2322}）。
	 *
	 * @param entity 被推挤的实体（canonical 的 {@code this}）
	 * @return {@link #RESULT_PUSHED} / {@link #RESULT_NO_NEED} / {@link #RESULT_TRAPPED}
	 */
	public static int push(Entity entity) {
		Level level = entity.level();

		// nn:2232：!world.isRemote && ticksExisted >= 2。
		if (level.isClientSide() || entity.tickCount < 2) {
			return RESULT_NO_NEED;
		}

		AABB box = entity.getBoundingBox();

		// nn:2233-2236：中心 y 取包围盒中点，x/z 取实体坐标。
		double originalCenterY = (box.minY + box.maxY) / 2.0;
		double centerX = entity.getX();
		double centerY = originalCenterY;
		double centerZ = entity.getZ();
		int x = Mth.floor(centerX);
		int y = Mth.floor(centerY);
		int z = Mth.floor(centerZ);

		// nn:2240-2245：脚下不是实心标准立方体（或是炼药锅）时，只有确实存在方块碰撞才继续。
		if (!isBlockFullSolidCube(level, x, y, z) || isCauldron(level, x, y, z)) {
			if (!hasBlockCollision(level, entity, box)) {
				return RESULT_NO_NEED;
			}
		}

		// nn:2247-2252：掉落物落在树叶里时同样先做碰撞确认。
		if (entity instanceof ItemEntity && isLeaves(level, x, y, z)) {
			if (!hasBlockCollision(level, entity, box)) {
				return RESULT_NO_NEED;
			}
		}

		// nn:2254-2257：经验球 2；牲畜/玩家 3；其余 1。
		int maxEscapeRange = entity instanceof ExperienceOrb ? 2 : 1;

		// nn:2246-2253 的判定是 `instanceof EntityLivestock`（rp）而非 `EntityAnimal`：R196 里狼/豹猫/鱿鱼等
		// 走 `of`（EntityCreature）分支得 1，只有鸡/牛/蘑菇牛/猪/羊（`MiteLivestock` 标记的四类）才是 3。
		// 该值同时决定候选矩阵尺寸与 `:2283-2289` 抽取循环的迭代次数（RNG 消耗量），必须按精确集合取。
		if (MiteLivestock.isR196Livestock(entity) || entity instanceof Player) {
			maxEscapeRange = 3;
		}

		// nn:2259-2273：候选格矩阵（只把「区块已加载且非实心标准立方体」的格子标为候选）。
		int matrixSize = maxEscapeRange * 2 + 1;
		int matrixSizeSq = matrixSize * matrixSize;
		boolean canEscape = false;
		boolean[] isCandidateBlock = new boolean[matrixSize * matrixSize * matrixSize];

		for (int dx = -maxEscapeRange; dx <= maxEscapeRange; dx++) {
			for (int dy = -maxEscapeRange; dy <= maxEscapeRange; dy++) {
				for (int dz = -maxEscapeRange; dz <= maxEscapeRange; dz++) {
					if (chunkExists(level, x + dx, y + dy, z + dz)
							&& !isBlockFullSolidCube(level, x + dx, y + dy, z + dz)) {
						canEscape = true;
						isCandidateBlock[dx + maxEscapeRange + (dy + maxEscapeRange) * matrixSize
								+ (dz + maxEscapeRange) * matrixSizeSq] = true;
					}
				}
			}
		}

		if (!canEscape) {
			return RESULT_TRAPPED;
		}

		// nn:2279-2281：候选包围盒副本 + 一次 Math.random 取索引起点（**不消耗 world RNG**）。
		AABB trialBox = new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
		int randomNumberIndex = (int) (Math.random() * 2.147483647E9);
		float range = 0.1F;

		// nn:2283-2316：半径自 0.101F 起每次 +0.001F，直到 range >= max_escape_range + 1；每轮抽三个 double。
		while ((range += 0.001F) < maxEscapeRange + 1) {
			randomNumberIndex++;
			double dPosX = MiteWorldRng.requireInitialized().double1[randomNumberIndex & 32767] * range * 2.0 - range;
			randomNumberIndex++;
			double dPosY = MiteWorldRng.requireInitialized().double1[randomNumberIndex & 32767] * range * 2.0 - range;
			randomNumberIndex++;
			double dPosZ = MiteWorldRng.requireInitialized().double1[randomNumberIndex & 32767] * range * 2.0 - range;

			centerX = entity.getX() + dPosX;
			centerY = originalCenterY + dPosY;
			centerZ = entity.getZ() + dPosZ;
			int trialX = Mth.floor(centerX);
			int trialY = Mth.floor(centerY);
			int trialZ = Mth.floor(centerZ);
			int dx = trialX - x;
			int dy = trialY - y;
			int dz = trialZ - z;

			if (dx >= -maxEscapeRange && dx <= maxEscapeRange
					&& dy >= -maxEscapeRange && dy <= maxEscapeRange
					&& dz >= -maxEscapeRange && dz <= maxEscapeRange
					&& isCandidateBlock[dx + maxEscapeRange + (dy + maxEscapeRange) * matrixSize
							+ (dz + maxEscapeRange) * matrixSizeSq]) {
				trialBox = new AABB(box.minX + dPosX, box.minY + dPosY, box.minZ + dPosZ,
						box.maxX + dPosX, box.maxY + dPosY, box.maxZ + dPosZ);

				if (!hasBlockCollision(level, entity, trialBox)) {
					// nn:2309-2312：设置新位置、立即同步、速度归零、上一 tick 位置同步。
					entity.setPos(entity.getX() + dPosX, entity.getY() + dPosY, entity.getZ() + dPosZ);
					entity.setOldPosAndRot();
					entity.setDeltaMovement(Vec3.ZERO);
					// nn:2310 `send_position_update_immediately = true` ⇒ 26.3 `Entity.needsSync`
					// （ServerEntity.sendChanges:132 立即下发；:186-188 在带位置包之后重设 codec 基准）。
					entity.needsSync = true;
					if (entity instanceof ServerPlayer player) {
						// jv:439-443：玩家覆写 `if (result == 1) this.a(u, v, w)` = `this.a.a(x, y, z, A, B)`
						// ⇒ 26.3 `ServerGamePacketListenerImpl.teleport`（一次完整位置+朝向同步，客户端不做插值）。
						player.connection.teleport(player.getX(), player.getY(), player.getZ(),
								player.getYRot(), player.getXRot());
					}
					return RESULT_PUSHED;
				}
			}
		}

		return RESULT_TRAPPED;
	}

	/**
	 * canonical {@code abw.isBlockFullSolidCube(x,y,z)}（{@code abw:3232-3246}）：
	 * 空气/无方块 ⇒ false；{@code isAlwaysSolidStandardFormCube} ⇒ true；
	 * {@code isNeverSolidStandardFormCube} ⇒ false；否则 {@code isSolid && isStandardFormCube}。
	 */
	public static boolean isBlockFullSolidCube(Level level, int x, int y, int z) {
		if (!level.hasChunkAt(new BlockPos(x, y, z))) {
			return false;
		}

		BlockState state = level.getBlockState(new BlockPos(x, y, z));

		if (state.isAir()) {
			return false;
		}

		if (MiteBlockSolidity.isAlwaysSolid(state)) {
			return true;
		}

		if (MiteBlockSolidity.isNeverSolid(state)) {
			return false;
		}

		return MiteBlockSolidity.isSolid(state) && MiteBlockProperties.standardFormCube(state);
	}

	/** canonical {@code abw.f(x,y,z)}（{@code abw:965-967}）：高度门 + 区块已加载。 */
	private static boolean chunkExists(Level level, int x, int y, int z) {
		if (y < level.getMinY() || y >= level.getMaxY()) {
			return false;
		}

		return level.hasChunkAt(new BlockPos(x, y, z));
	}

	/** canonical {@code getCollidingBlockBounds(bbox, entity).isEmpty()} 的取反。 */
	private static boolean hasBlockCollision(Level level, Entity entity, AABB box) {
		for (VoxelShape shape : level.getBlockCollisions(entity, box)) {
			if (!shape.isEmpty()) {
				return true;
			}
		}

		return false;
	}

	private static boolean isCauldron(Level level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof AbstractCauldronBlock;
	}

	private static boolean isLeaves(Level level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof LeavesBlock;
	}
}
