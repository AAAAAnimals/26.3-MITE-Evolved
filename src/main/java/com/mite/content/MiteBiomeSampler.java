package com.mite.content;

/**
 * S1-066 原群系采样（canonical {@code acv} + {@code akq} 工厂所达层链 + {@code acg}/{@code acq} 参数）。
 *
 * <p>纯 Java、无游戏依赖。忠实移植 {@code akq}/{@code akp}/{@code akn}/{@code akg}/{@code alc}/{@code aki}/{@code akh}/
 * {@code aks}/{@code akt}/{@code akw}/{@code akj}/{@code akr}/{@code akv}/{@code aky}/{@code aku}/{@code alb} 的层链与 LCG。
 * 用最小数组分配取代全局 {@code ako} 池（内容/次序不变）；不引入现代群系映射。
 * 粗层({@code d})第五参 {@code (startZ+2)*4}；细层({@code e})第五参 {@code startZ}；点查与细网格同源。
 */
public final class MiteBiomeSampler {
	private static final long MUL = 6364136223846793005L;
	private static final long INC = 1442695040888963407L;

	// canonical acq.N 群系 id（acq:9-33 静态定义）
	public static final int OCEAN = 0, PLAINS = 1, DESERT = 2, EXTREME_HILLS = 3, FOREST = 4, TAIGA = 5,
			SWAMPLAND = 6, RIVER = 7, FROZEN_OCEAN = 10, FROZEN_RIVER = 11, ICE_PLAINS = 12, ICE_MOUNTAINS = 13,
			BEACH = 16, DESERT_HILLS = 17, FOREST_HILLS = 18, TAIGA_HILLS = 19, EXTREME_HILLS_EDGE = 20,
			JUNGLE = 21, JUNGLE_HILLS = 22, DESERT_RIVER = 23, JUNGLE_RIVER = 24, SWAMP_RIVER = 25;
	/** canonical {@code acq:18 underworld = new BiomeGenUnderworld(26)}：地下世界单一群系 id（不是 signed byte）。 */
	public static final int UNDERWORLD = 26;

	/** canonical {@code acg}：世界类型（仅区分 largeBiomes 与 default_1_1 分支）。 */
	public enum WorldType { DEFAULT, FLAT, LARGE_BIOMES, DEFAULT_1_1 }

	/** canonical acq.F（温度），供 {@code akj} 温度过滤。 */
	/**
	 * canonical {@code acq.F}（温度）——**唯一真源 = {@link MiteBiomeCatalog} 的温度列**（O-030 项 12 单一真源化）。
	 *
	 * <p>旧实现自带 7 个硬编码 case + {@code default 0.5F}，与 catalog 并存两处（G1-026 §7 项 12）。
	 * 现改为直接读 catalog；未知/越界 id 回退 0.5F（= canonical {@code acq.java:41 public float F = 0.5F;}）。
	 * **可达 id 行为逐位不变**：PLAINS 0.8 / DESERT 1.6 / EXTREME_HILLS 0.4 / FOREST 0.7 / TAIGA 0.05 /
	 * SWAMPLAND 0.8 / JUNGLE 1.2（catalog 行 1/2/3/4/5/6/21，均由 `acq` 行号取证）。
	 */
	private static float tempOf(int id) {
		MiteBiomeCatalog.Entry entry = MiteBiomeCatalog.find(id);
		return entry != null ? entry.temperature : 0.5F; // acq.java:41（F 默认 0.5）
	}

	private final MiteGenLayer d;
	private final MiteGenLayer e;

	public MiteBiomeSampler(long seed, WorldType type) {
		MiteGenLayer[] chains = factory(seed, type);
		this.d = chains[0];
		this.e = chains[1];
	}

	/** canonical {@code acv.a(acq[],x,z,w,h)}（粗层，第五参 (startZ+2)*4）。 */
	public int[] getCoarseIds(int x, int z, int w, int h) {
		return this.d.getInts(x, z, w, h, (z + 2) * 4);
	}

	/** canonical {@code acv.a(acq[],x,z,w,h,false)}（细层，第五参 startZ）。 */
	public int[] getFineIds(int x, int z, int w, int h) {
		return this.e.getInts(x, z, w, h, z);
	}

	/** 点查（与细网格同源；canonical {@code acs.b(x,z)} -> {@code act.a}）。 */
	public int pointId(int x, int z) {
		return fineColumn(x, z)[(x & 15) + (z & 15) * 16];
	}

