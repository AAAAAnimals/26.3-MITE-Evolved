package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * R196 绿宝石附魔台（{@code aqz.enchantmentTableEmerald = aoc(245, akc.emerald)}；R196 {@code aoc}）。
 *
 * <p>与钻石附魔台（端口用 {@code minecraft:enchanting_table}）共用附魔容器；差别在**台功率**：
 * {@code vm.calcEnchantmentLevelsForSlot:282} {@code power=(1+书架数)×(绿宝石台?2:4)}。
 * 本方块打开现代 {@code EnchantmentMenu}（{@link MiteEnchantMenuMixin} 负责 R196 选项/花费/选择，
 * 并在 {@code slotsChanged} 里按本方块判定 {@code emeraldTable}）。
 *
 * <p>外形：R196 高 0.75（{@code aoc.setBlockBoundsForAllThreads(0,0,0,1,0.75,1)}），侧/顶用原包
 * {@code emerald_enchanting_table_side/_top}，底用 {@code enchanting_table_bottom}。
 */
public class MiteEmeraldEnchantingTable extends Block {
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

	public MiteEmeraldEnchantingTable(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean useShapeForLightOcclusion(BlockState state) {
		return true;
	}

	/** R196 {@code aoc:16-47}：客户端随机刻向书架发射符文粒子。 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
		MiteEnchantParticles.tick(level, pos, random);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		// aoc:61-63：正上方必须是空气/可通行方块，否则完全不可交互。
		if (!MiteEnchantParticles.canOpen(level, pos)) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider(
					(containerId, inventory, p) -> new EnchantmentMenu(containerId, inventory,
							ContainerLevelAccess.create(level, pos)),
					Component.translatable("block.mite.emerald_enchanting_table")));
		}

		return InteractionResult.SUCCESS;
	}
}
