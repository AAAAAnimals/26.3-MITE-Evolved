package com.mite.content;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;
import java.util.IdentityHashMap;
import java.util.Map;
import java.nio.file.Path;

/**
 * S1-066 主线01：世界生命周期 → {@link MiteOverworldChunkGenerator#bindWorld} 的生产入口。
 *
 * <p>在现代服务端各世界创建（{@code ServerWorldEvents.LOAD}，早于 spawn 区块生成）时，取真实 overworld 生成器实例、
 * 真实 world seed 与世界版本来源（{@link MiteReleaseStore} 绑定真实 storage），调用同一 {@code bindWorld} 完成
 * 全局首次 RNG 表来源初始化与研究准备绑定。
 *
 * <p>绑定失败（release 拒写/损坏）**不**回退隐式初始化，保留未初始化状态 → 后续生成经
 * {@link MiteWorldRng#requireInitialized()} fail-fast，阻止在未绑定来源下生成。
 *
 * <p>主世界：结构准备服务 {@link MiteStructurePreparationService} 以真实 seed/worldType/实时日数/持久
 * {@code village_conditions}/出生点/数据目录创建并绑定（{@link MiteOverworldChunkGenerator#bindWorld}）；四类遗迹
 * （矿井/村庄/要塞/神庙）组件 {@code place()} 已落地。**游戏生成/落点/保存重进仍未验证**。
 */
public final class MiteWorldBinding {
	private static final Map<ServerLevel, MiteStructurePreparationService> STRUCTURES = new IdentityHashMap<>();
	private static final Map<MinecraftServer, MiteStructureSaveCoordinator> COORDINATORS = new IdentityHashMap<>();
	private MiteWorldBinding() {
	}

	public static void onWorldLoad(MinecraftServer server, ServerLevel world) {
		com.mite.MiteMod.LOGGER.info("[MITE] loaded dimension: key={} seed={} generator={} biomeSource={}",
				world.dimension().identifier(), world.getSeed(),
				world.getChunkSource().getGenerator().getClass().getName(),
				world.getChunkSource().getGenerator().getBiomeSource().getClass().getName());
		// Underworld afp dungeon generation resolves the canonical world-shared
		// signature set from the overworld storage.  Re-acquire it on every
		// Underworld load so a server restart cannot leave this chain dependent
		// on an in-memory instance.  SavedDataStorage loads the persisted value
		// or creates it when the world is new.
		if (world.dimension().equals(MitePortalContract.UNDERWORLD_KEY)) {
			server.overworld().getDataStorage().computeIfAbsent(MiteSignatureData.TYPE);
			return;
		}
		if (world.dimension().equals(Level.NETHER)
				&& world.getChunkSource().getGenerator() instanceof MiteNetherChunkGenerator) {
			MiteNetherStructureWorld source = new MiteNetherStructureWorld(world);
			MiteNetherFortressBinding.bind(world, source.worldId(), source,
					server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("mite-structures").resolve("nether"),
					saveCoordinator(server));
			return;
		}
		if (!world.dimension().equals(Level.OVERWORLD)) {
			return;
		}
		ChunkGenerator generator = world.getChunkSource().getGenerator();
		if (!(generator instanceof MiteOverworldChunkGenerator mite)) {
			return; // 非 MITE 预设，不接管
		}
		MiteReleaseData release;
		try {
			MiteReleaseStore store = MiteReleaseStore.bind(world.getDataStorage());
			release = store.initialize(MiteReleaseData.createNewR196());
		} catch (RuntimeException e) {
			com.mite.MiteMod.LOGGER.error(
					"[MITE] world release binding failed; leaving RNG uninitialized (generation fail-fast): {}", e.toString());
			return; // 保留未初始化：不得隐式回退
		}
		// R196 aet:295-299 (prepare) / aet:461-465 (populate): all four overworld
		// structure piece chains (mineshaft/village/stronghold/temple) now have
		// real place(); wire the owned preparation service with faithful sources.
		// day and village_conditions are read live (world time / persisted
		// WorldInfoShared.village_conditions), worldType from the generator, and
		// the spawn from the level respawn data. tournament=false (anti-cheat excluded).
		MiteWorldInfoData worldInfo = server.overworld().getDataStorage().computeIfAbsent(MiteWorldInfoData.TYPE);
		net.minecraft.core.BlockPos spawn = world.getRespawnData().pos();
		Path structureDir = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("mite-structures").resolve("overworld");
		String worldId = world.dimension().identifier() + "@" + world.getSeed();
		MiteStructureSaveCoordinator coordinator = saveCoordinator(server);
		MiteStructurePreparationService service = new MiteStructurePreparationService(
				worldId, world.getSeed(), mite.worldType(),
				MiteStructureWorldDay.fromTotalWorldTime(world.getGameTime()), worldInfo.villageConditions(),
				() -> MiteStructureWorldDay.fromTotalWorldTime(server.overworld().getGameTime()),
				worldInfo::villageConditions,
				spawn.getX(), spawn.getZ(), false, structureDir, coordinator);
		// LOAD precedes initial spawn selection. Keep access live so the later initial spawn
		// and subsequent setworldspawn changes are observed before every temple candidate.
		((MitePreparationWorld) service.world()).bindLiveSpawn(
				() -> server.overworld().getRespawnData().pos().getX(),
				() -> server.overworld().getRespawnData().pos().getZ());
		STRUCTURES.put(world, service);
		mite.bindWorld(world.getSeed(), release, service);
		// 生命周期安全初始化：在 overworld 加载（主线程，早于区块生成）先建立保存级共享签名集实例，
		// 避免 worker 线程首次 computeIfAbsent 竞争创建；后续各维度解析到同一实例。
		world.getDataStorage().computeIfAbsent(MiteSignatureData.TYPE);
		com.mite.MiteMod.LOGGER.info("[MITE] world bound: seed={} release={} ({})",
				world.getSeed(), release.rawRelease(), release.origin());
	}

	/** 主线09：该世界的结构准备服务（未绑定/非 MITE 预设 → {@code null}）。供要塞接近度等查询复用。 */
	public static MiteStructurePreparationService structureService(ServerLevel world) {
		return STRUCTURES.get(world);
	}

	public static MiteStructureSaveCoordinator saveCoordinator(MinecraftServer server) {
		if (server == null) return null;
		return COORDINATORS.computeIfAbsent(server, ignored -> new MiteStructureSaveCoordinator());
	}

	public static void saveAll(MinecraftServer server) {
		MiteStructureSaveCoordinator coordinator = COORDINATORS.get(server);
		if (coordinator != null) coordinator.saveAll();
	}

	public static void stop(MinecraftServer server) {
		COORDINATORS.remove(server);
	}

	public static void unload(ServerLevel world) {
		MiteStructurePreparationService service = STRUCTURES.remove(world);
		if (service != null) service.close();
	}
}
