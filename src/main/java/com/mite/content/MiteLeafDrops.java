package com.mite.content;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * O-302：R196 **树叶 / 藤蔓 / 枯木** 的掉落（canonical {@code aoz.dropBlockAsEntityItem:224-242}、
 * {@code ant.dropBlockAsEntityItem:64-82}、{@code arm.dropBlockAsEntityItem:348-355}）。
 *
 * <pre>
 * aoz:224-242  public int dropBlockAsEntityItem(BlockBreakInfo info) {
 *                 if (BitHelper.isBitSet(info.getMetadata(), 4)) return 0;              // ① 玩家放置 ⇒ 不掉
 *                 else if (info.getBiome().isSwampBiome() &amp;&amp; info.world.s.nextInt(2) == 0) return 0;  // ② 沼泽 50%
 *                 else {
 *                    int leaf_kind = this.getBlockSubtype(info.getMetadata());          // 0 oak,1 spruce,2 birch,3 jungle
 *                    int num_drops;
 *                    if ((num_drops = dropBlockAsEntityItem(info, aqz.D.cF, leaf_kind, 1, 0.01F)) &gt; 0) return num_drops; // ③ 树苗 1%
 *                    else if ((num_drops = dropBlockAsEntityItem(info, yc.F.cv, 0, 1, 0.05F)) &gt; 0) return num_drops;     // ④ 木棍 5%
 *                    else if (leaf_kind == 0)                                                                          // ⑤ 果子 0.5%
 *                       return dropBlockAsEntityItem(info, info.getBiome().isJungleBiome() ? yc.orange.cv : yc.l.cv, 0, 1, 0.005F);
 *                    else return leaf_kind == 3 ? dropBlockAsEntityItem(info, yc.banana.cv, 0, 1, 0.005F) : 0;
 *                 }
 *              }
 * ant:64-82    普通(deadbush) 5% 木棍；witherwood(metadata 1) 50% 木棍
 * arm:348-355  dropBlockAsEntityItem ⇒ world.destroyBlock(info, false, true) ⇒ **不掉任何东西**
 * </pre>
 *
 * <p><b>RNG</b>：aoz 的每次候选掉落都是 `aqz:1302-1303` 的 `if (world.s.nextFloat() &lt; chance)`，
 * 且三次候选**顺序固定**（树苗 → 木棍 → 果子），失败会继续下一次抽取；沼泽门的 `nextInt(2)` 在**三次抽取之前**。
 * 本类严格按这个顺序消耗 `level.getRandom()`（= canonical `info.world.s`）。
 *
 * <p><b>爆炸上下文（O-313）</b>：canonical {@code aqz:1284-1297} 在 {@code BlockBreakInfo.wasExploded()} 时按材质折扣：
 * 雪/人造雪/玻璃 {@code chance *= 0.4F}；植物/仙人掌/藤蔓/蛋糕 {@code chance = 0.0F}；
 * {@code chance <= 0} 时**直接 return，不消耗 nextFloat**（{@code aqz:1295-1297}）。
 * <ul>
 *   <li><b>枯木/枯萎木</b>：canonical {@code ant:8} = {@code akc.l}（藤蔓档）⇒ 爆炸时**一根木棍都不掉**；
 *      由 {@link MiteExplosionDropContext}（{@code R196ExplosionDropContextMixin} 在
 *       {@code BlockBehaviour.onExplosionHit} 的入口/出口压弹栈）+ 本类的 {@code exploded} 门实现，且不抽随机数。</li>
 *   <li><b>树叶</b>：canonical {@code aoz:18} = {@code akc.tree_leaves}，**不在任何折扣档** ⇒
 *       爆炸照常走 1% / 5% / 0.5%，**不加**该门（守卫负例锁定）。</li>
 * </ul>
 *
 * <p><b>另一处已登记的移植等价</b>：{@code ant:74-76} 枯木 {@code wasNotLegal()} 后仍继续算 5%，
 * 端口由 {@link MiteLeafDecay} 统一接管自然凋落，只处理玩家破坏/自然摧毁的掉落。
 */
public final class MiteLeafDrops {
	private MiteLeafDrops() {
	}

	/** 叶子类别（R196 metadata 低两位）。 */
	private static int leafKind(BlockState state) {
		if (state.is(Blocks.SPRUCE_LEAVES)) {
			return 1;
		}

		if (state.is(Blocks.BIRCH_LEAVES)) {
			return 2;
		}

		if (state.is(Blocks.JUNGLE_LEAVES)) {
			return 3;
		}

		return 0;   // oak
	}

