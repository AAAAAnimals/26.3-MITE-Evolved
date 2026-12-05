package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;

/**
 * R196 玩家两套距离的**唯一实现**（{@code uf:2132-2178}）：**攻击**与**交互**是两个不同的数，
 * 客户端与服务端各按自己的上下文取用。
 *
 * <pre>
 * uf:2132-2134  hasExtendedReach() = instabuild -&gt; 5.0（两条都直接返回 5.0，不含高度与加成）
 * uf:2151-2167  elevation_difference = (posY - N)(攻击者) - (posY - N)(目标)；|x|&lt;0.5 -&gt; 0；
 *               否则 (|x|-0.5)*0.5，夹到 ±1.0
 * uf:2169  FOR_MELEE_ATTACK = adjustPlayerReachForAttacking(1.5 + height + item.getReachBonus())
 * uf:2173  FOR_INTERACTION  = adjustPlayerReachForInteraction(2.5 + height + item.getReachBonus(entity))
 * nn:2861-2867  adjustPlayerReachForAttacking/Interaction 基类 = 原值
 * uj:302-303    （火球族基类）攻击距离 + 2.0F
 * sq:471-473    （船）交互距离 = 2.5F **固定**（忽略高度与加成）
 * </pre>
 *
 * <p><b>{@code posY - N} 的等价</b>：R196 {@code nn.N} 对活体恒 0（`of:2183` 置 0），而对物品/经验球/船/落沙等
 * 实体在构造里置 {@code N = height / 2}（如 `ss:12/38`、`oa:15/37`、`sq:24`、`sr:30`），即「位置在中心时把原点拉回底部」
 * ⇒ {@code posY - N} **就是该实体的脚底 Y**，在现代等于 {@code entity.getY()}（活体）或 {@code boundingBox.minY}
 * （中心定位实体）。故端口用 {@code attacker.getY() - target.getBoundingBox().minY} 逐式等价，不是近似。
 *
 * <p><b>度量差异（登记）</b>：R196 比较「射线命中点到观测者的距离 ≤ 距离」（{@code uf:2209-2211 canReachEntity}），
 * 端口用「眼 → 目标 AABB 的距离」（现代无同一命中点可用）。
 */
public final class MiteReach {
	/** R196 {@code uf:2169} 近战基础距离。 */
	public static final float MELEE_BASE = 1.5F;
	/** R196 {@code uf:2173} 交互基础距离。 */
	public static final float INTERACTION_BASE = 2.5F;
	/** R196 {@code uf:2132-2134/2138/2148} 创造模式扩展距离。 */
	public static final float EXTENDED_REACH = 5.0F;

	private MiteReach() {
	}

	/** R196 {@code uf:2132-2134 hasExtendedReach()} = {@code bG.d}（instabuild）。 */
	public static boolean hasExtendedReach(Player player) {
		return player.hasInfiniteMaterials();
	}

	/** R196 {@code uf:2151-2167}：只吃「脚底 Y 之差」这一个输入。 */
	public static float heightAdvantage(double elevationDifference) {
		if (elevationDifference < -0.5D) {
			return Math.max((float) (elevationDifference + 0.5D) * 0.5F, -1.0F);
		}

		if (elevationDifference > 0.5D) {
			return Math.min((float) (elevationDifference - 0.5D) * 0.5F, 1.0F);
		}

		return 0.0F;
	}

	/** R196 {@code uf:2151}：{@code (attacker.posY - attacker.N) - (target.posY - target.N)}。 */
	public static float heightAdvantage(Entity attacker, Entity target) {
		return heightAdvantage(attacker.getY() - target.getBoundingBox().minY);
	}

	/** R196 {@code uj:302-303}：火球族（{@code um}/{@code uo}/{@code uv}）攻击距离 + 2.0F。 */
	public static double adjustPlayerReachForAttacking(Entity target, double reach) {
		return target instanceof AbstractHurtingProjectile ? reach + 2.0D : reach;
	}

	/** R196 {@code sq:471-473}：船 ⇒ 交互距离**固定** 2.5F（覆盖高度与加成）。 */
	public static double adjustPlayerReachForInteraction(Entity target, double reach) {
		return target instanceof Boat ? INTERACTION_BASE : reach;
	}

