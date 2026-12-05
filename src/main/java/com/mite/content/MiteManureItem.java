package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MITE R128.3：粪便可为农田施肥（bit 8）、让蘑菇逐阶段长成巨型蘑菇（骨粉对蘑菇无效）。
 *
 * <p>出处：{@code ItemManure.java:7-76}（{@code tryFertilizeBlock}）路由：
 * <ul>
 *   <li>点击 {@code apj} 蘑菇且下方农田 → 递归到农田顶面施肥（{@code aof.fertilize:213-226}）；</li>
 *   <li>草顶面且上方红蘑菇 → 递归到红蘑菇（{@code :49-51}）；</li>
 *   <li>菌丝顶面 → {@code apk.fertilize:135-149}：上方棕蘑菇**直接** {@code fertilizeMushroom}（**无前置 0.5 抽样**）+ {@code blockFX(manure)}；</li>
 *   <li>农田顶面 → {@code aof.fertilize}；</li>
 *   <li>直接点击蘑菇（含递归来的红蘑菇）：{@code isLegalAt} → 红/棕环境 → **一次** {@code nextFloat()<0.5F} → {@code fertilizeMushroom}；</li>
 *   <li>合法即消耗一个；**仅服务端**改世界/消耗（{@code onItemRightClick:61-75}：客户端只挥手）。</li>
 * </ul>
 * 现代蘑菇方块无 growth 元数据，进度由 {@link MiteMushroomGrowth} 随维度存档持久化；{@code isOutdoors} 经 {@link MiteOutdoors}。
 */
