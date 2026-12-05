package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code acu.a:128-310} biome vegetation features that run after the tree phase
 * (trees and the plains giant oak are handled by {@link MiteNaturalTrees}). Kept in the
 * canonical order so the shared decoration Random stays aligned for later features.
 *
 * <p><b>Coverage（B roll10 实核）</b>：{@code acu.a:128-310} **全段已实现** —— huge mushroom (J)、
 * flowers (A)、tall grass (B)、dead bush (C)、waterlily (y)、surface/subterranean mushrooms (t/s)、
 * reeds (v, 220-234)、pumpkin (afs, 236-241)、cactus (w, 243-248)、berry bushes (bush_gen, 250-258)、
 * liquid springs (afw, 260-269，含 3×3 邻区 mycelium 提前 return 与 underworld y-offset)。
 * 树木段 {@code acu.a:86-126} 见 {@link MiteNaturalTrees}；群系覆写（{@code acq.a:230-232} 蠹虫石、
 * {@code acx} 绿宝石、{@code acw} 沙漠井、{@code adc} 丛林藤）同见该类。
 * **未游戏验证**（世界生成需实测）。
 */
public final class MiteBiomeDecorator {
	private MiteBiomeDecorator() { }

	// canonical per-biome decorator counts (acu base + acp/acw/adc/add/adf/acz/adi/adj overrides).
	private static int flowers(int id) { // A
		return switch (id) {
			case 1 -> 4;      // adf Plains
			case 6 -> 1;  // adi Swampland; adh river biomes retain base counts
			case 21, 22 -> 6; // adc Jungle
			case 0, 10 -> 2; // ade inherits acu.A = 2
			default -> 2;
		};
	}
	private static int grass(int id) { // B
		return switch (id) {
			case 1 -> 10;     // adf Plains
			case 4, 18 -> 2;  // acz Forest
			case 5, 19 -> 1;  // adj Taiga
			case 6 -> 1;  // adi Swampland
			case 21, 22 -> 25; // adc Jungle
			case 0, 10 -> 1; // ade inherits acu.B = 1
			default -> 1;
		};
	}
	private static int deadBush(int id) { // C
		return switch (id) {
			case 2, 17 -> 2; // acw Desert family
			case 6 -> 1;     // adi Swampland
			case 16 -> 0;        // acp Beach
			default -> 0;
		};
	}
	private static int waterlily(int id) { // y
		return id == 6 ? 4 : 0; // adi Swampland
	}
	private static int surfaceMushrooms(int id) { // surface_mushrooms_per_chunk
		return switch (id) {
			case 4, 18 -> 2;   // acz Forest
			case 6 -> 8;   // adi Swampland
			case 0, 10 -> 0;   // Ocean family
			default -> 0;
		};
	}
	/** aff.java:15 取 {@code this.block.getPatchSize(biome)}；ane.java:31-34 = swamp ? 16 : 32。 */
	private static int flowerPatchSize(WorldGenLevel level, boolean underworld, int x, int z) {
		Integer biome = underworld ? MiteBiomeSampler.UNDERWORLD : new MiteLakeWorldAdapter(level).canonicalBiomeId(x, z);
		if (biome == null) throw new IllegalStateException("Missing canonical biome at flower patch: " + x + "," + z);
		return swamp(biome) ? 16 : 32;
	}

	private static boolean swamp(int id) { return id == 6 || id == 25; }
	private static boolean jungle(int id) { return id == 21 || id == 22 || id == 24; }

	public static void decorate(WorldGenLevel level, Random random, int biome, int originX, int originZ) {
		decorate(level, random, biome, originX, originZ, false);
	}