	/** The full 16x16 fine grid of the column containing (x,z) — exactly the array {@link #pointId} indexes. */
	public int[] fineColumn(int x, int z) {
		int cx = x >> 4 << 4;
		int cz = z >> 4 << 4;
		return this.e.getInts(cx, cz, 16, 16, cz);
	}

	/**
	 * canonical {@code acv.a(int,int,int,List):133-156}（areBiomesViable）：边界 {@code (x±radius)>>2}，
	 * 粗层 {@code d.getInts(...,**blockZ**)}（第五参为输入 blockZ，非现 getCoarseIds 的 {@code (coarseZ+2)*4}）；
	 * 负 id 返回 false；逐格全部在 allowed 才 true。Village 半径 0 仍是粗层格点（非细层列点查）。
	 */
	public boolean areBiomesViable(int blockX, int blockZ, int radius, int[] allowedIds) {
		int var5 = blockX - radius >> 2;
		int var6 = blockZ - radius >> 2;
		int var7 = blockX + radius >> 2;
		int var8 = blockZ + radius >> 2;
		int var9 = var7 - var5 + 1;
		int var10 = var8 - var6 + 1;
		int[] ids = this.d.getInts(var5, var6, var9, var10, blockZ);
		for (int i = 0; i < var9 * var10; i++) {
			if (ids[i] < 0) {
				return false; // canonical 打印 rare out of bounds 后返回 false
			}
			boolean ok = false;
			for (int a : allowedIds) {
				if (a == ids[i]) {
					ok = true;
					break;
				}
			}
			if (!ok) {
				return false;
			}
		}
		return true;
	}

	/**
	 * canonical {@code acv.a(int,int,int,List,Random):158-181}（findBiome）：同粗层 d、第五参 blockZ，
	 * x 快 z 慢扁平扫描，输出 {@code (minX+i%w)<<2,(minZ+i/w)<<2}；条件 {@code allowed && (hit==null || random.nextInt(counter+1)==0)}，
	 * **counter 仅成功替换后 ++**；首命中不消费 Random 短路；返回 null 表示无命中。
	 */
	public int[] findBiome(int blockX, int blockZ, int radius, int[] allowedIds, java.util.Random rand) {
		int var6 = blockX - radius >> 2;
		int var7 = blockZ - radius >> 2;
		int var8 = blockX + radius >> 2;
		int var9 = blockZ + radius >> 2;
		int var10 = var8 - var6 + 1;
		int var11 = var9 - var7 + 1;
		int[] ids = this.d.getInts(var6, var7, var10, var11, blockZ);
		int[] hit = null;
		int counter = 0;
		for (int i = 0; i < var10 * var11; i++) {
			int var16 = (var6 + i % var10) << 2;
			int var17 = (var7 + i / var10) << 2;
			int id = ids[i];
			if (id < 0) {
				continue; // canonical 未防护（会越界）；此处显式跳过并登记为非等价点
			}
			boolean allowed = false;
			for (int a : allowedIds) {
				if (a == id) {
					allowed = true;
					break;
				}
			}
			if (allowed && (hit == null || rand.nextInt(counter + 1) == 0)) {
				hit = new int[] { var16, var17 };
				counter++;
			}
		}
		return hit;
	}

	/** 供适配/验证：读取粗层 d 的 {@code getInts}（第五参按调用方语义，如 blockZ），不改变地形采样契约。 */
	public int[] coarseQueryIds(int x, int z, int w, int h, int fifthParam) {
		return this.d.getInts(x, z, w, h, fifthParam);
	}

	// ================= 工厂（canonical akq.a:7-55） =================
	private static MiteGenLayer[] factory(long seed, WorldType type) {
		Island var3 = new Island(1L);
		Zoom var9 = new Zoom(2000L, var3);
		AddIsland var10 = new AddIsland(1L, var9);
		ZoomFuzzy var11 = new ZoomFuzzy(2001L, var10);
		var10 = new AddIsland(2L, var11);
		AddSnow var12 = new AddSnow(2L, var10);
		var11 = new ZoomFuzzy(2002L, var12);
		var10 = new AddIsland(3L, var11);
		var11 = new ZoomFuzzy(2003L, var10);
		var10 = new AddIsland(4L, var11);
		AddMushroom var16 = new AddMushroom(5L, var10);
		byte var4 = 4;
		if (type == WorldType.LARGE_BIOMES) {
			var4 = 6;
		}

		MiteGenLayer var5 = ZoomFuzzy.chain(1000L, var16, 0);
		Shore var13 = new Shore(100L, var5);
		var5 = ZoomFuzzy.chain(1000L, var13, var4 + 2);
		RiverInit var14 = new RiverInit(1L, var5);
		Smooth var15 = new Smooth(1000L, var14);
		MiteGenLayer var6 = ZoomFuzzy.chain(1000L, var16, 0);
		Biome var17 = new Biome(200L, var6, type);
		var6 = ZoomFuzzy.chain(1000L, var17, 2);
		MiteGenLayer var18 = new BiomeEdge(1000L, var6);

		for (int var7 = 0; var7 < var4; var7++) {
			var18 = new ZoomFuzzy(1000 + var7, var18);
			if (var7 == 0) {
				var18 = new AddIsland(3L, var18);
			}
			if (var7 == 1) {
				var18 = new Hills(1000L, var18);
			}
			if (var7 == 1) {
				var18 = new River(1000L, var18);
			}
		}

		Smooth var19 = new Smooth(1000L, var18);
		RiverMix var20 = new RiverMix(100L, var19, var15);
		VoronoiZoom var8 = new VoronoiZoom(10L, var20);
		var20.a(seed);
		var8.a(seed);
		return new MiteGenLayer[] {var20, var8, var20};
	}

