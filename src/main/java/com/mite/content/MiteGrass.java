package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * canonical {@code aon}（草方块，legacy id 2）的 tramplings metadata（bits 0..3，0..15）→ 现代
 * {@code minecraft:grass_block} 的方块状态属性 {@link #TRAMPLINGS}。
 *
 * <p>属性由 {@code com.mite.mixin.SnowyBlockMixin} 注入到 {@code SnowyBlock.createBlockStateDefinition}，
 * 因此同族 {@code grass_block} 与 {@code mycelium} 都会获得该属性（现代 {@code MyceliumBlock} 亦
 * {@code extends SpreadingSnowyBlock}）。移植侧仅草方块的 {@link #onTrampledBy} 参与践踏逻辑，
 * 菌丝体上的额外属性恒为 0、不产生行为——登记为无害膨胀（canonical 仅 {@code aon} 有 tramplings）。
 *
 * <p>数值/边界/随机顺序逐式取自 canonical：{@code aon.getTramplingBits:222-224}、
 * {@code getTramplings:226-228}、{@code setTramplings:230-232}、{@code getTramplingEffect:234-236}、
 * {@code onTrampledBy:197-220}；{@code BlockPlant.onTrampledBy:72-75}/{@code dropsAsSelfWhenTrampled:68-70}。
 */
public final class MiteGrass {
	private MiteGrass() {
	}

	/** canonical {@code aon.getTramplingBits():222-224} = 15（4 bit）。 */
	public static final int TRAMPLING_BITS = 15;

	public static final IntegerProperty TRAMPLINGS = IntegerProperty.create("mite_tramplings", 0, 15);

	/** canonical {@code aon.isValidMetadata:22-24}：metadata ∈ [0,16)。 */
	public static boolean isValidTramplings(int tramplings) {
		return tramplings >= 0 && tramplings < 16;
	}

	/** canonical {@code aon.getTramplings:226-228}（{@code metadata & 15}）。 */
	public static int getTramplings(BlockState state) {
		return state.hasProperty(TRAMPLINGS) ? state.getValue(TRAMPLINGS) : 0;
	}

	/** canonical {@code aon.setTramplings:230-232}（{@code metadata & ~15 | tramplings & 15}）。 */
	public static BlockState setTramplings(BlockState state, int tramplings) {
		return state.hasProperty(TRAMPLINGS)
				? state.setValue(TRAMPLINGS, Mth.clamp(tramplings, 0, TRAMPLING_BITS))
				: state;
	}

	/** canonical {@code aon.getTramplingEffect:234-236}：{@code ls.a((t-3)*0.05F, 0, 0.5)}。 */
	public static float getTramplingEffect(int tramplings) {
		return Mth.clamp((tramplings - 3) * 0.05F, 0.0F, 0.5F);
	}

	/**
	 * canonical {@code aon.onTrampledBy:197-220}：仅服务端、家畜踩踏时——记录践踏次数（≤15），
	 * 计算效果（牛 {@code rr} ×2），当效果 ≥ 0.2 且 {@code Math.random() < effect*2} 时践踏上方植物。
	 */
	public static void onTrampledBy(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
		int tramplings = getTramplings(state);
		if (tramplings < TRAMPLING_BITS) {
			// canonical world.b(x,y,z,setTramplings(metadata,++tramplings),2)
			level.setBlock(pos, setTramplings(state, ++tramplings), 2);
		}

		float trampling_effect = getTramplingEffect(tramplings);
		if (entity instanceof AbstractCow) {
			trampling_effect *= 2.0F;
		}

		if (trampling_effect >= 0.2F && Math.random() < trampling_effect * 2.0F) {
			BlockPos abovePos = pos.above();
			BlockState above = level.getBlockState(abovePos);
			// canonical aqz block = aqz.s[world.a(x,y+1,z)]; if (block != null) block.onTrampledBy(...)
			if (above.getBlock() instanceof VegetationBlock) {
				tramplePlant(level, abovePos, above, entity);
			}
		}
	}

	/**
	 * canonical {@code BlockPlant.onTrampledBy:72-75}：{@code world.destroyBlock(info.setTrampledBy(entity),
	 * dropsAsSelfWhenTrampled(entity))}；{@code dropsAsSelfWhenTrampled:68-70} = 非牛（{@code !(entity instanceof rr)}）。
	 * 蓝莓灌木丛覆盖为 {@code BlockBush:91-93} 的 {@code false}（踩踏 0 掉落）。
	 */
	public static void tramplePlant(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
		if (!(state.getBlock() instanceof VegetationBlock)) {
			return;
		}
		// canonical BlockBush:91-93：dropsAsSelfWhenTrampled(entity) == false ⇒ destroyBlock(info, false)。
		// 且 BlockBush:153-158 的浆果门要求 pickedByPlayer/selfDropped/notLegal，踩踏三者皆否 ⇒ 也不掉蓝莓。
		boolean noDrop = state.getBlock() instanceof MiteBlueberryBushBlock
				|| state.getBlock() instanceof net.minecraft.world.level.block.CropBlock
				|| state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)
				|| state.is(net.minecraft.world.level.block.Blocks.FERN)
				|| state.getBlock() instanceof MiteFlowerBlock
						&& (entity instanceof net.minecraft.world.entity.animal.pig.Pig
								|| entity instanceof net.minecraft.world.entity.animal.sheep.Sheep);
		level.destroyBlock(pos, !noDrop && !(entity instanceof AbstractCow));
	}
}
