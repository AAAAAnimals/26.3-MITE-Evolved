package com.mite.content;

/** ait/aiv/ain放置期世界契约；id/metadata保留R196表达，由集中现代适配器转换。 */
public interface MiteStructurePlacementWorld {
	/** agz/agx -> ait:650-654; facing is in coord-base-mode 2 and must be transformed. */
	default void fortressChest(java.util.Random random, int x, int y, int z, int rolls, String facing, int orientation) {
		throw new UnsupportedOperationException("R196 fortress chest loot/placement adapter required");
	}
	/** R196 ahb:59-63: place ID52 and configure its tile entity as Blaze. */
	default void fortressBlazeSpawner(int x, int y, int z) {
		throw new UnsupportedOperationException("R196 fortress Blaze spawner adapter required");
	}
	/** R196 agv:92-95: immediate flowing-lava update using the population Random. */
	default void fortressLavaImmediately(java.util.Random random, int x, int y, int z) {
		throw new UnsupportedOperationException("R196 agv immediate lava update is not adapted");
	}
	int block(int x, int y, int z);
	boolean liquid(int x, int y, int z);
	void set(int x, int y, int z, int blockId, int metadata, int flags);
	/** ait:690-696 / xk:37-70, no Random consumed; only lower position is clipped. */
	default void villageDoor(int x, int y, int z, int metadata) {
		throw new UnsupportedOperationException("canonical village door helper required");
	}
	default int dayOfWorld() { throw new UnsupportedOperationException("world day required"); }
	default boolean opaqueCube(int x, int y, int z) { throw new UnsupportedOperationException("canonical aqz.t required"); }
	default void torchWithDefaultMetadata(int x, int y, int z) { throw new UnsupportedOperationException("canonical torch placement required"); }
	/** agi.generateStructureChestContents：包含附魔书抽样、3+nextInt(4)、矿车及loot消费原顺序。 */
	default boolean mineshaftChest(java.util.Random random, int x, int y, int z, int coordBaseMode, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("canonical mineshaft chest loot required");
	}
	default void spawnChestMinecart() { throw new UnsupportedOperationException("chest minecart spawn adapter required"); }
	default void caveSpiderSpawner(int x, int y, int z) { throw new UnsupportedOperationException("spawner adapter required"); }
	/** R196 aic:112-124: ID52 spawner with its mob set to Silverfish. */
	default void silverfishSpawner(int x, int y, int z) { throw new UnsupportedOperationException("R196 silverfish spawner required"); }
	default int topSolid(int x, int z) { throw new UnsupportedOperationException("abw.i height required"); }
	default int providerAverageGroundLevel() { throw new UnsupportedOperationException("world provider ground level required"); }
	/**
	 * canonical {@code ait:640-661} 的宝箱放置：{@code getDefaultMetadataAdjustedForCoordBaseMode(direction, g)}
	 * 把局部朝向按坐标基模式旋转；且**目标位置已是同类宝箱时直接返回 false**（不放置、不抽内容）。
	 */
	default boolean witchHutChest(java.util.Random random, int x, int y, int z, int rolls,
			MiteStructureBoundingBox clip, int coordBaseMode) {
		return witchHutChest(random, x, y, z, rolls, clip);
	}

	default boolean witchHutChest(java.util.Random random, int x, int y, int z, int rolls, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("ahp chest table and SOUTH-facing placement required");
	}
	/** R196 aji:137-146: iron chest at relative (5,1,5), SOUTH facing, store loot table, 3+nextInt(6) rolls. */
	default void villageStoreChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 village store iron chest required");
	}
	/**
	 * R196 {@code ait.generateStructureChestContents:634-661}（神庙 ahl/ahm）。
	 *
	 * <p>调用方须在**进入本方法前**完成 canonical 调用点顺序的两项随机消费：先
	 * {@code yc.bY.b(random)}（返回 {@code book}）再 {@code 2 + nextInt(5)}（{@code rolls}），因为它们是
	 * {@code generateStructureChestContents} 的实参、先于方法体内的裁剪判断。
	 * {@code facingMetadata} 为 {@code ank.getMetadataForDirectionFacing(0, direction.adjustForCoordBaseMode(g))} 结果（2=N,3=S,4=W,5=E）。
	 * 方法体内：裁剪通过且原方块非箱子时放箱子，然后按 {@code mk.generateChestContents}（含 artifact 前置消费）。返回是否放置。
	 */
	default boolean templeChest(java.util.Random random, int x, int y, int z, int facingMetadata,
			MiteUnderworldLoot.BookRoll book, java.util.List<MiteStructureChestLoot.Entry> baseTable,
			int rolls, float[] artifactChances, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 temple chest required");
	}
	/**
	 * R196 {@code ait.a(world,bb,random,x,y,z,metadata,table,count):663-688}：神庙发射器陷阱。
	 * {@code metadata} 为坐标基调整后的发射器 metadata(0=DOWN,1=UP,2=N,3=S,4=W,5=E)。返回是否放置。
	 */
	default boolean templeDispenser(java.util.Random random, int x, int y, int z, int metadata,
			java.util.List<MiteStructureChestLoot.Entry> table, int count, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 temple dispenser required");
	}
	/** R196 aif:138-150: stronghold chest (id54) with the stronghold loot table; the book then the rolls are drawn inside. */
	default void strongholdChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 stronghold chest required");
	}
	/** R196 ahw:106-126: chest-corridor chest (id54, WEST facing, 2+nextInt(2) rolls). */
	default void strongholdCorridorChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 stronghold chest corridor required");
	}
	/**
	 * R196 aia:133-162: library chest (id54), 1+nextInt(4) rolls, NORTH or WEST facing, library table.
	 *
	 * <p>{@code artifactChances} 即 canonical aia:133 的 {@code float[]{0.5F}}：**同一次 place 内两箱传同一数组**，
	 * 首箱 {@code mk:56-59} 成功取到神器时把数组清零，故同一次放置的第二箱概率为 0；数组**不跨 place 持久化**。
	 * 调用方不得每箱新建数组（A01-015），方法实现也不得复制该数组。
	 */
	default void strongholdLibraryChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip,
			boolean west, float[] artifactChances) {
		throw new UnsupportedOperationException("R196 stronghold library chest required");
	}
	default void witch(double x, double y, double z) { throw new UnsupportedOperationException("tv initialization and spawn required"); }
}
