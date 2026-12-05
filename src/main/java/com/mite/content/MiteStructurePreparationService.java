package com.mite.content;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * S1-066 结构准备：四类 owned 准备服务（单一所有者；世界身份+种子+worldType 绑定）。
 *
 * <p>持有 Mineshaft/Village/Stronghold/Temple 四生成器与四份 owned 存储；**同一 owner 锁内串行**处理目标区块，
 * 跨目标保留各自 store 缓存；显式 {@link #save()} / {@link #close()}（下次 prepare 自动 reopen）。
 * 群系读接真实 {@link MiteBiomeSampler}（细层点查/粗层 viability/find）；日数/条件/出生点/结构开关/锦标赛标记由调用者明确提供。
 * 不注册世界生命周期/事件。
 */
public final class MiteStructurePreparationService {
	private final String worldId;
	private final long seed;
	private final MiteBiomeSampler.WorldType worldType;
	private final MitePreparationWorld world;
	private final MiteStructureGenerator mineshaft;
	private final MiteStructureGenerator village;
	private final MiteStructureGenerator stronghold;
	private final MiteStructureGenerator temple;
	private final Map<String, MiteStructureStorage> storages = new LinkedHashMap<>();
	private final java.util.concurrent.locks.ReentrantLock lock;
	private final MiteStructureSaveCoordinator saveCoordinator;

	public MiteStructurePreparationService(String worldId, long seed, MiteBiomeSampler.WorldType worldType, int dayOfWorld,
			int villageConditions, int spawnX, int spawnZ, boolean tournament, Path dataDir) {
		this(worldId, seed, worldType, dayOfWorld, villageConditions, null, null, spawnX, spawnZ, tournament, dataDir);
	}

	/**
	 * 生产构造：日数/{@code village_conditions} 取实时来源（世界时间、持久值），与 canonical 一致；
	 * 传 {@code null} 则用固定值（离线/探针）。
	 */
	public MiteStructurePreparationService(String worldId, long seed, MiteBiomeSampler.WorldType worldType, int dayOfWorld,
			int villageConditions, java.util.function.IntSupplier dayOfWorldSupplier,
			java.util.function.IntSupplier villageConditionsSupplier, int spawnX, int spawnZ, boolean tournament, Path dataDir) {
		this(worldId, seed, worldType, dayOfWorld, villageConditions, dayOfWorldSupplier,
				villageConditionsSupplier, spawnX, spawnZ, tournament, dataDir, null);
	}

	/** Production owners share the save root monitor and first-load ordering. */
	public MiteStructurePreparationService(String worldId, long seed, MiteBiomeSampler.WorldType worldType, int dayOfWorld,
			int villageConditions, java.util.function.IntSupplier dayOfWorldSupplier,
			java.util.function.IntSupplier villageConditionsSupplier, int spawnX, int spawnZ, boolean tournament, Path dataDir,
			MiteStructureSaveCoordinator saveCoordinator) {
		this.saveCoordinator = saveCoordinator;
		this.lock = new java.util.concurrent.locks.ReentrantLock();
		this.worldId = worldId;
		this.seed = seed;
		this.worldType = worldType;
		MiteBiomeSampler sampler = new MiteBiomeSampler(seed, worldType);
		this.world = new MitePreparationWorld(worldId, seed, sampler, dayOfWorld, villageConditions,
				dayOfWorldSupplier, villageConditionsSupplier, spawnX, spawnZ, tournament);
		this.mineshaft = new MiteMineshaftGenerator();
		this.village = new MiteVillageGenerator();
		this.stronghold = new MiteStrongholdGenerator();
		this.temple = new MiteTempleGenerator();
		bind("Mineshaft", this.mineshaft, dataDir);
		bind("Village", this.village, dataDir);
		bind("Stronghold", this.stronghold, dataDir);
		bind("Temple", this.temple, dataDir);
	}

	private void bind(String name, MiteStructureGenerator gen, Path dataDir) {
		MiteStructureStorage st = new MiteStructureStorage(this.worldId, name, dataDir.resolve(name.toLowerCase() + ".dat"), this.saveCoordinator);
		this.storages.put(name, st);
		gen.bindStorage(st);
	}

	public String worldId() {
		return this.worldId;
	}

	/** 2026-10-22：指令只读访问（/mitewitchhut）。 */
	public MiteStructureGenerator templeGenerator() {
		return this.temple;
	}

	public long seed() {
		return this.seed;
	}

	public MiteBiomeSampler.WorldType worldType() {
		return this.worldType;
	}

	public MiteStructureWorld world() {
		return this.world;
	}

	/** R196 ain.a(world,x,y,z): nearest valid prepared start, otherwise ring candidates. */
	public MiteStructureCoord nearestStronghold(int x, int y, int z) {
		this.lock.lock();
		try {
			return MiteStrongholdProximity.nearest(this.world, this.stronghold, x, y, z);
		} finally {
			this.lock.unlock();
		}
	}

	/**
	 * Non-blocking stronghold proximity query for the server tick. Structure population may
	 * synchronously request chunks while holding the owner lock; the tick must never wait on
	 * that lock. A busy owner conservatively reports no proximity bonus for this tick.
	 */
	public MiteStructureCoord tryNearestStronghold(int x, int y, int z) {
		if (!this.lock.tryLock()) return null;
		try {
			return MiteStrongholdProximity.nearest(this.world, this.stronghold, x, y, z);
		} finally {
			this.lock.unlock();
		}
	}

	/**
	 * 单所有者串行准备目标区块：顺序 Mineshaft→Village→Stronghold→Temple（canonical {@code aet:295-299}）。
	 * 任一身份/种子/生成失败抛错（调用方须在写区块/发布 pending 前处理）；本方法不修改任何地形数组。
	 */
	public void prepare(int cx, int cz) {
		this.lock.lock();
		try {
			this.mineshaft.prepare(this.world, cx, cz);
			this.village.prepare(this.world, cx, cz);
			this.stronghold.prepare(this.world, cx, cz);
			this.temple.prepare(this.world, cx, cz);
		} finally {
			this.lock.unlock();
		}
	}

	/**
	 * 生产准备入口（canonical {@code aet:295-299}）：矿井+村庄+要塞+神庙，单所有者串行。
	 */
	public void prepareStructures(int cx, int cz) {
		this.lock.lock();
		try {
			this.mineshaft.prepare(this.world, cx, cz);
			this.village.prepare(this.world, cx, cz);
			this.stronghold.prepare(this.world, cx, cz);
			this.temple.prepare(this.world, cx, cz);
		} finally {
			this.lock.unlock();
		}
	}

	/** Canonical structure placement phase; caller owns the live world and RNG. */
	public boolean populate(MiteStructurePlacementWorld placement, java.util.Random random, int cx, int cz) {
		this.lock.lock();
		try {
			boolean generated = false;
			for (MiteStructureGenerator gen : new MiteStructureGenerator[] { this.mineshaft, this.village, this.stronghold, this.temple }) {
				generated |= gen.populate(this.world, placement, random, cx, cz);
			}
			return generated;
		} finally {
			this.lock.unlock();
		}
	}

	/**
	 * 生产放置入口：canonical {@code aet:461-466} 顺序与同一 populationRandom（矿井→村庄→要塞→神庙）。
	 * 返回 {@code aet:460 var11} = **村庄**是否放置（供后续湖泊抑制 {@code aet:469}）。
	 */
	public boolean populateStructures(MiteStructurePlacementWorld placement, java.util.Random random, int cx, int cz) {
		this.lock.lock();
		try {
			this.mineshaft.populate(this.world, placement, random, cx, cz);
			boolean village = this.village.populate(this.world, placement, random, cx, cz);
			this.stronghold.populate(this.world, placement, random, cx, cz);
			this.temple.populate(this.world, placement, random, cx, cz);
			return village;
		} finally {
			this.lock.unlock();
		}
	}

	public MiteStructureGenerator generator(String name) {
		switch (name) {
			case "Mineshaft":
				return this.mineshaft;
			case "Village":
				return this.village;
			case "Stronghold":
				return this.stronghold;
			case "Temple":
				return this.temple;
			default:
				throw new IllegalArgumentException("MiteStructurePreparationService: unknown structure " + name);
		}
	}

	public MiteStructureStorage storage(String name) {
		MiteStructureStorage st = this.storages.get(name);
		if (st == null) {
			throw new IllegalArgumentException("MiteStructurePreparationService: unknown structure " + name);
		}
		return st;
	}

	/** 持久化四份已审存储（失败传播，不吞错覆盖空文件）。 */
	public void save() {
		this.lock.lock();
		try {
			for (MiteStructureGenerator gen : new MiteStructureGenerator[] { this.mineshaft, this.village, this.stronghold, this.temple }) {
				gen.saveStore();
			}
		} finally {
			this.lock.unlock();
		}
	}

	/** 关闭四份存储（下次 prepare 自动 reopen；不隐式写盘）。 */
	public void close() {
		this.lock.lock();
		try {
			for (MiteStructureGenerator gen : new MiteStructureGenerator[] { this.mineshaft, this.village, this.stronghold, this.temple }) {
				gen.closeStore();
			}
		} finally {
			this.lock.unlock();
		}
	}
}
