package com.mite.content;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

/**
 * R196 {@code aqz.bj} carrier (id 90).  The destination is a block-state
 * property because modern blocks have no legacy metadata integer.  Entity
 * transfer is routed through the 26.3 Portal hook; destination selection and
 * search remain the R196 contracts in this package.
 */
public final class MitePortalBlock extends Block implements Portal {
	/** Rendering-only adaptation of aps:83-92; destination metadata stays independent. */
	public static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction.Axis> AXIS =
			net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
	public static final IntegerProperty DESTINATION = IntegerProperty.create("destination", 0, 10);
	/** acj constructor:12-14; one seed-owned Random per destination world. */
	private static final ConcurrentMap<ServerLevel, Random> PORTAL_RANDOMS = new ConcurrentHashMap<>();
	/** acj is constructed once by the destination world server. */
	private static final ConcurrentMap<ServerLevel, MitePortalSearch> PORTAL_SEARCHES = new ConcurrentHashMap<>();

	/** R196 acj.a(long):374-388; run once per loaded destination world tick. */
	public static void tickSearchCaches(ServerLevel level) {
		MitePortalSearch search = PORTAL_SEARCHES.get(level);
		if (search != null) {
			search.tick(level.getGameTime());
		}
	}

	/** World lifecycle adapter: acj is owned by one server world and must not leak after unload. */
	public static void unloadWorld(ServerLevel level) {
		PORTAL_SEARCHES.remove(level);
		PORTAL_RANDOMS.remove(level);
	}

