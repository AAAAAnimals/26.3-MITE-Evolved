package com.mite.content;

import java.util.Random;

/**
 * S1-066 结构准备：结构生成器基类（canonical {@code aer} seed 循环 + {@code ain} 准备保存；STR-PREP-03 强化为 owned 存储）。
 *
 * <p>{@link #prepare} = canonical {@code aer.a(ado,abw,cx,cz,byte[]):9-29}（双 {@code nextLong}，来源 ±8，{@code setSeed(v1^v2^worldSeed)}）。
 * {@link #prepareSource} = canonical {@code ain.a(abw,sx,sz,tx,tz,byte[]):12-34}（final，不读 byte[]）：**先消费一次 {@code nextInt()}**，再判定/构造/保存。
 *
 * <p>存储 = 世界身份 + 结构名的 {@link MiteStructureStore}（{@code ain.d} HashMap 语义）。可用 {@link #bindStorage} 绑定
 * {@link MiteStructureStorage}（owned 离线磁盘，关闭重开）；否则使用基于 {@link MiteStructureWorld#worldId()} 的内存 store。
 * 单所有者串行；每生成器实例独占 {@link Random}。
 */
public abstract class MiteStructureGenerator {
	protected final Random random = new Random();
	protected int randomNumberIndex; // canonical aer.random_number_index（保留字段语义；结构判定未用）
	private MiteStructureStore store;
	private MiteStructureStorage storage;

	public abstract String name();

	protected abstract boolean canSpawn(MiteStructureWorld world, int cx, int cz);

	protected abstract MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz);

	protected boolean isGenAllowedInBiome(MiteStructureWorld world, int cx, int cz) {
		return true;
	}

	/** 绑定 owned 离线存储（世界身份+结构名）；loadStarts 时打开。 */
	public void bindStorage(MiteStructureStorage storage) {
		this.storage = storage;
	}

	public MiteStructureStore store() {
		return this.store;
	}

	/**
	 * canonical {@code ain.a(abw):141-167} 的 owned 等价：首次调用建立/载入 store；
	 * **每次调用都校验当前世界身份与结构名**（拒绝跨世界/跨结构的既有 store 或绑定）。
	 */
	protected void loadStarts(MiteStructureWorld world) {
		String expectedWorld = world.worldId();
		String expectedName = this.name();
		if (this.storage != null) {
			if (!this.storage.worldId().equals(expectedWorld)) {
				throw new IllegalStateException("MiteStructureGenerator: storage world '" + this.storage.worldId() + "' != generator world '" + expectedWorld + "'");
			}
			if (!this.storage.structureName().equals(expectedName)) {
				throw new IllegalStateException("MiteStructureGenerator: storage structure '" + this.storage.structureName() + "' != generator '" + expectedName + "'");
			}
			if (this.store == null) {
				this.store = this.storage.open();
			}
		} else if (this.store == null) {
			this.store = new MiteStructureStore(expectedWorld, expectedName);
		}
		if (!this.store.worldId().equals(expectedWorld) || !this.store.structureName().equals(expectedName)) {
			throw new IllegalStateException("MiteStructureGenerator: store identity '" + this.store.worldId() + "/" + this.store.structureName() + "' != generator '" + expectedWorld + "/" + expectedName + "'");
		}
	}

	/** 持久化到绑定的 owned 存储（无绑定或未 open 则 no-op；未 open 表示本世界尚无内容可存）。 */
	public void saveStore() {
		if (this.storage != null && this.storage.isOpen()) {
			this.storage.save();
		}
	}

	/** 关闭绑定的 owned 存储并按需重新打开（simulate close/reopen）。 */
	public void closeStore() {
		if (this.storage != null) {
			this.storage.close();
			this.store = null;
		}
	}

	/** canonical {@code aer.a(ado,abw,cx,cz,byte[]):9-29}。 */
	public void prepare(MiteStructureWorld world, int cx, int cz) {
		if (!this.isGenAllowedInBiome(world, cx, cz)) {
			return;
		}
		int range = 8;
		long seed = world.worldSeed();
		this.random.setSeed(seed);
		long r1 = this.random.nextLong();
		long r2 = this.random.nextLong();
		for (int sx = cx - range; sx <= cx + range; sx++) {
			for (int sz = cz - range; sz <= cz + range; sz++) {
				if (this.isGenAllowedInBiome(world, sx, sz)) {
					long v1 = sx * r1;
					long v2 = sz * r2;
					this.random.setSeed(v1 ^ v2 ^ seed);
					this.randomNumberIndex = (int) (v1 ^ v2 ^ seed) & 32767;
					this.prepareSource(world, sx, sz);
				}
			}
		}
	}

	/** canonical {@code ain.a(abw,sx,sz,tx,tz,byte[]):12-34}。 */
	protected void prepareSource(MiteStructureWorld world, int sx, int sz) {
		this.loadStarts(world);
		if (!this.store.contains(sx, sz)) {
			this.random.nextInt(); // canonical this.b.nextInt()（无条件消费）
			if (this.canSpawn(world, sx, sz)) {
				MiteStructureStart start = this.createStart(world, sx, sz);
				this.store.put(sx, sz, start);
			}
		}
	}

	/** ain.a(abw,Random,cx,cz):36-50。严格保留+8裁剪区、HashMap顺序及同一Random。 */
	public boolean populate(MiteStructureWorld source, MiteStructurePlacementWorld world, Random populationRandom, int cx, int cz) {
		loadStarts(source);
		int x = (cx << 4) + 8, z = (cz << 4) + 8;
		boolean generated = false;
		for (MiteStructureStart start : store.view().values()) {
			if (start.isValid() && start.boundingBox().intersects2D(x, z, x + 15, z + 15)) {
				start.place(world, populationRandom, new MiteStructureBoundingBox(x, z, x + 15, z + 15));
				generated = true;
				// ain:46 / 165-168: snapshot this start and mark dirty; the world-save flush writes disk.
				store.update(start.chunkX(), start.chunkZ(), start);
			}
		}
		return generated;
	}
}
