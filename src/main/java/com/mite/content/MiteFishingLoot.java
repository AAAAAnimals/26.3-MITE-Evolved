package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

/**
 * R196 钓鱼战利品判定（{@code ul.java:386-410}，{@code EntityFishHook.getFishType()}）。
 *
 * <p>canonical 顺序（逐行）：
 * <ol>
 *   <li>{@code :387} {@code if (this.ab.nextFloat() < 0.8F) return yc.aW;} —— 80% 直接小鱼；</li>
 *   <li>{@code :391-396} 钩所在群系 {@code q.a(x,z) != acq.b}（**仅基类 Ocean**，不含 FrozenOcean）⇒ 小鱼；</li>
 *   <li>{@code :398-407} 以钩为中心 {@code dx/dz ∈ [-16,16]}、{@code dy ∈ [-3,0]} 扫描
 *       {@code aqz.A}(dirt id 3) / {@code aqz.z}(grass id 2) / {@code aqz.J}(sand id 12)，
 *       命中任一 ⇒ 小鱼；</li>
 *   <li>{@code :409} 否则 {@code yc.fishLargeRaw}（大生鱼）。</li>
 * </ol>
 *
 * <p>端口映射：{@code yc.aW}＝{@code yc.java:90} {@code ItemMeat(93, …, "fishRaw")}（vanilla {@code fish_raw} 贴图）
 * ⇒ {@code minecraft:cod}；{@code yc.fishLargeRaw}＝{@code yc.java:499} {@code ItemMeat(973, …, "fish_salmon_raw")}
 * ⇒ {@code mite:fish_large_raw}（port 已注销 `minecraft:salmon`，见 `mite/remove_items.txt:956`）。
 * 群系比较：port 把 R196 群系注册为 {@code mite:ocean}（{@code MiteBiomeSource.java:35}），故按注册名判等。
 */
public final class MiteFishingLoot {
	/** R196 {@code acq.b}（Ocean，id 0）在端口注册表里的键。 */
	private static final ResourceKey<Biome> OCEAN = ResourceKey.create(Registries.BIOME, Identifier.parse("mite:ocean"));

	private MiteFishingLoot() {
	}

	/** {@code yc.aW}：小鱼（{@code minecraft:cod}，对应 R196 {@code fishRaw}）。 */
	public static Item small() {
		return Items.COD;
	}

	/** {@code yc.fishLargeRaw}：大生鱼（{@code mite:fish_large_raw}）。 */
	public static Item large() {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("mite:fish_large_raw"));
	}

	/**
	 * 复刻 {@code ul.java:386-410}，返回本次应钓上的物品。
	 *
	 * @param level  服务端世界
	 * @param random 钩自身的随机源（canonical {@code this.ab}）
	 * @param hookX  钩浮点 X
	 * @param hookY  钩浮点 Y
	 * @param hookZ  钩浮点 Z
	 */
	public static Item fishType(ServerLevel level, RandomSource random, double hookX, double hookY, double hookZ) {
		if (random.nextFloat() < 0.8F) {
			return small();
		}

		int x = floor(hookX);
		int y = floor(hookY - 0.2F);
		int z = floor(hookZ);

		if (!isBaseOcean(level, x, z)) {
			return small();
		}

		for (int dx = -16; dx <= 16; dx++) {
			for (int dz = -16; dz <= 16; dz++) {
				for (int dy = -3; dy <= 0; dy++) {
					BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
					var state = level.getBlockState(pos);

					if (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SAND)) {
						return small();
					}
				}
			}
		}

		return large();
	}

	/** canonical {@code ls.c(double)}：向零截断的地板取整。 */
	private static int floor(double value) {
		int i = (int) value;
		return value < (double) i ? i - 1 : i;
	}

	/** {@code q.a(x,z) != acq.b}：只认基类 Ocean（{@code mite:ocean}），FrozenOcean 不算。 */
	private static boolean isBaseOcean(ServerLevel level, int x, int z) {
		return level.getBiome(new BlockPos(x, 0, z)).unwrapKey().map(OCEAN::equals).orElse(false);
	}
}
