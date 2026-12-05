package com.mite;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common (main) entrypoint.
 *
 * <p>This runs on both the dedicated server and the client. Keep all authoritative
 * gameplay logic (world gen, block/item/entity behaviour, survival numbers, crafting,
 * combat, mob AI, ...) on this side so that a dedicated server is fully authoritative.
 * Client-only code belongs in {@link com.mite.client.MiteModClient}.
 */
public class MiteMod implements ModInitializer {
	public static final String MOD_ID = "mite";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	/** 最近一次启动的服务端（资源 reload 监听器等无参回调需要；STOPPED 时清空）。 */
	private static volatile net.minecraft.server.MinecraftServer activeServer;

	@Override
	public void onInitialize() {
		LOGGER.info("MITE faithful port initialized (common).");
		// Identify the artifact actually selected by Fabric, not merely a file in mods.
		try {
			var location = MiteMod.class.getProtectionDomain().getCodeSource().getLocation();
			var path = java.nio.file.Path.of(location.toURI());
			if (java.nio.file.Files.isRegularFile(path)) {
				var digest = java.security.MessageDigest.getInstance("SHA-256");
				try (var input = java.nio.file.Files.newInputStream(path)) {
					byte[] buffer = new byte[65536];
					int count;
					while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
				}
				LOGGER.info("[MITE] loaded artifact: path={} sha256={}", path,
						java.util.HexFormat.of().formatHex(digest.digest()));
			} else {
				LOGGER.info("[MITE] loaded development classes: {}", path);
			}
		} catch (java.io.IOException | java.net.URISyntaxException | java.security.NoSuchAlgorithmException e) {
			LOGGER.warn("[MITE] artifact identity unavailable", e);
		}
		com.mite.content.MiteBlocks.register();
		com.mite.content.W02SparkBlock.register();
		com.mite.content.MiteComponents.register();
		com.mite.content.MiteAttachments.register();
		com.mite.content.MiteWorldGenSpawning.register();

		// R196 info.wasExploded(): loot condition "mite:was_exploded"（干净布尔）注册到冻结前。
		try {
			net.minecraft.core.Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.LOOT_CONDITION_TYPE,
					MiteMod.id("was_exploded"),
					com.mite.content.MiteWasExplodedCondition.MAP_CODEC);
		} catch (RuntimeException e) {
			LOGGER.error("[MITE] failed to register loot condition mite:was_exploded", e);
		}

		// A-03 PART2：R196 会话统计（canonical la.java:13-17 的 startGame/createWorld/loadWorld/
		// joinMultiplayer/leaveGame）——挂 BuiltInRegistries.CUSTOM_STAT，必须早于任何存档读写。
		com.mite.content.MiteSessionStats.register();

