package com.mite.content;

import com.mite.mixin.R196BasePressurePlateBlockMixin;
import com.mite.mixin.R196ButtonBlockInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.SoulSandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * R196 方块「投射物命中回调」端口（{@code aqz.a(abw world, int x, int y, int z, nn entity)} 的 12 处覆写中
 * 与凝胶球/箭矢相关的 5 处）。canonical 覆写点（{@code reference/MITE-R196-verified-src/}）：
 *
 * <pre>
 * amx.java:51   压力板      a(...) = if (!world.I) { var6 = c(metadata); if (var6 == 0) setStateIfMobInteractsWithPlate(...); }
 * anf.java:213  按钮        a(...) = if (!world.I &amp;&amp; this.a &amp;&amp; (metadata &amp; 8) == 0) func_82535_o(...)   // 扫 uh(EntityArrow)
 * ant.java:85   凋零木      a(...) = if (world.isWorldServer() &amp;&amp; entity instanceof of) → 加/续 wither
 * aqn.java:16   灵魂沙      a(...) = entity.x *= 0.4; entity.z *= 0.4; super.a(...)
 * aqw.java:29   末地传送门  a(...) = if (entity.o == null &amp;&amp; entity.n == null &amp;&amp; !world.I) entity.b(1);
 * </pre>
 *
 * <p>26.3 侧映射：投射物撞方块的唯一收敛点是 {@code Projectile.onHitBlock:370-373}
 * （{@code state.onProjectileHit(...)}），而现代 {@code onProjectileHit} 的 10 处覆写
 * （{@code AbstractCandleBlock:41}、{@code AmethystBlock:18}、{@code BellBlock:79}、
 * {@code BigDripleafBlock:122}、{@code CampfireBlock:220}、{@code ChorusFlowerBlock:246}、
 * {@code DecoratedPotBlock:210}、{@code SpeleothemBlock:183}、{@code TargetBlock:36}、
 * {@code TntBlock:132}）与 R196 的 12 处覆写**无交集** ⇒ 上述 5 族在现代没有等价回调，本类补回。
 *
 * <p><b>登记（未落地）</b>：{@code aqw.java:29-33} 末地传送门（A-288）需把非玩家实体送到维度 1，
 * 现代等价 {@code Entity.changeDimension(ServerLevel, TeleportTransition)} 必须显式给目的地；
 * R196 {@code nn.b(int)} 走目标世界的出生点/传送门生成，端口无对应「按维度取落点」策略 ⇒ 留缺口，见批次日志。
 */
public final class MiteR196ProjectileBlockCallbacks {
	private MiteR196ProjectileBlockCallbacks() {
	}

	/**
	 * 在 {@code state.onProjectileHit(...)} 之后调用（保持现代语义不变，只补 R196 回调）。
	 *
	 * @param level      命中所在世界（仅服务端执行，canonical 每个覆写都有 {@code !world.I} / {@code isWorldServer} 门）
	 * @param pos        命中方块坐标
	 * @param state      命中方块状态
	 * @param projectile 命中的投射物实体（canonical 的 {@code par5Entity}）
	 */
	public static void onProjectileHit(Level level, BlockPos pos, BlockState state, Entity projectile) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}

		var block = state.getBlock();

		// BlockFalling.a / BlockUnderminable.a: impact must trigger the same
		// gravity entry as physical contact, including a projectile discarded on hit.
		if (MiteUnderminable.isUnderminable(state)) {
			MiteUnderminable.undermine(server, pos);
			return;
		} else if (block instanceof net.minecraft.world.level.block.FallingBlock) {
			MiteUnderminable.tryToFall(server, pos, state);
			return;
		}

		// aqy:126-133: only plain glass panes (bv), only arrows faster than speed 2.
		if (state.is(net.minecraft.world.level.block.Blocks.GLASS_PANE)
				&& projectile instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow
				&& projectile instanceof MiteR196Projectile arrow && arrow.mite$r196SpeedBeforeCollisionSq() > 4.0F) {
			level.destroyBlock(pos, true);
			return;
		}

		// canonical amx.java:51-58 —— 压力板：未按下时按实体计数重算信号。
		if (block instanceof BasePressurePlateBlock plate) {
			R196BasePressurePlateBlockMixin invoker = (R196BasePressurePlateBlockMixin) plate;
			int signal = invoker.mite$getSignalForState(state);

			if (signal == 0) {
				invoker.mite$checkPressed(projectile, level, pos, state, signal);
			}

			return;
		}

		// canonical anf.java:213-252 —— 按钮：未按下时走 func_82535_o（扫箭矢 + 置位 + 点击音 + 排 tick）。
		if (block instanceof ButtonBlock button) {
			if (!state.getValue(BlockStateProperties.POWERED)) {
				((R196ButtonBlockInvoker) button).mite$checkPressed(state, level, pos);
			}

			return;
		}

		// canonical ant.java:85-114 —— 凋零木：对 of（活体）加/续 wither；投射物非活体 ⇒ 实为 no-op（仍按原样调用）。
		if (block instanceof MiteWitherwoodBlock) {
			MiteWitherwoodBlock.applyWitherwoodContact(level, projectile);
			return;
		}

		// canonical aqn.java:16-19 —— 灵魂沙：水平速度 ×0.4（y 不变），随后 super.a(...) 为空。
		if (block instanceof SoulSandBlock) {
			Vec3 motion = projectile.getDeltaMovement();
			projectile.setDeltaMovement(motion.x * 0.4, motion.y, motion.z * 0.4);
		}
	}
}
