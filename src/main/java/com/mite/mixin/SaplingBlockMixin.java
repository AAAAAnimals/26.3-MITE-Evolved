package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MITE {@code aqi.java:21-45}：树苗先标记、再按同一概率进入树木生成。 */
@Mixin(SaplingBlock.class)
public abstract class SaplingBlockMixin extends net.minecraft.world.level.block.VegetationBlock {
	protected SaplingBlockMixin(net.minecraft.world.level.block.state.BlockBehaviour.Properties properties) {
		super(properties);
	}

	/** BlockPlant.isLegalAt/isLegalOn:43-50; applies at placement and neighbour updates too. */
	@Override
	protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
		if (!mite$isR196Sapling(state)) return super.canSurvive(state, level, pos);
		BlockState below = level.getBlockState(pos.below());
		if (!below.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
				&& !below.is(net.minecraft.world.level.block.Blocks.DIRT)
				&& !below.is(net.minecraft.world.level.block.Blocks.FARMLAND)) return false;
		// abw.m:1354-1364 reads raw SKY/BLOCK with subtraction zero, not world.n.
		boolean openSky = level instanceof net.minecraft.world.level.Level world
				&& com.mite.content.MiteAiWorld.canSeeSky(world, pos);
		int light = level.getRawBrightness(pos, 0);
		return openSky || light >= 8 && light <= 15;
	}

	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
			net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
			net.minecraft.core.Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (mite$isR196Sapling(state) && !this.canSurvive(state, level, pos)) {
			if (level instanceof ServerLevel server) mite$removeIllegalSapling(server, pos);
			return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	/** BlockPlant.onNotLegal:54-60; must_be_alive=false includes dead players, distance is strict. */
	private static void mite$removeIllegalSapling(ServerLevel level, BlockPos pos) {
		boolean drops = false;
		for (var player : level.players()) {
			// uf.isGhost:2253-2260. Tournament/anti-cheat branches are excluded from this port.
			if (!player.getGameProfile().name().equals("Dedicated_Server")
					&& player.distanceToSqr(pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F) < 256.0) {
				drops = true;
				break;
			}
		}
		if (drops) level.destroyBlock(pos, true);
		else level.removeBlock(pos, false);
	}

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$markedSaplingGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!mite$isR196Sapling(state)) return;
		// aqi:22 -> BlockPlant:43-60: legality/removal precedes every growth RNG call.
		if (!state.canSurvive(level, pos)) {
			mite$removeIllegalSapling(level, pos);
			ci.cancel();
			return;
		}
		// aqi:25：亮度不足不消费成长随机。canonical world.n(x,y+1,z)（abw:1366-1368 → :1370-1415）用的是
		// 世界 skylightSubtracted（= 昼夜/天气），这里必须传 level.getSkyDarken()；传 0 会让夜晚也算白天。
		if (level.getRawBrightness(pos.above(), level.getSkyDarken()) < 9 || random.nextInt(28) != 0) {
			ci.cancel();
			return;
		}
		if (!mite$canGrowInBiome(level, pos, state)) {
			ci.cancel();
			return;
		}
		SaplingBlock sapling = (SaplingBlock) (Object) this;
		if (state.getValue(SaplingBlock.STAGE) == 0) {
			level.setBlock(pos, state.cycle(SaplingBlock.STAGE), 4);
		} else if (state.is(net.minecraft.world.level.block.Blocks.OAK_SAPLING)
				|| state.is(net.minecraft.world.level.block.Blocks.BIRCH_SAPLING)
				|| state.is(net.minecraft.world.level.block.Blocks.SPRUCE_SAPLING)
				|| state.is(net.minecraft.world.level.block.Blocks.JUNGLE_SAPLING)) {
			if (state.is(net.minecraft.world.level.block.Blocks.JUNGLE_SAPLING)) {
				mite$growJungle(level, pos, state, random);
				ci.cancel();
				return;
			}
			boolean bigOak = state.is(net.minecraft.world.level.block.Blocks.OAK_SAPLING) && random.nextInt(10) == 0;
			// aqi.d:95-105: remove before generation; failure restores subtype without bit8.
			level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 4);
			boolean grown = state.is(net.minecraft.world.level.block.Blocks.OAK_SAPLING)
					? bigOak ? com.mite.content.MiteBigOakTree.generate(level, pos, random)
							: com.mite.content.MiteOakTree.generate(level, pos, random)
					: state.is(net.minecraft.world.level.block.Blocks.BIRCH_SAPLING)
					? com.mite.content.MiteBirchTree.generate(level, pos, random)
					: state.is(net.minecraft.world.level.block.Blocks.SPRUCE_SAPLING)
					? com.mite.content.MiteSpruceTree.generate(level, pos, random)
					: com.mite.content.MiteJungleTree.generate(level, pos, random, 4);
			if (!grown) {
				level.setBlock(pos, state.setValue(SaplingBlock.STAGE, 0), 4);
			}
		} else {
			sapling.advanceTree(level, pos, state, random);
		}
		ci.cancel();
	}

	/** aqi.d:59-106: scan offsets in order, sample generator height before removing saplings. */
	private static void mite$growJungle(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		BlockPos square = null;
		for (int dx = 0; dx >= -1 && square == null; dx--) {
			for (int dz = 0; dz >= -1; dz--) {
				BlockPos candidate = pos.offset(dx, 0, dz);
				if (mite$jungleAt(level, candidate) && mite$jungleAt(level, candidate.east())
						&& mite$jungleAt(level, candidate.south()) && mite$jungleAt(level, candidate.east().south())) {
					square = candidate;
					break;
				}
			}
		}
		int minimumHeight = square == null ? 4 + random.nextInt(7) : 10 + random.nextInt(20);
		BlockPos origin = square == null ? pos : square;
		BlockPos[] saplings = square == null ? new BlockPos[]{pos}
				: new BlockPos[]{origin, origin.east(), origin.south(), origin.east().south()};
		for (BlockPos saplingPos : saplings) {
			level.setBlock(saplingPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 4);
		}
		boolean grown = square == null
				? com.mite.content.MiteOakTree.generate(level, origin, random, minimumHeight, true)
				: com.mite.content.MiteJungleTree.generate(level, origin, random, minimumHeight);
		if (!grown) {
			for (BlockPos saplingPos : saplings) level.setBlock(saplingPos, state.setValue(SaplingBlock.STAGE, 0), 4);
		}
	}
	private static boolean mite$jungleAt(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.JUNGLE_SAPLING);
	}

	/** aqi.canGrowInBiome:138-147；现代每种树苗是独立物品/方块，按注册名恢复R196 subtype。 */
	private static boolean mite$canGrowInBiome(ServerLevel level, BlockPos pos, BlockState state) {
		var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		// acq.hasRainfall:107-109 = T && G > 0; precipitation alone is insufficient.
		if (!level.getBiome(pos).value().hasPrecipitation()
				|| !com.mite.content.MiteAgricultureClimate.hasRainfall(level, pos)) return false;
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		String path = key.getPath();
		if (path.equals("oak_sapling")) return temperature >= 0.4F;
		if (path.equals("birch_sapling")) return temperature >= 0.5F;
		if (path.equals("jungle_sapling")) {
			// aqi:146 只认 acq.w / acq.x / acq.jungleRiver（Jungle / JungleHills / JungleRiver）；
			// 用 R196 群系 id 判定，不用现代注册名字符串匹配（会误收 bamboo_jungle/sparse_jungle 等）。
			return com.mite.content.MiteBiomeCatalog.isJungle(
					com.mite.content.MiteAgricultureClimate.biomeId(level, pos));
		}
		// spruce subtype=1：R196仅要求有降雨，不设额外温度门。
		return path.equals("spruce_sapling");
	}

	private static boolean mite$isR196Sapling(BlockState state) {
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return path.equals("oak_sapling") || path.equals("spruce_sapling")
				|| path.equals("birch_sapling") || path.equals("jungle_sapling");
	}
}
