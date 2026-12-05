package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/**
 * R196 村庄集合/管理器（{@code rm.java:5-236}，{@code extends all} = 世界保存数据 "villages"）的**纯逻辑 + NBT**移植。
 *
 * <pre>
 * rm.a(x,y,z):30-36      待扫描位置入队（上限 64；已存在则跳过）
 * rm.a():38-51           每 tick：e++ → 逐村庄 rj.a(e) → e() 移除空村 → f() 处理 1 个待扫描位置 →
 *                        g() 把待归属门并入（32+村庄半径内）/新建村庄 → e%400==0 时标记保存
 * rm.a(x,y,z,r):69-85    最近村庄：dist² &lt; best && dist² ≤ (r + 村庄半径)²
 * rm.g():93-117           门归属：已存在同 x/z 且 |Δy| ≤ 1 的门则并给该村；否则并入 32+半径内的村；再否则新建
 * rm.a(t):119-138         16×4×16 扫描：门方块 → 已有门则刷新时间戳，否则新建门记录（c(x,y,z)）
 * rm.b(x,y,z):140-155     查待归属/已有门
 * rm.c(x,y,z):157-196     门朝向判定（anz.d → 轴）+ 两侧 5 格实心计数决定偏移 ±2
 * rm.d(x,y,z):198-206     位置是否已在待扫描队列
 * rm.e(x,y,z):208-211     该位置是否门方块
 * NBT: b(by):227-236      "Tick" + "Villages"(rj[]); a(by):213-224 反向
 * </pre>
 *
 * <p>方块相关的部分（门方块判定/朝向/实心扫描）以 {@link DoorScanner} 回调注入，便于离线守卫。
 * {@code j} 的计数与铁傀儡生成回落点由 {@code MiteVillageRuntime} + 调用方提供。
 */
public final class MiteVillageManager {
	/** R196 {@code rm.a(x,y,z):31}：待扫描位置队列上限。 */
	public static final int MAX_QUEUED_POSITIONS = 64;
	/** R196 {@code rm.g():100}：门并入已有村庄的半径余量。 */
	public static final int VILLAGE_JOIN_MARGIN = 32;
	/** R196 {@code rm.a():48}：每 400 tick 标记一次保存。 */
	public static final int SAVE_INTERVAL_TICKS = 400;
	/** R196 {@code rm.a(t):120-122}：扫描盒 16×4×16。 */
	public static final int SCAN_RADIUS_XZ = 16;
	public static final int SCAN_RADIUS_Y = 4;

	/** 待扫描位置（R196 {@code rm.b}；{@code t} = 三元组）。 */
	public static final class PendingPosition {
		public final int x;
		public final int y;
		public final int z;

