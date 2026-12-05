package com.mite.mixin;

import com.mite.content.MiteLeafDecay;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LeavesBlock.class)
public abstract class LeavesDecayMixin extends Block {
	protected LeavesDecayMixin(Properties properties) { super(properties); }

	@Override
	protected net.minecraft.world.level.block.SoundType getSoundType(BlockState state) {
		// R196 aqz.P uses aqz.j = ard("grass", 1.0F, 1.0F).
		return MiteLeafDecay.leaves(state) ? net.minecraft.world.level.block.SoundType.GRASS : super.getSoundType(state);
	}

	@Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196Rain(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!MiteLeafDecay.leaves(state)) return;
		BlockPos below = pos.below();
		// R196 aoz.java:200-208: world.F(x, y+1, z) && !world.isBlockTopFlatAndSolid(x, y-1, z) && rand.nextInt(15) == 1.
		if (mite$r196PrecipitatingAt(level, pos.above())
				&& !com.mite.content.MiteR196BlockFaces.isTopFlatAndSolid(level.getBlockState(below))
				&& random.nextInt(15) == 1) {
			// aoz:203/205 integer+float is evaluated in float before conversion to double.
			double x = pos.getX() + random.nextFloat();
			double y = pos.getY() - 0.05;
			double z = pos.getZ() + random.nextFloat();
			level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER, x, y, z, 0.0, 0.0, 0.0);
		}
		ci.cancel();
	}

	/**
	 * canonical {@code abw.java:5317-5332 World.F(x,y,z)}：
	 * {@code isPrecipitating(true) && l(x,y,z) && h(x,z) <= y && biome.canSpawnLightningBolt(bloodMoon)}。
	 *
	 * <p>现代 {@code Level.precipitationAt(BlockPos)}（{@code reference/mc-26.3-src/.../Level.java:951-965}）
	 * 与这四项逐条同构：{@code isRaining()} / {@code canSeeSky(pos)} /
	 * {@code getHeightmapPos(MOTION_BLOCKING,pos).getY() > pos.getY()} / {@code biome.getPrecipitationAt(pos,seaLevel)}。
	 * 故 {@code != NONE} 恰等于 canonical「该位置正在降水」；
	 * 唯一差异：canonical 的 {@code isBloodMoon24HourPeriod()} 强制降水分支未移植（MITE 血月系统未落地），
	 * 记入 F-0575 证据栏，不在此近似。
	 */
	@org.spongepowered.asm.mixin.Unique
	private static boolean mite$r196PrecipitatingAt(net.minecraft.world.level.Level level, BlockPos pos) {
		return level.precipitationAt(pos) != net.minecraft.world.level.biome.Biome.Precipitation.NONE;
	}

	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void mite$state(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
		builder.add(MiteLeafDecay.CHECK);
	}
	@Inject(method = "isRandomlyTicking", at = @At("HEAD"), cancellable = true)
	private void mite$random(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (MiteLeafDecay.leaves(state)) cir.setReturnValue(true);
	}
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$decay(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!MiteLeafDecay.leaves(state)) return;

		// R196 aoz:86-87（分支总条件）= `(metadata & 8) != 0 && (metadata & 4) == 0`
		// ⇒ **CHECK ∧ PERSISTENT**（玩家放置、却被邻叶/原木破坏触发）走 **else = windfall**（并消费游标）；
		// 旧端口只按 CHECK 分派、再在 tick 内因 PERSISTENT 早退 ⇒ 该情形 0 消费（O-178 #4 ②）。
		boolean check = state.getValue(MiteLeafDecay.CHECK);
		boolean placed = state.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT);

		if (check && !placed) {
			MiteLeafDecay.tick(level, pos, state);
		} else {
			MiteLeafDecay.windfall(level, pos, state, random);
		}

		ci.cancel();
	}
}
