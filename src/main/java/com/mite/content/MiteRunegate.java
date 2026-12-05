package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * R196 符文门（runegate）传送链的服务端实现——工单 #38。
 *
 * <p>canonical 全链：
 * <ul>
 *   <li>{@code aps.a:551-568}（方块碰撞）：非符文门/非「回主世界出生点」门走普通传送（{@code nn.setInPortal}）；
 *       符文门与「主世界 metadata 0」门则调用 {@code initiateRunegateTeleport}。</li>
 *   <li>{@code aps.initiateRunegateTeleport:542-549}：置 {@code is_runegate_teleporting}、算 {@code runegate_destination_coords}、
 *       发 {@code runegate_start}、置 {@code prevent_runegate_achievement}。</li>
 *   <li>{@code aps.getRunegateDestinationCoords:448-533}：四角符文 metadata 种子 → 域内 x/z（四次尝试，Ocean 丢弃）
 *       → 逐维度的落点扫描。</li>
 *   <li>{@code ka:1050-1065}（{@code runegate_execute}）：{@code travelInsideDimension} 传送 →
 *       清标记 → 授予 {@code kp.runegate}(121)（被 {@code prevent} 抑制则不授予）→ 发 {@code runegate_finished}。</li>
 * </ul>
 */
public final class MiteRunegate {
	private MiteRunegate() {
	}

	/** R196 dimension id（{@code aps.getDestinationBitForDimensionId:385-399}）。 */
	public static int dimensionId(Level level) {
		if (level.dimension() == Level.NETHER) return MitePortalContract.NETHER;
		if (level.dimension() == MitePortalContract.UNDERWORLD_KEY) return MitePortalContract.UNDERWORLD;
		return MitePortalContract.OVERWORLD;
	}

	/** canonical {@code aps.isPortalToOverworldSpawn:301-303}: {@code world.isOverworld() && metadata == 0}。 */
	public static boolean isPortalToWorldSpawn(Level level, int metadata) {
		return level.dimension() == Level.OVERWORLD && metadata == 0;
	}

	/** canonical {@code aps.initiateRunegateTeleport:542-549}。 */
	public static void initiate(ServerPlayer player, int x, int y, int z, boolean portalToWorldSpawn) {
		if (!(player instanceof MiteRunegateHolder holder) || holder.mite$isRunegateTeleporting()) {
			return;
		}

		ServerLevel level = player.level() instanceof ServerLevel serverLevel ? serverLevel : null;

		if (level == null) {
			return;
		}

		// canonical aps:543 第一句就是 `player.is_runegate_teleporting = true;`——**先置标志再算坐标**。
		// 语义：`aps.a:554` 的方块刻入口以该标志区分「已发起的传送」与「新的碰撞」，算坐标期间若同一 tick
		// 再进一次 initiate（多格传送门方块逐个触发 onEntityCollidedWithBlock），必须已被拦住。
		holder.mite$setRunegateTeleporting(true);

		int[] destination;

		if (portalToWorldSpawn) {
			// aps:544-545: 出生点 x/z + getTopSolidOrLiquidBlockMITE(x,z,false) + 1。
			BlockPos spawn = level.getRespawnData().pos();
			destination = new int[] { spawn.getX(), topSolidOrLiquid(level, spawn.getX(), spawn.getZ(), false) + 1,
					spawn.getZ() };
		} else {
			destination = destination(level, x, y, z);
		}

		// canonical aps:544-548 余下顺序：写 destination（:544-546）→ 发 runegate_start 信号（:547）
		// → **最后**才写 prevent_runegate_achievement（:548）。
		holder.mite$setRunegateDestination(destination);
		ServerPlayNetworking.send(player, new MiteRunegatePayload(MiteRunegatePayload.START));
		holder.mite$setPreventRunegateAchievement(portalToWorldSpawn);
	}

