package com.mite.content;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 爆炸掉落的「材质乘子」分类（工单 #18 完整化）。
 *
 * <p>canonical {@code aqz.dropBlockAsEntityItem:1284-1293}：爆炸时
 * {@code akc.x/y/s} → {@code chance *= 0.4F}；{@code akc.k/z/l} 与 {@code akc.E} → {@code chance = 0.0F}；
 * **其余材质不变**（全额掉落）。
 *
 * <p>现代 {@code ExplosionCondition}（{@code survives_explosion}）与 {@code ApplyExplosionDecay}
 * （{@code explosion_decay}）都以 {@code nextFloat() <= 1.0F/radius} 概率衰减——对普通材质属偏差。
 * 本类把现代方块状态映射到 R196 的三档，供两个 mixin 统一判定。
 *
 * <p><b>登记（近似）</b>：以现代方块注册名枚举 R196 材质（非逐材质表）；现代独有植物
 * （bamboo/kelp/seagrass/sweet_berry_bush/tall_grass/sunflower 等，R196 无对应）归 {@link Cat#NORMAL}，
 * 不冒称 R196 材质。
 */
public final class MiteExplosionMaterial {
	private MiteExplosionMaterial() {
	}

	public enum Cat {
		/** R196 普通材质：爆炸全额掉落。 */
		NORMAL,
		/** R196 {@code akc.x/y/s}：爆炸每单位 ×0.4。 */
		FORTY_PERCENT,
		/** R196 {@code akc.k/z/l/E}：爆炸零掉落。 */
		ZERO
	}

	public static Cat of(BlockState state) {
		if (state == null) {
			return Cat.NORMAL;
		}

		Block block = state.getBlock();

		// akc.s（玻璃系：aqz.R glass / aqz.bv glass_pane / aqz.bi glowstone / ana beacon）、akc.x（雪层 aqz.aX）、akc.y（雪块 aqz.aZ）
		if (block == Blocks.GLASS || block == Blocks.GLASS_PANE || block == Blocks.GLOWSTONE
				|| block == Blocks.BEACON
				|| block == Blocks.SNOW || block == Blocks.SNOW_BLOCK) {
			return Cat.FORTY_PERCENT;
		}

		// aoj:116-124（flower_pot id140）+ BlockFlowerPotMulti:82-85（盆栽）：exploded/crushed → 0。
		if (block == Blocks.FLOWER_POT) {
			return Cat.ZERO;
		}

		{
			net.minecraft.resources.Identifier key =
					net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);

			if (key != null && key.getPath().startsWith("potted")) {
				return Cat.ZERO;
			}
		}

		// aqz:1204（默认 handler：{@code this.cU == akc.hardened_clay} → 0）。R196 硬化粘土 = 现代 terracotta。
		if (block == Blocks.TERRACOTTA) {
			return Cat.ZERO;
		}

		// aqz:1212（默认 handler：{@code this.cU == akc.netherrack} → 0）+ apm:8-10（下界岩 aqz.bg id87）→ 0。
		if (block == Blocks.NETHERRACK) {
			return Cat.ZERO;
		}

		// arg:123-125（火把 aqz.av id50「torch_on」）→ 0；现代 torch / wall_torch。
		// `apn`（id75/76 = 红石火把 off/on）extends arg ⇒ 爆炸同样 → 0（apn 自身覆写在非爆炸分支才掉 aqz.aV）。
		if (block == Blocks.TORCH || block == Blocks.WALL_TORCH
				|| block == Blocks.REDSTONE_TORCH || block == Blocks.REDSTONE_WALL_TORCH) {
			return Cat.ZERO;
		}

		// R196 BlockSlab:69-72：**单台阶爆炸 → 0**（全材质，逐方块覆写）；双台阶为独立方块 BlockDoubleSlab:62+，
		// 爆炸→掉 model_block（端口以 SlabType.DOUBLE 表达，此处归 NORMAL，其 model_block 差异另登记）。
		if (block instanceof net.minecraft.world.level.block.SlabBlock) {
			return state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
					== net.minecraft.world.level.block.state.properties.SlabType.DOUBLE
							? Cat.NORMAL
							: Cat.ZERO;
		}

		// aqk:90-92（头骨 BlockMountedWithTileEntity）：{@code if (info.wasExploded()) return 0;} —— 逐方块覆写
		// （非材质档），端口归 ZERO 以等价（其 crushed→1×骨粉 由 MiteFallingCrush.r196CrushedDrop 表达，不涉此）。
		if (block instanceof net.minecraft.world.level.block.AbstractSkullBlock) {
			return Cat.ZERO;
		}

		// akc.k/z/l/E（BlockPlant 默认 k：花/蘑菇/睡莲/树苗/作物/瓜藤/地狱疣；ant/aqv = l：枯木/高草/蕨；
		// aez = z：仙人掌；藤 = l；可可 = k；蛋糕 = E）。
		// 逐块对齐 R196 材质表（`tasks/R196-BLOCK-PROPS.tsv` material_name ∈ {plants,cactus,vine,cake}，经
		// `port_to_r196_ids.tsv` 逐名核对；见 `tasks/b-roll10-explosion-material-audit.txt`）：
		// 漏项补齐 = large_fern(31)、瓜藤/接瓜藤(104/105)、地狱疣(115)、蓝莓丛/现代 bush(249)、凋零灌木(32)、
		// MITE 洋葱/枯死作物(234/236/237/238)。现代独有植物（bamboo/kelp/…）无 R196 对应，仍 NORMAL。
		if (block == Blocks.CACTUS || block == Blocks.VINE || block == Blocks.CAKE || block == Blocks.SUGAR_CANE
				|| block == Blocks.BROWN_MUSHROOM || block == Blocks.RED_MUSHROOM || block == Blocks.LILY_PAD
				|| block == Blocks.DEAD_BUSH || block == Blocks.SHORT_GRASS || block == Blocks.FERN
				|| block == Blocks.LARGE_FERN
				|| block == Blocks.PUMPKIN_STEM || block == Blocks.ATTACHED_PUMPKIN_STEM
				|| block == Blocks.MELON_STEM || block == Blocks.ATTACHED_MELON_STEM
				|| block == Blocks.NETHER_WART
				|| block == Blocks.WHEAT || block == Blocks.CARROTS || block == Blocks.POTATOES
				|| block == Blocks.COCOA || block == Blocks.HAY_BLOCK
				|| block == Blocks.BUSH || block instanceof MiteBlueberryBushBlock
				|| block == MiteBlocks.WITHERWOOD
				|| block instanceof MiteOnionBlock || block instanceof MiteDeadCropBlock
				|| MiteBlocks.isR196Flower(block)
				|| block == Blocks.OAK_SAPLING || block == Blocks.SPRUCE_SAPLING
				|| block == Blocks.BIRCH_SAPLING || block == Blocks.JUNGLE_SAPLING) {
			return Cat.ZERO;
		}

		return Cat.NORMAL;
	}
}
