package com.mite.content;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;


/** 把 MITE 矿石的地物与生物加入主世界群系生成。 */
public final class MiteWorldGen {
	private MiteWorldGen() {
	}

	public static void register() {
		MiteBiomeColumns.register();
		MiteChunkFlags.register();
		// MAINLINE-01：独立 Nether/End generator codecs are registered before
		// MinecraftServer.createLevels decodes the player-selected LevelStems.
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath("mite", "mite_nether"),
				MiteNetherChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath("mite", "mite_end"),
				MiteEndChunkGenerator.CODEC);
		// MAINLINE-01 worldgen 接入：注册专用群系源与生成器 codec（worldgen 注册，非游戏/部署）。
		Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath("mite", "mite_overworld"),
				MiteBiomeSource.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath("mite", "mite_overworld"),
				MiteOverworldChunkGenerator.CODEC);

		// 主线01：地下世界（维度 -2）群系源与生成器 codec（canonical acq.underworld / ChunkProviderUnderworld）。
		Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath("mite", "mite_underworld"),
				MiteUnderworldBiomeSource.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath("mite", "mite_underworld"),
				MiteUnderworldChunkGenerator.CODEC);

		// S1-062：注册 canonical 矿脉序列的 Feature 类型；placed_feature mite:overworld_ores 每区块调用一次
		// （空 placement → 以区块原点运行；种子在 Feature 内按 acu.a 重建）。
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath("mite", "overworld_ores"),
				MiteOverworldOreFeature.CODEC);

		ResourceKey<PlacedFeature> overworldOres = ResourceKey.create(Registries.PLACED_FEATURE,
				Identifier.fromNamespaceAndPath("mite", "overworld_ores"));
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),
				GenerationStep.Decoration.UNDERGROUND_ORES, overworldOres);

		// 铜/银/秘银及全部基础矿石由 mite:overworld_ores 的 canonical acu.b 序列生成，
		// 原现代近似 feature（mite:copper_ore/silver_ore/mithril_ore）不再注册，避免双重生成。
		// 现代原版同类矿石 placed feature 按资源键定向移除（no-op 覆盖，见
		// data/minecraft/worldgen/placed_feature/ore_{dirt,gravel,coal_*,copper*,iron_*,gold*,redstone*,
		// diamond*,lapis*,infested}.json → mite:no_op）；不含 emerald/tuff/andesite/diorite/granite/clay
		// 及其它维度矿石（非本序列）。
		// 01.3：acu.b 的完整主世界矿脉序列无 ancient_metal；
		// acq.a 的额外资源仅为 generateSilverfishBlocks。撤下旧近似生成注册，存档方块身份保留。
		// 2026-10-12（裁决 C6）：原端口自造的 ruby 系列（ore/block/ingot/nugget/item/配方/战利品/群系矿物与
		// 生成 feature）**非 R196 内容**（R196 `akc` 无 ruby，资源包与 MITE_EN.lang 亦无）→ 已**物理注销**，见
		// content-removal/PORT-REMOVAL-LIST.md。

		// S1-063 → 2026-10-11：主世界水/熔岩湖改由生成器 population 序列直接运行（canonical aet.a:468-497，
		// 与结构/地牢共用同一 populationRandom，见 MiteOverworldChunkGenerator.applyBiomeDecoration），
		// 不再作为独立 LAKES placed-feature 应用（原入口用初始种子、与 canonical 全局随机流不一致）。
		// Feature 类型仍注册（placed_feature JSON 引用其 codec，避免注册表缺项），但不 attach 到任何生物群系。
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath("mite", "overworld_lakes"),
				MiteOverworldLakeFeature.CODEC);

		// 原现代熔岩湖 placed feature 按资源键 no-op 去重
		// （data/minecraft/worldgen/placed_feature/lake_lava_{surface,underground}.json → mite:no_op）；
		// 原版无现代水湖；MITE 水/熔岩湖现由 population 序列（同一 populationRandom）生成。

		// MITE 生物自然生成 —— R196 acq:61-90 基础生成表（`acr(类, 权重, 最小, 最大)`）。
		// 类别映射：`oh.a`(怪物)=MONSTER、`oh.animal`=CREATURE、`oh.aquatic`=WATER_CREATURE、`oh.c`(蝙蝠族)=AMBIENT。
		// 说明：R196 基础表**仅**含下列条目（黑寡妇见下方群系追加）；端口原有自定权重与非 R196 生物条目已移除（登记）。
		// 顺序说明（PORT-SPAWNLIST-ORDER-O1）：R196 的怪物表是**单一 WeightedList**，条目顺序 = 原版 6 条在前、
		// MITE 16 条随后（`acq.java:61-90`：spider 80/1-2、zombie 100/1-4、skeleton 100/1-4、creeper 100/1-2、
		// slime 100/1-4、enderman 10/1-4、ghoul 10/1-1、wight 10/1-1、invisible_stalker 10/1-1、demon_spider 10/1-1、
		// hellhound 10/1-2、wood_spider 20/1-1、shadow 10/1-1、revenant 10/1-1、earth_elemental 10/1-1、
		// jelly 30/1-4、blob 30/1-4、ooze 20/1-4、pudding 30/1-4、clay_golem 50/1-1、bone_lord 5/1-1、phase_spider 5/1-4），
		// 抽取按「总权重 nextInt 后**依列表顺序**定位」（`mi.a`）⇒ 顺序不同则同一次 roll 选中不同生物。
		// 故 16 条 MITE 怪物的 addSpawn **不再即时注册**，统一在下面 `r196_vanilla_spawn_weights` 的同一
		// BiomeModification 内、紧接原版 6 条之后按 R196 顺序追加（环境表亦为 bat → vampire_bat → nightwing）。


		// R196 acq:61-74 亦规定**原版**生物权重/组大小（蜘蛛 80/1-2、僵尸/骷髅 100/1-4、苦力怕 100/1-2、
		// 史莱姆 100/1-4、末影人 10/1-4、羊/猪/鸡/牛 10/1-1、鱿鱼 10/4-4、蝙蝠 100/8-8）——现代默认不同，
		// 经 `MobSpawnSettingsContext.removeSpawnsOfEntityType + addSpawn` 接管（本版 `BiomeModifications`
		// 无顶层 `removeSpawn`）。
		BiomeModifications.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_vanilla_spawn_weights"))
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.foundInOverworld(),
						(context, modification) -> {
							net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns =
									modification.getMobSpawnSettings();
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.SPIDER, 80, 1, 2);
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.ZOMBIE, 100, 1, 4);
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.SKELETON, 100, 1, 4);
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.CREEPER, 100, 1, 2);
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.SLIME, 100, 1, 4);
							r196Spawn(spawns, MobCategory.MONSTER, net.minecraft.world.entity.EntityTypes.ENDERMAN, 10, 1, 4);
							// A-31：羊/猪/鸡/牛（`acq.java:61-64` = `K` 基表）不在此处全量注册 —— 见下方
							// `r196_base_creature_animals`：`ade/adh/acp/acw` 构造器 `this.K.clear()` 把这些群系的
							// CREATURE 表清空（Ocean/FrozenOcean/River/FrozenRiver/DesertRiver/JungleRiver/
							// SwampRiver/Beach/Desert/DesertHills），此处若用 foundInOverworld() 全量加会覆盖清空。
							r196Spawn(spawns, MobCategory.WATER_CREATURE, net.minecraft.world.entity.EntityTypes.SQUID, 10, 4, 4);
							r196Spawn(spawns, MobCategory.AMBIENT, net.minecraft.world.entity.EntityTypes.BAT, 100, 8, 8);
							// R196 `acq.java:61-90` 的 MITE 条目顺序（紧接原版 6 条之后，权重/组大小逐值对齐）
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.GHOUL, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.WIGHT, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.INVISIBLE_STALKER, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.DEMON_SPIDER, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.HELLHOUND, 10, 1, 2);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.WOOD_SPIDER, 20, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.SHADOW, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.REVENANT, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.EARTH_ELEMENTAL, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.JELLY, 30, 1, 4);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.BLOB, 30, 1, 4);   // R196 EntityBlob
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.OOZE, 20, 1, 4);   // R196 EntityOoze
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.PUDDING, 30, 1, 4);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.CLAY_GOLEM, 50, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.SKELETON_LORD, 5, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.PHASE_SPIDER, 5, 1, 4);
							r196Append(spawns, MobCategory.AMBIENT, MiteEntities.VAMPIRE_BAT, 20, 8, 8);
							r196Append(spawns, MobCategory.AMBIENT, MiteEntities.NIGHTWING, 4, 1, 4);
						});

		// A-31（2026-11-06，审计清单 A-31）：`acq` 基类构造器把四种基础动物（羊 `rz` / 猪 `ry` / 鸡 `rq` /
		// 牛 `rr`，各 10,1-1，见 `acq.java:61-64`）加进 `K`(CREATURE)；但下列群系子类构造器随后
		// `this.K.clear()`：`ade`(Ocean0/FrozenOcean10)、`adh`(River7/FrozenRiver11/DesertRiver23/
		// JungleRiver24/SwampRiver25)、`acp`(Beach16)、`acw`(Desert2/DesertHills17)。⇒ 这些群系的自然
		// CREATURE 表为空（怪物 `J`/水生 `L`/环境 `M` 不清）。端口此前用 foundInOverworld() 全量加四畜，
		// 与 REMOVALS 阶段的 clearSpawns 谁后生效取决于阶段顺序 —— 现改为**按群系排除后注册**，
		// 与阶段顺序无关，且保留 `r196_empty_creature_biomes` 清掉现代默认条目。
		BiomeModifications.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_base_creature_animals"))
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(
								MiteBiomeSource.key(MiteBiomeSampler.OCEAN),
								MiteBiomeSource.key(MiteBiomeSampler.FROZEN_OCEAN),
								MiteBiomeSource.key(MiteBiomeSampler.RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.FROZEN_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.DESERT_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.JUNGLE_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.SWAMP_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.BEACH),
								MiteBiomeSource.key(MiteBiomeSampler.DESERT),
								MiteBiomeSource.key(MiteBiomeSampler.DESERT_HILLS))),
						(context, modification) -> {
							net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns =
									modification.getMobSpawnSettings();
							r196Spawn(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.SHEEP, 10, 1, 1);
							r196Spawn(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.PIG, 10, 1, 1);
							r196Spawn(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.CHICKEN, 10, 1, 1);
							r196Spawn(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.COW, 10, 1, 1);
						});

		// R80：黑寡妇在丛林稀有出现（R196 `acq` 子类 `adc`(Jungle/JungleHills) `:11` = 10,1-1）
		BiomeModifications.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_jungle_spawns"))
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.JUNGLE),
								MiteBiomeSource.key(MiteBiomeSampler.JUNGLE_HILLS)),
						(context, modification) -> {
							net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns =
									modification.getMobSpawnSettings();
							// adc:9-11（Jungle/JungleHills，acq:29-30 确认 id 21/22）：Ozelot 10,1-1、Chicken 10,1-1、BlackWidowSpider 10,1-1
							r196Append(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.OCELOT, 10, 1, 1);
							r196Append(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.CHICKEN, 10, 1, 1);
							r196Append(spawns, MobCategory.MONSTER, MiteEntities.BLACK_WIDOW, 10, 1, 1);
						});

		// R196 逐群系覆写（`acq` 子类）——**按端口自身的 R196 群系身份**（`mite:<name>`，见
		// {@link MiteBiomeSource}）定位：端口主世界由 `mite:mite_overworld` + {@link MiteBiomeSource}
		// 承载，群系键为 `mite:*`，故不能使用原版群系标签/键（此前以现代标签/键选择，实际不生效）。
		BiomeModifications.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_biome_spawns"))
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.FOREST),
								MiteBiomeSource.key(MiteBiomeSampler.FOREST_HILLS)),
						(context, modification) -> {
							// acz:6（Forest/ForestHills）：Wolf 10,1-3
							r196Append(modification.getMobSpawnSettings(), MobCategory.CREATURE,
									net.minecraft.world.entity.EntityTypes.WOLF, 10, 1, 3);
						})
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.TAIGA),
								MiteBiomeSource.key(MiteBiomeSampler.TAIGA_HILLS)),
						(context, modification) -> {
							// adj:6-7（Taiga/TaigaHills）：Wolf 10,1-3、DireWolf 5,1-3
							net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns =
									modification.getMobSpawnSettings();
							r196Append(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.WOLF, 10, 1, 3);
							r196Append(spawns, MobCategory.CREATURE, MiteEntities.DIRE_WOLF, 5, 1, 3);
						})
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.SWAMPLAND)),
						(context, modification) -> {
							// adi:14（Swampland）：Slime 10,1-1
							r196Append(modification.getMobSpawnSettings(), MobCategory.MONSTER,
									net.minecraft.world.entity.EntityTypes.SLIME, 10, 1, 1);
						})
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.PLAINS)),
						(context, modification) -> {
							// adf:4（Plains）：EntityHorse 5,1-2
							r196Append(modification.getMobSpawnSettings(), MobCategory.CREATURE,
									net.minecraft.world.entity.EntityTypes.HORSE, 5, 1, 2);
						})
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.ADDITIONS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.ICE_PLAINS),
								MiteBiomeSource.key(MiteBiomeSampler.ICE_MOUNTAINS)),
						(context, modification) -> {
							// adb:6-7（Ice Plains/Ice Mountains）：Wolf 4,1-3、DireWolf 1,1-3
							net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns =
									modification.getMobSpawnSettings();
							r196Append(spawns, MobCategory.CREATURE, net.minecraft.world.entity.EntityTypes.WOLF, 4, 1, 3);
							r196Append(spawns, MobCategory.CREATURE, MiteEntities.DIRE_WOLF, 1, 1, 3);
						});


		// acw:6 / ade:4 / adh:4 / acp:4: K.clear(), never clear monsters/water/ambient.
		BiomeModifications.create(Identifier.fromNamespaceAndPath("mite", "r196_empty_creature_biomes"))
				.add(net.fabricmc.fabric.api.biome.v1.ModificationPhase.REMOVALS,
						BiomeSelectors.includeByKey(MiteBiomeSource.key(MiteBiomeSampler.DESERT),
								MiteBiomeSource.key(MiteBiomeSampler.DESERT_HILLS),
								MiteBiomeSource.key(MiteBiomeSampler.OCEAN),
								MiteBiomeSource.key(MiteBiomeSampler.FROZEN_OCEAN),
								MiteBiomeSource.key(MiteBiomeSampler.RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.FROZEN_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.BEACH),
								MiteBiomeSource.key(MiteBiomeSampler.DESERT_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.JUNGLE_RIVER),
								MiteBiomeSource.key(MiteBiomeSampler.SWAMP_RIVER)),
						(context, modification) -> modification.getMobSpawnSettings().clearSpawns(MobCategory.CREATURE));

		// 注：下界群系修改会遍历已删群系的未绑定 holder 而崩溃，暂不接入下界金矿生成
	}

	private static void spawn(MobCategory category, net.minecraft.world.entity.EntityType<?> type,
			int weight, int min, int max) {
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), category, type, weight, min, max);
	}

	/** R196 acq:61-90 条目：先移除该类型的现代默认条目，再按 R196 权重/组大小加入。 */
	private static void r196Spawn(
			net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns,
			MobCategory category, net.minecraft.world.entity.EntityType<?> type, int weight, int min, int max) {
		spawns.removeSpawnsOfEntityType(type);
		spawns.addSpawn(category, new net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData(
				type, net.minecraft.util.valueproviders.UniformInt.of(min, max)), weight);
	}

	/** R196 逐群系 {@code acq} 子类的 {@code K.add}/{@code J.add}：**追加**一条（不移除既有 R196 基础条目，故同类型可出现多条并累加权重）。 */
	private static void r196Append(
			net.fabricmc.fabric.api.biome.v1.BiomeModificationContext.MobSpawnSettingsContext spawns,
			MobCategory category, net.minecraft.world.entity.EntityType<?> type, int weight, int min, int max) {
		spawns.addSpawn(category, new net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData(
				type, net.minecraft.util.valueproviders.UniformInt.of(min, max)), weight);
	}
}