	/**
	 * canonical {@code acu.a:128-310} 植被段。
	 *
	 * <p>{@code underworld=true}（canonical {@code BiomeGenUnderworld.a} → {@code super.a} → {@code acu.a}）：
	 * ① 地下蘑菇段走 {@code acu.a:194-203} 的**单次尝试后 break** 分支；
	 * ② 液体泉 y 取 {@code var4 + abw.underworld_y_offset}（120）；
	 * ③ 洞穴网络 stub 恒为 null（{@code js.getMapGenCaveNetwork:1802-1810} 仅对 {@code aet} 主世界区块提供者返回非空，
	 *    {@code ChunkProviderUnderworld} 非 {@code aet}）。
	 */
	public static void decorate(WorldGenLevel level, Random random, int biome, int originX, int originZ, boolean underworld) {
		// acu.a:128-132 huge mushroom (u = afl), J default 0.
		// (J > 0 is not set by any biome override in this port's scope.)
		// acu.a:134-149 flowers
		for (int i = 0, n = flowers(biome); i < n; i++) {
			int x = originX + random.nextInt(16) + 8;
			int y = random.nextInt(128);
			int z = originZ + random.nextInt(16) + 8;
			// aff.java:15 + ane.java:31-34：getPatchSize = swamp ? 16 : 32（两种花生成器同源）。
			patch(level, random, MiteBlocks.flower("dandelion"), 0, flowerPatchSize(level, underworld, x, z),
					underworld, x, y, z);
			if (random.nextInt(swamp(biome) ? 3 : 2) == 0) {
				x = originX + random.nextInt(16) + 8;
				y = random.nextInt(128);
				z = originZ + random.nextInt(16) + 8;
				int subtype = redFlowerSubtype(random, biome);
				// A01-025：canonical aff:22 → BlockFlowerMulti.canOccurAt:134-137 = isBiomeSuitable(world.a(x,z),metadata)
				// && super.canOccurAt(...)：**逐候选落点**都要复核群系。端口把该门放在
				// MiteFlowerBlock.canSurvive → mite$r196BiomeSuitable（WorldGenLevel 分支也已复核逐列群系）；
				// 子类型由方块注册名反查，与 redFlower(subtype) 一一对应，无需再传 metadata。
				if (subtype >= 0) patch(level, random, redFlower(subtype), 0,
						flowerPatchSize(level, underworld, x, z), underworld, x, y, z);
			}
		}
		// acu.a:151-157 biome tall grass (e.b)
		for (int i = 0, n = grass(biome); i < n; i++) {
			int x = originX + random.nextInt(16) + 8;
			int y = random.nextInt(128);
			int z = originZ + random.nextInt(16) + 8;
			grassPatch(level, random, biome, x, y, z);
		}
		// acu.a:159-164 dead bush
		for (int i = 0, n = deadBush(biome); i < n; i++) {
			int x = originX + random.nextInt(16) + 8;
			int y = random.nextInt(128);
			int z = originZ + random.nextInt(16) + 8;
			deadBushPatch(level, random, x, y, z);
		}
		// acu.a:166-176 waterlily (x = adm)
		for (int i = 0, n = waterlily(biome); i < n; i++) {
			int x = originX + random.nextInt(16) + 8;
			int z = originZ + random.nextInt(16) + 8;
			int y = random.nextInt(128);
			while (y > 0 && level.getBlockState(new BlockPos(x, y - 1, z)).isAir()) y--;
			waterlilyPatch(level, random, x, y, z);
		}
		// acu.a:178-192 surface mushrooms (t = red mushroom)
		for (int i = 0, n = surfaceMushrooms(biome); i < n; i++) {
			if (random.nextInt(6) == 0) {
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				int y = random.nextInt(128);
				mushroomPatch(level, random, Blocks.RED_MUSHROOM, underworld, x, y, z);
			}
		}
		if (random.nextInt(6) == 0) {
			int x = originX + random.nextInt(16) + 8;
			int y = random.nextInt(128);
			int z = originZ + random.nextInt(16) + 8;
			mushroomPatch(level, random, Blocks.RED_MUSHROOM, underworld, x, y, z);
		}
		// acu.a:194-218 subterranean mushrooms (s = brown mushroom)
		if (underworld) {
			// canonical acu.a:195-202：isUnderworld() 分支——一次 nextInt(4) 判定后立即 break（x,y,z 顺序）。
			if (random.nextInt(4) == 0) {
				int x = originX + random.nextInt(16) + 8;
				int y = random.nextInt(128);
				int z = originZ + random.nextInt(16) + 8;
				mushroomPatch(level, random, Blocks.BROWN_MUSHROOM, underworld, x, y, z);
			}
		} else {
			for (int i = 0; i < 4; i++) {
				if (random.nextInt(4) == 0) {
					int x = originX + random.nextInt(16) + 8;
					int y = random.nextInt(32) + 48;
					int z = originZ + random.nextInt(16) + 8;
					mushroomPatch(level, random, Blocks.BROWN_MUSHROOM, underworld, x, y, z);
				}
				if (random.nextInt(4) == 0) {
					int x = originX + random.nextInt(16) + 8;
					int y = random.nextInt(128);
					int z = originZ + random.nextInt(16) + 8;
					mushroomPatch(level, random, Blocks.BROWN_MUSHROOM, underworld, x, y, z);
				}
			}
		}
		// acu.a:220-234 reeds (v = aft) when biome temperature >= 0.3
		if (temperature(biome) >= 0.3F) {
			for (int i = 0, n = reeds(biome); i < n; i++) {
				int x = originX + random.nextInt(16) + 8;
				int z = originZ + random.nextInt(16) + 8;
				int y = random.nextInt(128);
				reedsPatch(level, random, x, y, z);
			}
			for (int i = 0; i < 10; i++) {
				reedsPatch(level, random, originX + random.nextInt(16) + 8, random.nextInt(128), originZ + random.nextInt(16) + 8);
			}
		}
		// acu.a:236-241 pumpkin (afs), 1/32
		if (random.nextInt(32) == 0) {
			pumpkinPatch(level, random, originX + random.nextInt(16) + 8, random.nextInt(128), originZ + random.nextInt(16) + 8);
		}
		// acu.a:243-248 cactus (w = aez)
		for (int i = 0, n = cactus(biome); i < n; i++) {
			cactusPatch(level, random, originX + random.nextInt(16) + 8, random.nextInt(128), originZ + random.nextInt(16) + 8);
		}
		// acu.a:250-258 berry bushes (bush_gen)
		int bushPatches = bushTenths(biome) / 10 + (random.nextInt(10) < bushTenths(biome) % 10 ? 1 : 0);
		for (int i = 0; i < bushPatches; i++) {
			bushPatch(level, random, originX + random.nextInt(16) + 8, random.nextInt(128), originZ + random.nextInt(16) + 8);
		}
		// acu.a:260-269 liquid springs (afw), 70 attempts, with cave-network stub suppression.
		// canonical：地下世界的区块提供者非 aet ⇒ getCaveNetworkStubAt 恒 null（js:1802-1814）。
		// canonical acu:260-269（K 恒 true，见 acu:46 且无任何 `K=false`）：装饰液体泉前先扫描 3×3 区块的
		// had_naturally_occurring_mycelium，命中即 world.decorating=false + return，**跳过液体泉整段及其随机消费**。
		if (nearbyNaturalMycelium(level, originX, originZ)) return;
		MiteOverworldChunkGenerator caveGenerator = !underworld
				&& level.getLevel().getChunkSource().getGenerator() instanceof MiteOverworldChunkGenerator generator
				? generator : null;
		for (int i = 0; i < 70; i++) {
			int x = originX + random.nextInt(16) + 8;
			int y = random.nextInt(random.nextInt(120) + 8);
			int z = originZ + random.nextInt(16) + 8;
			MiteCaveNetworkStub stub = caveGenerator == null ? null
					: caveGenerator.withGenerationContext(level.getSeed(), context -> context.getCaveNetworkStubAt(x >> 4, z >> 4));
			boolean preventWater = false, preventLava = false;
			if (stub != null) {
				if (stub.hasMycelium() || (!stub.allowsWater() && !stub.allowsLava()) || random.nextFloat() < 0.67F) continue;
				preventWater = !stub.allowsWater();
				preventLava = !stub.allowsLava();
			}
			boolean water;
			if (random.nextInt(32) + 16 < y) {
				if (preventWater) continue;
				water = true;
			} else if (random.nextFloat() < 0.95F) {
				if (preventLava) continue;
				water = false;
			} else {
				if (preventWater) continue;
				water = true;
			}
			spring(level, x, underworld ? y + MiteUnderworldChunkGenerator.UNDERWORLD_Y_OFFSET : y, z, water ? Blocks.WATER : Blocks.LAVA);
		}
	}

