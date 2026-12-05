package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** R196 aoz.updateTick and arj/aoz removal: metadata bit 8 is independent of distance. */
public final class MiteLeafDecay {
	public static final BooleanProperty CHECK = BooleanProperty.create("mite_check_decay");
	// aoz.c is shared by all four subtypes, including the unloaded-region fallback.
	private static final int[] WORK = new int[32 * 32 * 32];
	private static final ThreadLocal<Integer> DECORATING = ThreadLocal.withInitial(() -> 0);
	public static void beginDecoration() { DECORATING.set(DECORATING.get() + 1); }
	public static void endDecoration() {
		int depth = DECORATING.get() - 1;
		if (depth == 0) DECORATING.remove();
		else if (depth > 0) DECORATING.set(depth);
		else throw new IllegalStateException("Unbalanced leaf decoration scope");
	}

	private MiteLeafDecay() {}
	public static boolean leaves(BlockState s) {
		return s.is(Blocks.OAK_LEAVES) || s.is(Blocks.SPRUCE_LEAVES)
				|| s.is(Blocks.BIRCH_LEAVES) || s.is(Blocks.JUNGLE_LEAVES);
	}
	public static boolean log(BlockState s) {
		return s.is(Blocks.OAK_LOG) || s.is(Blocks.SPRUCE_LOG)
				|| s.is(Blocks.BIRCH_LOG) || s.is(Blocks.JUNGLE_LOG);
	}
	private static int index(int x, int y, int z) { return (x + 16) * 1024 + (y + 16) * 32 + z + 16; }
	public static void removed(ServerLevel level, BlockPos pos, BlockState previous) {
		// aoz:65 excludes the decorator, unlike arj's log-removal callback.
		if (leaves(previous) && DECORATING.get() > 0) return;
		// arj:13-30 marks radius 4 after log removal; aoz:64-81 marks radius 1 after leaf removal.
		// adr.setBlockIDWithMetadata:905-912 calls removal for replacements, not only destroyBlock.
		int radius = log(previous) ? 4 : leaves(previous) ? 1 : 0;
		if (radius == 0 || !level.hasChunksAt(pos.offset(-radius-1, -radius-1, -radius-1),
				pos.offset(radius+1, radius+1, radius+1))) return;
		for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++)
			for (int z = -radius; z <= radius; z++) {
				BlockPos p = pos.offset(x, y, z);
				BlockState s = level.getBlockState(p);
				if (leaves(s) && !s.getValue(CHECK)) level.setBlock(p, s.setValue(CHECK, true), 4);
			}
	}
	public static void tick(ServerLevel level, BlockPos pos, BlockState state) {
		if (!state.getValue(CHECK) || state.getValue(LeavesBlock.PERSISTENT)) return;
		// aoz:97-166 deliberately reuses its work buffer if the region is unavailable.
		if (level.hasChunksAt(pos.offset(-5, -5, -5), pos.offset(5, 5, 5))) {
		for (int x = -4; x <= 4; x++) for (int y = -4; y <= 4; y++) for (int z = -4; z <= 4; z++) {
			BlockState s = level.getBlockState(pos.offset(x, y, z));
			WORK[index(x,y,z)] = log(s) ? 0 : leaves(s) ? -2 : -1;
		}
		for (int distance = 1; distance <= 4; distance++) {
			for (int x = -4; x <= 4; x++) for (int y = -4; y <= 4; y++) for (int z = -4; z <= 4; z++) {
				int i = index(x,y,z);
				if (WORK[i] != distance - 1) continue;
				spread(i-1024, distance); spread(i+1024, distance);
				spread(i-32, distance); spread(i+32, distance);
				spread(i-1, distance); spread(i+1, distance);
			}
		}
		}
		if (WORK[index(0,0,0)] >= 0) level.setBlock(pos, state.setValue(CHECK, false), 4);
		else {
			// aoz.java:224-241: player-placed drops nothing; swamp suppresses half;
			// sapling 1%, else stick 5%, else oak fruit 0.5% or jungle fruit 0.5%.
			// Each success returns, so the three pools are mutually exclusive.
			mite$decayDrop(level, pos, state);
			level.removeBlock(pos, false);
		}
	}

	/** aoz.java:224-241 decay drop chain. */
	private static void mite$decayDrop(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getValue(LeavesBlock.PERSISTENT)) return;
		var random = level.getRandom();
		boolean swamp = mite$biomeIs(level, pos, MiteBiomeSampler.SWAMPLAND, MiteBiomeSampler.SWAMP_RIVER);
		if (swamp && random.nextInt(2) == 0) return;
		boolean jungle = mite$biomeIs(level, pos, MiteBiomeSampler.JUNGLE, MiteBiomeSampler.JUNGLE_HILLS,
				MiteBiomeSampler.JUNGLE_RIVER);
		Item sapling = state.is(Blocks.OAK_LEAVES) ? Items.OAK_SAPLING
				: state.is(Blocks.SPRUCE_LEAVES) ? Items.SPRUCE_SAPLING
				: state.is(Blocks.BIRCH_LEAVES) ? Items.BIRCH_SAPLING
				: state.is(Blocks.JUNGLE_LEAVES) ? Items.JUNGLE_SAPLING : null;
		if (sapling != null && random.nextFloat() < 0.01F) {
			Block.popResource(level, pos, new net.minecraft.world.item.ItemStack(sapling));
			return;
		}
		if (random.nextFloat() < 0.05F) {
			Block.popResource(level, pos, new net.minecraft.world.item.ItemStack(Items.STICK));
			return;
		}
		if (state.is(Blocks.OAK_LEAVES) && random.nextFloat() < 0.005F) {
			Item fruit = jungle ? BuiltInRegistries.ITEM.getOptional(
					Identifier.fromNamespaceAndPath("mite", "orange")).orElse(Items.APPLE) : Items.APPLE;
			Block.popResource(level, pos, new net.minecraft.world.item.ItemStack(fruit));
		} else if (state.is(Blocks.JUNGLE_LEAVES) && random.nextFloat() < 0.005F) {
			Item fruit = BuiltInRegistries.ITEM.getOptional(
					Identifier.fromNamespaceAndPath("mite", "banana")).orElse(Items.STICK);
			Block.popResource(level, pos, new net.minecraft.world.item.ItemStack(fruit));
		}
	}
	/**
	 * R196 {@code aoz.updateTick:174-194}（windfall 分支）。
	 *
	 * <p><b>求值顺序（必须保留）</b>：{@code aoz:175} 的
	 * {@code chance_in_100[++RNG.random_number_index + (int)total_time & 32767]} 位于 {@code &&} 左侧，
	 * **先于** {@code aoz:176 !wasPlaced(metadata)} 求值 —— 玩家放置的树叶（现代 {@link LeavesBlock#PERSISTENT}
	 * ↔ R196 metadata bit 4，{@code aoz.wasPlaced:219-221}）**仍会消费一次全局游标**后短路。
	 * 故 PERSISTENT 门必须置于 {@code chanceIn100} 消费**之后**。
	 */
	public static void windfall(ServerLevel level, BlockPos pos, BlockState state, net.minecraft.util.RandomSource random) {
		if (!leaves(state)) return;

		// R196 aoz:175：全局游标 `chance_in_100[++random_number_index + (int)total_time & 32767]`
		// （**+total_time 在掩码前相加**，故用未掩码的 incrementIndex()）。
		MiteRngTables rng = MiteRngTables.shared(level);
		int totalTime = (int) level.getGameTime();

		if (!rng.chanceIn100[(rng.incrementIndex() + totalTime) & 32767]) return;

		// R196 aoz:176 `!wasPlaced(metadata)`（metadata bit 4）↔ 现代 `LeavesBlock.PERSISTENT`（玩家放置）。
		if (state.getValue(LeavesBlock.PERSISTENT)) return;

		// R196 aoz:177 `!fast_forwarding || chance_in_32[++index & 32767]`：仅回补期消费 chance_in_32。
		if (MiteFastForwarding.isFastForwarding(level) && !rng.chanceIn32[rng.nextIndex()]) return;
		if (random.nextInt(500) != 0) return;
		// R196 aoz:179：沼泽门（第二次随机抽取）。
		// aoz:179-190：`par1World.a(x,z).isSwampBiome()` / `isJungleBiome()` —— 必须用 R196 逐列群系
		// （MiteBiomeColumns 256 列），现代 `level.getBiome` 返回的是 mite:swampland 等自定义键，直接用 Biomes.SWAMP
		// 判定恒 false（SF-0008 的根因）。
		boolean swamp = mite$biomeIs(level, pos, MiteBiomeSampler.SWAMPLAND, MiteBiomeSampler.SWAMP_RIVER);
		boolean jungle = mite$biomeIs(level, pos, MiteBiomeSampler.JUNGLE, MiteBiomeSampler.JUNGLE_HILLS,
				MiteBiomeSampler.JUNGLE_RIVER);
		if (swamp && random.nextInt(2) == 0) return;
		Item item = Items.STICK;
		if (state.is(Blocks.OAK_LEAVES) && random.nextInt(3) > 0) {
			item = jungle ? BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "orange")).orElse(Items.APPLE)
					: Items.APPLE;
		} else if (state.is(Blocks.JUNGLE_LEAVES) && random.nextInt(3) > 0) {
			item = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "banana")).orElse(Items.STICK);
		}
		// aqz:1303 precedes dropBlockAsItem_do:1367, even with doTileDrops=false.
		// chance=1.0F always succeeds but still consumes the world nextFloat.
		random.nextFloat();
		if (!level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS)) return;
		// R196 aoz:193 → aqz:1368 `dropBlockAsItem_do` → BlockBreakInfo.createEntityItem:347-352：
		// 落点用**世界随机**抽 **3 次 `nextFloat()`**（默认掉落箱 = 单位立方体绕中心 `scale(0.5)`
		// （BlockBreakInfo:25 + asx:309-320）⇒ 每轴 U(0.25, 0.75)），顺序 x→y→z；windfall 再把初速清零
		// （aqz:1376-1378 `entity_item.x = y = z = 0.0`）。此处 `random` 即随机刻传入的世界随机
		// （canonical `js:871` 传 `this.s`）⇒ 与 canonical **同一 RNG 流、同样 +3 次消费**（O-178 #4 ①）。
		double dropX = pos.getX() + random.nextFloat() * 0.5 + 0.25;
		double dropY = pos.getY() + random.nextFloat() * 0.5 + 0.25;
		double dropZ = pos.getZ() + random.nextFloat() * 0.5 + 0.25;
		net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, dropX,
				dropY, dropZ, new ItemStack(item));
		drop.setDeltaMovement(0.0, 0.0, 0.0);   // aqz:1376-1378：windfall 初速清零（现代构造器本会给 ±0.1 漂移）
		drop.setPickUpDelay(10);                // aqz:1369 `entity_item.b = 10`（SF-0012：先前未设拾取延迟）
		level.addFreshEntity(drop);
	}
	/** R196 逐列群系判定（`aoz:179`/`:187`）；无列数据时回退现代群系名。 */
	private static boolean mite$biomeIs(ServerLevel level, BlockPos pos, int... ids) {
		var key = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level.getChunkAt(pos))
				.getAttached(MiteBiomeColumns.TYPE) == null ? null
				: MiteBiomeSource.keyFor(((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level.getChunkAt(pos))
						.getAttached(MiteBiomeColumns.TYPE).get((pos.getX() & 15) + (pos.getZ() & 15) * 16));
		if (key == null) key = level.getBiome(pos).unwrapKey().orElse(null);
		for (int id : ids) if (MiteBiomeSource.keyFor(id).equals(key)) return true;
		return false;
	}

	private static void spread(int i, int distance) { if (WORK[i] == -2) WORK[i] = distance; }
}
