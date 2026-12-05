package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * canonical {@code aoi.updateTick:97-188} + {@code tryToCatchBlockOnFire:195-218}（R196 火蔓延）的逐行移植。
 *
 * <p><b>为什么需要它</b>：26.3 的 {@code FireBlock.tick} 是现代算法（雨中 {@code nextFloat()<0.2+age*0.03}
 * 概率熄灭、先排下一次 tick 再涨 age、3×3×5 用现代赔率表），与 R196 的**门/概率/RNG 次序**全不同。
 *
 * <p><b>RNG 次序（严格保序，红线 1）</b>：
 * <ol>
 *   <li>{@code nextInt(3)} —— 只在 {@code age < 15} 时（`aoi:117-120`，age += nextInt(3)/2）；</li>
 *   <li>{@code nextInt(10)} —— 排下一次 tick（`aoi:122`，30 + nextInt(10)）；</li>
 *   <li>{@code nextInt(4)} —— 仅 {@code age == 15} 且无燃料时的熄灭门（`aoi:128`）；</li>
 *   <li>六次 {@code tryToCatchBlockOnFire}：每次先 {@code nextInt(300|250)}，命中后再 {@code nextInt(age+10)}
 *       与（点燃时）{@code nextInt(5)}（`aoi:138-143` / `:197-205`）；</li>
 *   <li>3×3×5 扫描：每个"赔率>0"的候选一次 {@code nextInt(rate)}，命中后再 {@code nextInt(5)}
 *       （`aoi:161-174`；`rate = 100 + (dy>1 ? (dy-1)*100 : 0)`）。</li>
 * </ol>
 * 世界随机（`ServerLevel.getRandom()`）是唯一 RNG 源，调用**次数与顺序**与 R196 一致。
 *
 * <p><b>登记（映射口径，GM 2026-10-19 有条件批准）</b>
 * <ul>
 *   <li>{@code var6}（infiniburn）：R196 是"下方为 netherrack"（**任何维度**）或"末地且下方为 bedrock"。
 *       端口**不用**现代 {@code dimensionType().infiniburn()} 标签，而按 R196 原判据显式实现（更忠实）。</li>
 *   <li>{@code isPrecipitating(true)} = `abw:6523-6524` `i(1.0F) > 0.2` = **世界级**雨强 ⇒ 现代
 *       {@code Level.isRaining()}（同为世界级，非逐位）；{@code F(x,y,z)} = `abw:5300-5301`
 *       {@code isPrecipitatingAt} = 逐位 ⇒ {@code Level.isRainingAt(pos)}。</li>
 *   <li>{@code isBlockTopFlatAndSolid}（`abw:3249-3252` → `aqz.isTopFlatAndSolid`）⇒
 *       {@code state.isFaceSturdy(level, below, Direction.UP)}。**逐例待核**（仅影响"无燃料时是否移除火"）：
 *       slab（下半台阶顶面 sturdy=true）、stairs、fence（现代 UP 面 sturdy=false）、glass（sturdy=true）、
 *       leaves（现代 sturdy=false）。**已登记**：现代 predicate 与 R196 的"top-flat-solid"不是同一判据。</li>
 *   <li>{@code canBeCarried}/掉落、{@code douseFire}（`abw:5954`）不在本类范围。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteFireSpread {
	/** canonical {@code aoi:63-65}：{@code a(abw) = 30}。 */
	private static final int TICK_RATE = 30;

	/** canonical {@code acq:177-179}：{@code e() = this.G > 0.85F}（1.6.4 rainfall）。 */
	private static final float HIGH_HUMIDITY = 0.85F;

	private static volatile Map<String, int[]> FLAMMABILITY;

	private MiteFireSpread() {
	}

	/** {@code data/mite/reference/r196_flammability.tsv}（O-267 表 ⋈ port_to_r196_ids.tsv 机械生成）。 */
	private static Map<String, int[]> flammability() {
		Map<String, int[]> table = FLAMMABILITY;

		if (table != null) {
			return table;
		}

		synchronized (MiteFireSpread.class) {
			if (FLAMMABILITY != null) {
				return FLAMMABILITY;
			}

			Map<String, int[]> loaded = new HashMap<>();

			try (InputStream in = MiteFireSpread.class.getResourceAsStream("/data/mite/reference/r196_flammability.tsv")) {
				if (in == null) {
					FLAMMABILITY = loaded;
					return loaded;
				}

				try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
					String line;

					while ((line = reader.readLine()) != null) {
						if (line.isEmpty() || line.charAt(0) == '#') {
							continue;
						}

						String[] columns = line.split("\t");

						if (columns.length < 3) {
							continue;
						}

						try {
							loaded.put(columns[0], new int[] { Integer.parseInt(columns[1]), Integer.parseInt(columns[2]) });
						} catch (NumberFormatException ignored) {
							// 坏行忽略（表外 = 不可燃），不静默改写其它行
						}
					}
				}
			} catch (Exception ignored) {
				// 读表失败 ⇒ 空表 ⇒ 表外不可燃（G1 规则 5），与 R196 默认一致
			}

			FLAMMABILITY = loaded;
			return loaded;
		}
	}

	private static String id(BlockState state) {
		Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return key == null ? "" : key.toString();
	}

	/** canonical {@code aoi:238-264}：{@code a[blockId]}（火势权重/可蔓延值）。 */
	public static int flammability(BlockState state) {
		int[] row = flammability().get(id(state));
		return row == null ? 0 : row[0];
	}

	/** canonical {@code aoi:195-218}：{@code b[blockId]}（点燃赔率分子）。 */
	public static int burnOdds(BlockState state) {
		int[] row = flammability().get(id(state));
		return row == null ? 0 : row[1];
	}

	/** canonical {@code aoi:257-259} {@code d(acf)}：netherrack **或** 可燃。 */
	private static boolean isFlammableOrNetherrack(BlockState state) {
		return state.is(Blocks.NETHERRACK) || flammability(state) > 0;
	}

	/** canonical {@code aoi:220-236} {@code k()}：六邻任一 {@code d()}。 */
	private static boolean isNearFuel(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			if (isFlammableOrNetherrack(level.getBlockState(pos.relative(direction)))) {
				return true;
			}
		}

		return false;
	}

	/** canonical {@code aoi:238-250} {@code m()}：目标须为空气；六邻 {@code a[]} 最大值。 */
	private static int ignitionOdds(Level level, BlockPos pos) {
		if (!level.getBlockState(pos).isAir()) {
			return 0;
		}

		int max = 0;

		for (Direction direction : Direction.values()) {
			int value = flammability(level.getBlockState(pos.relative(direction)));
			if (value > max) {
				max = value;
			}
		}

		return max;
	}

	/** canonical {@code aoi:267-270} {@code isLegalAt}。 */
	public static boolean canSurvive(net.minecraft.world.level.LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());

		if (level instanceof Level world && world.dimension() == Level.END && below.is(Blocks.BEDROCK)) {
			return true;
		}

		return below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.NETHERRACK) || isNearFuel(level, pos);
	}

	/** canonical {@code abw:5300-5301} {@code F(x,y,z)} = 逐位降雨。 */
	private static boolean isRainingAt(Level level, BlockPos pos) {
		return level.isRainingAt(pos);
	}

	/** canonical {@code aoi:110-116}：雨中且五格内有雨。 */
	private static boolean isNearRain(Level level, BlockPos pos) {
		return isRainingAt(level, pos) || isRainingAt(level, pos.west()) || isRainingAt(level, pos.east())
				|| isRainingAt(level, pos.north()) || isRainingAt(level, pos.south());
	}

	/** canonical {@code aoi:132} {@code world.G(x,y,z)} → {@code acq.e()} = rainfall > 0.85F。 */
	private static boolean isHighHumidity(Level level, BlockPos pos) {
		int id = MiteAgricultureClimate.biomeId(level, pos);

		if (id < 0) {
			return false; // 无 R196 群系 id（下界/末地/地下世界）⇒ 不是高地湿度（Hell/Underworld rainfall = 0.0）
		}

		MiteBiomeCatalog.Entry entry = MiteBiomeCatalog.find(id);
		return entry != null && entry.rainfall > HIGH_HUMIDITY;
	}

	/**
	 * canonical {@code aoi.updateTick:97-188}。
	 */
	public static void tick(ServerLevel level, BlockPos pos, RandomSource random) {
		BlockState state = level.getBlockState(pos);

		if (!state.is(Blocks.FIRE)) {
			return;
		}

		// aoi:98-100 super.updateTick -> aqz:1102-1112 checkIfNotLegal：非法位直接摧毁。
		if (!canSurvive(level, pos)) {
			level.removeBlock(pos, false);
			return;
		}

		// aoi:103 `doFireTick` gamerule：**26.3 已移除该 gamerule**（`GameRules` 无 DOFIRE*；现代改为
		// `FIRE_SPREAD_RADIUS_AROUND_PLAYER` + `ServerLevel.canSpreadFireAround:1945-1948`，即"玩家附近才蔓延"）。
		// R196 的 doFireTick 默认 true 且**无**玩家距离限制 ⇒ 端口按 R196 语义视为恒真；
		// 现代"仅在玩家附近蔓延"的限制**不施加**（否则等于新增 R196 没有的规则）。已登记。
		BlockState below = level.getBlockState(pos.below());
		boolean infiniburn = below.is(Blocks.NETHERRACK)
				|| (level.dimension() == Level.END && below.is(Blocks.BEDROCK));
		int age = state.getValue(FireBlock.AGE);

		// aoi:110-116：非(雨且近雨) 才继续；否则 aoi:181-184 直接移除。
		if (!(infiniburn || !level.isRaining() || !isNearRain(level, pos))) {
			level.removeBlock(pos, false);
			return;
		}

		// aoi:117-120
		if (age < 15) {
			level.setBlock(pos, state.setValue(FireBlock.AGE, age + random.nextInt(3) / 2), 4);
		}

		// aoi:122
		level.scheduleTick(pos, Blocks.FIRE, TICK_RATE + random.nextInt(10));

		if (!infiniburn && !isNearFuel(level, pos)) {
			// aoi:123-127
			if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || age > 3) {
				level.removeBlock(pos, false);
				return;
			}
		} else if (!infiniburn && !isFlammableOrNetherrack(below) && age == 15 && random.nextInt(4) == 0) {
			// aoi:128-130
			level.removeBlock(pos, false);
			return;
		} else {
			// aoi:131-179
			boolean highHumidity = isHighHumidity(level, pos);
			int extra = highHumidity ? -50 : 0;

			tryToCatchBlockOnFire(level, pos.east(), 300 + extra, random, age);
			tryToCatchBlockOnFire(level, pos.west(), 300 + extra, random, age);
			tryToCatchBlockOnFire(level, pos.below(), 250 + extra, random, age);
			tryToCatchBlockOnFire(level, pos.above(), 250 + extra, random, age);
			tryToCatchBlockOnFire(level, pos.north(), 300 + extra, random, age);
			tryToCatchBlockOnFire(level, pos.south(), 300 + extra, random, age);

			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					for (int dy = -1; dy <= 4; dy++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}

						int rate = 100;

						if (dy > 1) {
							rate += (dy - 1) * 100;
						}

						BlockPos target = pos.offset(dx, dy, dz);
						int odds = ignitionOdds(level, target);

						if (odds <= 0) {
							continue;
						}

						int chance = (odds + 40 + level.getDifficulty().getId() * 7) / (age + 30);

						if (highHumidity) {
							chance /= 2;
						}

						if (chance > 0 && random.nextInt(rate) <= chance
								&& (!level.isRaining() || !isRainingAt(level, target))
								&& !isRainingAt(level, new BlockPos(target.getX() - 1, target.getY(), pos.getZ()))
								&& !isRainingAt(level, target.east())
								&& !isRainingAt(level, target.north())
								&& !isRainingAt(level, target.south())) {
							int newAge = age + random.nextInt(5) / 4;

							if (newAge > 15) {
								newAge = 15;
							}

							level.setBlock(target, Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE, newAge), 3);
						}
					}
				}
			}
		}
	}

	/** nn:559-595. Entity RNG, not world RNG; each nested gate preserves short-circuit draws. */
	public static void spreadFromEntity(net.minecraft.world.entity.Entity entity, int increasedChanceTicks) {
		if (!(entity.level() instanceof ServerLevel level)) return;
		float chance;
		if (entity instanceof MiteFireElemental) chance = 0.05F;
		else if (entity instanceof MiteEarthElemental earth && earth.isMagma()) chance = 0.04F;
		else if (entity instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube) chance = 0.04F;
		else if (!entity.isOnFire()) chance = 0.0F;
		else chance = entity instanceof net.minecraft.world.entity.Mob && increasedChanceTicks > 0 ? 0.01F : 0.00125F;
		if (chance <= 0.0F || entity.getRandom().nextFloat() >= chance) return;
		int x = net.minecraft.util.Mth.floor(entity.getX());
		int y = net.minecraft.util.Mth.floor(entity.getY());
		int z = net.minecraft.util.Mth.floor(entity.getZ());
		int height = (int) entity.getBbHeight() + 1;
		for (int dy = 0; dy < height; dy++) {
			BlockPos pos = new BlockPos(x, y + dy, z);
			if (level.getBlockState(pos).isAir()) {
				if (entity.getRandom().nextInt(10) == 0 && isNearFuel(level, pos)) {
					level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
				} else if (dy == 0) {
					BlockPos resting = restingBlock(entity);
					if (resting != null) melt(level, resting);
				}
			} else if (!tryToCatchBlockOnFire(level, pos, 100, entity.getRandom(), 1)) {
				melt(level, pos);
			}
		}
	}

	/** abw:6340-6342; aqz:2408 default false, aov:23, aqm:13, arf:77 only overrides. */
	public static boolean melt(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Blocks.ICE)) return level.setBlock(pos,
				Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), 3);
		if (state.is(Blocks.SNOW_BLOCK)) return level.setBlock(pos,
				Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 7), 3);
		if (!state.is(Blocks.SNOW)) return false;
		int layers = state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS);
		return layers == 1 ? level.removeBlock(pos, false) : level.setBlock(pos,
				state.setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, layers - 1), 3);
	}

	/** nn:2638-2685: allowance ignored, grounded/unmounted, equal top then nearest x/z center. */
	private static BlockPos restingBlock(net.minecraft.world.entity.Entity entity) {
		if (!entity.onGround() || entity.isPassenger()) return null;
		var box = entity.getBoundingBox();
		BlockPos selected = null;
		double highest = 0.0, closest = 0.0;
		var context = net.minecraft.world.phys.shapes.CollisionContext.of(entity);
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.ceil(box.maxX) - 1; x++) {
			for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.ceil(box.maxZ) - 1; z++) {
				for (int y = net.minecraft.util.Mth.floor(box.minY) - 1; y <= net.minecraft.util.Mth.ceil(box.maxY) - 1; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					var shape = entity.level().getBlockState(pos).getCollisionShape(entity.level(), pos, context);
					if (shape.isEmpty()) continue;
					double top = shape.bounds().maxY + y;
					if (top != box.minY) continue;
					double dx = x + 0.5 - entity.getX(), dz = z + 0.5 - entity.getZ();
					double distance = dx * dx + dz * dz;
					if (selected == null || top > highest || top == highest && distance < closest) {
						selected = pos; highest = top; closest = distance;
					}
				}
			}
		}
		return selected;
	}

	/** canonical {@code aoi:195-218} {@code tryToCatchBlockOnFire}。 */
	private static boolean tryToCatchBlockOnFire(ServerLevel level, BlockPos target, int bound, RandomSource random, int age) {
		int odds = burnOdds(level.getBlockState(target));

		if (random.nextInt(bound) >= odds) {
			return false;
		}

		BlockState targetState = level.getBlockState(target);
		boolean tnt = targetState.is(Blocks.TNT);

		if (random.nextInt(age + 10) < 5 && !isRainingAt(level, target)) {
			int newAge = age + random.nextInt(5) / 4;

			if (newAge > 15) {
				newAge = 15;
			}

			level.setBlock(target, Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE, newAge), 3);
		} else {
			level.removeBlock(target, false);
		}

		if (tnt) {
			// canonical aoi:210-212：`are.a(...)` = 点燃 TNT
			TntBlock.prime(level, target);
		}

		return true;
	}

	/**
	 * canonical {@code BlockOperation.perform:26-31} 的 {@code try_extinguish_by_items} 分支：到期时
	 * **只在该坐标仍是火**才执行，否则静默丢弃。
	 */
	public static void performTryExtinguishByItems(ServerLevel level, BlockPos pos) {
		if (!level.getBlockState(pos).is(Blocks.FIRE)) {
			return;
		}

		tryExtinguishByItems(level, pos);
	}

	/**
	 * canonical {@code ss:424-435}：可烹煮食物被火焰伤害时，对**物品所在方块坐标的 y**上的 3×3 dx/dz 邻域，
	 * 逐个"该坐标是火"的方块排一次 {@code try_extinguish_by_items}，tick = {@code (world.I()/10+1)*10}
	 * （= 下一个 10 tick 边界），{@code allow_duplicates=false} 对应 canonical 去重实参。
	 *
	 * <p>排程队列统一走 {@link MiteBlockOperationQueue}（canonical {@code js:1766-1780} 去重 + {@code js:242-256}
	 * {@code tick == now} 才执行），本类不自建队列。
	 */
	public static void scheduleTryExtinguishByItemsAround(ServerLevel level, BlockPos itemPos) {
		long tick = (level.getGameTime() / 10L + 1L) * 10L;   // canonical `(this.q.I() / 10L + 1L) * 10L`

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int x = itemPos.getX() + dx;
				int y = itemPos.getY();
				int z = itemPos.getZ() + dz;

				if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.FIRE)) {
					MiteBlockOperationQueue.add(level, MiteBlockOperationQueue.Type.try_extinguish_by_items,
							x, y, z, tick, false);
				}
			}
		}
	}

	/**
	 * canonical {@code aoi.tryExtinguishByItems:67-94}（由 {@code ss:424-435} 在"可烹煮食物被火烧"时按
	 * {@code (world.I()/10+1)*10} 的 10 tick 边界排程）。
	 *
	 * <p><b>RNG 红线</b>：概率门槛只在 {@code chance < 1.0F} 时消费**一次**世界 {@code nextFloat()}；
	 * {@code chance >= 1.0F}（n ≥ 7）**不抽随机**直接灭火 —— 与 canonical
	 * {@code !(chance>=1) && !(nextFloat()<chance) ? false : extinguish(...)} 的短路同序。
	 */
	public static boolean tryExtinguishByItems(ServerLevel level, BlockPos firePos) {
		AABB box = new AABB(firePos.getX() - 0.125F, firePos.getY(), firePos.getZ() - 0.125F,
				firePos.getX() + 1.125F, firePos.getY() + 1, firePos.getZ() + 1.125F);
		int cookable = 0;

		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
			ItemStack stack = item.getItem();

			if (!stack.isEmpty() && !MiteSmelting.cookedByFire(stack).isEmpty()) {
				cookable += stack.getCount();   // canonical :71-79 累加 `item_stack.b`（整叠数量）
			}
		}

		if (cookable < 2) {
			return false;   // canonical :82-84
		}

		if (cookable > 15) {
			return extinguishFireBlock(level, firePos);   // canonical :86-88（不抽随机）
		}

		float chance = 0.01F * (float) Math.pow(2.0, cookable);   // canonical :90

		if (chance < 1.0F && !(level.getRandom().nextFloat() < chance)) {
			return false;   // canonical :91-92
		}

		return extinguishFireBlock(level, firePos);   // canonical :93
	}

	/**
	 * canonical {@code abw.extinguishFire(null, x, y-1, z, TOP):3106-3117}：面 TOP 偏移后目标正是**火焰方块本身**。
	 * 音效走事件号：1.6.4 {@code playAuxSFX(1004)} = {@code random.fizz, 0.5F, 2.6F+(f-f)*0.8F}（客户端随机），
	 * 26.3 等价于 {@code LevelEvent.SOUND_EXTINGUISH_FIRE(1009)} + data 0
	 * （{@code LevelEventHandler:101-105} 同音源/同音量/同音高/同客户端随机）。
	 */
	private static boolean extinguishFireBlock(ServerLevel level, BlockPos firePos) {
		if (!level.getBlockState(firePos).is(Blocks.FIRE)) {
			return false;
		}

		level.levelEvent(net.minecraft.world.level.block.LevelEvent.SOUND_EXTINGUISH_FIRE, firePos, 0);
		level.removeBlock(firePos, false);   // canonical `abw.i(x,y,z)` = setBlockToAir
		return true;
	}
}
