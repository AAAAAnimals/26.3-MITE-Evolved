package com.mite.content;

import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * R196 爆炸火焰支持的 opaque-standard-form 固定判定（F-0668）。
 *
 * <p><b>canonical 锚点</b>：{@code abr.java:260-271} 火焰生成循环
 * {@code if (var7 == 0 && aqz.t[var24] && this.j.nextInt(3) == 0)}——「当前格空气 && 下方格
 * {@code aqz.t[]}（<b>opaque standard form cube</b>，与 solid/f() 无关）」都通过后才抽
 * <b>爆炸私有 Random {@code this.j}</b>（abr.java:12 {@code private Random j = new Random()}）。
 * 失败位置（空气或 opaque 判定不满足）<b>零随机消费</b>。
 *
 * <p>{@code aqz.t[]} 的语义（非 {@code is_normal_cube}，无 solid、无 {@code f()} 参与）：
 * <ul>
 *   <li>{@code aqz.java:460} {@code t[id] = isAlwaysOpaqueStandardFormCube()}；</li>
 *   <li>{@code aqz.java:440-441}：
 *       {@code is_always_opaque_standard_form_cube = is_always_standard_form_cube && !neverHidesAdjacentFaces()}；
 *       树叶（arh）/ 活塞基类（ast）强制 false（{@code aqz.java:433-438}）；</li>
 *   <li>{@code is_always_standard_form_cube} = 16 个 metadata 的 {@code isStandardFormCube} 全真
 *       （{@code aqz.java:384-410}），基类默认 true（{@code aqz.java:2188-2190}）。</li>
 * </ul>
 *
 * <p><b>canonical 全量搜索确认的显式 false 族</b>（{@code isStandardFormCube} 覆写）：
 * <ul>
 *   <li>{@code BlockSlab.java:139-141}（半砖，bounds 高 0.5，{@code BlockSlab.java:6}）；
 *       <b>BlockDoubleSlab 无覆写 ⇒ 默认全立方 ⇒ t=true</b>（{@code BlockDoubleSlab.java} 无
 *       {@code isStandardFormCube/setBlockBounds} 覆写，走 {@code aqz.java:459} 默认 1×1×1）；</li>
 *   <li>{@code aqp.java:386-388}（楼梯族：aqz.java:93/107/147-148/153-155/167/173-175/195/252
 *       中 ay/aM/bB/bC/bH/bV/cb/cc/cd/cx/stairsObsidian）；</li>
 *   <li>{@code aof.java:296-298}（耕地 farmland，aqz.aF，bounds 高 0.9375 {@code aof.java:9}）；</li>
 *   <li>{@code aoc.java:103-105}（附魔台：aqz.bJ id116 + enchantmentTableEmerald id245，bounds 高 0.75
 *       {@code aoc.java:10}）。</li>
 * </ul>
 * 注意：这四族构造器里的 {@code k(255)}（BlockSlab.java:8 / aqp.java:14 / aof.java:10 / aoc.java:11）
 * 抬的是光照透明度 {@code u[]}（{@code aqz.java:461/697-706}），<b>不是</b> {@code t[]}；
 * {@code t[]} 仍因非整立方为 false。
 *
 * <p><b>现代等价映射（精简最小集合，禁止全量枚举表）</b>：
 * <ul>
 *   <li>默认（无覆写，整立方）↔ {@code state.isSolidRender()}（现代整立方不 {@code noOcclusion}，
 *       与 {@code aqz.java:461} 的默认路径一致——R196 树叶/活塞强制非 opaque 对应现代
 *       {@code noOcclusion} → {@code isSolidRender()==false}，两端一致）；</li>
 *   <li>半砖 {@code BlockSlabGroup*}：现代 {@code SlabBlock} 单半砖（{@code SlabType.BOTTOM/TOP}）→ false；
 *       双半砖（{@code SlabType.DOUBLE}，对应 R196 {@code BlockDoubleSlab}）→ true（走默认整立方）；</li>
 *   <li>楼梯 {@code StairBlock} → false（aqp.java:386-388）；</li>
 *   <li>耕地 {@code FarmlandBlock} → false（aof.java:296-298）；</li>
 *   <li>附魔台 {@code EnchantingTableBlock} → false（aoc.java:103-105）；本项目
 *       {@link MiteEmeraldEnchantingTable}（enchantmentTableEmerald id245，同属 aoc）→ false。</li>
 * </ul>
 *
 * <p><b>与 {@link MiteNormalCube} 的区别</b>：后者是 {@code is_normal_cube}
 * （{@code aqz:466} = solid && opaque && !f()，用于铁傀儡生成），含 {@code isRedstoneConductor}；
 * 爆炸火焰判的是纯 {@code aqz.t[]}，不含 solid / {@code f()}——红石方块（R196 apu {@code f()=true}）在
 * R196 火焰判定中 t=true（可支持火），但非普通立方体。故本类独立存在，不得混用。
 */
public final class MiteOpaqueStandardForm {
	private MiteOpaqueStandardForm() {
	}

	/**
	 * R196 {@code aqz.t[blockId]}（{@code aqz.java:460} = {@code isAlwaysOpaqueStandardFormCube()}，
	 * {@code aqz.java:1019-1021}）的现代等价，用于 {@code abr.java:267} 的火焰支持判定。
	 *
	 * <p>刻意不接收 level/pos：{@code t[]} 是注册期静态方块类属性（与 metadata / 世界状态无关，
	 * 双半砖的 DOUBLE 状态除外——现代把双半砖折叠进 SlabBlock 的 metadata，故需读 state）。
	 */
	public static boolean isOpaqueStandardFormCube(BlockState state) {
		// BlockSlab.java:139-141：单半砖 false；BlockDoubleSlab（无覆写）→ SlabType.DOUBLE = true。
		if (state.getBlock() instanceof SlabBlock) {
			return state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
		}

		// aqp.java:386-388：楼梯族全 false（bounds 非整立方）。
		if (state.getBlock() instanceof StairBlock) {
			return false;
		}

		// aof.java:296-298：耕地（bounds 高 0.9375，aof.java:9）。
		if (state.getBlock() instanceof FarmlandBlock) {
			return false;
		}

		// aoc.java:103-105：附魔台（bounds 高 0.75，aoc.java:10），含 id116 钻石台与 id245 绿宝石台。
		if (state.getBlock() instanceof EnchantingTableBlock) {
			return false;
		}
		if (state.getBlock() instanceof MiteEmeraldEnchantingTable) {
			return false;
		}

		// aqz.java:440-441 默认路径：整立方 && !neverHidesAdjacentFaces → t=true。
		// 现代 isSolidRender()（occlusionShape 整块）等价承载；树叶/活塞例外在两端均判 false。
		return state.isSolidRender();
	}
}