		public PendingPosition(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	private final List<PendingPosition> pendingPositions = new ArrayList<>();
	private final List<MiteVillageRuntime.Door> pendingDoors = new ArrayList<>();
	private final List<MiteVillageRuntime> villages = new ArrayList<>();
	private int tick;
	private Runnable markDirty = () -> { };

	/** 由调用方注入的方块侧扫描（R196 直接读世界）。 */
	public interface DoorScanner {
		/** R196 {@code rm.e(x,y,z):208-211}：该位置是否门方块。 */
		boolean isDoorBlock(int x, int y, int z);

		/** R196 {@code rm.c(x,y,z):157-196}：门朝向/偏移判定；不是有效门返回 null。 */
		MiteVillageRuntime.Door createDoor(int x, int y, int z, int tick);
	}

	public void setMarkDirty(Runnable markDirty) {
		this.markDirty = markDirty;
	}

	public List<MiteVillageRuntime> villages() {
		return this.villages;
	}

	public List<MiteVillageRuntime.Door> pendingDoors() {
		return this.pendingDoors;
	}

	public int tick() {
		return this.tick;
	}

	public MiteVillageRuntime createVillage() {
		MiteVillageRuntime village = new MiteVillageRuntime();
		this.villages.add(village);
		this.markDirty.run();
		return village;
	}

	/** R196 {@code rm.a(x,y,z):30-36}：待扫描位置入队（上限 64、去重）。 */
	public void queuePosition(int x, int y, int z) {
		if (this.pendingPositions.size() > MAX_QUEUED_POSITIONS) {
			return;
		}

		for (PendingPosition position : this.pendingPositions) {
			if (position.x == x && position.y == y && position.z == z) {
				return;
			}
		}

		this.pendingPositions.add(new PendingPosition(x, y, z));
	}

	/**
	 * R196 {@code rm.a():38-51} 每 tick 三段 + 门归属 + 400 tick 保存。
	 *
	 * @param randomValue 铁傀儡生成判定用的 {@code nextInt(7000)} 取值器（按 R196 短路语义按需消费）
	 */
	public void tick(DoorScanner scanner, java.util.function.IntSupplier randomValue,
			java.util.function.BiConsumer<MiteVillageRuntime, java.util.function.IntSupplier> villageTick) {
		this.tick++;

		for (MiteVillageRuntime village : this.villages) {
			villageTick.accept(village, randomValue);
		}

		// R196 rm.e():53-63：空村移除。
		this.villages.removeIf(village -> {
			if (village.isEmpty()) {
				this.markDirty.run();
				return true;
			}

			return false;
		});

		// R196 rm.f():87-91：每 tick 只处理队首 1 个待扫描位置。
		if (!this.pendingPositions.isEmpty()) {
			this.scan(this.pendingPositions.remove(0), scanner);
		}

		this.assignPendingDoors();

		if (this.tick % SAVE_INTERVAL_TICKS == 0) {
			this.markDirty.run();
		}
	}

	/** R196 {@code rm.a(t):119-138}：16×4×16 扫描门方块。 */
	private void scan(PendingPosition center, DoorScanner scanner) {
		for (int x = center.x - SCAN_RADIUS_XZ; x < center.x + SCAN_RADIUS_XZ; x++) {
			for (int y = center.y - SCAN_RADIUS_Y; y < center.y + SCAN_RADIUS_Y; y++) {
				for (int z = center.z - SCAN_RADIUS_XZ; z < center.z + SCAN_RADIUS_XZ; z++) {
					if (!scanner.isDoorBlock(x, y, z)) {
						continue;
					}

					MiteVillageRuntime.Door existing = this.findDoor(x, y, z);

					if (existing != null) {
						existing.timestamp = this.tick;
					} else {
						MiteVillageRuntime.Door door = scanner.createDoor(x, y, z, this.tick);

						if (door != null) {
							this.pendingDoors.add(door);
						}
					}
				}
			}
		}
	}

	/** R196 {@code rm.b(x,y,z):140-155}：先查待归属门，再查各村庄已有门。 */
	private MiteVillageRuntime.Door findDoor(int x, int y, int z) {
		for (MiteVillageRuntime.Door door : this.pendingDoors) {
			if (door.x == x && door.z == z && Math.abs(door.y - y) <= 1) {
				return door;
			}
		}

		for (MiteVillageRuntime village : this.villages) {
			MiteVillageRuntime.Door door = village.doorAt(x, y, z);

			if (door != null) {
				return door;
			}
		}

		return null;
	}

	/** R196 {@code rm.g():93-117}：待归属门并入村庄（32+半径）或新建村庄。 */
	private void assignPendingDoors() {
		for (MiteVillageRuntime.Door door : this.pendingDoors) {
			boolean assigned = false;

			for (MiteVillageRuntime village : this.villages) {
				int dx = door.x - village.centerX();
				int dy = door.y - village.centerY();
				int dz = door.z - village.centerZ();
				int distanceSq = dx * dx + dy * dy + dz * dz;
				int limit = VILLAGE_JOIN_MARGIN + village.radius();

				if (distanceSq <= limit * limit) {
					village.addDoor(door);
					assigned = true;
					break;
				}
			}

			if (!assigned) {
				this.createVillage().addDoor(door);
			}
		}

		this.pendingDoors.clear();
	}

	/** R196 {@code rm.a(x,y,z,r):69-85}：最近村庄（{@code dist² ≤ (r + 村庄半径)²}）。 */
	public MiteVillageRuntime nearestVillage(int x, int y, int z, int radius) {
		MiteVillageRuntime best = null;
		float bestDistance = Float.MAX_VALUE;

		for (MiteVillageRuntime village : this.villages) {
			float distance = distanceSq(village, x, y, z);

			if (distance < bestDistance) {
				float limit = radius + village.radius();

				if (distance <= limit * limit) {
					best = village;
					bestDistance = distance;
				}
			}
		}

		return best;
	}

	private static float distanceSq(MiteVillageRuntime village, int x, int y, int z) {
		float dx = village.centerX() - x;
		float dy = village.centerY() - y;
		float dz = village.centerZ() - z;
		return dx * dx + dy * dy + dz * dz;
	}

	/** R196 {@code rm.b(by):227-236}：{@code Tick} + {@code Villages}。 */
	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("Tick", this.tick);

		ListTag list = new ListTag();

		for (MiteVillageRuntime village : this.villages) {
			list.add(village.save());
		}

		tag.put("Villages", list);
		return tag;
	}

	/** R196 {@code rm.a(by):213-224}。 */
	public void load(CompoundTag tag) {
		this.tick = tag.getIntOr("Tick", 0);
		this.villages.clear();
		ListTag list = tag.getListOrEmpty("Villages");

		for (int i = 0; i < list.size(); i++) {
			MiteVillageRuntime village = new MiteVillageRuntime();
			village.load(list.getCompoundOrEmpty(i));
			this.villages.add(village);
		}
	}
}