public class MiteManureItem extends Item {
	public MiteManureItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		// ItemManure.onItemRightClick -> tryFertilizeBlock: adapt selection only.
		// The modern server has validated the use-on packet's hit/reach before calling us.
		// Re-running the old custom raycast here can hit the dirt below 15/16-high farmland,
		// silently targeting a different block. Keep all fertilization rules in route unchanged.
		return route(context, context.getClickedPos(), context.getClickedFace());
	}

	/** canonical {@code ItemManure.tryFertilizeBlock} 路由（可对下方坐标递归）。 */
	private static InteractionResult route(UseOnContext context, BlockPos pos, Direction face) {
		Level level = context.getLevel();
		BlockState state = level.getBlockState(pos);

		// canonical ItemManure:9-13：蘑菇且下方农田 → 递归到农田顶面施肥。
		if (state.getBlock() instanceof MushroomBlock && level.getBlockState(pos.below()).is(Blocks.FARMLAND)) {
			return fertilizeFarmland(context, pos.below());
		}
		// canonical ItemManure:49-51：草顶面且上方红蘑菇 → 递归到红蘑菇。
		if (state.is(Blocks.GRASS_BLOCK) && face == Direction.UP
				&& level.getBlockState(pos.above()).is(Blocks.RED_MUSHROOM)) {
			return tryMushroom(context, pos.above());
		}
		// canonical ItemManure:52-53 → apk.fertilize:135-149：菌丝顶面，上方棕蘑菇直接 fertilizeMushroom（无 0.5 抽样）。
		if (state.is(Blocks.MYCELIUM) && face == Direction.UP) {
			BlockState above = level.getBlockState(pos.above());
			if (above.is(Blocks.BROWN_MUSHROOM)) {
				if (level instanceof ServerLevel serverLevel) {
					fertilizeMushroom(serverLevel, pos.above(), above, context.getPlayer());
					// canonical apk:142 blockFX(manure, x, y+1, z)：成长调用后（成长失败仍发）。
					MiteManureFX.broadcast(serverLevel, pos.above());
					if (context.getPlayer() != null && !context.getPlayer().isCreative()) {
						context.getItemInHand().shrink(1);
					}
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}
		// canonical ItemManure:53-54：农田顶面 → aof.fertilize。
		if (state.is(Blocks.FARMLAND) && face == Direction.UP) {
			return fertilizeFarmland(context, pos);
		}
		// canonical ItemManure:47-56：作物(anr)/茎(aqq) → 递归到下方 TOP。
		// aqq 的现代两形态：未结瓜 StemBlock 与结瓜后 AttachedStemBlock（二者均 extends VegetationBlock，非子类关系）。
		if (state.getBlock() instanceof net.minecraft.world.level.block.CropBlock
				|| state.getBlock() instanceof net.minecraft.world.level.block.StemBlock
				|| state.getBlock() instanceof net.minecraft.world.level.block.AttachedStemBlock) {
			return route(context, pos.below(), Direction.UP);
		}
		// canonical ItemManure:15-44：直接点击蘑菇。
		if (state.getBlock() instanceof MushroomBlock) {
			return tryMushroom(context, pos);
		}
		return InteractionResult.PASS;
	}

	/**
	 * canonical {@code ItemManure:15-44}：直接点击蘑菇（含草顶面递归来的红蘑菇）。
	 * 顺序：{@code isLegalAt} → 红/棕环境 → 服务端**一次** {@code nextFloat()<0.5F} → 生长；合法即消耗一个（仅服务端）。
	 */
	private static InteractionResult tryMushroom(UseOnContext context, BlockPos pos) {
		Level level = context.getLevel();
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof MushroomBlock)) {
			return InteractionResult.PASS;
		}
		if (!MiteMushroomLegality.isLegalAt(level, pos, state)) {
			return InteractionResult.PASS;
		}
		if (!environmentOk(level, pos, state)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel serverLevel) {
			// canonical ItemManure:38-40：仅 50% 概率进行增长尝试，但合法施肥即消耗一个。
			if (serverLevel.getRandom().nextFloat() < 0.5F) {
				fertilizeMushroom(serverLevel, pos, state, context.getPlayer());
			}
			// canonical ItemManure:42-44：合法使用后 blockFX(manure)（未命中仍发）。
			MiteManureFX.broadcast(serverLevel, pos);
			if (context.getPlayer() != null && !context.getPlayer().isCreative()) {
				context.getItemInHand().shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** canonical {@code ItemManure:20-36}：**先拒绝错误基底，再调用 isOutdoors**（红：草方块；棕：菌丝）。 */
	private static boolean environmentOk(Level level, BlockPos pos, BlockState state) {
		BlockState below = level.getBlockState(pos.below());
		if (state.is(Blocks.RED_MUSHROOM)) {
			return below.is(Blocks.GRASS_BLOCK) && MiteOutdoors.isOutdoors(level, pos);
		}
		return below.is(Blocks.MYCELIUM) && !MiteOutdoors.isOutdoors(level, pos);
	}

	/**
	 * canonical {@code apj.tryGrowGiantMushroom:157-210}（经 {@code fertilizeMushroom:153-155}）：
	 * {@code isLegalAt} → 红/棕环境 → 增量成长（{@code MiteMushroomGrowth} 持久化）→ 成熟生成/失败恢复成熟值。
	 */
	private static boolean fertilizeMushroom(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		if (!MiteMushroomLegality.isLegalAt(level, pos, state)) {
			return false;
		}
		if (!environmentOk(level, pos, state)) {
			return false;
		}
		MiteMushroomGrowth growth = level.getDataStorage().computeIfAbsent(MiteMushroomGrowth.TYPE);
		int next = Math.min(growth.growth(pos) + 1, MiteMushroomGrowth.MAX_GROWTH);

		if (next < MiteMushroomGrowth.MAX_GROWTH) {
			// apj:186-189：未成熟只推进进度。
			growth.setGrowth(pos, next);
			return true;
		}
		// canonical apj:192-208：成熟后先 world.i(x,y,z) 清空该蘑菇方块，再以 afl(0/1) 生成；
		// 失败则 world.f(x,y,z,this.cF,metadata,3) 恢复成熟蘑菇（红→afl(1)、棕→afl(0)）。
		int variant = state.is(Blocks.RED_MUSHROOM) ? 1 : 0;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		if (MiteGiantMushroom.tryPlace(level, level.getRandom(), pos.getX(), pos.getY(), pos.getZ(), variant)) {
			growth.clear(pos);
			// canonical apj:200-205：巨型蘑菇生成成功 → kp.supersizeMe（工单 #38）。
			if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
				MiteAchievementGrant.grant(serverPlayer,
						MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 125)); // kp.supersizeMe
			}
			return true;
		}
		level.setBlock(pos, state, 3);
		growth.setGrowth(pos, MiteMushroomGrowth.MAX_GROWTH);
		return false;
	}

	/**
	 * canonical {@code ItemManure.tryFertilizeBlock} → {@code aof.fertilize:213-226}：农田顶面施肥（bit 8）。
	 * **仅服务端**改世界与消耗物品；已施肥则 PASS 不消耗。此分支不把农田换成菌丝（仅检查）。
	 */
	private static InteractionResult fertilizeFarmland(UseOnContext context, BlockPos farmPos) {
		Level level = context.getLevel();
		BlockState state = level.getBlockState(farmPos);
		if (!state.is(Blocks.FARMLAND) || MiteFarmland.isFertilized(state)) {
			return InteractionResult.PASS; // canonical：已施肥 → false（不消耗）
		}
		if (level instanceof ServerLevel serverLevel) {
			// canonical aof:190-196：**先 manure FX 再置 bit8**（setFertilized 内 blockFX(manure) 在置位前）。
			MiteManureFX.broadcast(serverLevel, farmPos);
			serverLevel.setBlock(farmPos, MiteFarmland.setFertilized(state, true), 2);
			// canonical aof:218-222：置位后发 soilEnrichment（工单 #38）再检查菌丝条件。
			if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
				MiteAchievementGrant.grant(serverPlayer,
						MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 116)); // kp.soilEnrichment
			}

			MiteMycelium.checkForMyceliumConditions(level, farmPos, context.getPlayer());
			if (context.getPlayer() != null && !context.getPlayer().isCreative()) {
				context.getItemInHand().shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
