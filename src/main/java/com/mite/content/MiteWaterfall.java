package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.util.Mth;

/**
 * 瀑布判定与液体跳跃系数（MITE R80.5）。
 *
 * <p>瀑布判据出处：{@code of.java:2097-2100}。canonical 是
 * {@code q.h(x, 脚) == 9 && q.a(x, 脚) == 9 && q.h(x, 头) == 9 && q.a(x, 头) == 9}，
 * 即**脚部与头部方块都必须是 id==9（流动水）且 metadata==9**。
 *
 * <p>26.3 normalizes falling water to level 8. R196 apd.updateTick:73-79,125-129
 * propagates the feeder's level down the column, adding 8 once. Recover that
 * level for the swim check without modifying the host fluid spread.
 */
public final class MiteWaterfall {
	/** canonical {@code of:2101/2110} 的瀑布系数。 */
	public static final float WATERFALL_SWIM_MODIFIER = 0.4375F;

	private MiteWaterfall() {
	}

	/** R196 of:2097-2100,2309-2322: sample the feet and the top of the entity. */
	public static boolean isInWaterfall(LivingEntity entity) {
		Level level = entity.level();
		BlockPos feet = BlockPos.containing(entity.getX(), entity.getY() + 1.0E-4F, entity.getZ());
		BlockPos head = feet.atY(Mth.floor(entity.getBoundingBox().maxY + 1.0E-4F));

		return r196FallingWaterLevel(level, head) == 9
				&& (feet.equals(head) || r196FallingWaterLevel(level, feet) == 9);
	}

	private static int r196FallingWaterLevel(Level level, BlockPos pos) {
		var state = level.getBlockState(pos);
		if (!state.is(Blocks.WATER)) return -1;
		int waterLevel = state.getValue(LiquidBlock.LEVEL);
		if (waterLevel < 8) return -1;
		if (waterLevel > 8) return waterLevel;

		BlockPos.MutableBlockPos feeder = pos.mutable();
		for (int y = pos.getY() + 1; y <= level.getMaxY(); y++) {
			feeder.setY(y);
			state = level.getBlockState(feeder);
			if (!state.is(Blocks.WATER)) return 8;
			int feederLevel = state.getValue(LiquidBlock.LEVEL);
			if (feederLevel != 8) return feederLevel < 8 ? feederLevel + 8 : feederLevel;
		}
		return 8;
	}

	/**
	 * R196 {@code nn.isSuspendedInLiquid():2688-2694} =
	 * {@code o == null && !F && (H() || J()) && getBlockRestingOn(0.2F) == null}。
	 *
	 * <p>{@code nn:29 F} 是 OnGround（写入 {@code nn:1151}、NBT {@code "OnGround"} {@code nn:1848}），
	 * {@code H()/J()} 是在水/在岩浆。{@code getBlockRestingOn(0.2F)} 的实现要求
	 * {@code onGround && vehicle == null}，而本方法在此前已要求 {@code !onGround}，
	 * 故该支撑查询在 canonical 里恒为 null；不要换成 {@code getOnPos()} 或碰撞探针
	 * （那会引入 canonical 没有的支撑门）。
	 */
	public static boolean isSuspendedInLiquid(LivingEntity entity) {
		return !entity.isPassenger() && !entity.onGround()
				&& (MiteWetTicks.isInWaterMaterial(entity) || entity.isInLava());
	}

	/**
	 * R196 {@code of.java:2095-2127} 的 {@code swim_modifier}（液体里按跳跃键时的上浮系数）。
	 *
	 * <p>逐段对应：
	 * <ul>
	 *   <li>{@code of:2095-2096} {@code material_at_feet} / {@code outside_of_liquid}
	 *       （脚部方块材质不是水、也不是岩浆）；</li>
	 *   <li>{@code of:2101} 基准值：在液体里且不在瀑布 ⇒ {@code 1.0F}，否则 {@code 0.4375F}；</li>
	 *   <li>{@code of:2108-2110} 玩家「正在拉弓」（{@code uf:36 f} 是正在使用的物品栈，
	 *       {@code wp} 是弓）且 {@code isSuspendedInLiquid()} ⇒ 再乘 {@code 0.4375F}；</li>
	 *   <li>{@code of:2113-2116} {@code getSpeedBoostVsSlowDown() < 0} 且
	 *       {@code 1+系数 < swim_modifier} ⇒ 取 {@code 1+系数}；</li>
	 *   <li>{@code of:2118-2120} {@code swim_modifier < 1 && G（水平碰撞）&& 非拉弓 &&
	 *       在液体里 && 不在瀑布} ⇒ {@code *0.7F + 0.3F}；</li>
	 *   <li>{@code of:2123-2127} 夹到 {@code [0,1]}。</li>
	 * </ul>
	 * 客户端饥饿 {@code of:2104-2106}（{@code addHungerClientSide(0.01F)}）不参与本系数，
	 * 由调用方在回执 knownDifferences 里登记平台差异。
	 */
	public static float r196LiquidJumpModifier(LivingEntity entity) {
		Level level = entity.level();
		BlockPos feet = entity.blockPosition();
		FluidState fluidAtFeet = level.getFluidState(feet);
		boolean waterAtFeet = fluidAtFeet.is(FluidTags.WATER) && !fluidAtFeet.isEmpty();
		boolean lavaAtFeet = fluidAtFeet.is(FluidTags.LAVA) && !fluidAtFeet.isEmpty();
		boolean outsideOfLiquid = !waterAtFeet && !lavaAtFeet;
		boolean inWaterfall = isInWaterfall(entity);

		float swimModifier = !outsideOfLiquid && !inWaterfall ? 1.0F : WATERFALL_SWIM_MODIFIER;

		if (entity instanceof Player player) {
			boolean bothHandsOccupied = player.isUsingItem()
					&& player.getUseItem().getItem() instanceof BowItem;

			if (bothHandsOccupied && isSuspendedInLiquid(player)) {
				swimModifier *= WATERFALL_SWIM_MODIFIER;
			}

			float overallSpeedModifier = MiteStatusResistance.speedBoostVsSlowDown(player);

			if (overallSpeedModifier < 0.0F && 1.0F + overallSpeedModifier < swimModifier) {
				swimModifier = 1.0F + overallSpeedModifier;
			}

			if (swimModifier < 1.0F && player.horizontalCollision && !bothHandsOccupied
					&& !outsideOfLiquid && !inWaterfall) {
				swimModifier = swimModifier * 0.7F + 0.3F;
			}
		}

		return Mth.clamp(swimModifier, 0.0F, 1.0F);
	}
}
