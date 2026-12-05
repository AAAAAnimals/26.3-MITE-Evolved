package com.mite.content;

import net.minecraft.util.RandomSource;

/**
 * Canonical **client** interpreter for {@code Packet85SimpleSignal}/{@code EnumBlockFX}
 * ({@code bcw.handleBlockFX:1675-1758}).
 *
 * <p>canonical 该包由客户端解释：**粒子抖动用 {@code Math.random()}（客户端 java 随机，不消费世界/实体 RNG）**，
 * 只有 {@code random.fizz} 的音高用 {@code bcw.e}（= 当前连接 {@code ClientPacketListener.random}）。
 * 服务端只发分支号 + 方块坐标（{@code abw.blockFX:5907-5921}）。
 */
public final class MiteR196BlockFxClientFX {
	/** {@code EnumBlockFX} 序号（{@code bcw:1681-1754} 用到的分支）。 */
	public static final int LAVA_MIXING_WITH_WATER = 0;
	public static final int WATER_EVAPORATION_IN_HELL = 1;
	public static final int STEAM = 2;
	public static final int STEAM_PARTICLES_ONLY = 3;
	public static final int SMOKE_AND_STEAM = 4;
	public static final int ITEM_CONSUMED_BY_LAVA = 5;

	public interface Sink {
		/** {@code canonicalName} 是 R196 {@code EnumParticle} 名：explode / smoke / largesmoke。 */
		void particle(String canonicalName, double x, double y, double z, double dx, double dy, double dz);

		void fizz(double x, double y, double z, float volume, float pitch);
	}

	private MiteR196BlockFxClientFX() {
	}

	public static boolean isSupported(int kind) {
		return kind >= LAVA_MIXING_WITH_WATER && kind <= ITEM_CONSUMED_BY_LAVA;
	}

	/**
	 * {@code bcw.handleBlockFX:1675-1758} 逐分支。坐标是**方块整数坐标**；canonical 的
	 * {@code x + Math.random()} 直接作用在 int 上（先提升为 double）。
	 */
	public static void receive(int kind, int blockX, int blockY, int blockZ,
			Sink sink, RandomSource handlerRandom) {
		if (sink == null || handlerRandom == null || !isSupported(kind)) {
			return;
		}
		int x = blockX;
		int y = blockY;
		int z = blockZ;
		switch (kind) {
			// bcw:1681-1686
			case LAVA_MIXING_WITH_WATER -> {
				for (int i = 0; i < 8; i++) {
					sink.particle("largesmoke", x + Math.random(), y + 1.2, z + Math.random(), 0.0, 0.0, 0.0);
				}
				sink.fizz(x + 0.5F, y + 0.5F, z + 0.5F, 0.5F,
						2.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.8F);
			}
			// bcw:1687-1692
			case WATER_EVAPORATION_IN_HELL -> {
				for (int i = 0; i < 8; i++) {
					sink.particle("largesmoke", x + Math.random(), y + Math.random(), z + Math.random(),
							0.0, 0.0, 0.0);
				}
				sink.fizz(x + 0.5F, y + 0.5F, z + 0.5F, 0.5F,
						2.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.8F);
			}
			// bcw:1693-1700
			case STEAM -> {
				for (int i = 0; i < 8; i++) {
					sink.particle("explode", x + Math.random(), y + Math.random(), z + Math.random(),
							0.0, 0.0, 0.0);
				}
				sink.fizz(x + 0.5F, y + 0.5F, z + 0.5F, 0.5F,
						2.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.8F);
			}
			// bcw:1693-1700：同一粒子段，**不播** fizz
			case STEAM_PARTICLES_ONLY -> {
				for (int i = 0; i < 8; i++) {
					sink.particle("explode", x + Math.random(), y + Math.random(), z + Math.random(),
							0.0, 0.0, 0.0);
				}
			}
			// bcw:1701-1710
			case SMOKE_AND_STEAM -> {
				for (int i = 0; i < 6; i++) {
					sink.particle("largesmoke", x + Math.random(), y + Math.random(), z + Math.random(),
							0.0, 0.0, 0.0);
				}
				for (int i = 0; i < 6; i++) {
					sink.particle("explode", x + Math.random(), y + Math.random(), z + Math.random(),
							0.0, 0.0, 0.0);
				}
				sink.fizz(x + 0.5F, y + 0.5F, z + 0.5F, 0.5F,
						2.6F + (handlerRandom.nextFloat() - handlerRandom.nextFloat()) * 0.8F);
			}
			// bcw:1747-1754
			case ITEM_CONSUMED_BY_LAVA -> {
				for (int i = 0; i < 10; i++) {
					sink.particle("smoke",
							x + 0.25 + Math.random() * 0.5,
							y + 0.75 + Math.random() * 0.5,
							z + 0.25 + Math.random() * 0.5,
							0.0, 0.0, 0.0);
				}
				sink.fizz(x + 0.5F, y + 0.5F, z + 0.5F, 0.4F, 2.0F + handlerRandom.nextFloat() * 0.4F);
			}
			default -> {
			}
		}
	}
}