	public MitePortalBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(DESTINATION, 0).setValue(AXIS, net.minecraft.core.Direction.Axis.X));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(DESTINATION, AXIS);
	}

	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
			net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
			net.minecraft.core.Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		// During construction a column may not have its matching portal column yet.
		// Keep the frame's axis until an actual horizontal portal neighbor can confirm it.
		if (level.getBlockState(pos.west()).is(this) || level.getBlockState(pos.east()).is(this)) {
			return state.setValue(AXIS, net.minecraft.core.Direction.Axis.X);
		}
		if (level.getBlockState(pos.north()).is(this) || level.getBlockState(pos.south()).is(this)) {
			return state.setValue(AXIS, net.minecraft.core.Direction.Axis.Z);
		}
		return state;
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbor, net.minecraft.core.Direction direction) {
		return neighbor.is(this) || super.skipRendering(state, neighbor, direction);
	}

	public static BlockState stateForFrame(int metadata, boolean alongX) {
		return MiteBlocks.PORTAL.defaultBlockState().setValue(DESTINATION, metadata)
				.setValue(AXIS, alongX ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z);
	}

	/**
	 * canonical {@code aps.b(world,x,y,z,Random):570-588}（{@code randomDisplayTick}）的**音效段**
	 * （粒子段由端口符文门/传送门粒子链承担）：
	 * <pre>
	 * if (par5Random.nextInt(100) == 0)                       // 1% / tick，世界随机
	 *    world.a(x + 0.5, y + 0.5, z + 0.5,
	 *            (!is_runegate || !is_portal_to_overworld) &amp;&amp; !isPortalToOverworldSpawn(world, metadata)
	 *               ? "portal.portal" : "imported.portal.runegate",
	 *            0.5F, par5Random.nextFloat() * 0.4F + 0.8F, false);
	 * </pre>
	 * 逐值对应：{@code is_runegate} = {@code metadata >= RUNEGATE_BIT}；{@code is_portal_to_overworld} =
	 * 目的维度为主世界（{@code aps.getDestinationDimensionIdForMetadata}）；{@code isPortalToOverworldSpawn} =
	 * {@link MiteRunegate#isPortalToWorldSpawn}；原版分支 = {@code portal.portal}（现代 {@code PORTAL_AMBIENT}）；
	 * 音高用**同一次**世界随机（{@code nextFloat}）。{@code false} = 无距离衰减 ⇒ 现代客户端本地播放。
	 */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int metadata = state.getValue(DESTINATION);
		boolean runegate = metadata >= MitePortalContract.RUNEGATE_BIT;
		boolean portalToOverworld = MitePortalContract.isValidMetadata(metadata)
				&& MitePortalContract.dimensionForMetadata(metadata) == MitePortalContract.OVERWORLD;
		boolean portalToNether = MitePortalContract.isValidMetadata(metadata)
				&& MitePortalContract.dimensionForMetadata(metadata) == MitePortalContract.NETHER;
		boolean portalToWorldSpawn = MiteRunegate.isPortalToWorldSpawn(level, metadata);

		// aps:577-587 —— 1% / tick 的音效（注意：canonical **不**在此返回，粒子段每 tick 都跑）。
		if (random.nextInt(100) == 0) {
			net.minecraft.sounds.SoundEvent sound = (!runegate || !portalToOverworld) && !portalToWorldSpawn
					? SoundEvents.PORTAL_AMBIENT
					: MiteSounds.PORTAL_RUNEGATE;

			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, 0.5F,
					random.nextFloat() * 0.4F + 0.8F, false);
		}

		// aps:589-617 —— 固定 4 次粒子；每次 8 次世界 RNG（3 pos float + nextInt(2) + 3 vel float + 1 axis float）。
		// 类型映射 bfl:2366-2371：portal_underworld→type0(UNDERWORLD_PORTAL)、portal_nether→type2(NETHER_PORTAL)、
		// runegate→type1(RUNEGATE)；aps:609 的选择顺序是 overworld → nether → underworld。
		net.minecraft.core.particles.ParticleOptions particle = portalToOverworld
				? MiteParticles.RUNEGATE
				: (portalToNether ? MiteParticles.NETHER_PORTAL : MiteParticles.UNDERWORLD_PORTAL);

		for (int i = 0; i < 4; i++) {
			double px = pos.getX() + random.nextFloat();
			double py = pos.getY() + random.nextFloat();
			double pz = pos.getZ() + random.nextFloat();
			int side = random.nextInt(2) * 2 - 1;
			double vx = (random.nextFloat() - 0.5) * 0.5;
			double vy = (random.nextFloat() - 0.5) * 0.5;
			double vz = (random.nextFloat() - 0.5) * 0.5;

			if (!level.getBlockState(pos.west()).is(this) && !level.getBlockState(pos.east()).is(this)) {
				px = pos.getX() + 0.5 + 0.25 * side;
				vx = random.nextFloat() * 2.0F * side;
			} else {
				pz = pos.getZ() + 0.5 + 0.25 * side;
				vz = random.nextFloat() * 2.0F * side;
			}

			level.addParticle(particle, px, py, pz, vx, vy, vz);
		}
	}

	/**
	 * canonical {@code aps.updateTick:27-28}（传送门方块被**调度刻**时先 {@code updateType}）：
	 * {@code BlockRunestone.scheduleUpdatesForNearbyPortalBlocks:28-78} 向邻位传送门
	 * {@code world.a(x,y,z,block,1)} 调度一次更新 ⇒ 此处重算 runegate 位（仅当 runegate-ness 变化才改写）。
	 * （R196 {@code aps.updateTick:29-41} 仍消费世界 RNG；{@code flag=true} 只阻断后续生成分支。）
	 */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos,
			net.minecraft.util.RandomSource random) {
		MitePortalGate.updateTick(level, pos, random);
		syncRenderAxis(level, pos);
	}

	/**
	 * canonical {@code aps:13} 构造器里的 {@code this.b(true)}（{@code Block.setTickRandomly}）
	 * ⇒ 传送门方块**参与随机刻**，{@code aps.updateTick:27-28} 每次随机刻先 {@code updateType}
	 * 重算门类型（过去端口只在邻居变化/调度刻时纠正，下界贴底基岩一类结构长期不刷新）。
	 */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos,
			net.minecraft.util.RandomSource random) {
		// aps.updateTick:27-41：updateType 后按门类型消耗世界 RNG（见 MitePortalGate.updateTick）。
		MitePortalGate.updateTick(level, pos, random);
		syncRenderAxis(level, pos);
	}

	/**
	 * canonical {@code aps.onNeighborBlockChange:153-191}（符文石邻接通知的**门侧**）：门柱框架校验。
	 * 逐行等价 ——
	 * <ol>
	 *   <li>轴向 {dx,dz}：X 侧 (±1) 有传送门 ⇒ {@code (1,0)}，否则 {@code (0,1)}（aps:154-159）；</li>
	 *   <li>向下走到柱底；柱底下方非黑曜石（canonical id 49）⇒ 消除本方块（aps:161-169）；</li>
	 *   <li>向上数柱高（上限 4）；须恰为 3 且柱顶上方为黑曜石，否则消除（aps:171-175/188-190）；</li>
	 *   <li>X 侧与 Z 侧**同时**有传送门 ⇒ 消除（aps:176-181）；</li>
	 *   <li>轴向两侧须恰为「一侧框架（黑曜石）、一侧邻门」⇒ {@code updateType}，否则消除（aps:183-186）。</li>
	 * </ol>
	 * 消除 = canonical {@code world.i(x,y,z)} = {@code abw.i:1182-1184} → {@code abw.f(...,0,0,3)}（置空气 + flags 3，**无掉落**）。
	 * canonical 该方法签名取 {@code abw}（服务端世界）⇒ 仅服务端执行。
	 */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
			net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}

		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		int dx = 0;
		int dz = 1;

		if (isPortal(level, x - 1, y, z) || isPortal(level, x + 1, y, z)) {
			dx = 1;
			dz = 0;
		}

		int bottom = y;

		while (isPortal(level, x, bottom - 1, z)) {
			bottom--;
		}

		if (!isObsidian(level, x, bottom - 1, z)) {
			removePortalCell(level, pos);
			return;
		}

		int height = 1;

		while (height < 4 && isPortal(level, x, bottom + height, z)) {
			height++;
		}

		if (height != 3 || !isObsidian(level, x, bottom + height, z)) {
			removePortalCell(level, pos);
			return;
		}

		boolean portalOnX = isPortal(level, x - 1, y, z) || isPortal(level, x + 1, y, z);
		boolean portalOnZ = isPortal(level, x, y, z - 1) || isPortal(level, x, y, z + 1);

		if (portalOnX && portalOnZ) {
			removePortalCell(level, pos);
			return;
		}

		boolean framed = isObsidian(level, x + dx, y, z + dz) && isPortal(level, x - dx, y, z - dz)
				|| isObsidian(level, x - dx, y, z - dz) && isPortal(level, x + dx, y, z + dz);

		if (framed) {
			MitePortalGate.updateType(level, pos);
		} else {
			removePortalCell(level, pos);
		}
	}

	/** canonical {@code abw.i:1182-1184} = {@code abw.f(x,y,z,0,0,3)}：置空气、flags 3、无掉落。 */
	private static void removePortalCell(Level level, BlockPos pos) {
		level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
	}

	private static void syncRenderAxis(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(MiteBlocks.PORTAL)) return;
		var axis = level.getBlockState(pos.west()).is(MiteBlocks.PORTAL)
				|| level.getBlockState(pos.east()).is(MiteBlocks.PORTAL)
				? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z;
		if (state.getValue(AXIS) != axis) level.setBlock(pos, state.setValue(AXIS, axis), 2);
	}

	private static boolean isPortal(Level level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z)).is(MiteBlocks.PORTAL);
	}

	private static boolean isObsidian(Level level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z))
				.is(net.minecraft.world.level.block.Blocks.OBSIDIAN);
	}

	/** aps:83-92: orientation follows neighboring portal cells, not destination metadata. */
	@Override
	protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
			net.minecraft.world.level.BlockGetter world, BlockPos pos,
			net.minecraft.world.phys.shapes.CollisionContext context) {
		return !world.getBlockState(pos.west()).is(this) && !world.getBlockState(pos.east()).is(this)
				? Block.box(6, 0, 0, 10, 16, 16) : Block.box(0, 0, 6, 16, 16, 10);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
			net.minecraft.world.entity.InsideBlockEffectApplier effectApplier, boolean isPrecise) {
		// aps.a:551-568.
		int metadata = state.getValue(DESTINATION);
		boolean runegate = metadata >= MitePortalContract.RUNEGATE_BIT;
		boolean portalToWorldSpawn = MiteRunegate.isPortalToWorldSpawn(level, metadata);

		if (entity instanceof net.minecraft.server.level.ServerPlayer player
				&& player instanceof MiteRunegateHolder holder && holder.mite$isRunegateTeleporting()) {
			return; // aps:554: 已在符文门传送中，整段跳过
		}

		if (!runegate && !portalToWorldSpawn) {
			// aps.a:558-561: the only gates are "no vehicle" and "no ridden-by entity"
			// (`nn.o == null && nn.n == null`). nn.setInPortal:2117-2129 itself has no
			// alive/type gate, so no modern `canUsePortal` gate may be added here:
			// Entity.canUsePortal(false) = !isPassenger() && isAlive() (host Entity:3325-3327),
			// and the passenger half is already covered above. The host still applies
			// canUsePortal(false) at teleport time (host Entity:2710 handlePortal), which
			// is the modern equivalent of the 1.6.4 transfer check, so dropping it here
			// cannot teleport a dead entity.
			if (entity.getVehicle() == null && entity.getPassengers().isEmpty()) {
				if (entity.getPortalCooldown() > 0) {
					// nn.setInPortal:2118-2119 `if (ao > 0) { ao = ac(); }`：冷却期内**只**把冷却刷回 900，
					// 且**不**置 insidePortal ⇒ 下一 tick 走 nn:473-481 的 else 分支（aq -= 4，夹到 0），
					// 即「二次入门」必须从 0 重新攒传送时间。
					// host `Entity.setAsInsidePortal:2694-2696` 也识别冷却分支，但它写的是
					// `getDimensionChangingDelay()`（`Entity:2734-2737` 默认 300），而 R196 的 ac() 是 900
					// （`nn:2132-2134`）⇒ 必须显式覆盖为 900，不能再依赖宿主默认值。
					entity.setPortalCooldown(MitePortalContract.portalCooldown(entity));
					return;
				}
				MitePortalEntityContract.recordEntry(entity, this);
				entity.setAsInsidePortal(this, pos);
			}
			return;
		}

		// aps.a:562-566: 符文门 / 主世界出生点门——仅服务端玩家、且未骑乘。
		if (!(entity instanceof net.minecraft.server.level.ServerPlayer player)) {
			return;
		}
		if (player.getVehicle() != null || player.getFirstPassenger() != null) {
			return;
		}
		MiteRunegate.initiate(player, pos.getX(), pos.getY(), pos.getZ(), portalToWorldSpawn);
	}

	/**
	 * Equivalence adapter: nn.z():602-604 returns 0, and nn.y():463-469
	 * transfers on the first server portal tick.  PortalProcessor compares
	 * post-increment portalTime against this threshold (26.3:21-28).
	 */
	@Override
	public int getPortalTransitionTime(ServerLevel level, Entity entity) {
		// uf.z():479-482 overrides nn.z():602-604 only for players.
		return entity instanceof net.minecraft.world.entity.player.Player player
				&& !player.getAbilities().instabuild ? 80 : 0;
	}

	/** 2026-11-10 user directive: modern 26.3 nausea-swirl overlay + portal trigger sound while inside. */
	@Override
	public Portal.Transition getLocalTransition() {
		return Portal.Transition.CONFUSION;
	}

	@Override
	public TeleportTransition getPortalDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
		if (entity.getVehicle() != null || !entity.getPassengers().isEmpty()) return null;
		int metadata = currentLevel.getBlockState(portalEntryPos).getValue(DESTINATION);
		if (!MitePortalContract.isValidMetadata(metadata) || metadata >= MitePortalContract.RUNEGATE_BIT) return null;
		// R196 nn.java:458-470 / uf.java:484-487：转移前先写 ao = ac()（玩家 10、其它实体 900）。
		entity.setPortalCooldown(MitePortalContract.portalCooldown(entity));
		int targetDimension = MitePortalContract.dimensionForMetadata(metadata);
		// acj.placeInPortal:19: the destination portal leads BACK to the source.
		int returnMetadata = MitePortalContract.destinationBitForDimension(dimensionId(currentLevel));
		ServerLevel targetLevel = currentLevel.getServer().getLevel(
				MitePortalContract.levelKeyForDimension(targetDimension));
		if (targetLevel == null) return null;
		double[] scaled = MitePortalContract.scaleCoordinates(dimensionId(currentLevel), targetDimension,
				entity.getX(), entity.getZ());
		SearchWorld world = new SearchWorld(targetLevel);
		MitePortalSearch search = PORTAL_SEARCHES.computeIfAbsent(targetLevel,
			ignored -> new MitePortalSearch());
		double targetY = entity.getY(); // acj:17-22: first existing search keeps incoming height.
		MitePortalSearch.Position portal = search.find(world, scaled[0], targetY, scaled[1], returnMetadata);
		if (portal == null) {
			targetY = MitePortalBuilder.searchEntityY(dimensionId(currentLevel), targetDimension, world.height());
			// acj.placeInPortal:17-23: makePortal precedes the second search.
			// The Random is initialized from the target world's seed exactly as
			// acj.<init>:12-14 and advances across portal creations in that world.
			Random random = PORTAL_RANDOMS.computeIfAbsent(targetLevel,
				ignored -> new Random(targetLevel.getSeed()));
			MitePortalBuilder.makePortal(world, random, scaled[0], targetY, scaled[1], returnMetadata);
			portal = search.find(world, scaled[0], targetY, scaled[1], returnMetadata);
		}
		if (portal == null) return null;
		var movement = entity.getDeltaMovement();
		MitePortalSearch.Exit exit = MitePortalSearch.exit(world, portal,
				MitePortalEntityContract.savedDirection(entity),
				movement.x, movement.y, movement.z, entity.getYRot(), entity.getYRot(), entity.getXRot());
		return new TeleportTransition(targetLevel, new Vec3(exit.x(), exit.y(), exit.z()),
				new Vec3(exit.velocityX(), exit.velocityY(), exit.velocityZ()), exit.yaw(), exit.pitch(),
				// 2026-11-10 user directive: modern 26.3 portal travel feedback (PLAY_PORTAL_SOUND).
				TeleportTransition.PLAY_PORTAL_SOUND.then(entityAfterTeleport -> entityAfterTeleport.setPortalCooldown(
						MitePortalContract.portalCooldown(entityAfterTeleport))));
	}

	private static int dimensionId(ServerLevel level) {
		if (level.dimension() == Level.NETHER) return MitePortalContract.NETHER;
		if (level.dimension() == MitePortalContract.UNDERWORLD_KEY) return MitePortalContract.UNDERWORLD;
		return MitePortalContract.OVERWORLD;
	}

	private static final class SearchWorld implements MitePortalSearch.World, MitePortalBuilder.World {
		private final ServerLevel level;
		SearchWorld(ServerLevel level) { this.level = level; }
		// R196 abw.S(): exclusive Nether 128, Overworld/Underworld 256.
		public int height() { return level.dimension() == Level.NETHER ? 128 : 256; }
		public long time() { return level.getGameTime(); }
		public boolean portal(int x, int y, int z) {
			return level.getBlockState(new BlockPos(x, y, z)).is(MiteBlocks.PORTAL);
		}
		public boolean runegate(int x, int y, int z) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			return state.is(MiteBlocks.PORTAL) && state.getValue(DESTINATION) >= MitePortalContract.RUNEGATE_BIT;
		}
		public int metadata(int x, int y, int z) {
			return level.getBlockState(new BlockPos(x, y, z)).getValue(DESTINATION);
		}
		public boolean air(int x, int y, int z) { return level.getBlockState(new BlockPos(x, y, z)).isAir(); }
		public boolean solidMaterial(int x, int y, int z) {
			// acj:242/289 asks for akc.a(), not a full upper collision face.
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (state.is(MiteBlocks.PORTAL)) return false;
			return MiteMaterialContract.classify(net.minecraft.core.registries.BuiltInRegistries.BLOCK
					.getKey(state.getBlock()).toString()).isSolid();
		}
		public boolean ceilingBedrock(int x, int y, int z) {
			// abw.isCeilingBedrock:6768-6769, not just the topmost layer.
			return level.getBlockState(new BlockPos(x, y, z)).is(net.minecraft.world.level.block.Blocks.BEDROCK)
				&& y > 31;
		}
		public int block(int x, int y, int z) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (state.isAir()) return 0;
			if (state.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) return 49;
			if (state.is(net.minecraft.world.level.block.Blocks.FIRE)) return 51;
			if (state.is(MiteBlocks.PORTAL)) return 90;
			return -1;
		}
		public void setDefault(int x, int y, int z, int id) {
			// abw.c:1265-1266 delegates to f with metadata 0 and flags 3.
			set(x, y, z, id, 0, 3);
		}
		public void set(int x, int y, int z, int id, int metadata, int flags) {
			BlockState state;
			if (id == 0) {
				state = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
			} else if (id == 49) {
				state = net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState();
			} else if (id == 90) {
				state = MiteBlocks.PORTAL.defaultBlockState().setValue(DESTINATION, metadata);
			} else {
				throw new IllegalArgumentException("R196 portal builder attempted unsupported block id " + id);
			}
			level.setBlock(new BlockPos(x, y, z), state, flags);
		}
		@Override public void setPortal(int x, int y, int z, int metadata, int flags, boolean alongX) {
			level.setBlock(new BlockPos(x, y, z), stateForFrame(metadata, alongX), flags);
		}
		public void notifyNeighbors(int x, int y, int z, int id) {
			level.updateNeighborsAt(new BlockPos(x, y, z), id == 49
				? net.minecraft.world.level.block.Blocks.OBSIDIAN : MiteBlocks.PORTAL, null);
		}
	}
}