	// ================= 基类（canonical akq） =================
	public abstract static class MiteGenLayer {
		protected MiteGenLayer parent;
		protected long b;
		protected long c;
		private long seedD;

		protected MiteGenLayer(long par1) {
			long x = par1;
			x = x * (x * MUL + INC);
			x += par1;
			x = x * (x * MUL + INC);
			x += par1;
			x = x * (x * MUL + INC);
			x += par1;
			this.seedD = x;
		}

		public void a(long par1) {
			this.b = par1;
			if (this.parent != null) {
				this.parent.a(par1);
			}
			this.b = this.b * (this.b * MUL + INC);
			this.b += this.seedD;
			this.b = this.b * (this.b * MUL + INC);
			this.b += this.seedD;
			this.b = this.b * (this.b * MUL + INC);
			this.b += this.seedD;
		}

		public void a(long par1, long par3) {
			this.c = this.b;
			this.c = this.c * (this.c * MUL + INC);
			this.c += par1;
			this.c = this.c * (this.c * MUL + INC);
			this.c += par3;
			this.c = this.c * (this.c * MUL + INC);
			this.c += par1;
			this.c = this.c * (this.c * MUL + INC);
			this.c += par3;
		}

		protected int a(int par1) {
			int var2 = (int) ((this.c >> 24) % par1);
			if (var2 < 0) {
				var2 += par1;
			}
			this.c = this.c * (this.c * MUL + INC);
			this.c = this.c + this.b;
			return var2;
		}

		public abstract int[] getInts(int x, int z, int w, int h, int fifth);
	}

