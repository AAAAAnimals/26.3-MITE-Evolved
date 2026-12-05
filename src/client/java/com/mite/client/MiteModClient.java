package com.mite.client;

import com.mite.content.MiteStatsPayload;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

import com.mite.content.MiteEntities;

import net.minecraft.resources.Identifier;


/**
 * Client-only entrypoint.
 *
 * <p>Only put rendering / HUD / input handling here. Never put gameplay authority here.
 */
public class MiteModClient implements ClientModInitializer {
	/** 最近一次已发送的 Ctrl 按键状态（canonical wr.onItemRightClick 的 ctrl_is_down）。 */
	private static boolean lastCtrl = false;

	/** 工单 #35 参考 dump 的客户端触发说明：物品组件绑定后由 tick 事件写出（见 {@code onInitializeClient} 末段）。 */

	@Override
	public void onInitializeClient() {
		// OPT-25: preload the tooltip id table off the render thread so the first hover does not stall.
		java.util.concurrent.CompletableFuture.runAsync(com.mite.content.MiteReferenceTables::tooltipIds);
		com.mite.content.MiteCurses.setClientLearnHandler(MiteClientCurse::learnLocally);
		com.mite.client.W01CommandSignalsClient.initialize();
		com.mite.client.MiteFishingClientFX.install();
		com.mite.client.W01AnimalLoveClient.initialize();
		com.mite.client.W01EndermanTrailClient.initialize();
		com.mite.content.MiteW10BrewingIngredientSlot.setClientSkillsEnabledSupplier(MiteSkillSettingsClient::skillsEnabled);
		com.mite.content.MiteSkillDiagnostics.setClientSkillsEnabledSupplier(MiteSkillSettingsClient::skillsEnabled);
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteLavaMixingFXPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					var client = context.client();
					if (client.level != null && client.getConnection() != null)
						MiteLavaMixingClientFX.receive(payload, client.level, client.getConnection());
				}));
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.R196WeakHurtPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.R196WeakHurtFX.receive(payload, context.client().level)));
		// F-0993：R196 EnumEntityFX（bcw.handleEntityFX:1760-1797）客户端解释器；载荷只带分支号 + 实体 id，
		// 全部随机抽取在客户端按 canonical 顺序发生。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteR196EntityFxPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.MiteR196EntityFx.receive(payload, context.client().level,
								context.client().getConnection())));
		// A-188/A-189：R196 EnumBlockFX（bcw.handleBlockFX:1675-1758）客户端解释器；载荷只带分支号 + 方块坐标，
		// 粒子抖动用客户端 Math.random、fizz 音高用连接随机（bcw.e:41）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteR196BlockFxPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.MiteR196BlockFx.receive(payload, context.client().level,
								context.client().getConnection())));
		// F-0353/F-0341：R196 爆炸音高。服务端已按 canonical abr.java:213-215 抽完两次世界随机，
		// 这里只暂存（中心坐标 + pitch），等 ClientPacketListener.handleExplosion 处理爆炸包时取用。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.R196ExplosionPitchPayload.TYPE,
				(payload, context) -> com.mite.content.R196ExplosionPitchPayload.accept(payload));
		// O-193 · SC-03：R196「按 Z 放大视角」（canonical aul.java:72 key.zoom=44 / atv.java:1579-1581 切换 /
		// bex.java:214-216 FOV÷4 / bfe.java:740-744 灵敏度÷4）。注册键位与状态监听（两个 mixin 见 mite.client.mixins.json）。
		com.mite.client.MiteZoom.init();
		// O-242 · RS-012：R196 的另外两个键位（aul.java:71-73）——toggleRun(TAB) 与 redrawChunks(R)（含 7 tick 去抖
		// 的疾跑保持与 cannot_run 复位，canonical bdc.java:468-486 + bex.java:126-135）。
		com.mite.client.MiteKeyBinds.init();
		// R196 金属强箱（C 21:4x §2；GM 裁决归 B）：箱体由 ChestRenderer 承接（blockstate 指向无元素
		// 模型 mite:block/strongbox_empty；贴图 = R196 entity/chest/<metal>_single，经 mite.strongbox.mixins.json
		// 的 required:false 混入换 sprite）。R196 ary:207 排除 BlockStrongbox ⇒ 永不双联。
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(
				com.mite.content.MiteBlocks.MITE_CHEST,
				net.minecraft.client.renderer.blockentity.ChestRenderer::new);
		// UV-163-R8：末影人自发光（canonical bgl.java:37 tg->bgk；bgk.java:17 enderman 纹理 +
		// bgm.java:29-38 的 enderman_glow.png 覆盖层）——替换现代 EnderEyesLayer，保留携带方块层。
		EntityRendererRegistry.register(net.minecraft.world.entity.EntityTypes.ENDERMAN,
				MiteEndermanRenderer::new);
		// R196 nt:167 -> bgc/bbb: one boat, five hull boards, no rowing oars.
		EntityRendererRegistry.register(net.minecraft.world.entity.EntityTypes.OAK_BOAT, MiteBoatRenderer::new);
		// F-0930：R196 村民渲染器（bhu.java:12-14 单一 bch 模型实例 + 0.9375 整模缩放 +
		// 六槽职业贴图 bhu.java:16-24；无现代 VillagerProfessionLayer）。替换宿主 VillagerRenderer 后，
		// R196VillagerCareerRendererMixin 的贴图/职业捕获职责由本渲染器吸收。
		EntityRendererRegistry.register(net.minecraft.world.entity.EntityTypes.VILLAGER,
				W03VillagerRenderer::new);
		// O-198 · UV-163-R1：蜘蛛族 4 亚种（bgl.java:46/49；共用 ModelArachnid，仅贴图/体型不同；体型 canonical 0.6F）
		EntityRendererRegistry.register(MiteEntities.WOOD_SPIDER,
				context -> new MiteSpiderRenderer<>(context, MiteEntityTextures.SPIDER_WOOD, 0.6F,
						MiteEntityTextures.SPIDER_WOOD_GLOW));
		EntityRendererRegistry.register(MiteEntities.BLACK_WIDOW,
				context -> new MiteSpiderRenderer<>(context, MiteEntityTextures.SPIDER_BLACK_WIDOW, 0.6F,
						MiteEntityTextures.SPIDER_BLACK_WIDOW_GLOW));
		EntityRendererRegistry.register(MiteEntities.DEMON_SPIDER,
				context -> new MiteSpiderRenderer<>(context, MiteEntityTextures.SPIDER_DEMON, 1.0F,
						MiteEntityTextures.SPIDER_DEMON_GLOW));
		EntityRendererRegistry.register(MiteEntities.PHASE_SPIDER,
				context -> new MiteSpiderRenderer<>(context, MiteEntityTextures.SPIDER_PHASE, 0.6F,
						MiteEntityTextures.SPIDER_PHASE_GLOW));
		// O-198 · UV-163-R2：亡灵潜行者族（bgl.java:43/51；共用 ModelInvisibleStalker，影半径 0.5F）
		EntityRendererRegistry.register(MiteEntities.GHOUL,
				context -> new MiteInvisibleStalkerRenderer<>(context, MiteEntityTextures.GHOUL));
		EntityRendererRegistry.register(MiteEntities.SHADOW,
				context -> new MiteInvisibleStalkerRenderer<>(context, MiteEntityTextures.SHADOW));
		// O-196 · #15 批次 A2：地狱苦力怕（bgl.java:50 / RenderInfernalCreeper.java:5-10；贴图 + 2× 体型 `EntityInfernalCreeper.java:5`）。
		EntityRendererRegistry.register(MiteEntities.INFERNAL_CREEPER,
				context -> new MiteInfernalCreeperRenderer(context));
		EntityRendererRegistry.register(MiteEntities.HELLHOUND, MiteHellhoundRenderer::new);
		EntityRendererRegistry.register(MiteEntities.DIRE_WOLF, MiteDireWolfRenderer::new);
		EntityRendererRegistry.register(MiteEntities.CLAY_GOLEM,
				context -> new MiteEarthElementalRenderer<>(context));
		// O-196 · #15 批次 A：R196 骷髅族共用 bhm（bgl.java:62/63/69/70），本类只换贴图 + 自发光层。
		EntityRendererRegistry.register(MiteEntities.LONGDEAD,
				context -> new MiteSkeletonRenderer(context, MiteEntityTextures.SKELETON_LONGDEAD));
		EntityRendererRegistry.register(MiteEntities.LONGDEAD_GUARDIAN,
				context -> new MiteSkeletonRenderer(context, MiteEntityTextures.SKELETON_LONGDEAD_GUARDIAN,
						MiteEntityTextures.SKELETON_LONGDEAD_GUARDIAN_GLOW));
		// O-196 · #15 批次 A：蝙蝠族共用 bga（bgl.java:60/61/64）；giant = getScaleFactor 2.0（bga.java:39-42 + ro:37-39）。
		EntityRendererRegistry.register(MiteEntities.GIANT_VAMPIRE_BAT,
				context -> new MiteBatRenderer(context, MiteEntityTextures.BAT_VAMPIRE, 2.0F,
						MiteEntityTextures.BAT_VAMPIRE_GLOW));
		// O-196 · #15 批次 A：蠹虫族共用 bhl（bgl.java:65/66/67），只换贴图。
		EntityRendererRegistry.register(MiteEntities.HOARY_SILVERFISH,
				context -> new MiteSilverfishRenderer(context, MiteEntityTextures.SILVERFISH_HOARY));
		EntityRendererRegistry.register(MiteEntities.COPPERSPINE,
				context -> new MiteSilverfishRenderer(context, MiteEntityTextures.SILVERFISH_COPPERSPINE));
		// O-196 · #15 批次 A：地狱滋生（bhl.java:17 槽 1）——R196 专属贴图已按 O-173 逐字节拷入，不再是"近似"。
		EntityRendererRegistry.register(MiteEntities.NETHERSPAWN,
				context -> new MiteSilverfishRenderer(context, MiteEntityTextures.SILVERFISH_NETHERSPAWN));
		// O-196 · #15 批次 A：骨王（bhm.java:20 槽 4 + bone_lord_glow）。
		EntityRendererRegistry.register(MiteEntities.SKELETON_LORD,
				context -> new MiteSkeletonRenderer(context, MiteEntityTextures.SKELETON_BONE_LORD,
						MiteEntityTextures.SKELETON_BONE_LORD_GLOW));
		// O-202 · UV-163-R6：凝胶立方体族（bgl.java:56-59 → RenderGelatinousCube，内实外透两遍 + 0.25F 影）
		EntityRendererRegistry.register(MiteEntities.JELLY,
				context -> new MiteGelatinousCubeRenderer<>(context));
		EntityRendererRegistry.register(MiteEntities.VAMPIRE_BAT,
				context -> new MiteBatRenderer(context, MiteEntityTextures.BAT_VAMPIRE, 1.0F,
						MiteEntityTextures.BAT_VAMPIRE_GLOW));
		EntityRendererRegistry.register(MiteEntities.NIGHTWING,
				context -> new MiteBatRenderer(context, MiteEntityTextures.BAT_NIGHTWING, 1.0F,
						MiteEntityTextures.BAT_NIGHTWING_GLOW));
		// O-198 · UV-163-R4：土元素（bgl.java:55 → RenderEarthElemental，ModelInvisibleStalker + 0.5F，10 槽贴图 + glow）
		EntityRendererRegistry.register(MiteEntities.EARTH_ELEMENTAL,
				context -> new MiteEarthElementalRenderer<>(context));
		// O-198 · UV-163-R2：尸妖（wight.png）；潜行者复用 wight.png + canonical 0.05F 不透明度（RenderInvisibleStalker.java:25）
		EntityRendererRegistry.register(MiteEntities.WIGHT,
				context -> new MiteInvisibleStalkerRenderer<>(context, MiteEntityTextures.WIGHT));
		EntityRendererRegistry.register(MiteEntities.INVISIBLE_STALKER,
				context -> new MiteInvisibleStalkerRenderer<>(context, MiteEntityTextures.WIGHT, 0.05F));
		// O-196 · #15 批次 A：远古骨王 —— canonical bhm.java:35 取槽 3（longdead_guardian 贴图），与守卫同图不同模型缩放。
		EntityRendererRegistry.register(MiteEntities.ANCIENT_SKELETON_LORD,
				context -> new MiteSkeletonRenderer(context, MiteEntityTextures.SKELETON_LONGDEAD_GUARDIAN,
						MiteEntityTextures.SKELETON_LONGDEAD_GUARDIAN_GLOW));
		// O-198 · UV-163-R4：火元素（bgl.java:52 → RenderFireElemental，ModelInvisibleStalker + 0.5F；
		// canonical getModelOpacity = 0.0F ⇒ 模型不可见、无影，原包无 fire_elemental_glow.png ⇒ 无 glow 层）
		EntityRendererRegistry.register(MiteEntities.FIRE_ELEMENTAL,
				context -> new MiteFireElementalRenderer(context));
		// O-196 · #15 批次 A：亡魂（bhz.java:25 槽 3 + revenant_glow）。
		EntityRendererRegistry.register(MiteEntities.REVENANT,
				context -> new MiteRevenantRenderer(context, MiteEntityTextures.ZOMBIE_REVENANT,
						MiteEntityTextures.ZOMBIE_REVENANT_GLOW));
		EntityRendererRegistry.register(MiteEntities.BLOB,
				context -> new MiteGelatinousCubeRenderer<>(context));
		EntityRendererRegistry.register(MiteEntities.OOZE,
				context -> new MiteGelatinousCubeRenderer<>(context));
		EntityRendererRegistry.register(MiteEntities.PUDDING,
				context -> new MiteGelatinousCubeRenderer<>(context));
		EntityRendererRegistry.register(MiteEntities.THROWN_WEB,
				net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		// 工单 #40 §C：投掷砖（R196 EntityBrick；渲染复用 ThrownItemRenderer + 所投物品贴图，无需新贴图）。
		EntityRendererRegistry.register(MiteEntities.THROWN_BRICK,
				net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		// 工单 #40 §C：投掷凝胶球（R196 EntityGelatinousSphere；渲染复用所投球物品贴图）。
		EntityRendererRegistry.register(MiteEntities.THROWN_GELATINOUS_SPHERE,
				net.minecraft.client.renderer.entity.ThrownItemRenderer::new);

		// F08：接收服务端权威的 MITE 生存状态；断线时清空，避免显示陈旧值。
		// C10：网络回调不保证在主线程，先把快照写回本地玩家数据再刷新 HUD，
		// 使本地进食预测（ConsumableMixin.canConsume）与服务端裁决使用同一份数值。
		ClientPlayNetworking.registerGlobalReceiver(MiteStatsPayload.TYPE, (payload, context) -> {
			MiteClientStats.set(payload);
			net.minecraft.client.Minecraft.getInstance()
					.execute(() -> MiteClientStats.applyTo(net.minecraft.client.Minecraft.getInstance().player));
		});
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteRespawnCountdownPayload.TYPE,
				(payload, context) -> MiteRespawnCountdownClient.countdown = payload.countdown()); // bcw:1479-1482
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteMalnourishedPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						MiteClientStats.applyMalnourished(payload.bits(), context.client().player)));
		// R149：接收当前工具台的硬度等级，保证两端一致地阻止取出。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteToolTablePayload.TYPE,
				(payload, context) -> {
					var player = net.minecraft.client.Minecraft.getInstance().player;

					if (player != null && player.containerMenu.containerId == payload.containerId()
							&& player.containerMenu instanceof com.mite.content.MiteCraftingTier menu) {
						menu.mite$setToolTableTier(payload.tier());
					}
				});
		// O-242 RS-013: R196 crafting progress (canonical bcw:1336 wrote crafting_ticks from a packet) -> the two
		// crafting screens draw the progress arrow from it (axk:26-28 / axv:55-57).
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteCraftingProgressPayload.TYPE,
				(payload, context) -> {
					var player = net.minecraft.client.Minecraft.getInstance().player;

					if (player != null && player.containerMenu.containerId == payload.containerId()
							&& player.containerMenu instanceof com.mite.content.MiteCraftingTier menu) {
						menu.mite$setCraftingTicks(payload.ticks());
						menu.mite$setCraftingPeriod(payload.period());
						menu.mite$setCraftingExperienceCost(payload.experienceCost());
						menu.mite$setCraftingQualityIndex(payload.qualityIndex());
					}
				});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			MiteRunegateClient.clear();
			MiteClientStats.clear();
			MiteClientCurse.clear();
			com.mite.client.MiteAchievementClient.clear();
			// 断线重置本地 Ctrl 状态：否则“按住 Ctrl 断线→重连未松键”时首次状态不会发送，
			// 服务端可能保持默认 false，导致第一次带 Ctrl 的放置误判。
			lastCtrl = false;
			// R196 客户端 WorldInfo 随连接重建：清村庄解锁位镜像，避免换服后显示陈旧值。
			com.mite.client.MiteVillageConditionClient.clear();
			// R196 客户端 WorldInfo 随连接重建：清技能开关镜像（aa:185/195 的接收侧）。
			com.mite.client.MiteSkillSettingsClient.clear();
			com.mite.client.MiteW10CraftingClientRecipes.clear();
			// A09：清天气种子源（下次登录重新同步），避免用旧会话值重算天气。
			com.mite.content.MiteWeather.clearClientWorldCreationTime();
			com.mite.client.MiteDimensionTimesClient.reset();
		});

		// canonical bcw.handleBlockFX:1711-1712：manure 分支仅 particleEffect(..., 2 + world.s.nextInt(3))，**无声音**
		//（:1710 的 random.fizz 属前一个 smoke_and_steam 分支）。客户端世界 RNG 只为此消费一次 nextInt(3)。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteManureFXPayload.TYPE, (payload, context) -> {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			mc.execute(() -> {
				net.minecraft.world.level.Level level = mc.level;
				if (level == null) {
					return;
				}
				com.mite.content.MiteManureFX.particleEffect(level, payload.x(), payload.y(), payload.z(),
						2 + level.getRandom().nextInt(3));
			});
		});

		// MITEContainerCrafting:82-90 / ka:1180-1187: client FX request is relayed to associated players.
		// bcw:1844-1852: receipt consumes the connection RNG; particle-constructor parity remains separate.
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteCraftingFXPayload.TYPE,
				(payload, context) -> {
					net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
					mc.execute(() -> {
						net.minecraft.world.level.Level level = mc.level;
						net.minecraft.world.entity.Entity crafter = level == null ? null
								: level.getEntity(payload.entityId());

						if (level == null || crafter == null) {
							return;
						}

						var connection = mc.getConnection();
						if (connection == null) return;
						// bcw.e:41,1845-1848 belongs to the active connection; operands are doubles.
						net.minecraft.util.RandomSource rand = ((com.mite.mixin.client.R196ClientPacketRandomAccessor) connection).mite$packetRandom();
						double[] velocity = MiteCraftingFx.spawnOffset(
								(rand.nextFloat() - 0.5) * 0.1, Math.random() * 0.1 + 0.1, 0.0,
								crafter.getXRot(), crafter.getYRot());
						double[] offset = MiteCraftingFx.spawnOffset(
								(rand.nextFloat() - 0.5) * 0.3, -rand.nextFloat() * 0.6 - 0.3, 0.6,
								crafter.getXRot(), crafter.getYRot());
						// bfl:2439-2445: construction follows both vector calculations above.
						MiteCraftingFx.consumeR196SizeRoll();

						level.addParticle(
								new net.minecraft.core.particles.ItemParticleOption(
										net.minecraft.core.particles.ParticleTypes.ITEM,
										net.minecraft.world.item.ItemStackTemplate
												.fromNonEmptyStack(payload.stack())),
								crafter.getX() + offset[0],
								// bcw.java:1851 consumes getEyePosY(); the entity is the crafting PLAYER, so the
								// uf override wins, not of.java:2300-2303 (P * 0.85F):
								//   uf.java:1053-1056  getEyePosY() = ah() ? this.v - 0.2385F : this.v
								//   ah() = f(1) (nn.java:2163-2165) = the crouching pose
								// so the R196 craft-FX origin is the player's FOOT y (minus 0.2385 while sneaking),
								// not the modern eye height 1.62 and not 1.8 * 0.85 = 1.53.
								crafter.getY() + (crafter.isShiftKeyDown() ? -0.2385F : 0.0F) + offset[1],
								crafter.getZ() + offset[2],
								velocity[0], velocity[1] + 0.05, velocity[2]);
					});
				});

		// canonical bln.playLongDistanceSound:342-365（R196 客户端收 Packet80LongDistanceSound）：
		// min_distance = 16.0F / max_distance = 64.0F ⇒ 只在该区间内播放（区间外直接 return）；
		// 区间内再按 bln:360-361 衰减：attenuation = 1.0F / ((float)distance - 16.0F + 1.0F)、volume = par5 * attenuation。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteLongDistanceSoundPayload.TYPE,
				(payload, context) -> {
					net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
					mc.execute(() -> {
						net.minecraft.world.level.Level level = mc.level;
						net.minecraft.world.entity.player.Player player = mc.player;

						if (level == null || player == null) {
							return;
						}

						double dx = player.getX() - payload.x();
						double dy = player.getY() - payload.y();
						double dz = player.getZ() - payload.z();
						double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

						if (distance < 16.0 || distance > 64.0) {
							return;
						}

						// bln:360-361（min_distance = 16.0F）：d=16 ⇒ ×1、d=40 ⇒ ×0.04、d=64 ⇒ ×0.0204。
						float attenuation = 1.0F / ((float) distance - 16.0F + 1.0F);
						float volume = payload.volume() * attenuation;

						level.playLocalSound(payload.x(), payload.y(), payload.z(),
								net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
										net.minecraft.resources.Identifier.parse(payload.sound())),
								net.minecraft.sounds.SoundSource.NEUTRAL, volume, payload.pitch(), false);
					});
				});

		// canonical wr.onItemRightClick(ctrl_is_down)：把 Ctrl 修饰键状态同步给服务端（不使用 Shift 代替）。
		// 仅在按键状态变化时发送，避免每 tick 冗余包。
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			MiteClientCurse.tick();
			// R196 bdi:80-92：符文门传送计数器（客户端逐 tick）。
			MiteRunegateClient.tick();
			if (client.player == null) {
				return;
			}
			// R196 bex:60-70：openInventory 成就提示 + 抑制计数（客户端逐 tick）。
			// bex 由 World 构造（`bex(atv, abw, …)`）⇒ canonical 仅在有世界时 tick；且 26.3 物品组件在
			// 主菜单阶段尚未绑定（`new ItemStack` 抛 `Components not bound yet`，2026-10-13 实测首 tick 崩溃）
			// ⇒ 移到玩家就绪之后再 tick。
			MiteAchievementClient.tick();
			boolean ctrl = client.hasControlDown();
			if (ctrl != lastCtrl) {
				lastCtrl = ctrl;
				if (ClientPlayNetworking.canSend(com.mite.content.MiteCtrlPayload.TYPE)) {
					ClientPlayNetworking.send(new com.mite.content.MiteCtrlPayload(ctrl));
				}
			}
		});

		// R196 bcw:1320-1332：诅咒实现/解除通知（客户端置 100 tick 显示计数）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteCursePayload.TYPE,
				(payload, context) -> context.client().execute(() -> MiteClientCurse.apply(payload)));

		// R196 bcw:1350-1363：尝试自动切换/补货 → 记录上次使用物品（可损坏物品）/ 置 pending（其它）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteAutoSwitchPayload.TYPE,
				(payload, context) -> {
					net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM
							.getOptional(payload.itemId()).orElse(null);
					if (item == null) {
						return;
					}

					net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
					MiteUseButtonDelay.setLastUsedItem(stack, payload.subtype());

					if (!stack.isDamageableItem()) {
						MiteUseButtonDelay.setItemSwitchOrRestockPending(true);
					}
				});

		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MitePickedUpHeldItemPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (MiteUseButtonDelay.autoStockEnabled()) {
						MitePickupPlacementDelay.arm();
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteSleepSignalPayload.TYPE,
				(payload, context) -> com.mite.client.MiteConsciousStateClient.applySignal(payload.signal()));
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteSleepWakePayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().level == null || context.client().player == null) return;
					payload.applyClient(context.client().level);
					if (payload.playerId() == context.client().player.getId())
						com.mite.client.MiteConsciousStateClient.onGetOutOfBed();
				}));

		// R196 bcw:1315-1318：符文门传送信号（runegate_start / runegate_finished）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteRunegatePayload.TYPE,
				(payload, context) -> com.mite.client.MiteRunegateClient.applySignal(payload.signal()));

		// R196 Packet93WorldAchievement：成就解锁广播（GUI/提示未建模，仅消费包）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteWorldAchievementPayload.TYPE,
				(payload, context) -> com.mite.client.MiteAchievementClient.onUnlocked(payload));

		// R196 bcw:1277-1287：EnumSignal.achievement_unlocked → Minecraft.q.a(ko)（awp 滑入通知）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteAchievementUnlockedPayload.TYPE,
				(payload, context) -> com.mite.client.MiteAchievementClient.onAchievementUnlocked(payload.statId(), payload.showNotice()));

		// R196 bcw:159/1119-1120：村庄解锁位（ef(7, byte)）客户端镜像（登录/广播/重同步）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteVillageConditionPayload.TYPE,
				(payload, context) -> com.mite.client.MiteVillageConditionClient.set(payload.conditions()));

		// R196 aa:185/195：Packet85SimpleSignal(EnumSignal.skills) → 客户端 WorldInfoShared.are_skills_enabled 镜像。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteSkillSettingsPayload.TYPE,
				(payload, context) -> com.mite.client.MiteSkillSettingsClient.set(payload.enabled()));
		com.mite.client.MiteW10CraftingClientRecipes.install();
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteW10CraftingRecipePayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.MiteW10CraftingClientRecipes.receive(payload)));
		// canonical MITEContainerCrafting:93-108 / ka:919-925：槽位上锁/解锁信号接收端。
		// 客户端只处理 S2C（SLOT_LOCKED / UNLOCK_SLOTS）；COMPLETED 是 C2S，客户端不会收到。
		// 放在 recipe 接收器之后，保证配方列表先落地再解锁槽位（W10/F0157-F0154-proposals.md 缺口 A/B）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteW10CraftingSignalPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.MiteW10CraftingClientProtocol.receive(payload, context.client().player)));
		// F-0154：R196 工作台可见顺序（逐槽下发；顺序表本身两端共享 = MiteW10CraftingOrder）。
		// 必须排在配方接收器之后：先有配方再落顺序，避免索引引用尚未到达的配方。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteW10CraftingOrderPayload.TYPE,
				(payload, context) -> com.mite.content.MiteW10CraftingOrderPayload.accept(payload));

		// R196 bcw:149/848：世界创建时刻（天气种子源）——客户端醒来重算天气与服务端同源（A09）。
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteWorldClockPayload.TYPE,
				(payload, context) -> { com.mite.content.MiteWeather.setClientWorldCreationTime(payload.worldCreationTime()); com.mite.content.MiteWeather.clientHashedSeed = payload.hashedSeed(); });
		ClientPlayNetworking.registerGlobalReceiver(com.mite.content.MiteDimensionTimesPayload.TYPE,
				(payload, context) -> context.client().execute(() ->
						com.mite.client.MiteDimensionTimesClient.receive(payload,
								context.client().level, context.client().getConnection())));

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("mite", "stats"), new MiteHud());

		// canonical bfl:2425-2428 → beq：manure 专用粒子的客户端工厂（资源精灵经 FabricSpriteSet）。
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
				com.mite.content.MiteParticles.MANURE,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
						MiteManureParticle.create(level, x, y, z, xd, yd, zd, sprites.get(random)));

		// canonical bfl:2370-2371 → bej(type=1)：符文门粒子的客户端工厂（同 8 精灵 generic_0..7）。
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
				com.mite.content.MiteParticles.RUNEGATE,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
						MitePortalTypeParticle.create(MitePortalTypeParticle.TYPE_RUNEGATE, level, x, y, z, xd, yd, zd, sprites.get(random)));

		// canonical bfl:2366-2369 → bej(type=0/2)：末影珍珠的 portal_underworld / portal_nether（同 8 精灵）。
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
				com.mite.content.MiteParticles.UNDERWORLD_PORTAL,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
						MitePortalTypeParticle.create(MitePortalTypeParticle.TYPE_UNDERWORLD, level, x, y, z, xd, yd, zd,
								sprites.get(random)));
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
				com.mite.content.MiteParticles.NETHER_PORTAL,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
						MitePortalTypeParticle.create(MitePortalTypeParticle.TYPE_NETHER, level, x, y, z, xd, yd, zd,
								sprites.get(random)));

		// canonical bfl:2433-2434 → EntitySacredFX（唯一生产点 ant:117-129 = 枯萎木随机显示 tick）：
		// 精灵 = 从 R196 原包粒子图集单元 (4,6)（= `i(100)`）裁出的 assets/mite/textures/particle/sacred.png。
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
				com.mite.content.MiteParticles.SACRED,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
						MiteSacredParticle.create(level, x, y, z, 1.0F, sprites.get(random)));

		// R196 abw:181/266 -> RNG.init:62-66: the first constructed world's seed wins.
		// Direct multiplayer constructs WorldClient with seed 0L (bcw:140-151,841-850);
		// an integrated server initializes the shared JVM tables with its real save seed first.
		// JOIN plus the tick adapter retries readiness; the first-world gate never reseeds tables.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> bindParticleRngSeed(client));
		ClientTickEvents.END_CLIENT_TICK.register(MiteModClient::bindParticleRngSeed);

		// 工单 #4 余项（dig-reset）：canonical `bdc:388-395 clearAutoHarvestMode()` 尾部
		// `if (!this.a.u.R.e) { this.c(); }` —— 清除自动收割模式时若**未按住攻击键** ⇒ `bdc.c():175-183`
		// 取消当前挖掘（发 `digging_block_cancel` + 进度归零 + 更新破坏阶段）。端口以钩子表达，保持
		// `MiteAutoUseMode` 无输入依赖。现代 `MultiPlayerGameMode.stopDestroyBlock():218`（非挖掘时为空操作）。
		MiteAutoUseMode.setClearHook(() -> {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();

			if (mc.player != null && mc.gameMode != null && !mc.options.keyAttack.isDown()) {
				mc.gameMode.stopDestroyBlock();
			}
		});

		// Preserve 26.3 tab identity, layout, defaults and search; append only MITE-owned entries.
		injectMiteItems("building_blocks", MiteCreativeTabMembership.BUILDING_BLOCKS);
		injectMiteItems("functional_blocks", MiteCreativeTabMembership.DECORATIONS);
		injectMiteItems("redstone_blocks", MiteCreativeTabMembership.REDSTONE_BLOCKS);
		injectMiteItems("tools_and_utilities", MiteCreativeTabMembership.TOOLS_AND_UTILITIES,
				MiteCreativeTabMembership.TRANSPORTATION);
		injectMiteItems("food_and_drinks", MiteCreativeTabMembership.FOOD_AND_DRINKS);
		injectMiteItems("combat", MiteCreativeTabMembership.COMBAT);
		injectMiteItems("ingredients", MiteCreativeTabMembership.MATERIALS, MiteCreativeTabMembership.MISC);
		com.mite.client.MiteCreativeTabStacks.appendPotions(
				net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS, net.minecraft.world.item.Items.POTION);
		com.mite.client.MiteCreativeTabStacks.appendPotions(
				net.minecraft.world.item.CreativeModeTabs.COMBAT, net.minecraft.world.item.Items.SPLASH_POTION);
		injectMiteSpawnEggs();
		com.mite.client.MiteCreativeTabStacks.appendCustomBooks("tools",
				net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES);
		com.mite.client.MiteCreativeTabStacks.appendCustomBooks("combat",
				net.minecraft.world.item.CreativeModeTabs.COMBAT);


	}

	/**
	 * O-215（SC-04 批次 3b）：把一页的 port id 列表注入创造栏。
	 *
	 * <p>数据表 {@link MiteCreativeTabMembership} 由 O-213 的权威 TSV 机械生成（`tab_name` 非空 +
	 * `port_exists != N`，页内按 `port_id` 去重）。这里不做任何页归属判断；未知 id 或已移除物品
	 * （解析为空）直接跳过（排除表 `creative-tab-membership-excluded.tsv` 的行不会出现在表里）。
	 */
	private static void injectMiteItems(String tabName, String[]... groups) {
		net.minecraft.resources.ResourceKey<net.minecraft.world.item.CreativeModeTab> tab =
				net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
						net.minecraft.resources.Identifier.withDefaultNamespace(tabName));
		net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(tab).register(output -> {
			java.util.Set<String> emitted = new java.util.HashSet<>();
			for (String[] group : groups) {
				for (String id : group) {
					if (!id.startsWith("mite:") || !emitted.add(id)) continue;
					net.minecraft.resources.Identifier key = net.minecraft.resources.Identifier.tryParse(id);
					net.minecraft.world.item.Item item = key == null ? net.minecraft.world.item.Items.AIR
							: net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(key);
					if (item == null || item == net.minecraft.world.item.Items.AIR) continue;
					if (item instanceof net.minecraft.world.item.SpawnEggItem) continue;
					if (item instanceof net.minecraft.world.item.BlockItem blockItem
							&& com.mite.content.MiteBlockCarryable.dropsNothing(blockItem.getBlock())) continue;
					if (id.equals("mite:runestone_mithril") || id.equals("mite:runestone_adamantium")) {
						for (int rune = 0; rune < 16; rune++) {
							net.minecraft.world.item.ItemStack stack = com.mite.client.MiteCreativeTabStacks.runestone(id, rune);
							if (stack != null) output.accept(stack);
						}
					} else {
						output.accept(item);
					}
				}
			}
		});
	}

	private static void injectMiteSpawnEggs() {
		net.minecraft.resources.ResourceKey<net.minecraft.world.item.CreativeModeTab> tab =
				net.minecraft.world.item.CreativeModeTabs.SPAWN_EGGS;
		net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(tab)
				.register(output -> com.mite.content.MiteEntities.SPAWN_EGGS.values().forEach(output::accept));
	}

	/**
	 * R196 RNG.java:62-66 initializes shared tables once from the first constructed world.
	 * Direct multiplayer settings use seed 0L (bcw.java:140-151,841-850); integrated-server
	 * construction uses the real save seed first. Install the current-world seed provider before
	 * the initialization gate, so a later connection changes its view without reseeding the tables.
	 */
	private static void bindParticleRngSeed(net.minecraft.client.Minecraft client) {
		if (client.level == null) {
			return;
		}
		com.mite.content.MiteClientWorldSeed.install(() -> {
			net.minecraft.client.Minecraft self = net.minecraft.client.Minecraft.getInstance();
			if (self == null || self.level == null) {
				return com.mite.content.MiteClientWorldSeed.NO_SEED;
			}
			net.minecraft.client.server.IntegratedServer integrated = self.getSingleplayerServer();
			return integrated == null ? 0L : integrated.overworld() == null
					? com.mite.content.MiteClientWorldSeed.NO_SEED : integrated.overworld().getSeed();
		});
		if (com.mite.content.MiteParticleRng.isInitialized()) {
			return;
		}
		net.minecraft.client.server.IntegratedServer server = client.getSingleplayerServer();
		if (server != null && server.overworld() != null) {
			com.mite.content.MiteParticleRng.init(server.overworld().getSeed());
		} else if (server == null) {
			com.mite.content.MiteParticleRng.init(0L);
		}
	}

}
