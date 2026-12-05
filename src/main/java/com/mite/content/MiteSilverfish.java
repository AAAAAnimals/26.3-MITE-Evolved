package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 蠹虫族基类（{@code tq}）共享行为——端口 3 种蠹虫（{@code MiteCopperspine}/{@code MiteHoarySilverfish}/
 * {@code MiteNetherspawn}）的公共父类。
 *
 * <ul>
 *   <li>{@code tq.preysUpon:39-41} = {@code entity.isTrueAnimal() || entity instanceof ub}（村民）
 *       → 追加家畜与村民目标；</li>
 *   <li>{@code tq.a(nn,float):73-78} **碰撞攻击**：{@code aC <= 0 && par2 < 1.2F &&
 *       par1Entity.E.e > this.E.b && par1Entity.E.b < this.E.e}（垂直重叠）→ {@code aC = 20; attackEntityAsMob}；</li>
 *   <li>{@code tq.attackEntityFrom:59-71}：受魔法伤害（{@code nc}/`nb.k`）→ {@code bp = 20}；</li>
 *   <li>{@code tq.findPlayerToAttack:28-31} = {@code super.findPlayerToAttack(8.0F)}；{@code e_():23-25} = false。</li>
 * </ul>
 *
 * <p><b>AI-A20（2026-11-11）</b>：目标/攻击/受击计数/扫描/旧 AI 全部交由 R196SilverfishLegacyAiMixin + R196SilverfishAttributesMixin（与普通 tq 同链），本类不再自带 push 攻击与现代目标 goal。原登记：碰撞攻击仍以现代 {@code Entity.push(Entity)} 为落点近似；canonical
 * {@code tq.e_() == false} 经 {@code on.bl()} 的旧 AI 目标、路径与攻击调度尚未完整迁移。
 * 普通蠹虫由 {@code R196SilverfishAttributesMixin} 独立接受击召援与石头评分，共用本类扫描；
 * 不据此声称普通或自定义蠹虫完整 AI 忠实。
 */
public abstract class MiteSilverfish extends Silverfish {
	protected MiteSilverfish(net.minecraft.world.entity.EntityType<? extends Silverfish> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
		this.xpReward = 10; // tq.getExperienceValue: every custom subclass is non-normal.
	}

	/**
	 * R196 {@code tq.a(int,int,int):169-172}：
	 * <pre>
	 * public float a(int x, int y, int z) {
	 *    return this.q.a(x, y - 1, z) == aqz.y.cF ? 10.0F : super.a(x, y, z);
	 * }
	 * </pre>
	 * ⇒ 只有**脚下那一格是石头**（{@code aqz.y}，id 1 = 现代 {@code minecraft:stone}）时给 10.0F，
	 * 其余一律回退父类的通用行走评分；**不是**「所有可钻入宿主方块都给 10」。
	 * <p>现代 {@code Silverfish.getWalkTargetValue:107-108} 用
	 * {@code InfestedBlock.isCompatibleHostBlock(pos.below())}（石/圆石/石砖/深板岩等一整族）⇒ 宿主范围被放大。
	 * <p>RNG：本路径 0 次随机调用。
	 */
	@Override
	public float getWalkTargetValue(BlockPos pos, LevelReader level) {
		return level.getBlockState(pos.below()).is(Blocks.STONE) ? 10.0F
				: W07R196GoalSupport.walkTargetWeight(this, pos.getX(), pos.getY(), pos.getZ());
	}

	/**
	 * R196 {@code tq.bl():121-157}（{@code bp} 归零时）：以脚下为中心搜索 21(x: -10..10)×11(y: -5..5)×21(z: -10..10)，
	 * 把蠹虫宿主方块（{@code aqz.bq}，id 97 monsterStoneEgg，含 0 石 / 1 圆石 / 2 石砖 / 3 地狱岩 / 4 铜脉）
	 * 按 {@code mobGriefing} 还原或直接破坏，然后 **在原格生成一只敌对蠹虫而不是掉落方块物品**
	 * （{@code aqs.dropBlockAsEntityItem:121-128}：{@code wasSilverfish() || responsiblePlayer != null} ⇒
	 * {@code spawnSilverfishEntity}，且恒 {@code return 0}）——这是 PORT-SILVERFISH-GRIEF-DUPE-O1 的修正点。
	 * 每块之后 {@code nextInt(4) == 0} 提前结束（RNG 顺序与 R196 一致）。
	 */
	public static void revertInfestedStone(Silverfish silverfish, ServerLevel level) {
		int x0 = Mth.floor(silverfish.getX());
		int y0 = Mth.floor(silverfish.getY());
		int z0 = Mth.floor(silverfish.getZ());
		boolean stop = false;

		for (int dy = 0; !stop && dy <= 5 && dy >= -5; dy = dy <= 0 ? 1 - dy : 0 - dy) {
			for (int dx = 0; !stop && dx <= 10 && dx >= -10; dx = dx <= 0 ? 1 - dx : 0 - dx) {
				for (int dz = 0; !stop && dz <= 10 && dz >= -10; dz = dz <= 0 ? 1 - dz : 0 - dz) {
					BlockPos pos = new BlockPos(x0 + dx, y0 + dy, z0 + dz);
					BlockState state = level.getBlockState(pos);
					int metadata = MiteSilverfishHost.metadataOf(state);

					if (metadata < 0) {
						continue;
					}

					if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
						// tq:131-142：只对 metadata 1/2 特判；3/4 与 0 一样回石头。
						Block reverted = metadata == 1 ? Blocks.COBBLESTONE
								: metadata == 2 ? Blocks.STONE_BRICKS : Blocks.STONE;
						level.setBlock(pos, reverted.defaultBlockState(), 3);
					} else {
						level.destroyBlock(pos, false, silverfish);
					}

					// aqs:122-128 + BlockBreakInfo:157-160：自主破坏只 setSilverfish(蠹虫)，
					// getResponsiblePlayer() 为 null ⇒ 新虫 target 为 null（不把破坏者自身当仇恨目标）。
					MiteSilverfishHost.spawnAfterBreak(level, pos, metadata, null);

					if (silverfish.getRandom().nextInt(4) == 0) {
						stop = true;
						break;
					}
				}
			}
		}
	}

}
