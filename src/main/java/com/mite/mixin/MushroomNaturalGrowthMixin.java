package com.mite.mixin;

import com.mite.content.MiteGiantMushroom;
import com.mite.content.MiteMushroomLegality;
import com.mite.content.MiteMushroomGrowth;
import com.mite.content.MiteMycelium;
import com.mite.content.MiteOutdoors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * apj.updateTick:21-74：R196蘑菇扩散随机顺序、密度和四次位移尝试。
 *
 * <p>继承 {@code VegetationBlock} 以便按 {@code SaplingBlockMixin} 同款方式软覆写 {@code updateShape}
 * （{@code MushroomBlock} 自身不覆写该方法，直接 {@code @Inject} 找不到目标方法）。
 */
@Mixin(MushroomBlock.class)
public abstract class MushroomNaturalGrowthMixin extends net.minecraft.world.level.block.VegetationBlock {
	protected MushroomNaturalGrowthMixin(net.minecraft.world.level.block.state.BlockBehaviour.Properties properties) {
		super(properties);
	}

	/**
	 * canonical {@code apj.isLegalAt:119-121} / {@code BlockPlant.isLegalAt:43-46} / {@code canBePlacedAt:1524-1528}。
	 *
	 * <p>R196 只有单一 {@code abw} 世界对象 ⇒ **世界生成期与运行期同一套合法性**；现代的生成期读者是
	 * {@code WorldGenRegion}（{@code WorldGenLevel}，非 {@code Level}），此前直接落到原版
	 * {@code VegetationBlock.canSurvive}（只查 {@code mayPlaceOn}）⇒ 生成期蘑菇未受 R196 规则约束。
	 * 此处按 R196 口径补上该分支：方块/光照读生成区自身，维度读 {@code WorldGenLevel.getLevel()}。
	 */
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$r196Survival(BlockState state, LevelReader reader, BlockPos pos,
			CallbackInfoReturnable<Boolean> cir) {
		if (reader instanceof Level level) {
			cir.setReturnValue(MiteMushroomLegality.isLegalAt(level, pos, state));
		} else if (reader instanceof WorldGenLevel region) {
			cir.setReturnValue(MiteMushroomLegality.isLegalAt(region,
					!region.getLevel().dimension().equals(Level.OVERWORLD), pos, state));
		}
	}

	/**
	 * canonical {@code aqz.onNeighborBlockChange:1118-1131} → {@code checkIfNotLegal:1102-1109} → {@code onNotLegal}
	 * （蘑菇走 {@code BlockPlant.onNotLegal:53-61}：16 格内有玩家则**掉落**、否则静默移除）。
	 *
	 * <p>现代支撑消失走 {@code VegetationBlock.updateShape:24-37}：返回 AIR 但**不产生掉落**。R196 在该路径上
	 * 是要掉落的，故在此按 canonical 语义先做移除（掉落/静默由 {@link MiteMushroomLegality#removeAsNotLegal} 决定），
	 * 再返回 AIR 收口形状更新。
	 */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (level instanceof Level real && !MiteMushroomLegality.isLegalAt(real, pos, state)) {
			MiteMushroomLegality.removeAsNotLegal(real, pos);
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	/**
	 * canonical {@code aqz.onNeighborBlockChange:1118-1131}：任何邻块变化都走 {@code checkIfNotLegal}，
	 * 因此**纯光照变化**（火把/破顶见天，不改形状）也会立刻移除非法蘑菇。
	 *
	 * <p>现代 {@code updateShape} 只在形状/支撑关系变化时触发，覆盖不到该路径，故单独补一遍；
	 * 守卫 {@code getBlockState(pos).is(state.getBlock())} 防止与 {@code updateShape} 路径重复移除
	 * （{@code aqz:1118} 同样先确认位置还是本方块）。
	 */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block block,
			net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
		if (level instanceof ServerLevel serverLevel && serverLevel.getBlockState(pos).is(state.getBlock())
				&& !MiteMushroomLegality.isLegalAt(serverLevel, pos, state)) {
			MiteMushroomLegality.removeAsNotLegal(serverLevel, pos);
			return;
		}
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
	}

