package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;

/**
 * R196 村庄集合的现代持久化适配（{@code rm extends all}，保存名 {@code "villages"}）。
 *
 * <p>数据：{@code Tick} + {@code Villages}({@code rj[]})（见 {@link MiteVillageManager#save}）。
 * 世界每 tick 驱动 {@link #tick(ServerLevel)}：统计村民/铁傀儡、门扫描、村庄归属、铁傀儡生成判定。
 *
 * <p><b>已接（2026-10-16 F1-027 更正旧注释）</b>：铁傀儡生成落点 = 本类 {@code spawnGolem:63-89}
 * （canonical {@code rj.a(int):44-52} 触发 + {@code rj.a(w,h,d):55-66} 10 次随机取点 + `:68-87` 顶部/平台校验），
 * 由 {@code tick:55-58} 在判定成立后调用（生成后 `setGolems(golems+1)`）。
 * <p><b>2026-10-30 更正</b>：铁傀儡生成**不走** {@code EntityType.spawn(..., NATURAL)}，而是逐条对齐 canonical
 * {@code rj.java:47-49}（{@code new sd(this.a)} → {@code var4.b(x,y,z)} → {@code this.a.d(var4)}，裸 new + 裸 addEntity，
 * <b>不</b>跑 {@code finalizeSpawn}）：见 {@code spawnGolem} 的 {@code new IronGolem((EntityType) type, level)} +
 * {@code snapTo(...)} + {@code level.addFreshEntity(...)}。
 */