		// F08：MITE 生存状态同步包
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteStatsPayload.TYPE, com.mite.content.MiteStatsPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteMalnourishedPayload.TYPE, com.mite.content.MiteMalnourishedPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteRespawnCountdownPayload.TYPE, com.mite.content.MiteRespawnCountdownPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.command.W01CommandSignalPayload.TYPE, com.mite.command.W01CommandSignalPayload.CODEC);
		// canonical abw.blockFX(manure)：manure 方块效果广播包
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteManureFXPayload.TYPE, com.mite.content.MiteManureFXPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteLavaMixingFXPayload.TYPE, com.mite.content.MiteLavaMixingFXPayload.CODEC);
		// canonical abw.blockFX:5907-5921 + bcw.handleBlockFX:1675-1758：R196 EnumBlockFX 全分支
		// （第45批 A-188/A-189：随机数归客户端，服务端只发分支号 + 方块坐标）。
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteR196BlockFxPayload.TYPE,
						com.mite.content.MiteR196BlockFxPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.R196WeakHurtPayload.TYPE, com.mite.content.R196WeakHurtPayload.CODEC);
		// canonical jo:36-39 / bln:342-353：远距音（R196 Packet80LongDistanceSound）——服务端 →「<64 格且露天」玩家
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteLongDistanceSoundPayload.TYPE,
						com.mite.content.MiteLongDistanceSoundPayload.CODEC);
		// canonical MITEContainerCrafting:82-90 + bcw:1844-1852：合成台粒子（R196 Packet85/90 crafting FX）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteBoatBumpPayload.TYPE, com.mite.content.MiteBoatBumpPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteBoatBumpPayload.TYPE,
				(payload, context) -> com.mite.content.MiteBoatBumpPayload.receive(context.player(), payload));
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteCraftingFXPayload.TYPE, com.mite.content.MiteCraftingFXPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteCraftingFXPayload.TYPE, com.mite.content.MiteCraftingFXPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteCraftingFXPayload.TYPE,
				(payload, context) -> com.mite.content.MiteW10CraftingFXRelay.relay(context.player(), payload));
		// canonical MITEContainerCrafting:93-108 + ka:919-925：合成完成/槽位上锁信号。
		// 双端同型：C2S 带 COMPLETED（value=经验成本，服务端据此扣经验并唯一执行 take），
		// S2C 带 SLOT_LOCKED/UNLOCK_SLOTS（槽位解锁时机由服务端决定）。
		// 服务端唯一权威 = MiteW10CraftingSignalPayload.receive(COMPLETED)；客户端 tick 只发意图
		// （见 W10/F0157-F0154-proposals.md 缺口 A，F-0157）。
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteW10CraftingSignalPayload.TYPE,
						com.mite.content.MiteW10CraftingSignalPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteW10CraftingSignalPayload.TYPE,
						com.mite.content.MiteW10CraftingSignalPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteW10CraftingSignalPayload.TYPE,
				(payload, context) -> com.mite.content.MiteW10CraftingSignalPayload.receive(context.player(), payload));
		// F-0154：R196 工作台可见顺序载体（顺序表两端共享 = MiteW10CraftingOrder，
		// 包只声明「第 index 槽存在、共 total 槽」，未映射/缺口槽不占索引）。
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteW10CraftingOrderPayload.TYPE,
						com.mite.content.MiteW10CraftingOrderPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteR196EntityFxPayload.TYPE, com.mite.content.MiteR196EntityFxPayload.CODEC);
		// F-0353/F-0341：R196 爆炸音高（canonical abr.java:213-215 = 两次世界 nextFloat 算 pitch）。
		// 现代 ClientboundExplodePacket 无 pitch 字段、客户端自抽（ClientPacketListener.java:1341-1352），
		// 故加专用 S2C 包把服务端算好的 pitch 送达客户端，客户端不再消费自己的世界 RNG。
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.R196ExplosionPitchPayload.TYPE, com.mite.content.R196ExplosionPitchPayload.CODEC);
		// R149：工具台硬度同步包
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteToolTablePayload.TYPE, com.mite.content.MiteToolTablePayload.CODEC);
		// O-242 RS-013: crafting progress (ticks/period) S2C so the client can draw the R196 progress arrow
		// (canonical bcw:1336 wrote crafting_ticks from a packet).
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteCraftingProgressPayload.TYPE,
						com.mite.content.MiteCraftingProgressPayload.CODEC);
		// canonical wr.onItemRightClick(ctrl_is_down)：Ctrl 修饰键客户端→服务端同步包
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteCtrlPayload.TYPE, com.mite.content.MiteCtrlPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteAutoFishingPayload.TYPE, com.mite.content.MiteAutoFishingPayload.CODEC);
		com.mite.content.MiteAutoFishing.initialize();
		// canonical jv.sendTryAutoSwitchOrRestockPacket:1657-1664：尝试自动切换/补货信号（服务端→客户端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteAutoSwitchPayload.TYPE, com.mite.content.MiteAutoSwitchPayload.CODEC);
		// R196 Packet85 picked_up_held_item：拾取前空手、拾取后持物时的客户端保护信号。
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MitePickedUpHeldItemPayload.TYPE,
						com.mite.content.MitePickedUpHeldItemPayload.CODEC);
		// canonical Packet85SimpleSignal 睡眠四态：S2C（start_falling_asleep/start_waking_up）+ C2S（sleeping/fully_awake）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteSleepSignalPayload.TYPE, com.mite.content.MiteSleepSignalPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteSleepWakePayload.TYPE, com.mite.content.MiteSleepWakePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteSleepSignalPayload.TYPE, com.mite.content.MiteSleepSignalPayload.CODEC);
		// canonical Packet85SimpleSignal 符文门传送：S2C（runegate_start/runegate_finished）+ C2S（runegate_execute）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteRunegatePayload.TYPE, com.mite.content.MiteRunegatePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteRunegatePayload.TYPE, com.mite.content.MiteRunegatePayload.CODEC);
		// canonical Packet85SimpleSignal(EnumSignal.skills)：/skills 开关变化同步（服务端→执行命令的玩家）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteSkillSettingsPayload.TYPE,
						com.mite.content.MiteSkillSettingsPayload.CODEC);
		// canonical Packet93WorldAchievement：成就解锁广播（服务端→客户端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteWorldAchievementPayload.TYPE, com.mite.content.MiteWorldAchievementPayload.CODEC);
		// canonical EnumSignal.achievement_unlocked：解锁通知（服务端→客户端，触发 awp 滑入）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteAchievementUnlockedPayload.TYPE,
						com.mite.content.MiteAchievementUnlockedPayload.CODEC);
		// canonical uf.incrementStatForThisWorldFromClient(ku)：客户端上报成就 stat（客户端→服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteAchievementStatPayload.TYPE,
						com.mite.content.MiteAchievementStatPayload.CODEC);
		// Canonical curse signal identity is preserved in both directions (js:1720 / ka:1066-1067).
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteCursePayload.TYPE, com.mite.content.MiteCursePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.mite.content.MiteCursePayload.TYPE, com.mite.content.MiteCursePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteCursePayload.TYPE,
				(payload, context) -> {
					if (payload.event() == com.mite.content.MiteCursePayload.LEARNED) {
						com.mite.content.MiteCurses.markKnown(context.player());
					}
				});
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteFishingSoundPayload.TYPE, com.mite.content.MiteFishingSoundPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.W01AnimalLovePayload.TYPE, com.mite.content.W01AnimalLovePayload.CODEC);
		// canonical tg.j:351-376 → abw.blockFX(enderman_trail)：末影人传送轨迹粒子（此前载荷未注册、客户端未接收 ⇒ 轨迹从不显示）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.W01EndermanTrailPayload.TYPE, com.mite.content.W01EndermanTrailPayload.CODEC);
		// canonical ef(7, village_conditions)：村庄解锁位广播/登录/重同步（服务端→客户端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteVillageConditionPayload.TYPE,
						com.mite.content.MiteVillageConditionPayload.CODEC);
		// canonical ep.world_creation_time(hn:66-84)/Packet9Respawn(bcw:848)：天气种子源登录同步（A09）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteWorldClockPayload.TYPE,
						com.mite.content.MiteWorldClockPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteDimensionTimesPayload.TYPE,
						com.mite.content.MiteDimensionTimesPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.mite.content.MiteW10CraftingRecipePayload.TYPE,
						com.mite.content.MiteW10CraftingRecipePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteSleepSignalPayload.TYPE,
				(payload, context) -> {
					// canonical ka:926-929：sleeping / fully_awake
					if (context.player() instanceof com.mite.content.MiteConsciousStateHolder holder) {
						holder.mite$setConsciousState(switch (payload.signal()) {
							case com.mite.content.MiteSleepSignalPayload.SLEEPING -> com.mite.content.MiteConsciousState.SLEEPING;
							case com.mite.content.MiteSleepSignalPayload.FULLY_AWAKE -> com.mite.content.MiteConsciousState.FULLY_AWAKE;
							default -> holder.mite$getConsciousState();
						});
					}
				});
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteCtrlPayload.TYPE,
				(payload, context) -> com.mite.content.MiteCtrlState.set(context.player(), payload.ctrlDown()));
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteRunegatePayload.TYPE,
				(payload, context) -> {
					// canonical ka:1050-1065：仅 runegate_execute 触发传送。
					if (payload.signal() == com.mite.content.MiteRunegatePayload.EXECUTE) {
						com.mite.content.MiteRunegate.execute(context.player());
					}
				});
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.mite.content.MiteAchievementStatPayload.TYPE,
				(payload, context) -> {
					// canonical jv.addStat（客户端 GUI 开背包上报 kp.f）；服务端首次即通知 + 世界解锁。
					com.mite.content.MiteAchievement achievement =
							com.mite.content.MiteAchievement.byStatId(payload.statId());

					if (achievement != null) {
						com.mite.content.MiteAchievementGrant.grant(context.player(), achievement);
					}
				});
		// R149：工具台材质硬度（数值出处 MITE EnumEquipmentMaterial.durability）
		com.mite.content.MiteToolTable.register("tool_table_flint", com.mite.content.MiteToolTable.FLINT);
		com.mite.content.MiteToolTable.register("tool_table_obsidian", com.mite.content.MiteToolTable.OBSIDIAN);
		for (String wood : new String[]{"spruce", "birch", "jungle"}) {
			com.mite.content.MiteToolTable.register("tool_table_obsidian_" + wood, com.mite.content.MiteToolTable.OBSIDIAN);
		}
		com.mite.content.MiteToolTable.register("tool_table_copper", com.mite.content.MiteToolTable.COPPER);
		com.mite.content.MiteToolTable.register("tool_table_silver", com.mite.content.MiteToolTable.SILVER);
		// arv.tool_materials / RecipesMITE:292-319：铁级台是古金属台进阶的必要环节。
		com.mite.content.MiteToolTable.register("tool_table_gold", com.mite.content.MiteToolTable.GOLD);
		com.mite.content.MiteToolTable.register("tool_table_iron", com.mite.content.MiteToolTable.IRON);
		com.mite.content.MiteToolTable.register("tool_table_mithril", com.mite.content.MiteToolTable.MITHRIL);
		com.mite.content.MiteToolTable.register("tool_table_adamantium", com.mite.content.MiteToolTable.ADAMANTIUM);
		com.mite.content.MiteToolTable.register("tool_table_ancient_metal", com.mite.content.MiteToolTable.ANCIENT_METAL);
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
				(handler, sender, server) -> {
					// A-03 PART2：canonical atv:1884 / avb:198 / awh:141 / bdi:116-120。
					com.mite.content.MiteSessionStats.onJoin(handler.getPlayer(), server);
					com.mite.content.MiteStatsSync.send(handler.getPlayer());
					// R196 世界成就（Packet93）登录全量同步（#38 GUI 前置）。
					com.mite.content.MiteWorldAchievements.of(handler.getPlayer().level()).syncTo(handler.getPlayer());
					// R196 hn:66-84 / bcw:159：村庄解锁位登录同步（A02）。
					com.mite.content.MiteWorldInfoData.of(handler.getPlayer().level()).syncTo(handler.getPlayer());
					// R196 hn:81 / bcw:149：世界创建时刻（天气种子源）登录同步（A09）。
					// 天气事件仅主世界生成（abw:6345-6347）⇒ 以主世界 ServerLevel 的会话值为准。
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(handler.getPlayer(),
							new com.mite.content.MiteWorldClockPayload(com.mite.content.MiteWeather
									.serverWorldCreationTime(server.overworld()), com.mite.content.MiteUnderworldGenerator.hashSeed(server.overworld().getSeed())));
					// 2026-11-12 用户指示：彻底删除配方书（R196 原生无配方书）。不再登录解锁任何配方；
					// 服务端/客户端配方书由 R196NoRecipeBookMixin / R196NoRecipeBookScreenMixin 从根源关闭。
					// F-0154：登录后把 R196 工作台可见顺序逐槽下发（canonical aaf 表序，见 MiteW10CraftingOrder）。
					com.mite.content.MiteW10CraftingOrderPayload.sendAll(handler.getPlayer());
				});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
				(handler, server) -> {
					com.mite.content.MiteStatsSync.clear(handler.getPlayer().getUUID());
					com.mite.content.MiteCtrlState.clear(handler.getPlayer().getUUID());
				});
		// F-0154：数据包 reload 后重发一次顺序（客户端配方集合会被重载，索引需重新对齐）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(
				server -> activeServer = server);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(
				server -> activeServer = null);
		net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(
						net.minecraft.server.packs.PackType.SERVER_DATA)
				.registerReloadListener(new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
					@Override
					public net.minecraft.resources.Identifier getFabricId() {
						return net.minecraft.resources.Identifier.fromNamespaceAndPath("mite",
								"r196_crafting_order_resend");
					}

					@Override
					public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
						net.minecraft.server.MinecraftServer server = activeServer;
						if (server == null) {
							return;
						}
						for (net.minecraft.server.level.ServerPlayer player : server.getPlayerList().getPlayers()) {
							com.mite.content.MiteW10CraftingOrderPayload.sendAll(player);
						}
					}
				});

		// 把 MITE 熔炉接入原版熔炉方块实体
		java.util.Set<net.minecraft.world.level.block.Block> furnaceBlocks =
				((com.mite.mixin.BlockEntityTypeAccessor) (Object) net.minecraft.world.level.block.entity.BlockEntityTypes.FURNACE)
						.mite$getValidBlocks();
		furnaceBlocks.addAll(com.mite.content.MiteBlocks.FURNACES);

		// R111：熔炉温度分级（数值出处：MITE BlockFurnace*.getMaxHeatLevel）
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_clay", 1);
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_cobblestone", 2);
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_hardened_clay", 1);
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_sandstone", 1);
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_netherrack", 4);
		com.mite.content.MiteFurnaceHeat.registerFurnace("furnace_obsidian", 3);
		// 原版熔炉在 MITE 里等同圆石熔炉
		com.mite.content.MiteFurnaceHeat.registerFurnace(net.minecraft.world.level.block.Blocks.FURNACE, 2);
		com.mite.content.MiteTools.register();
		com.mite.content.MiteAncientMetalItems.register();
		com.mite.content.MiteTagPropagatingShapelessRecipe.register();
		com.mite.content.MiteSnowRecipe.register();
		com.mite.content.MiteBows.register();
		com.mite.content.MiteMetalBuckets.register();
		// C4 桶族发射器行为：**必须**在两族桶物品均已注册之后调用。原在 MiteAncientMetalItems.register 末尾，
		// 早于 MiteMetalBuckets.register ⇒ MiteMetalBuckets.itemFor(铜/银/金/秘银/艾德曼,·) 返回 null
		// ⇒ DispenserBlock.registerBehavior(null,…) NPE（2026-10-14 第 7 例，crash-1040）。canonical wr.getDispenserBehavior:373-377。
		com.mite.content.MiteAncientMetalDispenser.register();
		com.mite.content.MiteFoods.register();
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register(
				(level, chunk, generated) -> com.mite.content.MiteCropState.migrateChunk(level, chunk));
		com.mite.content.MiteArmor.register();
		com.mite.content.MiteWorldGen.register();
		com.mite.content.MitePendingSandFalls.register();
		com.mite.content.MiteEntities.register();
		// Entity-data components become readable after server data loading.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(
				server -> com.mite.content.MiteEntities.validateSpawnEggs());
		com.mite.content.MiteCoins.register();
		com.mite.content.MiteMisc.register();
		com.mite.content.MiteArrows.register();
		com.mite.content.MiteArrowDispenser.register();
		com.mite.content.MiteParticles.register();
		com.mite.content.MiteFragItems.register(); // F-0664: R196 碎片物品（W02 落地，主窗接线）
		com.mite.content.W02BoneMealDispenser.register();
		com.mite.content.R196FlintAndSteelDispenser.register();
		// A-374: R196 gq.java has no shears behavior → any.java default bh (eject item).
		net.minecraft.world.level.block.DispenserBlock.registerBehavior(net.minecraft.world.item.Items.SHEARS,
				new net.minecraft.core.dispenser.DefaultDispenseItemBehavior());
		// A-375: R196 yt (saddle) has no dispenser behavior → default eject; block EQUIPPABLE-derived auto-equip.
		net.minecraft.world.level.block.DispenserBlock.registerBehavior(net.minecraft.world.item.Items.SADDLE,
				new net.minecraft.core.dispenser.DefaultDispenseItemBehavior());
		// A-166/167/168：经验瓶发射器按 R196 gz/gl 重建（覆盖 vanilla registerProjectileBehavior 的默认行为）。
		com.mite.content.MiteExperienceBottleDispenser.register();
		// A-344: gq:16 / ha:5-6 use bh for every non-splash potion; no block-watering or mud conversion.
		net.minecraft.world.level.block.DispenserBlock.registerBehavior(net.minecraft.world.item.Items.POTION,
				new net.minecraft.core.dispenser.DefaultDispenseItemBehavior());
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register(
			(dispatcher, registryAccess, environment) -> com.mite.command.W01CanonicalCommands.register(dispatcher));
		// Release builds do not register development test commands.
		com.mite.command.MiteWitchHutCommand.register(); // 2026-10-22 董事长：/mitewitchhut find|tp

		// S1-066 主线01（IR-004 / F-0045 / F-0174）：release 记录的装配必须在任何消费者之前——
		// canonical WorldInfoShared:132-165 的两条可达语义（字段缺失 ⇒ 0/migrated；新世界 ⇒ 196/created）
		// 由 MiteReleaseBootstrap 在 overworld 加载时定型，故注册在 MiteWorldBinding::onWorldLoad 之前
		// （Fabric 按注册序调用同一 LOAD 事件）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents.LOAD.register(
				com.mite.content.MiteReleaseBootstrap::onWorldLoad);
		// S1-066 主线01：世界生命周期 → bindWorld（真实世界 seed + release 来源；早于 spawn 区块生成）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents.LOAD.register(
				com.mite.content.MiteWorldBinding::onWorldLoad);
		// R196 acj.a(long):374-388: expire portal search entries every 100 world ticks.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(
				com.mite.content.MitePortalBlock::tickSearchCaches);

		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
				com.mite.content.MiteRespawn.schedule(player);
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
				com.mite.content.MiteRespawn::tick);
		// R196 jv:626-628：地下世界每玩家 tick 的 bedrock 可见性成就判定（canonical 在玩家 tick 内；
		// 端口等价挂 END_SERVER_TICK 逐玩家，节奏一致）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (net.minecraft.server.level.ServerPlayer player : server.getPlayerList().getPlayers()) {
				com.mite.content.MiteAchievementGrant.checkUnderworldBottomBedrockVisible(player);
			}
		});
		// canonical js:210：每世界 tick 递减调度条目（js.instantiateScheduledBlockChangesList：每世界独立队列）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(
				com.mite.content.MiteScheduledBlockChange::tick);
		// canonical js:224 performQueuedBlockOperations()：在主世界 tick 顺序里紧跟 tickTiles 之后 ⇒ 同一 END_LEVEL_TICK 注册。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(
				com.mite.content.MiteBlockOperationQueue::performQueued);
		// canonical og.java:743-765：每 tick 对被加载但**不在实体 tick 带内**的生物推进 despawn_counter 并执行
		// checkDespawn（26.3 只有带内实体走 Entity.tick ⇒ 带外实体不会自然清除，须由本扫描补齐）。
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(
				com.mite.content.MiteLoadedMobDespawnSweep::sweep);
		// canonical js:1362：保存前 flush 未到期的调度变更（在 chunk 写盘前）。
		// O-138（董事长 D-0059，A 案）：创建世界界面的「职业/技能」开关在 R196 里**创建即被隐藏**
		// （avb:90 建按钮 → avb:91 button_skills.i = false；avb:264-271 展开更多选项后又置 false；
		// 专服 is:90-91 硬覆盖 false）⇒ 原版从未让玩家看到它。端口按此**不提供任何 UI 入口**，
		// 也不再存在「界面 → MiteSkillSettings」的写入路径；技能只能由 /miteskills（开发对照）启用。

		// Fabric BeforeSave 第三参数是 force（非 skipSave）；真实“是否保存该 level”条件同 MinecraftServer.saveAllChunks:591
		// 的 level.save(null, flush, DEBUG_DONT_SAVE_WORLD || level.noSave && !force)——据此逐 level 判定，不反转 force。
			net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.BEFORE_SAVE.register(
				(server, flush, force) -> {
					for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
						boolean noSave = com.mite.content.MiteScheduledBlockChange.skipSave(
								net.minecraft.SharedConstants.DEBUG_DONT_SAVE_WORLD, level.noSave, force);
						if (!noSave) {
							com.mite.content.MiteScheduledBlockChange.flush(level);
						// canonical js:258-269/1363 flushQueuedBlockOperations()：保存前只 flush spawn_silverfish 型操作。
						com.mite.content.MiteBlockOperationQueue.flushQueued(level);
							// jl:15,20-22 shares z but never saves it; js:1384-1387 flushes it from the main world.
							if (level == server.overworld()) {
								com.mite.content.MiteWorldBinding.saveAll(server);
							}
						}
					}
				});
		// 世界卸载/停服：丢弃残留调度任务，不交给下一个世界。
			net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents.UNLOAD.register(
				(server, level) -> {
					com.mite.content.MitePortalBlock.unloadWorld(level);
					if (level.dimension().equals(net.minecraft.world.level.Level.NETHER)
							&& level.getChunkSource().getGenerator() instanceof com.mite.content.MiteNetherChunkGenerator) {
					com.mite.content.MiteNetherFortressBinding.unbind(level);
					}
					// WorldBinding owns per-level services independently of the
					// Nether-only fortress binding; release it for every dimension.
					com.mite.content.MiteWorldBinding.unload(level);
					com.mite.content.MiteScheduledBlockChange.clear(level);
					com.mite.content.MiteBlockOperationQueue.clear(level);
				});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(
				server -> {
					com.mite.content.MiteScheduledBlockChange.clearAll();
					com.mite.content.MiteBlockOperationQueue.clearAll();
					com.mite.content.MiteWorldBinding.stop(server);
				});
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
