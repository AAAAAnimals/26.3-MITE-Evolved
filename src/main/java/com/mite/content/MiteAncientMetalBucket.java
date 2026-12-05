package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * S1-066：R196 古金属桶（canonical {@code wr extends ItemVessel extends yc}）的现代核心适配（26.3 API）。
 *
 * <p><b>与默认 {@code BucketItem} 的差异</b>：同材质转换（空↔水/岩浆/牛奶/石均为 `mite:bucket_ancient_metal*`，
 * 不回退默认桶）；普通生存取液**保留液源**（{@code wr:25-74} 仅 creative/Ctrl 删液）；不可损伤（{@code yc.p():692-694}）。
 *
 * <p><b>取液</b>：只转换 1 个（canonical {@code ud.convertOneItem:808-825}）；世界/库存/效果写入仅服务端；
 * 创造不转换/不消耗手持；水/岩浆按 source+flowing 分类；岩浆命中熔毁（{@code wr:55-69} 世界 Random 概率）。
 *
 * <p><b>放液（{@code wr.onItemRightClick:19-139} / {@code tryPlaceContainedLiquid:163-240}）</b>：
 * 石内容拒绝、水桶农田施肥、同液体目标、命中/邻格目标选择、灭火/下界蒸汽/mantle 蒸汽、水↔岩浆转石、
 * 源液放置（{@code creative || ctrl && bJ>=100}）扣 100 经验点、非源液 16/48 tick 定时转流动。
 * Ctrl 由 {@link MiteCtrlPayload}/{@link MiteCtrlState} 从客户端同步（不使用 Shift 代替）。
 *
 * <p><b>标记未完成</b>：熔毁统计 {@code player.a(la.F[...],1)} 与 1500ms 拾取限制、{@code item_consumed_by_lava}
 * 精确效果；{@code checkForMyceliumConditions} 已按 canonical {@code aof:310-320}/{@code apj:77-95} 接入
 * （见 {@link MiteMycelium}；农田“施肥”位经 {@link MiteFarmland} 方块状态属性表达），但 {@code kp.makeMycelium}/
 * {@code kp.soilEnrichment} 奖励（端口无成就基建）与 {@code isOutdoors}（{@link MiteOutdoors} 为 {@code canSeeSky}
 * **近似待替换**，canonical 为 49 格递归判定）标未完成；家畜补水 {@code 0.25F*4}、石内容、弓/钓竿完整行为。
 */