	/** R196 {@code uf:2169}：近战距离（含高度优势、逐工具加成与目标实体的调整）。 */
	public static double meleeReach(Player player, Entity target, ItemStack weapon) {
		if (hasExtendedReach(player)) {
			return EXTENDED_REACH;
		}

		return adjustPlayerReachForAttacking(target,
				MELEE_BASE + heightAdvantage(player, target) + MiteToolStats.reachBonus(weapon));
	}

	/**
	 * R196 {@code uf:2173}（FOR_INTERACTION）＝ {@code 2.5F + height_advantage + getReachBonus(entity)}。
	 * <b>O-178 #1 亲核</b>：canonical {@code yc:1027-1029} {@code public float getReachBonus(nn entity) { return 0.0F; }}
	 * 且全仓**无任何覆写**（实体重载只有这一个实现）⇒ **交互伸手不含物品加成**；物品 {@code reach_bonus} 只作用于
	 * 近战 {@code uf:2169 getReachBonus()}（无参）与对方块 {@code uf:2143 getReachBonus(block, metadata)}。
	 * （旧端口此处加了 {@code MiteToolStats.reachBonus(stack)}，等于给交互伸手凭空虚加 0.25–1.0。）
	 */
	public static double interactionReach(Player player, Entity target, ItemStack stack) {
		if (hasExtendedReach(player)) {
			return EXTENDED_REACH;
		}

		return adjustPlayerReachForInteraction(target, INTERACTION_BASE + heightAdvantage(player, target));
	}

	/**
	 * 眼/射线 → 目标的近战可达判定（canonical {@code uf:2209-2211 canReachEntity}）。
	 *
	 * <p><b>O-296 C3</b>：R196 的"可打到"判定挂在**同一条选择射线**的最近命中上（{@code Raycast.getNearestCollision:472-490}，
	 * 含 {@code calcEntityBiasMethod2:458-469} 的 {@code -border*3} 与玩家 {@code +0.75} 偏置）⇒ 本方法复用
	 * {@link MiteRaycast#nearestCollision} 而不是裸 AABB 距离，保证"选中框"与"打得到"同源。
	 *
	 * <p><b>登记</b>：partialTick 固定 1.0（攻击瞬间无插值参数）；射线长度固定 16.0（{@code uf:2201}）。
	 */
	public static boolean withinMeleeReach(Player player, Entity target, double buffer) {
		double reach = meleeReach(player, target, player.getMainHandItem()) + buffer;
		net.minecraft.world.level.Level level = player.level();
		net.minecraft.world.phys.Vec3 from = player.getEyePosition();
		net.minecraft.world.phys.Vec3 to = from.add(player.getViewVector(1.0F).scale(16.0));

		MiteRaycastCollision blockCollision = MiteRaycast.forBlockSelection(level, from, to, false);
		MiteRaycastCollision entityCollision = MiteRaycast.nearestEntityCollision(level, player, from, to,
				MiteRaycastPolicies.forSelection(false));
		MiteRaycastCollision nearest = MiteRaycast.nearestCollision(level, player, from, to, blockCollision,
				entityCollision);

		if (nearest == null || nearest.entityHit() != target) {
			return false;   // 更近的是方块/别的实体 ⇒ 不可达（与选中一致）
		}

		return from.distanceTo(nearest.positionHit()) <= reach;
	}

	/**
	 * 眼 → 目标 AABB 的距离是否在交互距离内。
	 *
	 * <p><b>回归修复（2026-10-30）</b>：此前实现要求 {@code MiteRaycast.getSelectedObject} 的命中实体
	 * **正是** target，等于把「可达」绑死在自己的射线实现上 ⇒ 实机所有实体交互（村民交易、喂家畜、剪羊毛）
	 * 一律 {@code OUT_OF_REACH}（实测村民 0.9 格也开不了交易界面）。按本文件已登记的度量差异
	 * （R196 {@code uf:2209-2211} 用命中点距离，现代无同一命中点）改回**纯 AABB 距离**：
	 * {@code 眼 → target.getBoundingBox() 最近点} ≤ {@code interactionReach}。
	 */
	public static boolean withinInteractionReach(Player player, Entity target, double buffer) {
		double reach = interactionReach(player, target, player.getMainHandItem()) + buffer;
		double distanceSqr = target.getBoundingBox().distanceToSqr(player.getEyePosition());
		return distanceSqr <= reach * reach;
	}
}
