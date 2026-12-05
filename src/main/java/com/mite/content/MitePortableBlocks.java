package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196「便携方块」({@code isPortable}) 机制。
 *
 * <p>canonical：
 * <ul>
 *   <li>默认 {@code aqz.isPortable:1888-1890} → {@code false}。</li>
 *   <li>消费点 {@code uf.getCurrentPlayerStrVsBlock:872-874}：
 *       {@code if (block.isPortable(world, this, x, y, z)) str_vs_block = min_str_vs_block = 4.0F * block_hardness;}
 *       ——便携方块**绕过工具门**，起手强度即 {@code 4×硬度}，其后仍按 {@code uf:907-927} 乘 haste/疲劳/
 *       水中/离地/食物能量/HARVESTING，末尾 {@code uf:928 Math.max(str_vs_block, min_str_vs_block)}
 *       ⇒ 便携方块**不低于** {@code 4×硬度}（减速类效果被下限抵消）。</li>
 *   <li>工具损耗豁免 {@code xj.onBlockDestroyed:197-201}：
 *       {@code item_stack.g() && !block.isPortable(...) && !creative && !(hardness<=0) && !(getStrVsBlock<=1)} 才扣损
 *       ⇒ 便携方块**不消耗工具耐久**。</li>
 * </ul>
 *
 * <p><b>逐方块覆写</b>（权威取自 R196 原包运行期导出
 * {@code MITE R196原始无模组端/.../1.6.4-MITE/MITE/reference/block_hardness.txt} 的 {@code {Portable}} 行）：
 * <pre>
 *   23 发射器 / 25 音符盒 / 26 床 / 36 移动活塞 / 46 TNT / 54 箱子 /
 *   58 工作台(0..14) / 61|62 熔炉 / 63 立地告示牌 / 65 梯子 / 68 壁挂告示牌 / 84 唱片机 /
 *   116 附魔台(钻石) / 117 酿造台 / 118 炼药锅 / 119 末地传送门 / 122 龙蛋 / 130 末影箱 /
 *   137 命令方块 / 138 信标 / 144 头颅 / 145 铁砧(0..2) / 146 陷阱箱 / 151 阳光传感器 /
 *   154 漏斗 / 158 投掷器 / 218-225|250|251 MITE 熔炉族(idle/active) /
 *   229-233|254 MITE 砧族 / 245 绿宝石附魔台
 * </pre>
 * 恒 {@code true} 覆写挑出的 MITE 基类：{@code arv}(工作台)、{@code amv/amw}(砧)、{@code anb}(床)、
 * {@code aob}(龙蛋)、{@code aoy}(梯子)、{@code are}(TNT)、{@code anj}(炼药锅)、
 * {@code BlockMountedWithTileEntity}(告示牌/头颅)、{@code BlockDirectionalWithTileEntity}(发射器/箱子/熔炉/漏斗/投掷器…)。
 * 条件覆写：{@code BlockStrongbox:75-82}（仅 owner）；{@code api}(刷怪笼) 显式 {@code false}（同默认）。
 *
 * <p><b>登记（现代扩展 / 未游戏验证）</b>：现代悬挂告示牌（{@code *_hanging_sign}）亦继承 {@link SignBlock}，
 * R196 无此方块，作为现代扩展一并计入；{@code minecraft:crafting_table} 为端口保留的原版合成用方块（R196 id58
 * 即工作台），一并计入。MITE 熔炉/砧/金属箱以 blockstate（{@code LIT}/{@code DAMAGE}）承载态，按方块身份判定。
 */
public final class MitePortableBlocks {
	private MitePortableBlocks() {
	}

	/** 采掘进度计算期间「当前的便携基值」({@code 4×硬度})，由 {@link #portableBase} 设置。 */
	private static final ThreadLocal<Float> PORTABLE_BASE = new ThreadLocal<>();

	/** {@code uf:873-874}：便携分支的基值；非便携返回 {@code null}。 */
	public static Float portableBase(BlockGetter level, LivingEntity entity, BlockPos pos, BlockState state, float hardness) {
		return isPortable(level, entity, pos, state) ? Float.valueOf(4.0F * hardness) : null;
	}

	public static void beginPortable(float base) {
		PORTABLE_BASE.set(Float.valueOf(base));
	}

	public static void endPortable() {
		PORTABLE_BASE.remove();
	}

	/** 工具层 ({@code ItemStack.getDestroySpeed}) 钩子读取：设置期间返回便携基值，否则 {@code null}。 */
	public static Float activePortableBase() {
		return PORTABLE_BASE.get();
	}

	/**
	 * R196 {@code aqz.isPortable:1888}（默认 false）+ 全部覆写。
	 *
	 * @param entity R196 {@code of entity_living_base}（可为 {@code null}，如导出工具）
	 */
	public static boolean isPortable(BlockGetter level, LivingEntity entity, BlockPos pos, BlockState state) {
		Block block = state.getBlock();

		// BlockStrongbox:75-82：仅 owner 便携（需 world/entity/x/y/z，未绑定 owner 时对所有人开放）。
		if (block instanceof MiteStrongboxBlock) {
			if (level == null || pos == null || !(entity instanceof Player player)) {
				return false;
			}

			return level.getBlockEntity(pos) instanceof MiteStrongboxBlockEntity box && box.isOwner(player);
		}

		// MITE 覆写类（按方块身份；MITE 熔炉=vanilla FurnaceBlock、工作台=vanilla CraftingTableBlock）。
		if (block instanceof MiteAnvilBlock) {
			return true; // 229-233 / 254
		}
		if (block instanceof CraftingTableBlock) {
			return true; // 58（含 vanilla crafting_table）
		}
		if (block instanceof FurnaceBlock) {
			return true; // 61/62 + 218-225 / 250-251
		}
		if (block instanceof AnvilBlock) {
			return true; // 145 vanilla 砧族（0..2）
		}
		if (block instanceof BedBlock) {
			return true; // 26（16 色）
		}
		if (block instanceof SignBlock) {
			return true; // 63 / 68（含现代悬挂牌，登记扩展）
		}
		if (block instanceof AbstractSkullBlock) {
			return true; // 144
		}
		if (block instanceof AbstractCauldronBlock) {
			return true; // 118
		}
		if (block == MiteBlocks.EMERALD_ENCHANTING_TABLE) {
			return true; // 245
		}

		return block == Blocks.DISPENSER // 23
				|| block == Blocks.DROPPER // 158
				|| block == Blocks.NOTE_BLOCK // 25
				|| block == Blocks.MOVING_PISTON // 36
				|| block == Blocks.TNT // 46
				|| block == Blocks.CHEST // 54
				|| block == Blocks.TRAPPED_CHEST // 146
				|| block == Blocks.LADDER // 65
				|| block == Blocks.JUKEBOX // 84
				|| block == Blocks.ENCHANTING_TABLE // 116
				|| block == Blocks.BREWING_STAND // 117
				|| block == Blocks.END_PORTAL // 119
				|| block == Blocks.DRAGON_EGG // 122
				|| block == Blocks.ENDER_CHEST // 130
				|| block == Blocks.COMMAND_BLOCK // 137
				|| block == Blocks.CHAIN_COMMAND_BLOCK
				|| block == Blocks.REPEATING_COMMAND_BLOCK
				|| block == Blocks.BEACON // 138
				|| block == Blocks.DAYLIGHT_DETECTOR // 151
				|| block == Blocks.HOPPER; // 154
	}
}