	/** canonical {@code aps.getRunegateDestinationCoords:448-533}。 */
	public static int[] destination(ServerLevel level, int x, int y, int z) {
		RunegateWorldAdapter world = new RunegateWorldAdapter(level);
		int[] xz = MitePortalContract.runegateDestinationXZ(world, x, y, z);
		return MitePortalContract.findRunegateArrival(world, dimensionId(level), xz[0], xz[1]);
	}

	/** canonical {@code ka:1050-1065}（{@code EnumSignal.runegate_execute}）。 */
	public static void execute(ServerPlayer player) {
		if (!(player instanceof MiteRunegateHolder holder) || !holder.mite$isRunegateTeleporting()) {
			return;
		}

		int[] destination = holder.mite$getRunegateDestination();

		if (destination == null || destination.length < 3) {
			holder.mite$setRunegateTeleporting(false);
			return;
		}

		// ka:1051-1057: jv.travelInsideDimension(x+0.5, y+0.1, z+0.5)（同维度）。
		if (player.level() instanceof ServerLevel level) {
			// A-135：canonical hn.teleportPlayerInsideDimension:351-367 → nn.setPosition:227-241 只写坐标，
			// 不动 motion。26.3 teleportTo 走 Entity.teleport（Entity.java:3163-3192）→
			// teleportSetPosition(PositionMoveRotation.of(transition), ...)，transition 的 movement 是 Vec3.ZERO
			// ⇒ 入门前动量被抹掉（落地时序/摔落距离/弹射轨迹可观测差异）。传送前后原样保留。
			net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
			player.teleportTo(level, destination[0] + 0.5, destination[1] + 0.1, destination[2] + 0.5,
					java.util.Set.of(net.minecraft.world.entity.Relative.DELTA_X,
						net.minecraft.world.entity.Relative.DELTA_Y, net.minecraft.world.entity.Relative.DELTA_Z),
					player.getYRot(), player.getXRot(), false);
			player.setDeltaMovement(motion);

			// canonical jv.java:972-974（travelInsideDimension）：传送**之前**把三个「上次已同步值」
			// 打成哨兵 —— last_experience = -1、bP = -1.0F、last_nutrition = -1 ⇒ 下一个玩家 tick 的
			// 同步循环必然与真实值不等，于是各重发一次经验/血量/饥饿包，强制客户端重建显示。
			// 26.3 的对应哨兵是 ServerPlayer 的 private lastSentExp / lastSentHealth / lastSentFood
			// （ServerPlayer.java:246-247、728-731、689-696），private 不可写；此处不改字段，
			// 直接把同一 tick 内同步循环要发的两个包原样发一次（构造函数见 ServerPlayer.java:692、730），
			// 客户端可见效果等价，且下一 tick 的字段比较仍按真实值收敛（至多多发一次，幂等）。
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHealthPacket(
					player.getHealth(), player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(
					player.experienceProgress, player.totalExperience, player.experienceLevel));
		}

		holder.mite$setRunegateTeleporting(false);

		if (holder.mite$isPreventRunegateAchievement()) {
			holder.mite$setPreventRunegateAchievement(false);
		} else {
			MiteAchievementGrant.grant(player, MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 121)); // kp.runegate
		}