	/**
	 * canonical {@code acu:260-269}：{@code for chunk_dx/chunk_dz in -1..1} 取
	 * {@code getChunkFromBlockCoordsIfItExists(c + chunk_dx*16, d + chunk_dz*16)}，任一块区
	 * {@code getHadNaturallyOccurringMycelium()} 为真即中止装饰（跳过液体泉段）。
	 *
	 * <p>{@code hasChunk} 守卫与端口既有邻区读取（{@code MiteNetherWorldAdapter:212}）一致；
	 * {@code originX}/{@code originZ} 为用户传入的区块原点（{@code chunkX*16}）。
	 */
	private static boolean nearbyNaturalMycelium(WorldGenLevel level, int originX, int originZ) {
		int cx = originX >> 4;
		int cz = originZ >> 4;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				// O-056 修法 A：canonical acu:263 `getChunkFromBlockCoordsIfItExists` 取不到（未加载）即 null ⇒
				// 不计入；端口统一走 MiteChunkReadiness（写入半径 + 地形已写）。
				if (!MiteChunkReadiness.ready(level, (cx + dx) << 4, (cz + dz) << 4)) continue;
				var chunk = level.getChunk(cx + dx, cz + dz);
				if (chunk instanceof net.fabricmc.fabric.api.attachment.v1.AttachmentTarget target
						&& Boolean.TRUE.equals(target.getAttached(MiteChunkFlags.HAD_NATURALLY_OCCURRING_MYCELIUM))) {
					return true;
				}
			}
		}
		return false;
	}

	

	/** afw.generate: 3 stone sides + 1 air side, stone above and below. */
	private static void spring(WorldGenLevel level, int x, int y, int z, Block liquid) {
		BlockPos pos = new BlockPos(x, y, z);
		if (!level.getBlockState(pos.above()).is(Blocks.STONE) || !level.getBlockState(pos.below()).is(Blocks.STONE)) return;
		BlockState current = level.getBlockState(pos);
		if (!current.isAir() && !current.is(Blocks.STONE)) return;
		int stone = 0, air = 0;
		for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
			BlockState side = level.getBlockState(new BlockPos(x + d[0], y, z + d[1]));
			if (side.is(Blocks.STONE)) stone++;
			if (side.isAir()) air++;
		}
		if (stone == 3 && air == 1) {
			BlockState liquidState = liquid.defaultBlockState();
			level.setBlock(pos, liquidState, 2);
			MiteFluidTicks.mark(level, pos, liquidState); // afw 泉需标记后才会流动
			// afw:51-54：放置成功后**立即** updateTick（首轮横向流写在同一次装饰调用内生效）；
			// 现代 WorldGenRegion 期不能安全调用 ServerLevel 流体 tick，故按 canonical 的等价结果直写。
			MiteFluidTicks.springFirstUpdate(level, pos, liquid);
		}
	}

	private static int reeds(int id) { // E
		return switch (id) {
			case 2, 17 -> 50; // acw Desert family
			case 6 -> 10;     // adi Swampland
			case 16 -> 0;         // acp Beach
			default -> 0;
		};
	}
	private static int cactus(int id) { // F
		return switch (id) {
			case 2, 17 -> 10; // acw Desert family
			case 16 -> 0;         // acp Beach
			default -> 0;
		};
	}
	private static int bushTenths(int id) { // bush_patches_per_chunk_tenths
		return id == 4 || id == 18 ? 2 : 0; // acz Forest
	}

	/** aft: reed patch (20 attempts) adjacent to water. */
	static void reedsPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		for (int i = 0; i < 20; i++) {
			int xx = x + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(4) - random.nextInt(4);
			BlockPos pos = new BlockPos(xx, y, zz);
			if (level.isEmptyBlock(pos) && MiteSugarCanePlacement.hasAdjacentWater(level, pos.below())) {
				int height = 2 + random.nextInt(random.nextInt(3) + 1);
				for (int dy = 0; dy < height; dy++) {
					BlockPos cane = new BlockPos(xx, y + dy, zz);
					// canonical aft:10 `aqz.bc.canOccurAt(...)`（=`aqe.canOccurAt:54-56` = world.l(x,y+1,z) && world.c(...) && canBePlacedAt(...)）
					// ⇒ 世界生成期每格甘蔗还须「其上方一格见天」（现代 canSurvive 无此门；见 mainline-open §05）。
					if (level.isEmptyBlock(cane) && reedCanSeeSky(level, cane.above())
							&& MiteSugarCanePlacement.isLegalAt(level, cane)) {
						level.setBlock(cane, Blocks.SUGAR_CANE.defaultBlockState(), 2);
					}
				}
			}
		}
	}
	/** aqe.canOccurAt → abw.l → adr.d: compare with the opacity heightmap, not a SKY light sample. */
	static boolean reedCanSeeSky(WorldGenLevel level, BlockPos pos) {
		// Features run before INITIALIZE_LIGHT. Use the live R196 opacity height so foliage
		// still blocks the column, transparent decoration does not, and no light data is needed.
		int x = pos.getX();
		int z = pos.getZ();
		return MiteAiWorld.isWithinBlockDomain(level, x, z) && MiteChunkReadiness.ready(level, x, z)
				&& pos.getY() >= MiteAiWorld.surfaceHeight(level, x, z);
	}


	/** afs: pumpkin patch (64 attempts) on grass. */
	private static void pumpkinPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		for (int i = 0; i < 64; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			int metadata = random.nextInt(4);
			BlockPos pos = new BlockPos(xx, yy, zz);
			BlockState pumpkinState = MiteR196DirectionalPumpkinBlock.stateForMetadata(
					MiteBlocks.R196_DIRECTIONAL_PUMPKIN.defaultBlockState(), metadata);
			if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
					&& pumpkinState.canSurvive(level, pos)) {
				level.setBlock(pos, pumpkinState, 2);
			}
		}
	}

	/** aez: cactus column patch (10 attempts) with the R196 deterministic max height. */
	private static void cactusPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		for (int i = 0; i < 10; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			BlockPos pos = new BlockPos(xx, yy, zz);
			if (level.isEmptyBlock(pos)) {
				int height = MiteCactusGrowth.maxHeight(level.getLevel(), xx, yy - 1, zz);
				for (int dy = 0; dy < height; dy++) {
					BlockPos cane = new BlockPos(xx, yy + dy, zz);
					if (level.isEmptyBlock(cane) && Blocks.CACTUS.defaultBlockState().canSurvive(level, cane)) {
						level.setBlock(cane, Blocks.CACTUS.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	/** WorldGenPlants(aqz.bush): berry bush patch (64 attempts, early exit after 3). */
	private static void bushPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "blueberry_bush"));
		if (block == null) return;
		int placements = 0;
		for (int i = 0; i < 64; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			BlockPos pos = new BlockPos(xx, yy, zz);
			// R196 BlockBush.canBePlacedAt: valid soil below (BlockGrowingPlant) + biome + sky condition.
			// The port registers the bush as a plain block whose canSurvive is always true, so without the
			// soil check the patch scatters bushes in mid-air (floating green blocks above the forest).
			BlockState soil = level.getBlockState(pos.below());
			// R196 acu:256 setMetadata(BlockBush.getMetadataForBushWithBerries(0))：自然丛带果（growth=3）。
			BlockState bushState = block.defaultBlockState()
					.setValue(MiteBlueberryBushBlock.AGE, MiteBlueberryBushBlock.MAX_BERRY_GROWTH);
			if (level.isEmptyBlock(pos) && (soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT) || soil.is(Blocks.FARMLAND))
					&& MiteBlueberryBushBlock.canOccurAt(level, pos)
					&& bushState.canSurvive(level, pos)) {
				level.setBlock(pos, bushState, 2);
				if (++placements > 3 && random.nextInt(3) == 0) break;
			}
		}
	}

	/**
	 * {@code aff.java:14-29}（{@code BlockPatch.a}）：按尝试次数撒一片同种方块。
	 *
	 * <pre>
	 * aff:15  int attempts = block instanceof ane ? block.getPatchSize(biome) : 64;
	 * aff:17  for (int var6 = 0; var6 &lt; attempts; var6++) {
	 * aff:18     int var8 = par4 + rnd.nextInt(4) - rnd.nextInt(4);            // 先抽 y，两次 nextInt(4)
	 * aff:19     if (var8 &gt;= 0 &amp;&amp; var8 &lt;= 255) {                              // 越界则**不抽** x/z
	 * aff:20        int var7 = par3 + rnd.nextInt(8) - rnd.nextInt(8);
	 * aff:21        int var9 = par5 + rnd.nextInt(8) - rnd.nextInt(8);
	 * aff:22        if (world.c(var7, var8, var9) &amp;&amp; (!world.t.g || var8 &lt; 127)
	 * aff:22            &amp;&amp; block.canOccurAt(world, var7, var8, var9, metadata)) {
	 * aff:23           world.f(var7, var8, var9, this.a, this.metadata, 2);
	 * </pre>
	 *
	 * <p>{@code !world.t.g || var8 < 127} 是「无天空维度（下界/地下世界）里花只长在 127 以下」的
	 * canonical 门；端口用 {@code underworld} 承载 {@code provider.hasNoSky}。
	 *
	 * <p><b>A01-025</b>：{@code canOccurAt} 的群系门（{@code BlockFlowerMulti.canOccurAt:134-137} →
	 * {@code isBiomeSuitable(world.a(x,z),metadata)}）作用在**每个候选落点**（含 {@code ±8} 偏移后的
	 * {@code xx/zz}），因此不能只在中心点按群系挑子类型；端口此门由 {@code state.canSurvive} 内的
	 * {@code MiteFlowerBlock.mite$r196BiomeSuitable} 承担，且已覆盖 {@code WorldGenLevel}（生成期）。
	 * 本方法不含群系参数，故 RNG 顺序与 canonical 一致（y→x→z；无额外随机消费）。
	 */
	private static void patch(WorldGenLevel level, Random random, Block block, int metadata, int attempts,
			boolean noSky, int x, int y, int z) {
		BlockState state = block.defaultBlockState();
		for (int i = 0; i < attempts; i++) {
			int yy = y + random.nextInt(4) - random.nextInt(4);
			if (yy >= 0 && yy <= 255) {
				int xx = x + random.nextInt(8) - random.nextInt(8);
				int zz = z + random.nextInt(8) - random.nextInt(8);
				// aff:22 的 `(!world.t.g || var8 < 127)`：无天空维度只允许 y < 127。
				if (noSky && yy >= 127) continue;
				BlockPos pos = new BlockPos(xx, yy, zz);
				if (level.isEmptyBlock(pos) && state.canSurvive(level, pos)) level.setBlock(pos, state, 2);
			}
		}
	}

	/** afz: one-block grass; adc.b selects metadata 2 (fern) or metadata 1 (grass). */
	private static void grassPatch(WorldGenLevel level, Random random, int biome, int x, int y, int z) {
		boolean fern = (biome == 21 || biome == 22) && random.nextInt(4) == 0;
		BlockState state = (fern ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState();
		while (y > 0) {
			BlockState below = level.getBlockState(new BlockPos(x, y, z));
			if (!(below.isAir() || leaves(below))) break;
			y--;
		}
		for (int i = 0; i < 128; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			BlockPos pos = new BlockPos(xx, yy, zz);
			if (level.isEmptyBlock(pos) && state.canSurvive(level, pos)) level.setBlock(pos, state, 2);
		}
	}

	/**
	 * {@code afc.java:13-33}（{@code WorldGenDeadBush}，主世界 metadata 0）。
	 *
	 * <p><b>A01-026</b>：canonical {@code afc:27} 的落点门 = {@code world.c && block.canOccurAt(...,0)}，而
	 * {@code ant.canOccurAt:14-17} 对普通枯灌木（非 witherwood）要求 {@code world.l(x,y,z)}（**见天**），
	 * {@code ant.isLegalOn:19-22} 要求下方方块 **{@code == J}（沙）**，光照门 {@code [0,15]} 恒真（{@code ant:24-27}）。
	 * 原先只用 vanilla {@code canSurvive}（允许泥土/陶瓦等，且无见天门）⇒ 过宽。RNG 顺序不变（x→y→z，各两次 nextInt(8/4)）。
	 *
	 * <p>只放 metadata 0（普通枯灌木）；witherwood（metadata 1，仅下界沙砾）不在此生成器内，仍保持不生成。
	 */
	private static void deadBushPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		// afc:18-21：下移到第一个「非空气且非树叶」的方块（afc 比较 block id：0=空气、aqz.P.cF=树叶）。
		while ((level.getBlockState(new BlockPos(x, y, z)).isAir() || leaves(level.getBlockState(new BlockPos(x, y, z)))) && y > 0) y--;
		for (int i = 0; i < 4; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			BlockPos pos = new BlockPos(xx, yy, zz);
			if (!level.isEmptyBlock(pos)) continue;                    // afc:27 `world.c(x,y,z)`
			if (!MiteMushroomLegality.seesSkyByOpacity(level, pos)) continue; // ant:16 `world.l(x,y,z)`（普通枯灌木须见天）
			if (!level.getBlockState(pos.below()).is(Blocks.SAND)) continue;  // ant:21 普通枯灌木下方仅 `J`(沙)
			level.setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), 2);
		}
	}

	/** adm: waterlily patch (10 attempts on water). */
	private static void waterlilyPatch(WorldGenLevel level, Random random, int x, int y, int z) {
		for (int i = 0; i < 10; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			BlockPos pos = new BlockPos(xx, yy, zz);
			if (level.isEmptyBlock(pos) && Blocks.LILY_PAD.defaultBlockState().canSurvive(level, pos)) level.setBlock(pos, Blocks.LILY_PAD.defaultBlockState(), 2);
		}
	}

	/**
	 * {@code aff.java:14-29} for mushrooms（{@code apj} 不是 {@code ane} ⇒ 64 次；y 先抽，再 x/z）。
	 *
	 * <p><b>A01-024</b>：canonical {@code aff.java:22} 的落点门是
	 * {@code world.c(x,y,z) && (!world.t.g || y < 127) && block.canOccurAt(world,x,y,z,metadata)}。
	 * 蘑菇的 {@code canOccurAt}（{@code aqz.canOccurAt:1529-1531} = {@code world.c && canBePlacedAt}）在
	 * {@code apj.canBePlacedAt:98-116} 里含**红蘑菇户外 + 3×3 遮顶、棕蘑菇非户外**，
	 * {@code apj.isLegalAt:120} 含**遮光**，{@code apj.isLegalOn:124-135} 含下方方块表 —— 这些都不能用现代
	 * {@code canSurvive} 代替。故这里直接调 {@link MiteMushroomLegality#canOccurAt}（同口径、生成期可用的
	 * {@code LevelReader} 版），并补 {@code y < 127} 的无天空维度门。RNG 顺序不变（y→x→z，各两次 nextInt）。
	 */
	private static void mushroomPatch(WorldGenLevel level, Random random, Block block, boolean nonOverworld, int x, int y, int z) {
		int attempts = 64;
		BlockState state = block.defaultBlockState();
		for (int i = 0; i < attempts; i++) {
			int yy = y + random.nextInt(4) - random.nextInt(4);
			if (yy >= 0 && yy <= 255) {
				int xx = x + random.nextInt(8) - random.nextInt(8);
				int zz = z + random.nextInt(8) - random.nextInt(8);
				// aff:22 的 `(!world.t.g || var8 < 127)`：无天空维度（= 本端口 underworld 承载的 t.g）蘑菇只到 y<127。
				if (nonOverworld && yy >= 127) continue;
				BlockPos pos = new BlockPos(xx, yy, zz);
				if (MiteMushroomLegality.canOccurAt(level, nonOverworld, pos, state)) {
					level.setBlock(pos, state, 2);
				}
			}
		}
	}

	/** BlockFlowerMulti.getRandomSubtypeForBiome:8-96 with the port's biome temperature rules. */
	static int redFlowerSubtype(Random random, int biome) {
		if (biome == 1 && random.nextInt(2) == 0) return 8; // acq.c Plains -> daisy
		int[] candidates = new int[6];
		int count = 0;
		for (int subtype : new int[]{0, 1, 2, 5, 7, 8}) {
			if (subtype == 2 && !swamp(biome) || swamp(biome) && subtype != 2) continue;
			if (subtype == 1 && temperature(biome) <= 0.8F) continue;
			if ((subtype == 5 || subtype == 7) && temperature(biome) < 0.7F) continue;
			if (jungle(biome) && subtype == 8) continue;
			candidates[count++] = subtype;
		}
		return count == 0 ? -1 : candidates[random.nextInt(count)];
	}

	/** R196 {@code aqz.ai}（蒲公英）/ {@code BlockFlowerMulti}（子类型 0/1/2/5/7/8）→ 端口 {@code mite:flower_*} 载体。 */
	static Block redFlower(int subtype) {
		String name = switch (subtype) {
			case 0 -> "rose";
			case 1 -> "orchid";
			case 2 -> "allium";
			case 5 -> "tulip";
			case 7 -> "dahlia";
			default -> "daisy";
		};
		return MiteBlocks.flower(name);
	}

	private static boolean leaves(BlockState state) {
		return state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES);
	}

	private static float temperature(int biome) {
		// canonical acq:18 underworld = ...a(1.0F, 0.0F) ⇒ F=1.0（acq.a(float,float):97-105 写入 F）。
		// MiteBiomeCatalog 仅登记主世界群系，故此处显式给出地下世界温度，避免回退 0.5F 改变
		// redFlowerSubtype 的候选数（⇒ nextInt(count) 的消费量）与 R196 错位。
		if (biome == MiteBiomeSampler.UNDERWORLD) return 1.0F;
		try { return MiteBiomeCatalog.get(biome).temperature; } catch (RuntimeException error) { return 0.5F; }
	}
}