	private static boolean isJungle(ServerLevel level, BlockPos pos) {
		int id = MiteAgricultureClimate.biomeId(level, pos);

		if (id >= 0) {
			return MiteBiomeCatalog.isJungle(id);
		}

		return level.getBiome(pos).unwrapKey()
				.map(key -> key.identifier().getPath().contains("jungle"))
				.orElse(false);
	}

	private static boolean isSwamp(ServerLevel level, BlockPos pos) {
		int id = MiteAgricultureClimate.biomeId(level, pos);

		if (id >= 0) {
			return MiteBiomeCatalog.isSwamp(id);
		}

		return level.getBiome(pos).unwrapKey()
				.map(key -> key.identifier().getPath().contains("swamp"))
				.orElse(false);
	}

	private static Item miteItem(String path, Item fallback) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", path)).orElse(fallback);
	}

	private static ItemStack saplingFor(int kind) {
		return new ItemStack(switch (kind) {
			case 1 -> Items.SPRUCE_SAPLING;
			case 2 -> Items.BIRCH_SAPLING;
			case 3 -> Items.JUNGLE_SAPLING;
			default -> Items.OAK_SAPLING;
		});
	}

	/**
	 * 断/自然移除方块时的掉落覆盖（返回 {@code null} = 不覆盖，交给现代 loot table）。
	 *
	 * <p>只接管三类：4 种原版树叶、藤蔓、枯木/枯萎木。
	 */
	public static List<ItemStack> overrideDrops(ServerLevel level, BlockPos pos, BlockState state) {
		if (isLeaves(state)) {
			return leavesDrops(level, pos, state);
		}

		if (state.is(Blocks.VINE)) {
			return List.of();   // arm:348-355
		}

		// O-313：canonical 枯木/枯萎木材质 = akc.l（藤蔓档，ant:8）⇒ aqz:1288-1289 爆炸时 chance = 0.0F，
		// 一根木棍都不掉；且 aqz:1295-1297 在 chance &lt;= 0 时**直接 return**，不消耗 nextFloat。
		// 树叶材质 akc.tree_leaves（aoz:18）不在任何折扣档 ⇒ 树叶**不**受此门影响（爆炸照常掉落）。
		boolean exploded = MiteExplosionDropContext.wasExploded();

		if (state.is(Blocks.DEAD_BUSH)) {
			return exploded ? List.of() : deadbushDrops(level, 0.05F);   // ant:78-81
		}

		if (isWitherwood(state)) {
			return exploded ? List.of() : deadbushDrops(level, 0.5F);    // ant:72
		}

		return null;
	}

	private static boolean isLeaves(BlockState state) {
		return state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES);
	}

	private static boolean isWitherwood(BlockState state) {
		return MiteBlocks.WITHERWOOD != null && state.is(MiteBlocks.WITHERWOOD);
	}

	/** canonical {@code aoz:224-242}。 */
	private static List<ItemStack> leavesDrops(ServerLevel level, BlockPos pos, BlockState state) {
		RandomSource random = level.getRandom();

		if (state.getValue(LeavesBlock.PERSISTENT)) {              // aoz:225-226（metadata bit 4 = 玩家放置）
			return List.of();
		}

		if (isSwamp(level, pos) && random.nextInt(2) == 0) {      // aoz:227-228（先抽，再进入三次候选）
			return List.of();
		}

		int kind = leafKind(state);

		if (random.nextFloat() < 0.01F) {                          // aoz:232 树苗 1%
			return List.of(saplingFor(kind));
		}

		if (random.nextFloat() < 0.05F) {                          // aoz:234 木棍 5%
			return List.of(new ItemStack(Items.STICK));
		}

		if (kind == 0) {                                           // aoz:236-237 橡树：丛林群系 ⇒ 橘子，否则苹果
			return random.nextFloat() < 0.005F
					? List.of(new ItemStack(isJungle(level, pos)
							? miteItem("orange", Items.APPLE) : Items.APPLE))
					: List.of();
		}

		if (kind == 3) {                                           // aoz:238-239 丛林叶 ⇒ 香蕉
			return random.nextFloat() < 0.005F
					? List.of(new ItemStack(miteItem("banana", Items.STICK)))
					: List.of();
		}

		return List.of();                                          // aoz:239 else 0
	}

	/** canonical {@code ant:64-82}（0.05F / 0.5F 单次判定）。 */
	private static List<ItemStack> deadbushDrops(ServerLevel level, float chance) {
		return level.getRandom().nextFloat() < chance ? List.of(new ItemStack(Items.STICK)) : List.of();
	}

	/** 供守卫/调试：该方块是否被本类接管。 */
	public static boolean handles(BlockState state) {
		return isLeaves(state) || state.is(Blocks.VINE) || state.is(Blocks.DEAD_BUSH) || isWitherwood(state);
	}
}
