package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** BlockSpark:19-34. No fire tick delay RNG is consumed by the transient spark. */
public final class W02SparkBlock extends FireBlock {
	// 26.3: BlockBehaviour 已无 codec()/simpleCodec（方块序列化改走注册表），故不再声明 CODEC/覆写。
	private static W02SparkBlock instance;
	public W02SparkBlock(BlockBehaviour.Properties properties) { super(properties); }
	public static W02SparkBlock instance() { return instance; }
	public static void register() {
		ResourceKey<net.minecraft.world.level.block.Block> key = ResourceKey.create(Registries.BLOCK,
				Identifier.fromNamespaceAndPath("mite", "spark"));
		instance = Registry.register(BuiltInRegistries.BLOCK, key, new W02SparkBlock(
				BlockBehaviour.Properties.ofFullCopy(Blocks.FIRE).setId(key)));
	}
	@Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
		if (!level.isClientSide() && !activate(level, pos)) level.scheduleTick(pos, this, 2);
	}
	@Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean fuel = false;
		for (Direction direction : Direction.values()) {
			BlockState neighbour = level.getBlockState(pos.relative(direction));
			if (neighbour.is(Blocks.NETHERRACK) || MiteFireSpread.flammability(neighbour) > 0) { fuel = true; break; }
		}
		if (!fuel && !level.getBlockState(pos.below()).is(Blocks.NETHERRACK)) level.removeBlock(pos, false);
		else level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
	}
	@Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		this.tick(state, level, pos, random);
	}
	@Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return MiteFireSpread.canSurvive(level, pos);
	}
	@Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
	}
	public static boolean activate(Level level, BlockPos pos) {
		return MitePortalBuilder.activate(new MitePortalBuilder.ActivationWorld() {
			@Override public boolean end() { return level.dimension() == Level.END; }
			@Override public int block(int x, int y, int z) {
				BlockState candidate = level.getBlockState(new BlockPos(x, y, z));
				if (candidate.isAir()) return 0;
				if (candidate.is(Blocks.OBSIDIAN)) return 49;
				if (candidate.is(Blocks.FIRE)) return 51;
				if (instance != null && candidate.is(instance)) return -2;
				return -1;
			}
			@Override public boolean spark(int id) { return id == -2; }
			@Override public boolean touchingBottomBedrock(int x, int y, int z) {
				return MitePortalGate.touchingBottomBedrock(level, x, y, z);
			}
			@Override public void setPortal(int x, int y, int z, int metadata, int flags, boolean alongX) {
				level.setBlock(new BlockPos(x, y, z), MitePortalBlock.stateForFrame(metadata, alongX), flags);
			}
			@Override public int portalType(int x, int y, int z, boolean runegate) {
				return MitePortalGate.portalType(level, x, y, z, runegate);
			}
		}, pos.getX(), pos.getY(), pos.getZ());
	}
}