	/** Target has no declared placement override; merge one to preserve apj's placement-only rules. */
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
		BlockState state = ((MushroomBlock) (Object) this).defaultBlockState();
		return MiteMushroomLegality.canBePlacedAt(context.getLevel(), context.getClickedPos(), state) ? state : null;
	}

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$mushroomSpread(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		// apj:14-20 -> BlockPlant:53-61: illegal removal precedes nextInt(100)，且掉落/静默口径同 onNotLegal。
		if (!MiteMushroomLegality.isLegalAt(level, pos, state)) {
			MiteMushroomLegality.removeAsNotLegal(level, pos);
			ci.cancel();
			return;
		}
		int ran = random.nextInt(100);
		if (ran == 1 || ran == 2) {
			// apj:66-72、157-210：自然巨型生长与施肥共用同一3阶段成长/失败保留语义。
			if (state.is(Blocks.BROWN_MUSHROOM)) {
				mite$tryNaturalGiant(level, pos, state, random);
			}
			ci.cancel();
			return;
		}
		if (ran >= 3 && ran < 10 && state.is(Blocks.BROWN_MUSHROOM)
				&& MiteMycelium.checkForMyceliumConditions(level, pos.below(), null)) {
			// apj:66-69：仅棕蘑菇、湿润且施肥农田、非户外且光照合法时转菌丝。
			BlockPos below = pos.below();
			if (level.getBlockState(below).is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
				level.setBlock(below, Blocks.MYCELIUM.defaultBlockState(), 3);
			}
			ci.cancel();
			return;
		}
		if (ran != 0) {
			ci.cancel();
			return;
		}

		int remaining = 5;
		for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = -1; y <= 1; y++) {
			if (level.getBlockState(pos.offset(x, y, z)).is(state.getBlock()) && --remaining <= 0) {
				ci.cancel();
				return;
			}
		}

		BlockPos candidate = pos.offset(random.nextInt(3) - 1,
				random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
		for (int i = 0; i < 4; i++) {
			if (level.isEmptyBlock(candidate) && MiteMushroomLegality.isLegalAt(level, candidate, state)) {
				pos = candidate;
			}
			candidate = pos.offset(random.nextInt(3) - 1,
					random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
		}
		if (level.isEmptyBlock(candidate) && MiteMushroomLegality.isLegalAt(level, candidate, state)) {
			// apj:60-61：棕蘑菇在菌丝上扩散仅四分之一成功。
			if (state.is(Blocks.BROWN_MUSHROOM)
					&& level.getBlockState(candidate.below()).is(Blocks.MYCELIUM) && random.nextInt(4) > 0) {
				ci.cancel();
				return;
			}
			level.setBlock(candidate, state, 2);
		}
		ci.cancel();
	}

	private static void mite$tryNaturalGiant(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		if (!MiteMushroomLegality.isLegalAt(level, pos, state)
				|| !level.getBlockState(pos.below()).is(Blocks.MYCELIUM)
				|| MiteOutdoors.isOutdoors(level, pos)) return;

		MiteMushroomGrowth growth = level.getDataStorage().computeIfAbsent(MiteMushroomGrowth.TYPE);
		int next = Math.min(growth.growth(pos) + 1, MiteMushroomGrowth.MAX_GROWTH);
		if (next < MiteMushroomGrowth.MAX_GROWTH) {
			growth.setGrowth(pos, next);
			return;
		}

		// canonical apj:192-208：成熟后先 world.i(x,y,z) 清空该蘑菇方块，再以 afl(0/1) 生成；
		// 生成失败则 world.f(x,y,z,this.cF,metadata,3) 恢复成熟蘑菇。自然生长仅棕蘑菇（apj:70-71 → afl(0)）。
		int variant = state.is(Blocks.RED_MUSHROOM) ? 1 : 0;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		if (MiteGiantMushroom.tryPlace(level, random, pos.getX(), pos.getY(), pos.getZ(), variant)) {
			growth.clear(pos);
		} else {
			level.setBlock(pos, state, 3);
			growth.setGrowth(pos, MiteMushroomGrowth.MAX_GROWTH);
		}
	}
}
