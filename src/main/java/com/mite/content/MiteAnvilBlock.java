package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * R196 铁砧方块（{@code aqz} 铁砧 / {@code amv}；容器 {@code va}）。
 *
 * <p>打开现代 {@link AnvilMenu}（{@link com.mite.mixin.MiteAnvilMenuMixin} 接入 R196 语义）；
 * 携带方块实体 {@link MiteAnvilBlockEntity}（持久化累积损伤），并暴露损伤阶段方块状态
 * {@link #DAMAGE}（R196 metadata bits 2-3 的 4 阶段）。
 *
 * <p><b>下落（{@code amv extends BlockFalling}）</b>：R196 {@code BlockFalling.tryToFall:34-67}
 * （下方非实心 → 下落实体）、{@code amv.onStartFalling:116-123}（{@code sr.a(true)} 伤实体 +
 * 复制 {@code damage}/{@code custom_name} + 移除方块实体）、{@code amv.onFinishFalling:125-131}
 * （事件 1022 + 还原 {@code damage}/{@code custom_name}）；{@code sr} 默认 {@code FallHurtAmount=2.0F}、
 * {@code FallHurtMax=40}（{@code sr:12-13}），伤害类型 {@code nb.m}（铁砧，{@code sr:202}）。
 * 现代映射：{@code FallingBlock} 调度（{@code onPlace}/{@code updateShape} → {@code scheduleTick}）+ 覆写 {@code tick}
 * （捕捉方块实体 NBT → {@link FallingBlockEntity#blockData}，落地自动合并回方块实体）+ {@code falling}
 * 等价的 {@code setHurtsEntities(2.0F, 40)} + {@code onLand} 事件 + {@code getFallDamageSource} 铁砧伤害源。
 *
 * <p><b>登记（适配）</b>：① R196 事件 1022（1.6.4 铁砧落地）→ 现代 {@code levelEvent(1031)}（铁砧落地音）；
 * ② {@code custom_name} 与累积 {@code damage} 一同写入下落实体 {@code blockData} 并在落地时恢复；③ 下方可落判定以
 * {@code !MiteBlockSolidity.isSolid || canBeReplaced} 表达 R196 {@code !isSolid || canDislodgeOrCrush}（B01 统一）。
 */
public class MiteAnvilBlock extends FallingBlock implements EntityBlock {
	/** R196 铁砧损伤阶段（metadata bits 2-3）。 */
	public static final IntegerProperty DAMAGE = IntegerProperty.create("damage", 0, 3);
	/** J2-11: amv.getMetadataForPlacement:44-49 orientation bits 0-1 (host AnvilBlock FACING convention). */
	public static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction> FACING =
			net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
	/** amv.setBlockBoundsBasedOnStateAndNeighbors: 0.125..0.875 across the facing axis. */
	private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE_X = Block.box(0.0, 0.0, 2.0, 16.0, 16.0, 14.0);
	private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE_Z = Block.box(2.0, 0.0, 0.0, 14.0, 16.0, 16.0);

	private final int metalDurability;

	public MiteAnvilBlock(int metalDurability, Properties properties) {
		super(properties);
		this.metalDurability = metalDurability;
		registerDefaultState(stateDefinition.any().setValue(DAMAGE, 0).setValue(FACING, net.minecraft.core.Direction.NORTH));
	}

	/** R196 {@code akc.<metal>.durability}（铁砧耐久 = {@code 1600×31×本值}）。 */
	public int metalDurability() {
		return this.metalDurability;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(DAMAGE, FACING);
	}

	/**
	 * R196 {@code amv.getMetadataForPlacement:45-50}：朝向取自放置者的 yaw（1.6.4 铁砧语义）；
	 * 现代与宿主 {@code AnvilBlock.getStateForPlacement} 同约定（水平朝向顺时针），模型旋转随之对齐。
	 * 修复前未覆写 ⇒ 一律 NORTH。
	 */
	@Override
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
		int stage = this.damageStage(context.getItemInHand().getDamageValue());
		// Old builds dropped exhausted anvils. They are not a placeable R196 damage tier.
		return stage == 3 ? null : this.defaultBlockState()
				.setValue(FACING, context.getHorizontalDirection().getClockWise()).setValue(DAMAGE, stage);
	}

	int damageStage(int damage) {
		return MiteAnvilDamage.damageStage(damage, MiteAnvilDamage.durability(this.metalDurability));
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state,
			net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity anvil) {
			anvil.restorePlacedDamage(server, state, this.damageStage(stack.getDamageValue()),
					stack.getDamageValue(), stack.get(DataComponents.CUSTOM_NAME));
		}
	}

	/**
	 * R196 {@code amv.setBlockBoundsBasedOnStateAndNeighbors:100-107}：沿朝向轴收窄到 0.125..0.875、全高。
	 * 修复前未覆写 ⇒ 被当成整格不透明方块，相邻面被剔除（看穿到天空的"贴图错误"）。
	 */
	@Override
	protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
			net.minecraft.world.phys.shapes.CollisionContext context) {
		return state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.X ? SHAPE_X : SHAPE_Z;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MiteAnvilBlockEntity(pos, state);
	}

	/**
	 * R196 {@code BlockFalling.updateTick:23-25} → {@code tryToFall:34-67}：下方非实心则下落。
	 * 捕捉方块实体累积损伤为 {@code blockData}（落地由 {@code FallingBlockEntity} 合并回方块实体，
	 * 等价 {@code amv.onStartFalling:119-121} + {@code onFinishFalling:128-130} 的 damage 传递）；
	 * 并设 {@code setHurtsEntities(2.0F, 40)}（等价 {@code amv.onStartFalling:118 sr.a(true)} 与
	 * {@code sr:12-13} 默认值）。
	 */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (pos.getY() < level.getMinY() || !canFallDownTo(level, pos.below())) {
			return;
		}

		CompoundTag blockData = null;

		if (level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity anvil) {
			blockData = new CompoundTag();
			blockData.putInt("damage", anvil.getDamage());
			if (anvil.getCustomName() != null) {
				blockData.store("CustomName", net.minecraft.network.chat.ComponentSerialization.CODEC, anvil.getCustomName());
			}
		}

		FallingBlockEntity entity = FallingBlockEntity.fall(level, pos, state);

		if (blockData != null) {
			entity.blockData = blockData;
		}

		entity.setHurtsEntities(2.0F, 40);
	}

	/**
	 * R196 {@code BlockFalling.canFallDownTo:77-81}（{@code !below.isSolid || sr.canDislodgeOrCrushBlockAt}），
	 * 铁砧另有 {@code amv:163-165} 追加的「材质为 circuits 的方块也可替换」分支，统一走
	 * {@link MiteFallingPhysics#anvilCanReplace(net.minecraft.world.level.block.state.BlockState)}，
	 * 避免此处与落体链各持一份判据。
	 */
	private static boolean canFallDownTo(ServerLevel level, BlockPos below) {
		BlockState belowState = level.getBlockState(below);
		return belowState.isAir() || MiteFallingPhysics.anvilCanReplace(belowState);
	}

	/** R196 {@code amv.onFinishFalling:126-131}：事件 1022（铁砧落地）——现代等价 {@code levelEvent(1031)}。 */
	@Override
	public void onLand(Level level, BlockPos pos, BlockState state, BlockState replacedBlock, FallingBlockEntity entity) {
		if (!entity.isSilent()) {
			level.levelEvent(1031, pos, 0);
		}
	}

	/** R196 {@code sr:202}：铁砧下落实体伤害类型 {@code nb.m}（anvil）。 */
	@Override
	public DamageSource getFallDamageSource(Entity entity) {
		return entity.damageSources().anvil(entity);
	}

	/** R196 {@code amv} 无 {@code getDustColor} 对应（1.6.4 无下落粒子）；以现代方块地图色近似。 */
	@Override
	public int getDustColor(BlockState blockState, BlockGetter level, BlockPos pos) {
		return blockState.getMapColor(level, pos).col;
	}

	/** R196 下落方块无「下落尘」粒子（1.6.4）；关闭现代 {@code FallingBlock.animateTick} 的尘粒子。 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
	}

	/**
	 * R196 {@code amv.dropBlockAsEntityItem:222-226}：掉落自身并携带累积 {@code damage}——物品损伤值 +
	 * {@code BLOCK_STATE}（放置时还原损伤阶段）+ {@code BLOCK_ENTITY_DATA}（放置时还原累积损伤）。
	 */
	public ItemStack createDrop(BlockState state, BlockEntity blockEntity) {
		ItemStack drop = new ItemStack(this.asItem());

		if (blockEntity instanceof MiteAnvilBlockEntity anvil) {
			drop.setDamageValue(anvil.getDamage());
			drop.set(DataComponents.BLOCK_STATE,
					BlockItemStateProperties.EMPTY.with(DAMAGE, state));
			CompoundTag tag = new CompoundTag();
			tag.putInt("damage", anvil.getDamage());
			if (anvil.getCustomName() != null) {
				tag.store("CustomName", net.minecraft.network.chat.ComponentSerialization.CODEC, anvil.getCustomName());
				drop.set(DataComponents.CUSTOM_NAME, anvil.getCustomName());
			}
			drop.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(MiteBlocks.MITE_ANVIL_BE, tag));
		}

		return drop;
	}

	/**
	 * 非玩家移除路径（爆炸、活塞/水流等）的掉落入口：canonical {@code amv.dropBlockAsEntityItem:222-226}
	 * 对所有 {@code BlockBreakInfo} 一律 {@code info.setDamage(tile_entity_anvil.damage)}。
	 *
	 * <p>R196 的 {@code BlockBreakInfo} 在爆炸路径上同样带 {@code tile_entity}，因此铁砧被爆炸摧毁时
	 * 掉落物必须携带累积损伤；26.3 的爆炸掉落转换只拿到 {@code BlockState}（{@code MiteExplosionConversions.convert}
	 * 签名），方块实体要按坐标另行解引用，故这里补一个等价入口。方块实体已不在（例如随区块卸载）时
	 * 退化为不带损伤的自身掉落，与 {@code aqz:1217-1219} 的默认自身掉落一致。</p>
	 */
	public static ItemStack createDropAt(BlockGetter level, BlockPos pos, BlockState state) {
		if (!(state.getBlock() instanceof MiteAnvilBlock anvilBlock)) {
			return ItemStack.EMPTY;
		}

		return anvilBlock.createDrop(state, level.getBlockEntity(pos));
	}

	/** 同 {@link #createDropAt} 的损伤值读数（{@code amv:224} 的 {@code tile_entity_anvil.damage}）。 */
	public static int r196DamageAt(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity anvil ? anvil.getDamage() : 0;
	}

	/** R196 {@code amv.dropBlockAsEntityItem}：玩家破坏时掉落带损伤的自身（默认无战利品表，故仅补掉落）。 */
	@Override
	public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
			net.minecraft.world.level.block.entity.BlockEntity blockEntity, ItemStack destroyedWith) {
		super.playerDestroy(level, player, pos, state, blockEntity, destroyedWith);
		Block.popResource(level, pos, createDrop(state, blockEntity));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (!MiteAiWorld.isAirOrPassableBlock(level, pos.getX(), pos.getY() + 1, pos.getZ(), false)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider(
					(containerId, inventory, p) -> new AnvilMenu(containerId, inventory,
							ContainerLevelAccess.create(level, pos)),
					level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity anvil && anvil.getCustomName() != null
							? anvil.getCustomName() : this.getName()));
		}

		return InteractionResult.SUCCESS;
	}
}