public final class MiteVillageData extends SavedData {
	private static final Codec<MiteVillageData> CODEC = CompoundTag.CODEC
			.xmap(MiteVillageData::new, data -> data.manager.save());
	public static final SavedDataType<MiteVillageData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "villages"), MiteVillageData::new, CODEC,
			DataFixTypes.SAVED_DATA_MAP_DATA);

	private final MiteVillageManager manager = new MiteVillageManager();

	public MiteVillageData() {
	}

	private MiteVillageData(CompoundTag tag) {
		this.manager.load(tag);
	}

	public MiteVillageManager manager() {
		return this.manager;
	}

	/** R196 {@code rm(abw)} 构造处 {@code this.c()}（世界加载后按需创建/读取）。 */
	public static MiteVillageData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	/** R196 {@code rm.a():38-51}：世界每 tick 驱动。 */
	public void tick(ServerLevel level) {
		this.manager.setMarkDirty(this::setDirty);
		this.manager.tick(new WorldDoorScanner(level),
				() -> level.getRandom().nextInt(MiteVillageRuntime.GOLEM_SPAWN_RANDOM_BOUND),
				(village, randomValue) -> {
					if (village.tickAndShouldSpawnGolem(this.manager.tick(), randomValue,
							() -> village.setPopulation(count(level, village, Villager.class)),
							() -> village.setGolems(count(level, village, IronGolem.class)),
							() -> {
								village.removeUnstableDoors(level.getRandom().nextInt(50) == 0,
									door -> isWoodenDoor(level.getBlockState(new BlockPos(door.x, door.y, door.z))));
								village.pruneFellows(entity -> entity instanceof net.minecraft.world.entity.LivingEntity living && living.isAlive());
							})) {
						spawnGolem(level, village);
					}
				});
	}

	/**
	 * R196 {@code rj.a(int):44-52} + {@code rj.a(w,h,d):55-66}：10 次随机取点（{@code nextInt(16)/nextInt(6)/nextInt(16)}），
	 * 命中「点在村庄内」且 {@code b(x,y,z,2,4,2)} 通过后，在该坐标生成铁傀儡（{@code new sd(world)} + {@code setPosition(vec)}）。
	 */
	private static boolean spawnGolem(ServerLevel level, MiteVillageRuntime village) {
		for (int attempt = 0; attempt < 10; attempt++) {
			int x = village.centerX() + level.getRandom().nextInt(16) - 8;
			int y = village.centerY() + level.getRandom().nextInt(6) - 3;
			int z = village.centerZ() + level.getRandom().nextInt(16) - 8;

			if (!village.contains(x, y, z) || !platformOk(level, x, y, z, 2, 4, 2)) {
				continue;
			}

			// canonical rj.java:47-50 是「裸 new sd(world) + setPosition + addEntity」，**不走** EntityType.spawn
			// （那条路会多跑一遍 finalizeSpawn，额外抽随机、写持久化字段）。审计 11-P1-3。
			// 26.3 的 EntityType 无常量字段 → 经注册表取（同 MiteUnderworldDungeon 的做法）。
			net.minecraft.world.entity.EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
					.getOptional(Identifier.parse("minecraft:iron_golem")).orElse(null);

			if (type == null) {
				continue;
			}

			@SuppressWarnings("unchecked")
			net.minecraft.world.entity.animal.golem.IronGolem golem = new net.minecraft.world.entity.animal.golem.IronGolem(
					(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.animal.golem.IronGolem>) type,
					level);
			golem.snapTo(x, y, z, 0.0F, 0.0F); // rj:47-48 uses the generated integer position verbatim
			level.addFreshEntity(golem);

			if (golem != null) {
				village.setGolems(village.golems() + 1);
			}

			return true;
		}

		return false;
	}

	/**
	 * R196 {@code rj.b(x,y,z,w,h,d):68-87}：下方 {@code isBlockTopFlatAndSolid}，
	 * 且 {@code w×h×d} 体积内无普通立方体（{@code abw.u} = {@code aqz.l} = isNormalCube）。
	 */
	private static boolean platformOk(ServerLevel level, int x, int y, int z, int w, int h, int d) {
		BlockPos below = new BlockPos(x, y - 1, z);

		if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) {
			return false;
		}

		int minX = x - w / 2;
		int minZ = z - d / 2;

		for (int px = minX; px < minX + w; px++) {
			for (int py = y; py < y + h; py++) {
				for (int pz = minZ; pz < minZ + d; pz++) {
					BlockPos pos = new BlockPos(px, py, pz);

					if (MiteNormalCube.isNormalCube(level.getBlockState(pos), level, pos)) {
						return false;
					}
				}
			}
		}

		return true;
	}

	/** R196 {@code rj.k():94-100}/{@code j():89-92}：盒半径 = 村庄半径，Y 方向 ±4。 */
	private static <T extends Entity> int count(ServerLevel level, MiteVillageRuntime village, Class<T> type) {
		AABB box = new AABB(
				village.centerX() - village.radius(), village.centerY() - 4, village.centerZ() - village.radius(),
				village.centerX() + village.radius(), village.centerY() + 4, village.centerZ() + village.radius());
		return level.getEntitiesOfClass(type, box).size();
	}

	/**
	 * canonical {@code rj.java:277-280}（清理侧）与 {@code rm.java:208-211}（扫描侧）都只认**木门方块**
	 * （橡木/云杉/白桦/丛林/金合欢/深色橡木/红树/樱花/竹），**不含铁门**。
	 *
	 * <p>端口此前清理侧写死 {@code Blocks.OAK_DOOR}、扫描侧用 {@code instanceof DoorBlock}（铁门也算）
	 * ⇒ 云杉/白桦等村庄的门每 50 tick 被采样清掉、1200 tick 过期，门数永远起不来
	 * （人口/铁傀儡/繁殖的门条件全废）。审计 11-P1-1。
	 */
	static boolean isWoodenDoor(BlockState state) {
		return state.is(net.minecraft.tags.BlockTags.WOODEN_DOORS);
	}

	/** R196 {@code rm.e/b/c}：门方块判定（**两侧同一谓词**，见 {@link MiteVillageData#isWoodenDoor}）。 */
	private record WorldDoorScanner(ServerLevel level) implements MiteVillageManager.DoorScanner {
		@Override
		public boolean isDoorBlock(int x, int y, int z) {
			return MiteVillageData.isWoodenDoor(this.level.getBlockState(new BlockPos(x, y, z)));
		}

		@Override
		public MiteVillageRuntime.Door createDoor(int x, int y, int z, int tick) {
			BlockState state = this.level.getBlockState(new BlockPos(x, y, z));

			if (!(state.getBlock() instanceof DoorBlock) || !MiteVillageData.isWoodenDoor(state)) {
				return null;
			}

			// R196 朝向 0/2 = 薄面在 Z（门面朝 ±Z）→ 沿 X 计数；1/3 = 薄面在 X → 沿 Z 计数。
			int facing = state.getValue(DoorBlock.FACING).get2DDataValue();

			if (facing != 0 && facing != 2) {
				int count = 0;

				for (int dz = -5; dz < 0; dz++) {
					if (this.isSolid(x, y, z + dz)) count--;
				}

				for (int dz = 1; dz <= 5; dz++) {
					if (this.isSolid(x, y, z + dz)) count++;
				}

				return count == 0 ? null : new MiteVillageRuntime.Door(x, y, z, 0, count > 0 ? -2 : 2, tick);
			}

			int count = 0;

			for (int dx = -5; dx < 0; dx++) {
				if (this.isSolid(x + dx, y, z)) count--;
			}

			for (int dx = 1; dx <= 5; dx++) {
				if (this.isSolid(x + dx, y, z)) count++;
			}

			return count == 0 ? null : new MiteVillageRuntime.Door(x, y, z, count > 0 ? -2 : 2, 0, tick);
		}

		/** R196 {@code abw.l(x,y,z)}（方块侧实心判定）。 */
		private boolean isSolid(int x, int y, int z) {
			return this.level.getBlockState(new BlockPos(x, y, z)).isSolidRender();
		}
	}
}