	// canonical akp（Island）
	static final class Island extends MiteGenLayer {
		Island(long s) { super(s); }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] out = new int[w * h];
			for (int zz = 0; zz < h; zz++) {
				for (int xx = 0; xx < w; xx++) {
					this.a(x + xx, z + zz);
					out[xx + zz * w] = this.a(10) == 0 ? 1 : 0;
				}
			}
			if (x > -w && x <= 0 && z > -h && z <= 0) {
				out[-x + -z * w] = 1;
			}
			return out;
		}
	}

	// canonical akn（Zoom）
	static final class Zoom extends MiteGenLayer {
		Zoom(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x >> 1;
			int var6 = z >> 1;
			int var7 = (w >> 1) + 3;
			int var8 = (h >> 1) + 3;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[var7 * 2 * var8 * 2];
			int var11 = var7 << 1;
			for (int var12 = 0; var12 < var8 - 1; var12++) {
				int var13 = var12 << 1;
				int var14 = var13 * var11;
				int var15 = var9[0 + (var12 + 0) * var7];
				int var16 = var9[0 + (var12 + 1) * var7];
				for (int var17 = 0; var17 < var7 - 1; var17++) {
					long p1 = var17 + var5 << 1;
					long p3 = var12 + var6 << 1;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					int var18 = var9[var17 + 1 + (var12 + 0) * var7];
					int var19 = var9[var17 + 1 + (var12 + 1) * var7];
					var10[var14] = var15;
					var10[var14++ + var11] = (this.c >> 24 & 1L) == 0L ? var15 : var16;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					var10[var14] = (this.c >> 24 & 1L) == 0L ? var15 : var18;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					int int4 = (int) (this.c >> 24 & 3L);
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					var10[var14++ + var11] = int4 == 0 ? var15 : (int4 == 1 ? var18 : (int4 == 2 ? var16 : var19));
					var15 = var18;
					var16 = var19;
				}
			}
			int[] var20 = new int[w * h];
			for (int var13 = 0; var13 < h; var13++) {
				System.arraycopy(var10, (var13 + (z & 1)) * (var7 << 1) + (x & 1), var20, var13 * w, w);
			}
			return var20;
		}
	}

	// canonical akg（AddIsland）
	static final class AddIsland extends MiteGenLayer {
		AddIsland(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x - 1;
			int var6 = z - 1;
			int var7 = w + 2;
			int var8 = h + 2;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[w * h];
			for (int var11 = 0; var11 < h; var11++) {
				for (int var12 = 0; var12 < w; var12++) {
					int var13 = var9[var12 + 0 + (var11 + 0) * var7];
					int var14 = var9[var12 + 2 + (var11 + 0) * var7];
					int var15 = var9[var12 + 0 + (var11 + 2) * var7];
					int var16 = var9[var12 + 2 + (var11 + 2) * var7];
					int var17 = var9[var12 + 1 + (var11 + 1) * var7];
					this.a(var12 + x, var11 + z);
					if (var17 != 0 || var13 == 0 && var14 == 0 && var15 == 0 && var16 == 0) {
						if (var17 > 0 && (var13 == 0 || var14 == 0 || var15 == 0 || var16 == 0)) {
							if (this.a(5) == 0) {
								if (var17 == ICE_PLAINS) {
									var10[var12 + var11 * w] = FROZEN_OCEAN;
								} else {
									var10[var12 + var11 * w] = 0;
								}
							} else {
								var10[var12 + var11 * w] = var17;
							}
						} else {
							var10[var12 + var11 * w] = var17;
						}
					} else {
						int var18 = 1;
						int var19 = 1;
						if (var13 != 0 && this.a(var18++) == 0) {
							var19 = var13;
						}
						if (var14 != 0 && this.a(var18++) == 0) {
							var19 = var14;
						}
						if (var15 != 0 && this.a(var18++) == 0) {
							var19 = var15;
						}
						if (var16 != 0 && this.a(var18++) == 0) {
							var19 = var16;
						}
						if (this.a(3) == 0) {
							var10[var12 + var11 * w] = var19;
						} else if (var19 == ICE_PLAINS) {
							var10[var12 + var11 * w] = FROZEN_OCEAN;
						} else {
							var10[var12 + var11 * w] = 0;
						}
					}
				}
			}
			return var10;
		}
	}

	// canonical alc（ZoomFuzzy）
	static final class ZoomFuzzy extends MiteGenLayer {
		ZoomFuzzy(long s, MiteGenLayer p) { super(s); this.parent = p; }

		static MiteGenLayer chain(long s, MiteGenLayer p, int n) {
			MiteGenLayer cur = p;
			for (int i = 0; i < n; i++) {
				cur = new ZoomFuzzy(s + i, cur);
			}
			return cur;
		}

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x >> 1;
			int var6 = z >> 1;
			int var7 = (w >> 1) + 3;
			int var8 = (h >> 1) + 3;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[var7 * 2 * var8 * 2];
			int var11 = var7 << 1;
			for (int var12 = 0; var12 < var8 - 1; var12++) {
				int var13 = var12 << 1;
				int var14 = var13 * var11;
				int var15 = var9[0 + (var12 + 0) * var7];
				int var16 = var9[0 + (var12 + 1) * var7];
				for (int var17 = 0; var17 < var7 - 1; var17++) {
					long p1 = var17 + var5 << 1;
					long p3 = var12 + var6 << 1;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					int var18 = var9[var17 + 1 + (var12 + 0) * var7];
					int var19 = var9[var17 + 1 + (var12 + 1) * var7];
					var10[var14] = var15;
					var10[var14++ + var11] = (this.c >> 24 & 1L) == 0L ? var15 : var16;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					var10[var14] = (this.c >> 24 & 1L) == 0L ? var15 : var18;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					var10[var14++ + var11] = this.b(var15, var18, var16, var19);
					var15 = var18;
					var16 = var19;
				}
			}
			int[] var20 = new int[w * h];
			for (int var13 = 0; var13 < h; var13++) {
				System.arraycopy(var10, (var13 + (z & 1)) * (var7 << 1) + (x & 1), var20, var13 * w, w);
			}
			return var20;
		}

		protected int b(int p1, int p2, int p3, int p4) {
			if (p2 == p3 && p3 == p4) return p2;
			if (p1 == p2 && p1 == p3) return p1;
			if (p1 == p2 && p1 == p4) return p1;
			if (p1 == p3 && p1 == p4) return p1;
			if (p1 == p2 && p3 != p4) return p1;
			if (p1 == p3 && p2 != p4) return p1;
			if (p1 == p4 && p2 != p3) return p1;
			if (p2 == p1 && p3 != p4) return p2;
			if (p2 == p3 && p1 != p4) return p2;
			if (p2 == p4 && p1 != p3) return p2;
			if (p3 == p1 && p2 != p4) return p3;
			if (p3 == p2 && p1 != p4) return p3;
			if (p3 == p4 && p1 != p2) return p3;
			if (p4 == p1 && p2 != p3) return p3;
			if (p4 == p2 && p1 != p3) return p3;
			if (p4 == p3 && p1 != p2) return p3;
			int var5 = (int) (this.c >> 24 & 3L);
			this.c = this.c * (this.c * MUL + INC);
			this.c = this.c + this.b;
			return var5 == 0 ? p1 : (var5 == 1 ? p2 : (var5 == 2 ? p3 : p4));
		}
	}

	// canonical aki（AddSnow）
	static final class AddSnow extends MiteGenLayer {
		AddSnow(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x - 1;
			int var6 = z - 1;
			int var7 = w + 2;
			int var8 = h + 2;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[w * h];
			for (int var11 = 0; var11 < h; var11++) {
				for (int var12 = 0; var12 < w; var12++) {
					int var13 = var9[var12 + 1 + (var11 + 1) * var7];
					this.a(var12 + x, var11 + z);
					if (var13 == 0) {
						var10[var12 + var11 * w] = 0;
					} else {
						int var14 = this.a(5);
						if (var14 == 0) {
							var14 = ICE_PLAINS;
						} else {
							var14 = 1;
						}
						var10[var12 + var11 * w] = var14;
					}
				}
			}
			return var10;
		}
	}

	// canonical akh（AddMushroomIsland；verified 正文两支同输出，保留条件 a(100) 消费）
	static final class AddMushroom extends MiteGenLayer {
		AddMushroom(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x - 1;
			int var6 = z - 1;
			int var7 = w + 2;
			int var8 = h + 2;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[w * h];
			for (int var11 = 0; var11 < h; var11++) {
				for (int var12 = 0; var12 < w; var12++) {
					int var13 = var9[var12 + 0 + (var11 + 0) * var7];
					int var14 = var9[var12 + 2 + (var11 + 0) * var7];
					int var15 = var9[var12 + 0 + (var11 + 2) * var7];
					int var16 = var9[var12 + 2 + (var11 + 2) * var7];
					int var17 = var9[var12 + 1 + (var11 + 1) * var7];
					this.a(var12 + x, var11 + z);
					if (var17 == 0 && var13 == 0 && var14 == 0 && var15 == 0 && var16 == 0 && this.a(100) == 0) {
						var10[var12 + var11 * w] = var17;
					} else {
						var10[var12 + var11 * w] = var17;
					}
				}
			}
			return var10;
		}
	}

	// canonical aks（Shore）
	static final class Shore extends MiteGenLayer {
		Shore(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.parent.getInts(x, z, w, h, fifth);
			int[] var6 = new int[w * h];
			for (int var7 = 0; var7 < h; var7++) {
				for (int var8 = 0; var8 < w; var8++) {
					this.a(var8 + x, var7 + z);
					var6[var8 + var7 * w] = var5[var8 + var7 * w] > 0 ? this.a(2) + 2 : 0;
				}
			}
			return var6;
		}
	}

	// canonical akt（RiverInit）
	static final class RiverInit extends MiteGenLayer {
		RiverInit(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x - 1;
			int var6 = z - 1;
			int var7 = w + 2;
			int var8 = h + 2;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[w * h];
			for (int var11 = 0; var11 < h; var11++) {
				for (int var12 = 0; var12 < w; var12++) {
					int var13 = var9[var12 + 0 + (var11 + 1) * var7];
					int var14 = var9[var12 + 2 + (var11 + 1) * var7];
					int var15 = var9[var12 + 1 + (var11 + 0) * var7];
					int var16 = var9[var12 + 1 + (var11 + 2) * var7];
					int var17 = var9[var12 + 1 + (var11 + 1) * var7];
					if (var17 != 0 && var13 != 0 && var14 != 0 && var15 != 0 && var16 != 0 && var17 == var13 && var17 == var15 && var17 == var14 && var17 == var16) {
						var10[var12 + var11 * w] = -1;
					} else {
						var10[var12 + var11 * w] = RIVER;
					}
				}
			}
			return var10;
		}
	}

	// canonical akw（Smooth）
	static final class Smooth extends MiteGenLayer {
		Smooth(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int var5 = x - 1;
			int var6 = z - 1;
			int var7 = w + 2;
			int var8 = h + 2;
			int[] var9 = this.parent.getInts(var5, var6, var7, var8, fifth);
			int[] var10 = new int[w * h];
			for (int var11 = 0; var11 < h; var11++) {
				for (int var12 = 0; var12 < w; var12++) {
					int var13 = var9[var12 + 0 + (var11 + 1) * var7];
					int var14 = var9[var12 + 2 + (var11 + 1) * var7];
					int var15 = var9[var12 + 1 + (var11 + 0) * var7];
					int var16 = var9[var12 + 1 + (var11 + 2) * var7];
					int var17 = var9[var12 + 1 + (var11 + 1) * var7];
					if (var13 == var14 && var15 == var16) {
						long p1 = var12 + x;
						long p3 = var11 + z;
						this.c = this.b;
						this.c = this.c * (this.c * MUL + INC);
						this.c += p1;
						this.c = this.c * (this.c * MUL + INC);
						this.c += p3;
						this.c = this.c * (this.c * MUL + INC);
						this.c += p1;
						this.c = this.c * (this.c * MUL + INC);
						this.c += p3;
						var17 = (this.c >> 24 & 1L) == 0L ? var13 : var15;
						this.c = this.c * (this.c * MUL + INC);
						this.c = this.c + this.b;
					} else {
						if (var13 == var14) var17 = var13;
						if (var15 == var16) var17 = var15;
					}
					var10[var12 + var11 * w] = var17;
				}
			}
			return var10;
		}
	}

	// canonical akj（Biome）
	static final class Biome extends MiteGenLayer {
		private int[] list = {DESERT, FOREST, EXTREME_HILLS, SWAMPLAND, PLAINS, TAIGA, JUNGLE};

		Biome(long s, MiteGenLayer p, WorldType type) {
			super(s);
			this.parent = p;
			if (type == WorldType.DEFAULT_1_1) {
				this.list = new int[] {DESERT, FOREST, EXTREME_HILLS, SWAMPLAND, PLAINS, TAIGA};
			}
		}

		private float getLatitudeTemperature(int z) {
			return Math.max(-0.1F, Math.min(2.0F, 0.7F + z / 1024.0F)); // canonical ls.a(float,min,max)
		}

		private boolean doesBiomeHaveValidTemperature(int biomeId, int z, float tolerance) {
			float lat = this.getLatitudeTemperature(z);
			return tempOf(biomeId) >= lat - tolerance && tempOf(biomeId) <= lat + tolerance;
		}

		private int getRandomBiomeWithValidTemperature(int z) {
			float tolerance = 0.2F;
			int biomeId;
			do {
				biomeId = this.list[this.a(this.list.length)];
				if (tolerance < 0.5F) {
					tolerance += 0.01F;
				}
			} while (!this.doesBiomeHaveValidTemperature(biomeId, z, tolerance));
			return biomeId;
		}

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.parent.getInts(x, z, w, h, fifth);
			int[] var6 = new int[w * h];
			for (int var7 = 0; var7 < h; var7++) {
				for (int var8 = 0; var8 < w; var8++) {
					this.a(var8 + x, var7 + z);
					int var9 = var5[var8 + var7 * w];
					if (var9 == 0) {
						var6[var8 + var7 * w] = 0;
					} else if (var9 == 1) {
						var6[var8 + var7 * w] = this.list[this.a(this.list.length)];
					} else {
						int var10 = this.list[this.a(this.list.length)];
						if (var10 == TAIGA) {
							var6[var8 + var7 * w] = var10;
						} else {
							var6[var8 + var7 * w] = ICE_PLAINS;
						}
					}
				}
			}
			return var6;
		}
	}

	// canonical akr（BiomeEdge）
	static final class BiomeEdge extends MiteGenLayer {
		BiomeEdge(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.parent.getInts(x - 1, z - 1, w + 2, h + 2, fifth);
			int[] var6 = new int[w * h];
			int wp2 = w + 2;
			for (int var7 = 0; var7 < h; var7++) {
				for (int var8 = 0; var8 < w; var8++) {
					long p1 = var8 + x;
					long p3 = var7 + z;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					int var9 = var5[var8 + 1 + (var7 + 1) * wp2];
					if ((this.c >> 24) % 3L == 0L) {
						int var10 = var9;
						if (var9 == DESERT) var10 = DESERT_HILLS;
						else if (var9 == FOREST) var10 = FOREST_HILLS;
						else if (var9 == TAIGA) var10 = TAIGA_HILLS;
						else if (var9 == PLAINS) var10 = FOREST;
						else if (var9 == ICE_PLAINS) var10 = ICE_MOUNTAINS;
						else if (var9 == JUNGLE) var10 = JUNGLE_HILLS;
						if (var10 == var9) {
							var6[var8 + var7 * w] = var9;
						} else {
							int var11 = var5[var8 + 1 + (var7 + 1 - 1) * wp2];
							int var12 = var5[var8 + 1 + 1 + (var7 + 1) * wp2];
							int var13 = var5[var8 + 1 - 1 + (var7 + 1) * wp2];
							int var14 = var5[var8 + 1 + (var7 + 1 + 1) * wp2];
							if (var11 == var9 && var12 == var9 && var13 == var9 && var14 == var9) {
								var6[var8 + var7 * w] = var10;
							} else {
								var6[var8 + var7 * w] = var9;
							}
						}
					} else {
						var6[var8 + var7 * w] = var9;
					}
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
				}
			}
			return var6;
		}
	}

	// canonical akv（Hills）
	static final class Hills extends MiteGenLayer {
		Hills(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.parent.getInts(x - 1, z - 1, w + 2, h + 2, fifth);
			int[] var6 = new int[w * h];
			for (int var7 = 0; var7 < h; var7++) {
				for (int var8 = 0; var8 < w; var8++) {
					this.a(var8 + x, var7 + z);
					int var9 = var5[var8 + 1 + (var7 + 1) * (w + 2)];
					if (var9 != OCEAN && var9 != RIVER && var9 != SWAMPLAND && var9 != EXTREME_HILLS) {
						int var10 = var5[var8 + 1 + (var7 + 1 - 1) * (w + 2)];
						int var11 = var5[var8 + 1 + 1 + (var7 + 1) * (w + 2)];
						int var12 = var5[var8 + 1 - 1 + (var7 + 1) * (w + 2)];
						int var13 = var5[var8 + 1 + (var7 + 1 + 1) * (w + 2)];
						if (var10 != OCEAN && var11 != OCEAN && var12 != OCEAN && var13 != OCEAN) {
							var6[var8 + var7 * w] = var9;
						} else {
							var6[var8 + var7 * w] = BEACH;
						}
					} else if (var9 == EXTREME_HILLS) {
						int var10 = var5[var8 + 1 + (var7 + 1 - 1) * (w + 2)];
						int var11 = var5[var8 + 1 + 1 + (var7 + 1) * (w + 2)];
						int var12 = var5[var8 + 1 - 1 + (var7 + 1) * (w + 2)];
						int var13 = var5[var8 + 1 + (var7 + 1 + 1) * (w + 2)];
						if (var10 == EXTREME_HILLS && var11 == EXTREME_HILLS && var12 == EXTREME_HILLS && var13 == EXTREME_HILLS) {
							var6[var8 + var7 * w] = var9;
						} else {
							var6[var8 + var7 * w] = EXTREME_HILLS_EDGE;
						}
					} else {
						var6[var8 + var7 * w] = var9;
					}
				}
			}
			return var6;
		}
	}

	// canonical aky（River）
	static final class River extends MiteGenLayer {
		River(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.parent.getInts(x - 1, z - 1, w + 2, h + 2, fifth);
			int[] var6 = new int[w * h];
			for (int var7 = 0; var7 < h; var7++) {
				for (int var8 = 0; var8 < w; var8++) {
					this.a(var8 + x, var7 + z);
					int var9 = var5[var8 + 1 + (var7 + 1) * (w + 2)];
					if (var9 == SWAMPLAND && this.a(6) == 0 || (var9 == JUNGLE || var9 == JUNGLE_HILLS) && this.a(8) == 0) {
						if (var9 == JUNGLE || var9 == JUNGLE_HILLS) {
							var6[var8 + var7 * w] = JUNGLE_RIVER;
						} else if (var9 == SWAMPLAND) {
							var6[var8 + var7 * w] = SWAMP_RIVER;
						} else {
							var6[var8 + var7 * w] = RIVER;
						}
					} else {
						var6[var8 + var7 * w] = var9;
					}
				}
			}
			return var6;
		}
	}

	// canonical aku（RiverMix）
	static final class RiverMix extends MiteGenLayer {
		private MiteGenLayer b;
		private MiteGenLayer c;

		RiverMix(long s, MiteGenLayer p, MiteGenLayer q) { super(s); this.b = p; this.c = q; }

		@Override
		public void a(long par1) {
			this.b.a(par1);
			this.c.a(par1);
			super.a(par1);
		}

		@Override
		public int[] getInts(int x, int z, int w, int h, int fifth) {
			int[] var5 = this.b.getInts(x, z, w, h, fifth);
			int[] var6 = this.c.getInts(x, z, w, h, fifth);
			int[] var7 = new int[w * h];
			for (int var8 = 0; var8 < w * h; var8++) {
				if (var5[var8] == OCEAN) {
					var7[var8] = var5[var8];
				} else if (var6[var8] >= 0) {
					int id = var5[var8];
					if (id == ICE_PLAINS) var7[var8] = FROZEN_RIVER;
					else if (id == DESERT || id == DESERT_HILLS) var7[var8] = DESERT_RIVER;
					else if (id == JUNGLE || id == JUNGLE_HILLS) var7[var8] = JUNGLE_RIVER;
					else if (id == SWAMPLAND) var7[var8] = SWAMP_RIVER;
					else var7[var8] = var6[var8];
				} else {
					var7[var8] = var5[var8];
				}
			}
			return var7;
		}
	}

	// canonical alb（VoronoiZoom）
	static final class VoronoiZoom extends MiteGenLayer {
		VoronoiZoom(long s, MiteGenLayer p) { super(s); this.parent = p; }

		@Override
		public int[] getInts(int par1, int par2, int w, int h, int fifth) {
			par1 -= 2;
			par2 -= 2;
			byte var5 = 2;
			int var6 = 1 << var5;
			int var7 = par1 >> var5;
			int var8 = par2 >> var5;
			int var9 = (w >> var5) + 3;
			int var10 = (h >> var5) + 3;
			int[] var11 = this.parent.getInts(var7, var8, var9, var10, fifth);
			int var12 = var9 << var5;
			int var13 = var10 << var5;
			int[] var14 = new int[var12 * var13];
			for (int var15 = 0; var15 < var10 - 1; var15++) {
				int var16 = var11[0 + (var15 + 0) * var9];
				int var17 = var11[0 + (var15 + 1) * var9];
				for (int var18 = 0; var18 < var9 - 1; var18++) {
					double var19 = var6 * 0.9;
					long p1 = var18 + var7 << var5;
					long p3 = var15 + var8 << var5;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					double var21 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					double var23 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					p1 = var18 + var7 + 1 << var5;
					p3 = var15 + var8 << var5;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					double var25 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19 + var6;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					double var27 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					p1 = var18 + var7 << var5;
					p3 = var15 + var8 + 1 << var5;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					double var29 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					double var31 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19 + var6;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					p1 = var18 + var7 + 1 << var5;
					p3 = var15 + var8 + 1 << var5;
					this.c = this.b;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p1;
					this.c = this.c * (this.c * MUL + INC);
					this.c += p3;
					double var33 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19 + var6;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					double var35 = ((this.c >> 24 & 1023L) / 1024.0 - 0.5) * var19 + var6;
					this.c = this.c * (this.c * MUL + INC);
					this.c = this.c + this.b;
					int var37 = var11[var18 + 1 + (var15 + 0) * var9];
					int var38 = var11[var18 + 1 + (var15 + 1) * var9];
					for (int var39 = 0; var39 < var6; var39++) {
						int var40 = ((var15 << var5) + var39) * var12 + (var18 << var5);
						for (int var41 = 0; var41 < var6; var41++) {
							double var42 = (var39 - var23) * (var39 - var23) + (var41 - var21) * (var41 - var21);
							double var44 = (var39 - var27) * (var39 - var27) + (var41 - var25) * (var41 - var25);
							double var46 = (var39 - var31) * (var39 - var31) + (var41 - var29) * (var41 - var29);
							double var48 = (var39 - var35) * (var39 - var35) + (var41 - var33) * (var41 - var33);
							if (var42 < var44 && var42 < var46 && var42 < var48) {
								var14[var40++] = var16;
							} else if (var44 < var42 && var44 < var46 && var44 < var48) {
								var14[var40++] = var37;
							} else if (var46 < var42 && var46 < var44 && var46 < var48) {
								var14[var40++] = var17;
							} else {
								var14[var40++] = var38;
							}
						}
					}
					var16 = var37;
					var17 = var38;
				}
			}
			int[] var50 = new int[w * h];
			for (int var16 = 0; var16 < h; var16++) {
				System.arraycopy(var14, (var16 + (par2 & var6 - 1)) * (var9 << var5) + (par1 & var6 - 1), var50, var16 * w, w);
			}
			return var50;
		}
	}
}
