package com.mite.content;

import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

import java.util.Set;

/**
 * R196 **FARMING 技能门**：技能开启时，**没有 FARMING 技能就不能播种/放苗**。
 *
 * <p>canonical 共 4 处（一手逐行）：
 * <ul>
 *   <li>{@code yv.onItemRightClick:19-21}：{@code if (player.q.areSkillsEnabled() && !player.hasSkill(Skill.FARMING)) return false;}
 *       —— {@code yv} = 种子/可食作物物品族（{@code yc.onion:415}、{@code yc.bM carrots:140}、{@code yc.bN potato:141}）；</li>
 *   <li>{@code yw.onItemRightClick:32-34}：同上 —— {@code yw} = {@code yc.U seeds(小麦):40}、{@code yc.bi seeds_pumpkin:102}、
 *       {@code yc.bj seeds_melon:103}、{@code yc.bt netherStalkSeeds:116}；</li>
 *   <li>{@code zh.onItemRightClick:48-49}：{@code else if (player.q.areSkillsEnabled() && this.getBlock() instanceof apj &&
 *       !player.hasSkill(Skill.FARMING)) return false;} —— {@code zh} 是**通用方块物品**（{@code yc.java:2616 yc.g[var0] = new zh(block)}），
 *       而 {@code apj} 的实例只有 {@code aqz.ak}(棕色蘑菇)/{@code al}(红色蘑菇)（{@code aqz.java:79-80}）⇒ 放蘑菇受门；</li>
 *   <li>{@code zi.onItemRightClick:15-17}：{@code return player.q.areSkillsEnabled() && this.a == aqz.bc.cF &&
 *       !player.hasSkill(Skill.FARMING) ? false : player.tryPlaceHeldItemAsBlock(...);} —— {@code zi} 是带固定方块的方块物品，
 *       {@code aqz.bc} = 甘蔗，其实例 = {@code yc.aL = new zi(82, aqz.bc, "reeds")}（{@code yc.java:79}）⇒ 种甘蔗受门。</li>
 * </ul>
 * 四处都是「**返回 false ⇒ 不放置、不消耗**」，且都以 {@code areSkillsEnabled()} 为前提（R196 技能系统**默认关闭** ⇒ 默认无门）。
 *
 * <p>端口 API 与既有先例一致（{@code MiteFishingBite:63-66} FISHING、{@code MiteProjectileFlight:365} ARCHERY）：
 * {@link MiteSkillSettings#of(ServerLevel)} + {@link MitePlayerData#mite$hasSkill(MiteSkill)}。
 *
 * <p>**登记（实现面适配）**：canonical 对 {@code yv}/{@code yw} 是**按物品类**设门（这些物品既是种子又是食物）；
 * 端口按**被放置方块的注册 id** 判定 —— 4 处门展开的方块集合 = {小麦、南瓜茎、西瓜茎、地狱疣、胡萝卜、马铃薯、
 * {@code mite:onions}、棕色蘑菇、红色蘑菇、甘蔗}，与「按物品类」在这 10 个物品上一一对应（R196 物品↔方块 1:1），
 * 且对端口侧 id 变体更稳健；**不含**树苗/草等（R196 无该门）。用**注册 id 字符串**而非 {@code Block} 常量，
 * 避免在模组静态初始化完成前触碰 {@code MiteBlocks} 字段。
 */
public final class MiteFarmingGate {
	/** 受 FARMING 门管辖的「被放置方块」注册 id（canonical 四处门展开；集合语义，顺序无关）。 */
	public static final Set<String> FARMING_GATED_BLOCK_IDS = Set.of(
			"minecraft:wheat",          // yw: yc.U seeds
			"minecraft:pumpkin_stem",   // yw: yc.bi seeds_pumpkin
			"minecraft:melon_stem",     // yw: yc.bj seeds_melon
			"minecraft:nether_wart",    // yw: yc.bt netherStalkSeeds（R196 115 `apl`）
			"minecraft:carrots",        // yv: yc.bM carrots
			"minecraft:potatoes",       // yv: yc.bN potato
			"mite:onions",              // yv: yc.onion
			"minecraft:brown_mushroom", // zh + apj: aqz.ak
			"minecraft:red_mushroom",   // zh + apj: aqz.al
			"minecraft:sugar_cane");    // zi: yc.aL reeds（aqz.bc）

	private MiteFarmingGate() {
	}

	/**
	 * **类判据**（O-136/05-01，取代此前的注册 id 清单）：
	 * <ul>
	 *   <li>{@code yv}（可食作物物品族）+ {@code yw}（种子族）→ 现代 {@code CropBlock}/{@code StemBlock}/{@code NetherWartBlock}；</li>
	 *   <li>{@code zh}（通用方块物品，但只有 {@code apj} 蘑菇块实例受门）→ 被放方块是蘑菇族；</li>
	 *   <li>{@code zi}（带固定方块的物品，只有 {@code aqz.bc} 甘蔗实例受门）→ 甘蔗。</li>
	 * </ul>
	 *
	 * <p><b>O-139：曾有的"现代独有种子排除集合"已删除</b>——{@code beetroots}/{@code pitcher_crop}/{@code torchflower_crop}
	 * 都在 {@code mite/remove_blocks.txt} 里（R196 移除）⇒ 这些方块在端口根本不存在，排除分支是死代码；
	 * **不需要排除，也不需要 baseline 放行**。
	 */
	public static boolean isGated(net.minecraft.world.item.Item item, Block block) {
		if (block == null || item == null) {
			return false;
		}

		// yv + yw：作物/茎/下界疣（= R196 种子与可食作物物品族）
		if (block instanceof net.minecraft.world.level.block.CropBlock
				|| block instanceof net.minecraft.world.level.block.StemBlock
				|| block instanceof net.minecraft.world.level.block.NetherWartBlock) {
			return true;
		}

		// zh + apj：蘑菇块类
		if (block == net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM
				|| block == net.minecraft.world.level.block.Blocks.RED_MUSHROOM) {
			return true;
		}

		return block == net.minecraft.world.level.block.Blocks.SUGAR_CANE; // zi + aqz.bc
	}

	/** 该方块是否是「放置它自己的物品受 FARMING 门」的方块（保留给只拿到方块的调用方；类判据见 {@link #isGated(net.minecraft.world.item.Item, Block)}）。 */
	public static boolean isGated(Block block) {
		if (block == null) {
			return false;
		}

		return FARMING_GATED_BLOCK_IDS.contains(BuiltInRegistries.BLOCK.getKey(block).toString());
	}

	/**
	 * canonical 门本体：技能开启 **且** 玩家没有 FARMING 技能 **且** 目标是受门作物 ⇒ 拒绝放置（返回 true）。
	 * 服务端判定（canonical 的 {@code player.q} 即服务端世界）。
	 */
	public static boolean blocksPlanting(ServerLevel level, Player player, Block block, net.minecraft.world.item.Item item) {
		if (!isGated(item, block)) {
			return false;
		}

		if (!MiteSkillSettings.of(level).skillsEnabled()) {
			return false;
		}

		return !(player instanceof MitePlayerData data) || !data.mite$hasSkill(MiteSkill.FARMING);
	}
}
