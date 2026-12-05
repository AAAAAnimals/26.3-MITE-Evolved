package com.mite.content;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * S1-066 / IR-004：世界版本（release）数据的**装配入口**。
 *
 * <p>canonical {@code WorldInfoShared.java:132-165} 在读取 level.dat 时做三件事：
 * <ol>
 *   <li>{@code earliest_MITE_release_run_in} 字段**缺失** ⇒ {@code earliest = 0} 且 {@code is_valid_MITE_world = false}
 *       （{@code :132-137}）；</li>
 *   <li>{@code latest_MITE_release_run_in} 字段**缺失** ⇒ 同样判为无效世界（{@code :139-143}）；</li>
 *   <li>{@code latest} 小于 196 时抬到 196（{@code :160-161}），大于 196 才拒绝（{@code :162-164}）。</li>
 * </ol>
 *
 * <p>26.3 已把 level.dat 的这几项换成 SavedData（{@link MiteReleaseData#TYPE}）。1.6.4 的原始 NBT 键在
 * 26.3 的 level.dat 里不再被保留（宿主只回写自己认识的字段），因此**按字段值迁移的通道不可达**（登记为
 * knownDifference）；可达的语义只有两条，且与 canonical 一一对应：
 * <ul>
 *   <li><b>已有记录</b>：{@link MiteReleaseStore#initialize} 幂等保留原值，本类不写。</li>
 *   <li><b>无记录</b>：区分「新建世界」与「已玩过的旧世界」——前者 {@link MiteReleaseData#createNewR196()}
 *       （196/created，对应新世界）；后者 {@link MiteReleaseData#migrateLegacyMissingField()}
 *       （0/migrated，正是 canonical 字段缺失分支 {@code :132-137} 的语义）。判定量取世界时间：
 *       26.3 新建世界在首次加载时 {@code gameTime == 0}，已被玩过的世界必然 {@code > 0}。</li>
 * </ul>
 *
 * <p>执行时机：本监听在 {@code MiteMod} 里注册在 {@code MiteWorldBinding::onWorldLoad} **之前**，Fabric 按注册序调用，
 * 因此 release 记录在任何消费者（{@code MiteWorldBinding} 的 {@code bindWorld}）读到它之前就已定型。
 */
public final class MiteReleaseBootstrap {
	private MiteReleaseBootstrap() {
	}

	public static void onWorldLoad(MinecraftServer server, ServerLevel world) {
		if (!world.dimension().equals(Level.OVERWORLD)) {
			return;
		}
		if (!(world.getChunkSource().getGenerator() instanceof MiteOverworldChunkGenerator)) {
			return; // 非 MITE 预设不接管（与 MiteWorldBinding.onWorldLoad 同一门）
		}
		try {
			MiteReleaseStore store = MiteReleaseStore.bind(world.getDataStorage());
			MiteReleaseData existing = store.read();
			if (existing != null && existing.isKnown()) {
				return; // 幂等：已有有效记录，交给 MiteWorldBinding 的 initialize 原样保留
			}
			// canonical :132-137 的「字段缺失 ⇒ earliest 0 + migrated」只适用于**已存在且被玩过**的世界；
			// 新世界走 :160-161 的「latest 抬到 196」与 createNewR196。
			boolean preexistingWorld = world.getGameTime() > 0L;
			MiteReleaseData candidate = preexistingWorld
					? MiteReleaseData.migrateLegacyMissingField()
					: MiteReleaseData.createNewR196();
			MiteReleaseData applied = store.initialize(candidate);
			com.mite.MiteMod.LOGGER.info("[MITE] release bootstrap: gameTime={} -> {} ({})",
					world.getGameTime(), applied.rawRelease(), applied.origin());
		} catch (RuntimeException e) {
			// 与 MiteWorldBinding 同策：绑定失败不回退隐式初始化，交由后续 fail-fast。
			com.mite.MiteMod.LOGGER.error("[MITE] release bootstrap failed: {}", e.toString());
		}
	}
}
