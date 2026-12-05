package com.mite.content;

/**
 * S1-066 主世界群系参数目录（canonical {@code acq} 子类初始化）。
 *
 * <p>供粗窗口 D/E、细列 top/filler/temp、洞穴频率（{@code aeq} 的 acq.c/h/o/e）与 Ocean 资格共用。
 * 每项标注 canonical 依据（静态定义行 + 子类构造覆盖）。**未知 id 显式失败**，不回退 Plains。
 *
 * <p>D/E = {@code acq.b(float,float)}（acq:112-113）；F = {@code acq.a(float,float)}（温度，{@code j()} 返回 F，acq:197-199）；
 * A/B 默认 {@code acq.A=aqz.z(草=2)}、{@code acq.B=aqz.A(泥土=3)}，仅 Desert 类(acw)、Beach 类(acp) 覆盖为砂(12)。
 */
public final class MiteBiomeCatalog {
	public static final class Entry {
		public final int id;
		public final float depth;
		public final float scale;
		public final byte top;
		public final byte filler;
		public final float temperature;
		/** canonical acq rainfall (1.6.4 BiomeGenBase.rainfall / .a(temp, rainfall) 2nd arg); acq:177-179 e() = rainfall > 0.85F. */
		public final float rainfall;
		public final String provenance;

		Entry(int id, float depth, float scale, int top, int filler, float temperature, float rainfall, String provenance) {
			this.id = id;
			this.depth = depth;
			this.scale = scale;
			this.top = (byte) top;
			this.filler = (byte) filler;
			this.temperature = temperature;
			this.rainfall = rainfall;
			this.provenance = provenance;
		}
	}

	private static final Entry[] BY_ID = new Entry[256];

	static {
		// id, D, E, top, filler, F, provenance（acq 静态行 + 子类构造）
		put(0, -1.0F, 0.4F, 2, 3, 0.5F, 0.5F, "acq:9 Ocean ade; b(-1.0,0.4); F default 0.5");
		put(1, 0.1F, 0.3F, 2, 3, 0.8F, 0.4F, "acq:10 Plains adf; a(0.8,0.4)");
		put(2, 0.1F, 0.2F, 12, 12, 1.6F, 0.0F, "acq:11 Desert acw; a(1.6,0.0).b(0.1,0.2); acw:7-8 A=B=sand");
		put(3, 0.3F, 1.5F, 2, 3, 0.4F, 0.3F, "acq:12 ExtremeHills acx; b(0.3,1.5).a(0.4,0.3)");
		put(4, 0.1F, 0.3F, 2, 3, 0.7F, 0.8F, "acq:13 Forest acz; a(0.7,0.8)");
		put(5, 0.1F, 0.4F, 2, 3, 0.05F, 0.8F, "acq:14 Taiga adj; a(0.05,0.8).b(0.1,0.4)");
		put(6, -0.2F, 0.1F, 2, 3, 0.8F, 0.9F, "acq:15 Swampland adi; b(-0.2,0.1).a(0.8,0.9)");
		put(7, -0.5F, 0.0F, 2, 3, 0.5F, 0.5F, "acq:16 River adh; b(-0.5,0.0); F default 0.5");
		put(10, -1.0F, 0.5F, 2, 3, 0.0F, 0.5F, "acq:20 FrozenOcean ade; b(-1.0,0.5).a(0.0,0.5)");
		put(11, -0.5F, 0.0F, 2, 3, 0.0F, 0.5F, "acq:21 FrozenRiver adh; b(-0.5,0.0).a(0.0,0.5)");
		put(12, 0.1F, 0.3F, 2, 3, 0.0F, 0.5F, "acq:22 Ice Plains adb; a(0.0,0.5)");
		put(13, 0.3F, 1.3F, 2, 3, 0.0F, 0.5F, "acq:23 Ice Mountains adb; b(0.3,1.3).a(0.0,0.5)");
		put(16, 0.0F, 0.1F, 12, 12, 1.0F, 0.4F, "acq:24 Beach acp; a(1.0,0.4).b(0.0,0.1); acp:5-6 A=B=sand");
		put(17, 0.3F, 0.8F, 12, 12, 1.6F, 0.0F, "acq:25 DesertHills acw; a(1.6,0.0).b(0.3,0.8); acw A=B=sand");
		put(18, 0.3F, 0.7F, 2, 3, 0.7F, 0.8F, "acq:26 ForestHills acz; a(0.7,0.8).b(0.3,0.7)");
		put(19, 0.3F, 0.8F, 2, 3, 0.05F, 0.8F, "acq:27 TaigaHills adj; a(0.05,0.8).b(0.3,0.8)");
		put(20, 0.2F, 0.8F, 2, 3, 0.4F, 0.3F, "acq:28 ExtremeHillsEdge acx; b(0.2,0.8).a(0.4,0.3)");
		put(21, 0.2F, 0.4F, 2, 3, 1.2F, 0.9F, "acq:29 Jungle adc; a(1.2,0.9).b(0.2,0.4)");
		put(22, 1.8F, 0.5F, 2, 3, 1.2F, 0.9F, "acq:30 JungleHills adc; a(1.2,0.9).b(1.8,0.5)");
		put(23, -0.5F, 0.0F, 2, 3, 1.4F, 0.0F, "acq:31 DesertRiver adh; b(-0.5,0.0).a(1.4,0.0)");
		put(24, -0.5F, 0.0F, 2, 3, 1.0F, 0.9F, "acq:32 JungleRiver adh; b(-0.5,0.0).a(1.0,0.9)");
		put(25, -0.5F, 0.0F, 2, 3, 0.8F, 0.9F, "acq:33 SwampRiver adh; b(-0.5,0.0).a(0.8,0.9)");
	}

