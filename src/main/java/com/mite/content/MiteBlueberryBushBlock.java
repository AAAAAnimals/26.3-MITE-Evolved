package com.mite.content;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * R196 {@code aqz.bush}/{@code BlockBush}（蓝莓灌木丛）：{@code BlockGrowingPlant} 小灌木（十字），
 * 徒手可采、草/土着地，含**浆果生长/再生**。
 *
 * <ul>
 *   <li>浆果生长 metadata bits 2-3（{@code BlockBush:60-74}）：{@code growth} 0..3，{@code 3}=有果；
 *       现代以方块状态 {@link #AGE}（0..3）表达；</li>
 *   <li>生长（{@code BlockBush.updateTick:175-198}）：无果时按 {@code getGrowthRate:166-172} =
 *       {@code 0.1F × 温度修正 × 湿度修正(1.0F) × 全局修正(0.25F)} 概率逐级 +1；组合光
 *       （{@code world.n(x,y+1,z)}）须 ==15（{@code isLightLevelSuitableForGrowth:92-94}，
 *       min=max=15，{@code BlockGrowingPlant:84-90}）；温度修正 {@code BlockGrowingPlant:19-32}
 *       （{@code lowestOptimal=acq.t.F=0.7F}、{@code highestOptimal=acq.f.F=0.7F}、容差 1.0F）；</li>
 *   <li>右键采摘（{@code BlockBush.onBlockActivated:110-122}）：有果 → 掉 1 蓝莓并重置 growth=0；</li>
 *   <li>掉落（{@code BlockBush.dropBlockAsEntityItem:153-158}）：仅 {@code hasBerries && (玩家收获 || 自掉 || 非法)}
 *       → 掉蓝莓；{@code dropBlockAsItself:148-151} 另掉自身。爆炸材质 k → 0。</li>
 * </ul>
 *
 * <p>Combined light subtracts current sky darkening. Placement checks forest identity and sky;
 * survival checks legal soil and sky-or-light. Item subtype uses mite:bush_growth.
 */
public final class MiteBlueberryBushBlock extends BushBlock {
	/** R196 {@code BlockBush} 浆果生长（metadata bits 2-3）。 */
	public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 3);
	/** R196 {@code getMaxBerryGrowth()=3}。 */
	public static final int MAX_BERRY_GROWTH = 3;

	public MiteBlueberryBushBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AGE);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		// BlockPlant:8 registers random ticks for all metadata, including ripe bushes.
		return true;
	}

	/**
	 * R196 {@code BlockBush.canBePlacedAt:100-102}：
	 * {@code isBiomeSuitable(world.a(x,z), metadata) && world.l(x,y,z)（本列见天）&& super.canBePlacedAt}。
	 *
	 * <p>{@code BlockBush.isBiomeSuitable:95-97} 只认 {@code acq.f}（Forest）/ {@code acq.t}（ForestHills）⇒
	 * 端口按现代群系 {@code forest} / {@code forest_hills}（含 {@code birch_forest} 等 MITE 无对应者不认）判定。
	 */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockState soil = level.getBlockState(pos.below());
		return (soil.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
				|| soil.is(net.minecraft.world.level.block.Blocks.DIRT)
				|| soil.is(net.minecraft.world.level.block.Blocks.FARMLAND))
				&& (level.canSeeSky(pos) || level.getMaxLocalRawBrightness(pos) >= 8);
	}

	/** BlockBush.canBePlacedAt: biome and sky are placement-only gates. */
	public static boolean canOccurAt(LevelReader level, BlockPos pos) {
		return level.canSeeSky(pos)
				&& (level.getBiome(pos).is(MiteBiomeSource.key(MiteBiomeSampler.FOREST))
						|| level.getBiome(pos).is(MiteBiomeSource.key(MiteBiomeSampler.FOREST_HILLS)));
	}

	@Override
	public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state,
			BonemealSource source) {
		return state.getValue(AGE) < MAX_BERRY_GROWTH;
	}

	@Override
	public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state,
			BonemealSource source) {
		return true;
	}

	@Override
	public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state,
			BonemealSource source) {
		int added = 1 + level.getRandom().nextInt(2);
		level.setBlock(pos, state.setValue(AGE, Math.min(MAX_BERRY_GROWTH, state.getValue(AGE) + added)), 2);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// BlockBush:176 calls aqz.updateTick/BlockPlant legality before any mature/growth gate.
		if (!state.canSurvive(level, pos)) {
			MiteMushroomLegality.removeAsNotLegal(level, pos);
			return;
		}
		int growth = state.getValue(AGE);

		if (growth >= MAX_BERRY_GROWTH) {
			return;
		}

		float growthRate = getGrowthRate(level, pos);

		if (growthRate == 0.0F) {
			return;
		}

		if (combinedLight(level, pos.above()) == 15 && random.nextFloat() < growthRate) {
			level.setBlock(pos, state.setValue(AGE, growth + 1), 2);
		}
	}

	/** R196 {@code BlockBush.getGrowthRate:166-172}（温度修正 × 1.0F × 0.25F，基数 0.1F）。 */
	private static float getGrowthRate(ServerLevel level, BlockPos pos) {
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		float lowestOptimal = 0.7F; // acq.t.F（ForestHills）
		float highestOptimal = 0.7F; // acq.f.F（Forest）
		float delta = temperature < lowestOptimal ? lowestOptimal - temperature
				: temperature > highestOptimal ? temperature - highestOptimal : 0.0F;
		float temperatureModifier = Math.max(1.0F - delta / 1.0F, 0.0F); // 容差 1.0F
		return 0.1F * temperatureModifier * 1.0F * 0.25F;
	}

	/** abw.n -> b(...,true): sky light minus the current darkness, combined with block light. */
	private static int combinedLight(Level level, BlockPos pos) {
		return level.getRawBrightness(pos, level.getSkyDarken());
	}

	/** R196 {@code BlockBush.onBlockActivated:110-122}：有果 → 掉 1 蓝莓并重置 growth=0。 */
	/**
	 * R196 {@code BlockBush.getMetadataForPlacement:160-163}：
	 * {@code entity instanceof uf && inCreativeMode() ? item_stack.getItemSubtype() : setBerryGrowth(item_stack.getItemSubtype(), 0)}。
	 * 端口以组件 {@code mite:bush_growth} 承载副类型（物品本身无 damage 槽）。
	 */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (!canOccurAt(context.getLevel(), context.getClickedPos())) return null;
		BlockState state = super.getStateForPlacement(context);
		if (state == null) {
			return null;
		}
		ItemStack stack = context.getItemInHand();
		int subtype = stack.getOrDefault(MiteComponents.BUSH_GROWTH, 0);
		Player player = context.getPlayer();
		boolean creative = player != null && player.getAbilities().instabuild;
		int growth = creative ? subtype : 0;
		if (growth < 0) {
			growth = 0;
		} else if (growth > MAX_BERRY_GROWTH) {
			growth = MAX_BERRY_GROWTH;
		}
		return state.setValue(AGE, growth);
	}

	/**
	 * R196 {@code BlockBush.dropBlockAsItself:148-151} + {@code dropBlockAsEntityItem:153-158}
	 * （{@code aqz.dropBlockAsEntityItem(block,info):1165-1167} 先按 {@code wasSilkHarvested} 分派）。
	 *
	 * <p>浆果门（{@code BlockBush:155}）：{@code hasBerries && (wasHarvestedByPlayer || wasSelfDropped || wasNotLegal)}；
	 * 现代等价同 {@code StartingPlantDropsMixin} 既有登记——“无破坏实体”即 R196 的
	 * {@code wasSelfDropped}/{@code wasNotLegal}（支撑消失、活塞/水流/世界编辑），
	 * 而 {@code wasExploded}/{@code wasCollidedWith}/{@code wasCrushed} 三者皆否（{@code aqz:1179-1181}
	 * 压碎直接 0，且 {@code BlockBush:154-158} 覆写里没有爆炸分支）。
	 *
	 * <p>丝触分支（{@code aqz:1165-1167} → {@code BlockBush.dropBlockAsItself}）额外掉自身，
	 * 自身副类型 = {@code getItemSubtype(metadata)=setBerryGrowth(subtype,getMaxBerryGrowth())}（{@code BlockBush:47-50}）。
	 */
	@Override
	public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		boolean exploded = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS) != null
				|| MiteExplosionDropContext.wasExploded();
		// R196 setCollidedWith/setCrushed 都不是 selfDropped/notLegal：压碎 0 掉落，撞掉也没有浆果分支。
		boolean fallingBlockBreak = MiteFallingPhysics.isFallingBlockBreak();
		if (exploded || fallingBlockBreak) {
			return List.of();
		}
		Object breaker = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY);
		boolean harvested = breaker instanceof Player;
		// 玩家以外的破坏（无实体）= R196 wasSelfDropped() || wasNotLegal()。
		boolean selfDroppedOrNotLegal = breaker == null;
		// 26.3: LootContextParams.TOOL 的声明类型是 ContextKey<ItemInstance>（实际值仍是 ItemStack，
		// 见 Block#dropFromBlockInteractLootTable 与 Block#getDrops），故按 ItemStack 模式匹配后再问精准采集等级。
		Object tool = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL);
		boolean silk = harvested && tool instanceof ItemStack toolStack && MiteEnchantData.silkLevel(toolStack) > 0;
		java.util.ArrayList<ItemStack> drops = new java.util.ArrayList<>();
		// BlockBush:153-158: berries only when hasBerries && (harvested || self || illegal); the bush itself only via silk.
		if ((harvested || selfDroppedOrNotLegal) && state.getValue(AGE) == MAX_BERRY_GROWTH) {
			params.getLevel().getRandom().nextFloat();
			drops.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mite", "blueberries"))));
		}
		// BlockBush:148-151 / aqz:1165-1167: silk harvest = berries (+ if any) then the block itself.
		if (silk) {
			params.getLevel().getRandom().nextFloat();
			ItemStack bush = new ItemStack(this.asItem());
			bush.set(MiteComponents.BUSH_GROWTH, MAX_BERRY_GROWTH);
			drops.add(bush);
		}
		return drops;
	}
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (state.getValue(AGE) < MAX_BERRY_GROWTH) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			Item blueberries = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mite", "blueberries"));

			if (blueberries != null) {
				level.getRandom().nextFloat(); // aqz.dropBlockAsEntityItem: chance=1 仍消费一次 nextFloat
				// BlockBush.java:117 `setPickedBy(player)` ⇒ 该掉落移到玩家中心、速度归零、拾取延迟 0。
				com.mite.content.MitePickedByPlayer.run(player,
						() -> Block.popResource(level, pos, new ItemStack(blueberries)));
			}

			level.setBlock(pos, state.setValue(AGE, 0), 2);
		}

		return InteractionResult.SUCCESS;
	}
}