public class MiteAncientMetalBucket extends Item {
	/**
	 * R196 选择射线（canonical {@code uf.getSelectedObject(partial_tick, hit_liquids)}，调用点 {@code wr:20/…}、{@code yi:28}）：
	 * 以 #40 端口 {@link MiteRaycast#getSelectedObject} 表达；命中为方块时转换为现代 {@code BlockHitResult}
	 * （{@code face_hit} → {@code Direction}、{@code position_hit} → 命中位置、{@code block_hit_*} → 命中方块），
	 * 否则返回 MISS（对应 canonical {@code rc == null || !rc.isBlock()} 的「不动作」）。
	 */
	private static BlockHitResult r196SelectedObject(Level level, Player player, boolean hitLiquids) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return BlockHitResult.miss(player.getEyePosition(), Direction.UP, player.blockPosition());
		}

		MiteRaycastCollision rc = MiteRaycast.getSelectedObject(serverLevel, player, hitLiquids, false, null);

		if (rc == null || rc.blockHit() == null) {
			return BlockHitResult.miss(player.getEyePosition(), Direction.UP, player.blockPosition());
		}

		return new BlockHitResult(rc.positionHit(), rc.faceHit() == null ? Direction.UP : rc.faceHit(), rc.blockHit(),
				false);
	}

	/** 内容物。 */
	public enum Content {
		EMPTY, WATER, LAVA, MILK, STONE
	}

	private final Content content;
	private final MiteBucketMetal metal;

	/** 默认古金属（既有调用点/消费方零改）。 */
	public MiteAncientMetalBucket(Properties properties, Content content) {
		this(properties, MiteBucketMetal.ANCIENT_METAL, content);
	}

	public MiteAncientMetalBucket(Properties properties, MiteBucketMetal metal, Content content) {
		super(properties);
		this.metal = metal;
		this.content = content;
	}

	public Content content() {
		return this.content;
	}

	public MiteBucketMetal metal() {
		return this.metal;
	}

	/**
	 * 端口物品 → R196 桶材质（{@code ItemVessel.getVesselMaterial()} 的端口入口）。
	 * {@code yc:66-68/76}：铁族 4 件 = **原版物品**（{@code Items.BUCKET/WATER_BUCKET/LAVA_BUCKET/MILK_BUCKET}），
	 * 按 R196 材质 {@code akc.f}(=iron) 映射；非桶返回 {@code null}。
	 */
	public static MiteBucketMetal metalOf(Item item) {
		if (item instanceof MiteAncientMetalBucket bucket) {
			return bucket.metal();
		}

		return item == Items.BUCKET || item == Items.WATER_BUCKET || item == Items.LAVA_BUCKET
				|| item == Items.MILK_BUCKET ? MiteBucketMetal.IRON : null;
	}

	/** 端口物品 → R196 桶内容物（{@code ItemVessel.getContents()} 的端口入口）；非桶返回 {@code null}。 */
	public static Content contentOf(Item item) {
		if (item instanceof MiteAncientMetalBucket bucket) {
			return bucket.content();
		}

		if (item == Items.BUCKET) {
			return Content.EMPTY;
		}

		if (item == Items.WATER_BUCKET) {
			return Content.WATER;
		}

		if (item == Items.LAVA_BUCKET) {
			return Content.LAVA;
		}

		return item == Items.MILK_BUCKET ? Content.MILK : null;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return this.content == Content.MILK ? ItemUseAnimation.DRINK : ItemUseAnimation.NONE;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return this.content == Content.MILK ? 32 : 0;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (this.content == Content.MILK) {
			// yi:27-40: douse the neighboring fire before attempting to drink.
			BlockHitResult hit = r196SelectedObject(level, player, true);
			if (hit.getType() == HitResult.Type.BLOCK) {
				BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
				if (level.getBlockState(pos).is(Blocks.FIRE)) {
					if (!level.isClientSide()) {
						douseFire(level, pos, player);
						if (!player.isCreative()) convertOne(player, hand, player.getItemInHand(hand), this.metal, Content.EMPTY);
					}
					return InteractionResult.SUCCESS;
				}
			}
			return super.use(level, player, hand);
		}
		return useLiquidBucket(level, player, hand, this.metal, this.content);
	}

	public static InteractionResult useLiquidBucket(Level level, Player player, InteractionHand hand,
			MiteBucketMetal metal, Content content) {
		if (content != Content.EMPTY && content != Content.WATER && content != Content.LAVA) return InteractionResult.PASS;
		ItemStack stack = player.getItemInHand(hand);
		boolean server = !level.isClientSide();

		// ===== canonical wr:19-74：空桶取液 =====
		if (content == Content.EMPTY) {
			BlockHitResult hit = r196SelectedObject(level, player, true);
			if (hit.getType() != HitResult.Type.BLOCK) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			Content got = liquidContentAt(level, pos);
			// canonical wr:30-43：命中方块材质为液体则用命中格，否则用邻格。
			if (got == null && hit.getDirection() != null) {
				BlockPos near = pos.relative(hit.getDirection());
				got = liquidContentAt(level, near);
				if (got != null) {
					pos = near;
				}
			}
			if (got == null) {
				return InteractionResult.PASS;
			}
			// canonical wr:46-50：创造删液但保持手持（先 canMineAndEditBlock 权限）；非创造服务端只转换 1 个。
			if (server) {
				if (player.isCreative()) {
					// canonical wr:46-47 + uf:2664-2666：world.a(player,x,y,z) && canPlayerEdit(x,y,z,held)。
					if (!canMineAndEditBlock(level, player, pos, hit.getDirection(), stack)) {
						return InteractionResult.PASS; // 权限拒绝：不变更方块、不报成功
					}
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
				} else {
					if (MiteCtrlState.isCtrlDown(player)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
					// canonical wr:55-69：岩浆取液先消费世界 Random nextFloat()，概率 0.01F*(akc.mithril.durability/material.durability)
					// （端口 mithril=64/ancient_metal=16 → 0.04F）；命中则熔毁（ancient_metal 受岩浆伤害 → 产物 null → 销毁 1 个）。
					if (got == Content.LAVA && level.getRandom().nextFloat() < metal.meltChance()) {
						destroyOne(level, player, hand, stack, pos);
						return InteractionResult.SUCCESS;
					}
					convertOne(player, hand, stack, metal, got);
				}
			}
			level.playSound(player, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
			return InteractionResult.SUCCESS;
		}

		// ===== canonical wr:75-139：放置（水/岩浆） =====
		// canonical getSelectedObject(partial_tick, true)（hit_liquids=true）。
		BlockHitResult hit = r196SelectedObject(level, player, true);
		if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() == null) {
			return InteractionResult.PASS;
		}
		BlockPos hitPos = hit.getBlockPos();
		Direction face = hit.getDirection();

		// canonical wr:81-99：水桶 → 农田施肥（3x3 湿润 / 下界蒸发）。
		if (content == Content.WATER) {
			BlockPos farmPos = hitPos;
			Direction farmFace = face;
			if (level.getBlockState(hitPos.below()).is(Blocks.FARMLAND)) {
				farmPos = hitPos.below();
				farmFace = Direction.UP;
			}
			if (level.getBlockState(farmPos).is(Blocks.FARMLAND) && farmFace == Direction.UP) {
				if (fertilizeFarmland(level, farmPos, player)) {
					if (server && !player.isCreative()) {
						convertOne(player, hand, stack, metal, Content.EMPTY);
					}
					return InteractionResult.SUCCESS;
				}
				return InteractionResult.PASS;
			}
		}

		// canonical wr:101-102：命中/邻格是否已是同种液体。
		boolean sameTarget = blockContentAt(level, hitPos) == content
				|| blockContentAt(level, hitPos.relative(face)) == content;

		if (player.isCreative() || !sameTarget) {
			// canonical wr:103-112：命中非液体且不可被本桶方块替换 → 邻格，否则命中格。
			BlockState hitState = level.getBlockState(hitPos);
			BlockPos placePos = (!hitState.liquid() && !hitState.canBeReplaced() && !hitState.is(Blocks.LILY_PAD))
					? hitPos.relative(face) : hitPos;
			// canonical wr:114-116：canPlayerEdit（uf:1990-1992 = bG.e || itemStack.z()）。
			// canonical wr:117-129：shouldContainedLiquidBePlacedAsSourceBlock + tryPlaceContainedLiquid。
			if (!canPlayerEdit(level, player, placePos, face, stack)) {
				return InteractionResult.PASS; // 权限拒绝：不改方块、不消耗
			}
			boolean raisedWaterPour = content == Content.WATER && face == Direction.UP
					&& placePos.equals(hitPos.above());
			if (tryPlaceContainedLiquid(level, player, placePos, shouldPlaceAsSource(player), content, raisedWaterPour)) {
				if (server && !player.isCreative()) {
					convertOne(player, hand, stack, metal, Content.EMPTY);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		} else {
			// canonical wr:131-136：目标已是同液体 → 服务端返空桶。
			if (server) {
				convertOne(player, hand, stack, metal, Content.EMPTY);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** canonical {@code wr:141-148}：{@code creative ? true : ctrl_is_down && player.bJ >= 100}。 */
	private static boolean shouldPlaceAsSource(Player player) {
		if (player == null) {
			return false;
		}
		return player.isCreative() || (MiteCtrlState.isCtrlDown(player) && player.totalExperience >= 100);
	}

	/**
	 * canonical {@code uf.canPlayerEdit:1990-1992}：{@code bG.e(mayBuild) ? true : itemStack.z()}。
	 * 现代等价：{@code Player.mayUseItemAt(pos, face, stack)}（mayBuild + 冒险模式物品放置限制）；
	 * 物品编辑权限 {@code yc.z()} 默认 true，故普通物品在生存/创造下恒为 true。
	 */
	private static boolean canPlayerEdit(Level level, Player player, BlockPos pos, Direction face, ItemStack stack) {
		return player.mayBuild() || !stack.isEmpty();
	}

	/**
	 * canonical {@code uf.canMineAndEditBlock:2664-2666}：{@code world.a(player,x,y,z) && canPlayerEdit(x,y,z,held)}。
	 * 现代等价：{@code Level.mayInteract(player,pos)}（世界/区块交互权限，含出生点保护等）+ {@link #canPlayerEdit}。
	 */
	private static boolean canMineAndEditBlock(Level level, Player player, BlockPos pos, Direction face, ItemStack stack) {
		return level.mayInteract(player, pos) && canPlayerEdit(level, player, pos, face, stack);
	}

	/**
	 * canonical {@code wr.tryPlaceContainedLiquid:163-240}：放置水/岩浆。
	 *
	 * <p>顺序：目标为普通固体→false；水灭火/下界蒸发→prevented；同液体目标→true（不放置）；
	 * 摧毁可替换非液体；水↔岩浆转石；mantle 蒸汽；非创造时源液扣 100 经验 / 非源液 16-48 tick 定时转流动；放置。
	 *
	 * <p>包内可见：发射器 {@code gs}（canonical 传 {@code player=null}、{@code allow_source=false}）。
	 */
	boolean tryPlaceContainedLiquid(Level level, Player player, BlockPos pos, boolean placeSource) {
		return tryPlaceContainedLiquid(level, player, pos, placeSource, this.content);
	}

	/** Host iron bucket placement, including dispensers without a player. */
	public static boolean placeIronBucketLiquid(Level level, Player player, BlockPos pos, Content content) {
		return tryPlaceContainedLiquid(level, player, pos, shouldPlaceAsSource(player), content);
	}

	private static boolean tryPlaceContainedLiquid(Level level, Player player, BlockPos pos, boolean placeSource, Content material) {
		return tryPlaceContainedLiquid(level, player, pos, placeSource, material, false);
	}

	private static boolean tryPlaceContainedLiquid(Level level, Player player, BlockPos pos, boolean placeSource,
			Content material, boolean raisedWaterPour) {
		BlockState targetState = level.getBlockState(pos);
		// canonical wr:170-172：目标材质为普通固体（akc.a()==true）→ false（空气/液体/可替换不算）。
		if (!targetState.liquid() && !targetState.canBeReplaced() && !targetState.is(Blocks.LILY_PAD)) {
			return false;
		}

		boolean placementPrevented = false;
		// canonical wr:178-186：水浇灭火 / 下界水蒸发。
		if (material == Content.WATER && targetState.is(Blocks.FIRE)) {
			if (!level.isClientSide()) {
				douseFire(level, pos, player);
			}
			placementPrevented = true;
		} else if (material == Content.WATER && level.dimension() == Level.NETHER) {
			if (!level.isClientSide()) {
				steamFX(level, pos);
			}
			placementPrevented = true;
		}

		if (!placementPrevented) {
			// canonical wr:195-198：目标已是同液体 → 直接 true（不放置、不消耗）。
			if (player != null && !player.isCreative() && blockContentAt(level, pos) == material) {
				return true;
			}

			if (!level.isClientSide()) {
				// canonical wr:202-204：可替换的非液体方块 → 摧毁。
				if ((targetState.canBeReplaced() || targetState.is(Blocks.LILY_PAD)) && !targetState.liquid()) {
					level.destroyBlock(pos, true);
				}

				Content at = blockContentAt(level, pos);
				if (material == Content.WATER && at == Content.LAVA) {
					// canonical wr:206-207：水入岩浆 → 黑曜石/圆石。
					tryConvertLavaToCobblestoneOrObsidian(level, pos);
				} else if (material == Content.WATER && isMantleOrCore(level.getBlockState(pos.below()))) {
					// canonical wr:209-212：水在 mantle/core 上方 → 蒸汽，不放置。
					// canonical 比较同一 aqz.mantleOrCore（metadata 0=mantle/1=core）；端口拆为 MANTLE/CORE 两方块，故两者皆判。
					steamFX(level, pos);
					return true;
				} else if (material == Content.LAVA && at == Content.WATER) {
					// canonical wr:214-215 → abw.tryConvertWaterToCobblestone:5986-5994：
					// **先** blockFX(lava_mixing_with_water)，**后**置圆石。
					lavaMixingWithWaterFX(level, pos);
					level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
				} else {
					// canonical wr:217-231：源液扣 100 经验 / 非源液 16(水)/48(岩浆) tick 定时转流动。
					if (player == null || !player.isCreative()) {
						if (material == Content.WATER) {
							if (!placeSource) {
								if (raisedWaterPour && targetState.isAir() && level instanceof ServerLevel serverLevel) {
									MiteScheduledBlockChange.scheduleBucketWater(serverLevel, pos, 16,
											R196TWaterPit.dryCenters(level, pos));
								} else {
									scheduleFlowing(level, pos, Content.WATER, 16);
								}
							} else if (player != null) {
								player.giveExperiencePoints(-100);
							}
						} else if (material == Content.LAVA) {
							if (!placeSource) {
								scheduleFlowing(level, pos, Content.LAVA, 48);
							} else if (player != null) {
								player.giveExperiencePoints(-100);
							}
						}
					}
					// canonical wr:233：放置 getBlockForContents()（流动方块 F/H）；现代等价：先放源液，
					// 非源态由 scheduleFlowing 定时转为流动后自然流失。
					placeLiquid(level, pos, material);
				}
			}
		}
		return true;
	}

	/**
	 * canonical {@code wr:220/226}：{@code scheduleBlockChange(x, y, z, from_block_id, to_block_id, to_metadata=1, 16/48)}。
	 *
	 * <p><b>R196 metadata → 现代 {@code LiquidBlock.LEVEL} 显式映射</b>：
	 * R196 {@code apc} metadata = 流体等级（0=源/最满，1..7=流动，8=下落）。注意 {@code apc.d(metadata)}=(m+1)/9
	 * 是**顶面下降量**（{@code abw:2941} 用 {@code y+1-apc.d(metadata)} 得顶面），相对液面为 {@code (8-m)/9}（非下落 m=0..7）；
	 * {@code apc.isFullWaterBlock:406-407} 要求 {@code metadata==0}。现代 {@code LiquidBlock.LEVEL} 同语义：
	 * {@code FlowingFluid.getLegacyLevel} = {@code isSource ? 0 : 8 - min(amount,8) (+8 if falling)}，相对液面 {@code amount/9}。
	 * 二者对同一等级给出同一相对液面（metadata v ↔ LEVEL v，v∈[0,7]；8=下落）。故 canonical {@code to_metadata=1}
	 * → {@code LiquidBlock.LEVEL=1} → {@code FluidState = fluid.getFlowing(8-1, false)}（{@code createLegacyBlock} 再映射回 LEVEL 1）。
	 * 已由非游戏探针 {@code LevelMapProbe} 实测确认（该探针仅证 API 级映射，不代表生产/游戏行为）。
	 *
	 * <p><b>from 匹配（canonical js:1539-1547 的 id+别名，单向）</b>：水 {@code from=aqz.G}(still 水,id9)，别名亦匹配 {@code aqz.F}(flowing,id8)；
	 * 岩浆 {@code from=aqz.H}(flowing,id10)，别名亦匹配 {@code aqz.I}(still,id11)。现代 {@code Blocks.WATER}/{@code Blocks.LAVA}
	 * 已把 still/flowing 合并为同一方块，故按方块类型匹配即等价：水调度匹配水（源或流）、岩浆调度匹配岩浆（源或流）。
	 * 因此对本桶放置的**源态**方块，水与岩浆调度**均会命中**并转为 LEVEL 1 流动态（岩浆 {@code H→H} 经别名 {@code I} 生效，非 no-op）。
	 */
	private static void scheduleFlowing(Level level, BlockPos pos, Content material, int delay) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		// wr:220/226 schedules metadata 1. Water still uses the host's merged identity.
		Block from = material == Content.WATER ? Blocks.WATER : MiteBlocks.NETHER_LAVA_FLOW;
		MiteScheduledBlockChange.schedule(serverLevel, pos, from, from.defaultBlockState(), 1, delay);
	}

	/** wr:233 writes moving lava at metadata zero. Water retains the host's merged identity. */
	private static void placeLiquid(Level level, BlockPos pos, Content material) {
		Block block = material == Content.WATER ? Blocks.WATER : MiteBlocks.NETHER_LAVA_FLOW;
		level.setBlock(pos, block.defaultBlockState(), 3);
	}

	/** canonical {@code aqz.mantleOrCore}（metadata 0=mantle/1=core）；端口拆为 MANTLE/CORE 两方块，故两者皆判。 */
	private static boolean isMantleOrCore(BlockState state) {
		return state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE);
	}

	/**
	 * canonical {@code abw.tryConvertLavaToCobblestoneOrObsidian:5966-5980}：满源岩浆→黑曜石，否则→圆石。
	 *
	 * <p>canonical 还要求 {@code !isBlockScheduledToBecome(x,y,z, aqz.H.cF, -1)}（{@code abw:5973}，metadata 通配 -1）：
	 * 已计划成为 flowing lava 的方块不用黑曜石。现代经 {@link MiteScheduledBlockChange#isScheduledToBecome} 查询。
	 */
	public static void tryConvertLavaToCobblestoneOrObsidian(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
			return;
		}
		lavaMixingWithWaterFX(level, pos); // canonical bcw:1681-1686：8× largesmoke(y+1.2) + random.fizz（替代现代 LAVA_FIZZ 事件号）
		boolean fullSource = state.getFluidState().isSource() && state.getFluidState().isFull();
		// canonical abw:5973：已计划成为 flowing lava(aqz.H) → 不用黑曜石（用圆石）。
		boolean scheduledToFlow = MiteScheduledBlockChange.isScheduledToBecome(level, pos, MiteBlocks.NETHER_LAVA_FLOW, -1);
		level.setBlock(pos, (fullSource && !scheduledToFlow ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
	}

	/**
	 * canonical {@code aof.fertilize} 水桶分支（{@code wr:81-99}）：下界→{@code water_evaporation_in_hell} 蒸汽；
	 * 否则湿润以 {@code (x,y,z)} 为中心的 3x3 农田（湿值 7）。返回是否发生变更。
	 */
	private static boolean fertilizeFarmland(Level level, BlockPos center, Player player) {
		if (level.dimension() == Level.NETHER) {
			if (!level.isClientSide()) {
				waterEvaporationInHellFX(level, center.above());
			}
			return true;
		}
		boolean used = false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos p = center.offset(dx, 0, dz);
				BlockState s = level.getBlockState(p);
				if (s.is(Blocks.FARMLAND) && s.getValue(FarmlandBlock.MOISTURE) < 7) {
					if (!level.isClientSide()) {
						level.setBlock(p, s.setValue(FarmlandBlock.MOISTURE, 7), 2);
						// canonical aof:272：置湿后检查菌丝条件（顺序：先置湿，再检查）。
						MiteMycelium.checkForMyceliumConditions(level, p, player);
					}
					used = true;
				}
			}
		}
		return used;
	}

	/** canonical {@code wr:379-382}：按**本桶材质**取值（adamantium=0.0、gold=0.2、其余 0.01F*(64/durability)）。 */
	float meltChance() {
		return this.metal.meltChance();
	}

	/**
	 * canonical {@code bcw.handleBlockFX:1693-1700}（{@code EnumBlockFX.steam}）：8×{@code EnumParticle.explode}
	 * + {@code random.fizz}（音量 0.5、音高 {@code 2.6+(f-f)*0.8}）——逐行实现见 {@link MiteBlockFX#steam}。
	 */
	public static void steamFX(Level level, BlockPos pos) {
		MiteBlockFX.steam(level, pos);
	}

	/** canonical {@code bcw:1701-1710}（{@code smoke_and_steam}）：6×largesmoke + 6×explode + fizz（0.5/2.6±0.8）。 */
	public static void smokeAndSteamFX(Level level, BlockPos pos) {
		MiteBlockFX.smokeAndSteam(level, pos);
	}

	/** canonical {@code bcw:1687-1692}（{@code water_evaporation_in_hell}）：8×largesmoke（三轴均匀）+ fizz。 */
	public static void waterEvaporationInHellFX(Level level, BlockPos pos) {
		MiteBlockFX.waterEvaporationInHell(level, pos);
	}

	/** canonical {@code bcw:1681-1686}（{@code lava_mixing_with_water}）：8×largesmoke（**y 固定 +1.2**）+ fizz。 */
	public static void lavaMixingWithWaterFX(Level level, BlockPos pos) {
		MiteBlockFX.lavaMixingWithWater(level, pos);
	}

	/**
	 * canonical {@code bcw:1747-1754}（{@code item_consumed_by_lava}）：10×{@code smoke}（方块内 ±0.25 **均匀**）
	 * + {@code random.fizz}（音量 0.4、音高 {@code 2.0+f*0.4}）——逐行实现见
	 * {@link MiteBlockFX#itemConsumedByLava}（A-188/A-189）。
	 */
	public static void itemConsumedByLavaFX(Level level, BlockPos pos) {
		MiteBlockFX.itemConsumedByLava(level, pos);
	}

	/** canonical {@code ud.convertOneItem:808-825}：只转换 1 个；count==1 优先与**主背包**已有堆叠合并，否则替换手持槽。 */
	private static void convertOne(Player player, InteractionHand hand, ItemStack stack, MiteBucketMetal metal, Content to) {
		convertOneHeldVessel(player, hand, stack, new ItemStack(MiteMetalBuckets.itemFor(metal, to)));
	}

	/** Server-side R196 inventory conversion shared by milking and bucket use. */
	public static void convertOneHeldVessel(Player player, InteractionHand hand, ItemStack stack, ItemStack product) {
		if (stack.getCount() > 1) {
			stack.shrink(1);
			placeInMainOrDrop(player, product);
			player.getInventory().setChanged();
			return;
		}
		// R196 ud:812-814：`item_stack.b == 1 && slot_index == this.c`（当前槽最后 1 个发生转换）→
		// jv.sendTryAutoSwitchOrRestockPacket（客户端记录「上次使用物品」以触发自动切换/补货）。
		if (hand == InteractionHand.MAIN_HAND && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			net.minecraft.resources.Identifier sentId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
			if (sentId != null) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
						new MiteAutoSwitchPayload(sentId, 0));
			}
		}
		if (mergeIntoMain(player, product)) {
			player.setItemInHand(hand, ItemStack.EMPTY);
		} else {
			player.setItemInHand(hand, product);
		}
		player.getInventory().setChanged();
	}

	/** 主背包（槽 0..35）是否存在可完全合并的同物品堆叠。 */
	private static boolean mergeIntoMain(Player player, ItemStack product) {
		net.minecraft.world.entity.player.Inventory inv = player.getInventory();
		for (int i = 0; i < 36 && i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, product)
					&& s.getCount() + product.getCount() <= s.getMaxStackSize()) {
				s.grow(product.getCount());
				return true;
			}
		}
		return false;
	}

	/** 主背包合并→空槽→掉落（不优先副手 40，Astra r41/r43）。 */
	private static void placeInMainOrDrop(Player player, ItemStack product) {
		net.minecraft.world.entity.player.Inventory inv = player.getInventory();
		for (int i = 0; i < 36 && i < inv.getContainerSize() && !product.isEmpty(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, product) && s.getCount() < s.getMaxStackSize()) {
				int move = Math.min(product.getCount(), s.getMaxStackSize() - s.getCount());
				s.grow(move);
				product.shrink(move);
			}
		}
		for (int i = 0; i < 36 && i < inv.getContainerSize() && !product.isEmpty(); i++) {
			if (inv.getItem(i).isEmpty()) {
				inv.setItem(i, product.copy());
				product.setCount(0);
			}
		}
		if (!product.isEmpty()) {
			player.drop(product, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

	/**
	 * 牛奶完成（canonical {@code yi:12-18} 顺序）：**仅服务端**先 `player.aK()` 清效果，再应用营养
	 * （{@code MiteFoodApplication}，与 FOOD hook 共用）；非创造单个返本材质空桶（merge/掉落经 convertOne 语义）。
	 * **不调用 super**（避免 {@code Consumable.onConsume} 的 ClearAllEffects 在 FOOD 之后、以及 USE_REMAINDER 直接返空桶）。
	 */
	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (this.content == Content.MILK) {
			if (!(entity instanceof Player player)) {
				return stack;
			}
			// 权威变更仅服务端；客户端（含 Player.handleEntityEvent(9) 的 completeUsingItem）返回原栈，避免覆盖服务端同步。
			if (level.isClientSide()) {
				return stack;
			}
			player.removeAllEffects(); // yi: 服务端先清效果
			com.mite.food.MiteFoodApplication.apply(player, stack); // 再营养 0/4 蛋白
			if (player.isCreative()) {
				return stack; // 创造保留
			}
			ItemStack empty = new ItemStack(MiteMetalBuckets.itemFor(this.metal, Content.EMPTY));
			if (stack.getCount() > 1) {
				// 非创造 count>1：消费 1，1 个空桶经主背包合并/空槽/掉落，返回剩余牛奶栈。
				stack.shrink(1);
				placeInMainOrDrop(player, empty);
				player.getInventory().setChanged();
				return stack;
			}
			// count==1：可合并 → 清槽(EMPTY)，否则替换为 1 个空桶。
			if (mergeIntoMain(player, empty)) {
				player.getInventory().setChanged();
				return ItemStack.EMPTY;
			}
			return empty;
		}
		return stack;
	}

	/** 仅纯液体方块（LiquidBlock）视为可取；waterlogged 固体不算（canonical wr:30-43 按液体材质，非含水固体）。 */
	static Content liquidContentAt(Level level, BlockPos pos) {
		BlockState bs = level.getBlockState(pos);
		if (!(bs.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) {
			return null;
		}
		return contentForFluid(level.getFluidState(pos));
	}

	/** 命中/邻格液体判定（同液体比较用；canonical 按方块材质，非含水固体不算）。 */
	private static Content blockContentAt(Level level, BlockPos pos) {
		BlockState bs = level.getBlockState(pos);
		if (!(bs.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) {
			return null;
		}
		return contentForFluid(level.getFluidState(pos));
	}

	/** canonical {@code wr:57-67} 熔毁：ancient_metal 受岩浆伤害 → 产物 null，**销毁 1 个不产空桶**；blockFX/统计/1500ms 近似。 */
	private static void destroyOne(Level level, Player player, InteractionHand hand, ItemStack stack, BlockPos pos) {
		if (stack.getCount() > 1) {
			stack.shrink(1);
		} else {
			player.setItemInHand(hand, ItemStack.EMPTY);
		}
		player.getInventory().setChanged();
		// canonical wr:57-67：blockFX(item_consumed_by_lava)（bcw:1747-1754：10×smoke + random.fizz 0.4）。
		itemConsumedByLavaFX(level, pos);
		// canonical wr:59 `player.a(la.F[this.cv], 1)`：la.F = 物品使用统计数组 ⇒ 现代 Stats.ITEM_USED。
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			serverPlayer.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(stack.getItem()));
		}

		// canonical wr:63-65：若这次熔毁把**手持**清空，则 1500ms 内不再自动拾取（防刚掉的空桶立刻被捡回）。
		if (player.getItemInHand(hand).isEmpty() && player instanceof com.mite.content.MitePickupGate gate) {
			gate.mite$setPickupBlockedUntil(System.currentTimeMillis() + 1500L);
		}
	}

	/**
	 * canonical {@code abw.douseFire:5954-5964}：
	 * <pre>
	 * if (getBlock(x,y,z) == fire) {
	 *     blockFX(EnumBlockFX.smoke_and_steam, x, y, z);   // 6×largesmoke + 6×explode + random.fizz 0.5/2.6±0.8
	 *     setBlockToAir(x, y, z);                          // R196 i()：flags=3 静默置空
	 *     if (dousing_entity != null) dousing_entity.causeQuenchEffect();  // entityFX(steam_with_hiss)
	 * }
	 * </pre>
	 * 供水碗（{@code ItemBowl:47-54}）与水瓶（{@code yp:105-112}）两条 canonical 灭火入口共用。
	 * <b>修正</b>：此前在方块位置额外补了一次 fizz（与 blockFX 内建 fizz 重复，且丢掉 {@code causeQuenchEffect}
	 * 的实体蒸汽），现按 canonical 改为「方块 FX 自带 fizz + 实体淬火 FX」。
	 */
	public static void douseFire(Level level, BlockPos pos, Entity dousingEntity) {
		if (level.isClientSide() || !level.getBlockState(pos).is(Blocks.FIRE)) {
			return;
		}
		MiteBlockFX.smokeAndSteam(level, pos);
		level.removeBlock(pos, false);
		if (dousingEntity != null && level instanceof ServerLevel serverLevel) {
			MiteEntityFX.steamWithHiss(serverLevel, dousingEntity);
		}
	}

	/** 水/岩浆按 source+flowing 分类（canonical wr:30-43 不限定源液）。 */
	private static Content contentForFluid(FluidState fs) {
		if (fs.is(Fluids.WATER) || fs.is(Fluids.FLOWING_WATER)) {
			return Content.WATER;
		}
		if (fs.is(Fluids.LAVA) || fs.is(Fluids.FLOWING_LAVA)) {
			return Content.LAVA;
		}
		return null;
	}
}
