package com.mite.content;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** BlockHardness / EnumMaterialHardness。02采集方块的硬度共用映射，未映射返回现代输入。 */
public final class MiteStartingBlockHardness {
	private MiteStartingBlockHardness() { }
	public static float of(BlockState state, float fallback) {
		if (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				|| state.getBlock() instanceof MiteOnionBlock || state.getBlock() instanceof MiteDeadCropBlock) {
			int age = state.getValue(CropBlock.AGE);
			// anr.<init>:16 sets 0.02F through aqz.c; anr.getBlockHardness:255-256
			// checks the entire metadata, so blighted age zero (metadata 8) is not zero hardness.
			int metadata = age | (!MiteCropState.isDead(state) && MiteCropState.isBlighted(state) ? 8 : 0);
			return metadata == 0 ? 0.0F : 0.02F * (age == 7 ? 2 : 1);
		}
		float hardness = of(state.getBlock(), fallback);
		// arm:313-341: only the four horizontal attachments count; the minimum is one.
		if (state.is(Blocks.VINE)) {
			return hardness * MiteVineHarvest.units(state);
		}
		// BlockSlab/BlockDoubleSlab: registered R196 single slabs have double counterparts.
		if (state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
				&& r196Hardness(state.getBlock()) != null
				&& state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
						== net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) {
			return hardness * 2.0F;
		}
		// arf.getBlockHardness: depth is 1..8; the full snow block is separate.
		if (state.is(Blocks.SNOW)) {
			return hardness * state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS);
		}
		return hardness;
	}
	public static float of(Block block, float fallback) {
		// aqz:136 .c(0.75F) overrides aqs.<init>:8 .c(0); aqs has no hardness override for metadata 3/4.
		if (block == MiteBlocks.INFESTED_NETHERRACK || block == MiteBlocks.INFESTED_COPPERSPINE) return 0.75F;
		Float r196 = r196Hardness(block);
		if (r196 != null) {
			return r196;
		}
		if (block == Blocks.OAK_LOG || block == Blocks.SPRUCE_LOG || block == Blocks.BIRCH_LOG || block == Blocks.JUNGLE_LOG) return 1.2F;
		if (block == Blocks.OAK_PLANKS || block == Blocks.SPRUCE_PLANKS || block == Blocks.BIRCH_PLANKS || block == Blocks.JUNGLE_PLANKS) return 1.2F * 2.0F / 3.0F;
		if (block == Blocks.OAK_LEAVES || block == Blocks.SPRUCE_LEAVES || block == Blocks.BIRCH_LEAVES || block == Blocks.JUNGLE_LEAVES) return 0.2F;
		if (block == Blocks.OAK_SAPLING || block == Blocks.SPRUCE_SAPLING || block == Blocks.BIRCH_SAPLING || block == Blocks.JUNGLE_SAPLING
				|| block == Blocks.SHORT_GRASS || block == Blocks.FERN) return 0.02F;
		if (block == Blocks.DEAD_BUSH) return 0.04F;
		if (block == Blocks.GRAVEL) return 0.8F;
		if (block == Blocks.SAND) return 0.4F;
		if (block == Blocks.DIRT || block == Blocks.GRASS_BLOCK) return 0.5F;
		if (block == Blocks.CLAY || block == Blocks.SANDSTONE) return 1.0F;
		if (block == Blocks.COBWEB) return 0.1F;

		// —— R196 BlockHardness.java:1-104 ——（现代硬度与 R196 不同的方块逐个对齐）
		if (block == Blocks.STONE) return 2.4F;                       // BlockHardness.stone = akc.stone.getFullBlockHardness() = 2.4（EnumMaterialHardness.stone）
		if (block == Blocks.COBBLESTONE) return 1.5F;
		if (block == Blocks.OBSIDIAN) return 8.0F;
		if (block == Blocks.NETHERRACK) return 4.0F;
		if (block == Blocks.GLOWSTONE) return 3.0F;
		if (block == Blocks.GLASS) return 0.1F;
		if (block == Blocks.GLASS_PANE) return 0.02F;
		if (block == Blocks.SPONGE || block == Blocks.WET_SPONGE) return 0.2F;
		if (block == Blocks.COAL_ORE) return 1.5F;
		if (block == Blocks.IRON_ORE) return 3.0F;
		if (block == Blocks.GOLD_ORE) return 2.5F;
		if (block == Blocks.DIAMOND_ORE) return 2.5F;
		if (block == Blocks.REDSTONE_ORE) return 2.0F;
		if (block == Blocks.LAPIS_ORE) return 2.0F;
		if (block == Blocks.EMERALD_ORE) return 2.5F;
		if (block == Blocks.NETHER_QUARTZ_ORE) return 2.5F;
		if (block == Blocks.BOOKSHELF) return 0.5F;
		if (block == Blocks.RAIL) return 0.5F;
		if (block == Blocks.PISTON || block == Blocks.STICKY_PISTON) return 0.5F;
		if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) return 0.5F;
		if (block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER) return 1.5F;
		if (block == Blocks.CACTUS) return 0.5F;
		if (block == Blocks.JUKEBOX) return 0.5F;
		if (block == Blocks.PUMPKIN) return 0.5F;
		if (block == Blocks.CARVED_PUMPKIN || block == Blocks.JACK_O_LANTERN) return 0.25F;
		if (block == Blocks.MELON) return 0.5F;
		if (block == Blocks.SUGAR_CANE) return 0.04F;
		if (block == Blocks.VINE) return 0.2F;
		if (block == Blocks.MYCELIUM) return 0.1F;
		if (block == Blocks.LILY_PAD) return 0.02F;
		if (block == Blocks.NETHER_BRICKS) return 4.0F;
		if (block == Blocks.STONE_BRICKS) return 2.0F;
		if (block == Blocks.BRICKS) return 1.5F;
		if (block == Blocks.SNOW) return 0.4F / 8.0F;
		if (block == Blocks.SNOW_BLOCK) return 0.4F;
		if (block == Blocks.ICE || block == Blocks.PACKED_ICE) return 1.2F;
		if (block == Blocks.REDSTONE_BLOCK) return 2.5F;
		if (block == Blocks.COAL_BLOCK) return 1.0F;
		if (block == Blocks.HAY_BLOCK) return 0.4F;
		if (block == Blocks.COCOA) return 0.1F;
		if (block == Blocks.TORCH || block == Blocks.SOUL_TORCH) return 0.0F;
		if (block == Blocks.TNT) return 0.0F;
		if (block == Blocks.LEVER) return 0.5F;
		if (block == Blocks.LADDER) return 0.5F;
		if (block == Blocks.CRAFTING_TABLE) return 1.6F;
		if (block == Blocks.ENCHANTING_TABLE || block == Blocks.BREWING_STAND || block == Blocks.CAULDRON) return 1.6F;
		if (block == Blocks.HOPPER) return 1.6F;
		if (block == Blocks.BEACON) return 0.5F;
		if (block == Blocks.DAYLIGHT_DETECTOR) return 0.2F;
		if (block == Blocks.REDSTONE_LAMP) return 0.2F;
		if (block == Blocks.DISPENSER || block == Blocks.DROPPER) return 0.5F;
		if (block == Blocks.CAKE) return 0.05F;
		if (block == Blocks.TERRACOTTA) return 2.0F;
		if (block == Blocks.BROWN_MUSHROOM_BLOCK || block == Blocks.RED_MUSHROOM_BLOCK
				|| block == Blocks.MUSHROOM_STEM) return 0.2F;
		if (block.defaultBlockState().is(BlockTags.BEDS)) return 0.2F; // aqz.X.c(0.2F)
		if (block.defaultBlockState().is(BlockTags.WOOL_CARPETS)) return 0.1F; // aqz.cC.c(0.1F):199
		if (block.defaultBlockState().is(BlockTags.WOODEN_BUTTONS)) return 0.5F; // aqz.ck.c(0.5F):182
		if (block.defaultBlockState().is(BlockTags.WOODEN_PRESSURE_PLATES)) return 0.5F; // aqz.aR.c(0.5F):112
		if (block.defaultBlockState().is(BlockTags.WOODEN_TRAPDOORS)) return 0.8F; // ari.<init>: planks
		if (block.defaultBlockState().is(BlockTags.WOODEN_FENCES)) return 0.4F;
		if (block.defaultBlockState().is(BlockTags.WOODEN_DOORS)) return 0.25F; // anz: 0.5F * wood durability
		if (block.defaultBlockState().is(BlockTags.STANDING_SIGNS)
				|| block.defaultBlockState().is(BlockTags.WALL_SIGNS)) return 0.1F; // aqj.<init>
		if (block.defaultBlockState().is(BlockTags.ANVIL)) return 1.6F;
		// 染色陶瓦（R196 stained hardened_clay，材质 hardened_clay = 2.0）；BlockTags.TERRACOTTA 含现代釉陶（R196 无对应）→ 差异登记。
		if (block.defaultBlockState().is(BlockTags.TERRACOTTA)) return 2.0F;

		// —— 2026-10-13 逐项核对 `BlockHardness.java:1-104` 后**补齐的缺失映射**（此前落到现代 fallback）——
		if (block == Blocks.LAPIS_BLOCK) return 2.0F;                    // blockLapis = 2.0
		if (block == Blocks.END_STONE) return 2.4F;                      // whiteStone = stone = 2.4（canonical aqz.bO id 121 = end_stone）
		if (block == Blocks.NOTE_BLOCK) return 0.5F;                     // music = 0.5
		if (block == Blocks.SPAWNER) return 0.5F;                        // spawner = 0.5
		if (block == Blocks.FARMLAND) return 0.5F;                       // tilledField = 0.5
		if (block == Blocks.INFESTED_STONE || block == Blocks.INFESTED_COBBLESTONE
				|| block == Blocks.INFESTED_STONE_BRICKS || block == Blocks.INFESTED_MOSSY_STONE_BRICKS
				|| block == Blocks.INFESTED_CRACKED_STONE_BRICKS || block == Blocks.INFESTED_CHISELED_STONE_BRICKS
				|| block == Blocks.INFESTED_DEEPSLATE) return 0.75F;      // silverfish = 0.75
		if (block == Blocks.PUMPKIN_STEM || block == Blocks.MELON_STEM || block == Blocks.ATTACHED_PUMPKIN_STEM
				|| block == Blocks.ATTACHED_MELON_STEM) return 0.02F;     // pumpkinStem / melonStem = 0.02
		if (block == Blocks.NETHER_BRICK_FENCE) return 1.6F;             // netherFence = 1.6
		if (block == Blocks.NETHER_BRICK_STAIRS) return 2.0F;            // netherStairs = 2.0
		if (block == Blocks.NETHER_WART) return 0.0F;                   // apl(115) sets no hardness; aqz.cG defaults to 0
		if (block.defaultBlockState().is(BlockTags.WOOL)) return 0.1F;    // cloth = 0.1
		if (block.defaultBlockState().is(BlockTags.SMALL_FLOWERS)) return 0.0F; // flower = 0.0
		if (block.defaultBlockState().is(BlockTags.WOODEN_STAIRS)) return 0.8F; // aqp:12 model planks C // stairsWood = 0.5
		if (block.defaultBlockState().is(BlockTags.WOODEN_SLABS)) return 0.4F; // BlockSlab:110, Group2:30  // slabWood = 0.5
		if (block.defaultBlockState().is(BlockTags.SKULLS)) return 0.1F;        // skull = 0.1

		return fallback;
	}
	// —— 2026-10-13 统筹验收 ②：canonical `aqz.getBlockHardness` 逐方块值（含 `BlockHardness.*` 常量/.c(f)/.r()/.setHardnessRelativeToWood），
	// 由 `tools/extract-r196-block-props.ps1` + `tools/build-port-r196-hardness.ps1` 机械导出为
	// `data/mite/reference/r196_block_hardness.tsv`（port 方块注册名 → 硬度）。命中即用，未命中回退下方手写映射/现代 fallback。
	private static volatile java.util.Map<String, Float> r196Hardness;

	private static java.util.Map<String, Float> r196HardnessMap() {
		java.util.Map<String, Float> map = r196Hardness;
		if (map != null) {
			return map;
		}
		synchronized (MiteStartingBlockHardness.class) {
			if (r196Hardness == null) {
				java.util.Map<String, Float> loaded = new java.util.HashMap<>();
				try (var in = MiteStartingBlockHardness.class.getResourceAsStream("/data/mite/reference/r196_block_hardness.tsv")) {
					if (in != null) {
						for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
							if (line.isBlank() || line.startsWith("#")) {
								continue;
							}
							String[] p = line.strip().split("\t");
							if (p.length >= 2) {
								try {
									loaded.put(p[0].strip(), Float.parseFloat(p[1].strip()));
								} catch (NumberFormatException ignored) {
								}
							}
						}
					}
				} catch (java.io.IOException ignored) {
				}
				r196Hardness = loaded;
			}
			return r196Hardness;
		}
	}

	private static Float r196Hardness(Block block) {
		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
		return id == null ? null : r196HardnessMap().get(id.toString());
	}

	/**
	 * ss:686 uses registered cG, or aqp's model resistance, never metadata-dependent mining hardness.
	 * Values are dumped from all 221 initialized canonical blocks, projected onto explicit block-item carriers.
	 * Null means a host-only/unmapped block; the caller keeps that compatibility boundary explicit.
	 */
	public static Float auditedRegisteredExplosionResistance(Block block) {
		var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
		return id == null ? null : ExplosionResistance.VALUES.get(id.toString());
	}

	private static final class ExplosionResistance {
		static final java.util.Map<String, Float> VALUES = load();
		private static java.util.Map<String, Float> load() {
			java.util.Map<String, Float> result = new java.util.HashMap<>();
			for (String line : MiteReferenceTables.lines("/data/mite/reference/r196_block_explosion_resistance.tsv")) {
				if (line.isBlank() || line.startsWith("#")) continue;
				String[] columns = line.split("\t");
				if (columns.length < 3) throw new IllegalStateException("Malformed R196 explosion resistance row: " + line);
				if (result.put(columns[0], Float.parseFloat(columns[1])) != null)
					throw new IllegalStateException("Duplicate R196 explosion resistance: " + columns[0]);
			}
			if (result.isEmpty()) throw new IllegalStateException("Missing R196 explosion resistance table");
			return java.util.Map.copyOf(result);
		}
	}

	/**
	 * R196 aqz:89 registers obsidian cG=2.4F; modern mining/destroy speed is not that value.
	 * Keep this narrow override separate from the mining-hardness table until each block's
	 * canonical cG has been audited independently.
	 */
	public static float explosionResistance(BlockState state, float fallback) {
		return state.is(Blocks.OBSIDIAN) ? 2.4F : fallback;
	}

	/** uf.getRelativeBlockHardness/getRelativeStrVsBlock/getDamageVsBlock:931-958。 */
	public static float damage(float hardness, float strength) {
		float relative;
		if (hardness == 0.0F) relative = 0.0F;
		else if (!(hardness < 0.0F) && !(strength <= 0.0F)) {
			relative = hardness / strength;
			if (relative < 0.0029296875F) relative = 0.0F;
		} else relative = -1.0F;
		float str = relative < 0.0F ? 0.0F : relative == 0.0F ? 512.0F : 1.0F / relative;
		return str / 512.0F;
	}
}