		ServerPlayNetworking.send(player, new MiteRunegatePayload(MiteRunegatePayload.FINISHED));
	}

	/** canonical {@code abw.getTopSolidOrLiquidBlockMITE:2451-2469}（返回 y，不含 +1）。 */
	public static int topSolidOrLiquid(ServerLevel level, int x, int z, boolean ignoreLeaves) {
		for (int y = 255; y > 0; y--) { // abw:2455-2465: R196 chunk domain; y=0 excluded.
			BlockState state = level.getBlockState(new BlockPos(x, y, z));

			if (state.isAir()) {
				continue;
			}

			if (ignoreLeaves && state.is(net.minecraft.tags.BlockTags.LEAVES)) {
				continue;
			}

			// abw:2461: block.isSolid(...) || block.material.isLiquid()
			if (isSolid(state) || !state.getFluidState().isEmpty()) {
				return y;
			}
		}

		return -1;
	}

	private static boolean isSolid(BlockState state) {
		// canonical abw:2461 `block.isSolid(this, x, var4, z)`（= aqz.isBlockSolid → aqz:2234-2240）
		// ⇒ 统一走 MiteBlockSolidity（B01 底座），替代原先的材质级近似。
		return MiteBlockSolidity.isSolid(state);
	}

	/** canonical {@code aps.getRunegateDestinationCoords} 的 {@code FrameWorld} + {@code RunegateWorld} + arrival 边界。 */
	private static final class RunegateWorldAdapter implements MitePortalContract.RunegateWorld,
			MitePortalContract.ArrivalWorld {
		private final ServerLevel level;
		private final MiteLakeWorldAdapter arrivals;
		/** canonical {@code world.a(x,z)} 的同源采样；非主世界源无 {@code acq.b} Ocean。 */
		private final MiteBiomeSampler sampler;

		RunegateWorldAdapter(ServerLevel level) {
			this.level = level;
			this.arrivals = new MiteLakeWorldAdapter(level);
			MiteBiomeSampler found = null;

			if (level.getChunkSource().getGenerator().getBiomeSource() instanceof MiteBiomeSource source) {
				found = new MiteBiomeSampler(level.getSeed(), source.worldType());
			}

			this.sampler = found;
		}

		@Override
		public boolean portal(int x, int y, int z) {
			return this.level.getBlockState(new BlockPos(x, y, z)).is(MiteBlocks.PORTAL);
		}

		@Override
		public int metadata(int x, int y, int z) {
			// R196 aps 的 world.h(x,y,z) = **通用方块元数据**：符文石取符文（0..15），传送门取 destination 位。
			net.minecraft.world.level.block.state.BlockState state = this.level.getBlockState(new BlockPos(x, y, z));

			if (state.getBlock() instanceof MiteRunestoneBlock) {
				return state.getValue(MiteRunestoneBlock.RUNE);
			}

			if (state.is(MiteBlocks.PORTAL)) {
				return state.getValue(MitePortalBlock.DESTINATION);
			}

			return 0;
		}

		@Override
		public Block block(int x, int y, int z) {
			return this.level.getBlockState(new BlockPos(x, y, z)).getBlock();
		}

		@Override
		public int domainRadius(boolean adamantium) {
			return MitePortalContract.runegateDomainRadius(dimensionId(this.level), adamantium);
		}

		@Override
		public int biomeId(int x, int z) {
			if (dimensionId(this.level) == MitePortalContract.UNDERWORLD) {
				return MiteBiomeSampler.UNDERWORLD; // acq.underworld 恒非 Ocean
			}

			if (this.sampler != null) {
				return this.sampler.pointId(x, z);
			}

			// 非 mite 群系源（如下界原版群系）：canonical 下界群系恒非 acq.b Ocean ⇒ 恒不丢弃。
			return MiteBiomeSampler.UNDERWORLD;
		}

		@Override
		public boolean airOrPassable(int x, int y, int z, boolean allowLiquid) {
			return this.arrivals.isAirOrPassable(x, y, z, allowLiquid);
		}

		@Override
		public boolean lava(int x, int y, int z) {
			return !this.level.getFluidState(new BlockPos(x, y, z)).isEmpty()
					&& this.level.getFluidState(new BlockPos(x, y, z)).is(net.minecraft.world.level.material.Fluids.LAVA);
		}

		@Override
		public boolean ceilingBedrock(int x, int y, int z) {
			// abw.isCeilingBedrock:6768-6769: y > 31 && block == bedrock。
			return y > 31 && this.level.getBlockState(new BlockPos(x, y, z)).is(Blocks.BEDROCK);
		}

		@Override
		public void ensureChunk(int chunkX, int chunkZ) {
			this.level.getChunk(chunkX, chunkZ);
		}

		@Override
		public void makeSafe(int x, int y, int z) {
			// abw.i(x,y,z):1182-1184 = f(x,y,z,0,0,3)。
			this.level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
		}
	}
}