	private static void put(int id, float d, float e, int top, int filler, float f, float rainfall, String prov) {
		BY_ID[id] = new Entry(id, d, e, top, filler, f, rainfall, prov);
	}

	/** 未知 id 显式失败（群系 id 非 signed block byte：先判 0..255 再查表，不用 id&255 把 256/-256 当 Ocean）。 */
	public static Entry get(int id) {
		if (id < 0 || id >= BY_ID.length) {
			throw new IllegalArgumentException("MiteBiomeCatalog: biome id out of range 0..255: " + id);
		}
		Entry e = BY_ID[id];
		if (e == null) {
			throw new IllegalArgumentException("MiteBiomeCatalog: unknown biome id " + id);
		}
		return e;
	}

	/** 非失败式查询（玩法频道路径用；未知/越界返回 null，不抛异常）。 */
	public static Entry find(int id) {
		return id >= 0 && id < BY_ID.length ? BY_ID[id] : null;
	}

	public static boolean isOcean(int id) {
		return id == 0; // acq.b Ocean
	}

	/** canonical {@code acq.isJungleBiome:251-253}：{@code Jungle || JungleHills || JungleRiver}。 */
	public static boolean isJungle(int id) {
		return id == MiteBiomeSampler.JUNGLE || id == MiteBiomeSampler.JUNGLE_HILLS
				|| id == MiteBiomeSampler.JUNGLE_RIVER;
	}

	/** canonical {@code acq.isSwampBiome:259-261}：{@code Swampland || SwampRiver}。 */
	public static boolean isSwamp(int id) {
		return id == MiteBiomeSampler.SWAMPLAND || id == MiteBiomeSampler.SWAMP_RIVER;
	}

	/** canonical {@code aeq.a:335-343} 频率分类：acq.c=Plains, acq.h=Swampland, acq.o=IceMountains, acq.e=ExtremeHills。 */
	public static MiteCaveGenerator.BiomeCat caveCategory(int id) {
		if (id == 1) {
			return MiteCaveGenerator.BiomeCat.PLAINS;
		}
		if (id == 6) {
			return MiteCaveGenerator.BiomeCat.SWAMPLAND;
		}
		if (id == 13) {
			return MiteCaveGenerator.BiomeCat.ICE_MOUNTAINS;
		}
		if (id == 3) {
			return MiteCaveGenerator.BiomeCat.EXTREME_HILLS;
		}
		return MiteCaveGenerator.BiomeCat.OTHER;
	}

	private MiteBiomeCatalog() {
	}
}
