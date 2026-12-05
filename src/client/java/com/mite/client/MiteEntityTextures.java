package com.mite.client;

import net.minecraft.resources.Identifier;

/**
 * R196 实体贴图引用（O-196 · #15 批次 A）—— 全部指向 **R196 原包** 拷贝（O-173 逐字节拷入）。
 *
 * <p>canonical 贴图槽出处：{@code bhm.java:16-22}（骷髅族 5 槽）、{@code bhl.java:13-16}（蠹虫族 4 槽）、
 * {@code bga.java:15-17}（蝙蝠族 3 槽）、{@code bhz.java:22-25}（僵尸族 4 槽）；自发光 {@code bgm.java:29-38}。
 */
public final class MiteEntityTextures {
	private MiteEntityTextures() {
	}

	private static Identifier of(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	// bhm.java:18-20
	public static final Identifier SKELETON_LONGDEAD = of("textures/entity/skeleton/longdead.png");
	public static final Identifier SKELETON_LONGDEAD_GUARDIAN = of("textures/entity/skeleton/longdead_guardian.png");
	public static final Identifier SKELETON_LONGDEAD_GUARDIAN_GLOW = of("textures/entity/skeleton/longdead_guardian_glow.png");
	public static final Identifier SKELETON_BONE_LORD = of("textures/entity/skeleton/bone_lord.png");
	public static final Identifier SKELETON_BONE_LORD_GLOW = of("textures/entity/skeleton/bone_lord_glow.png");

	// bhl.java:17-19
	public static final Identifier SILVERFISH_NETHERSPAWN = of("textures/entity/silverfish/netherspawn.png");
	public static final Identifier SILVERFISH_COPPERSPINE = of("textures/entity/silverfish/copperspine.png");
	public static final Identifier SILVERFISH_HOARY = of("textures/entity/silverfish/hoary.png");

	// bga.java:18-19
	public static final Identifier BAT_VAMPIRE = of("textures/entity/bat/vampire.png");
	public static final Identifier BAT_VAMPIRE_GLOW = of("textures/entity/bat/vampire_glow.png");
	public static final Identifier BAT_NIGHTWING = of("textures/entity/bat/nightwing.png");
	public static final Identifier BAT_NIGHTWING_GLOW = of("textures/entity/bat/nightwing_glow.png");

	// bgl.java:46,49,53,71 —— 蜘蛛族 4 亚种（共用 ModelArachnid，仅贴图/体型不同）；glow = bgm.java:29-38
	public static final Identifier SPIDER_WOOD = of("textures/entity/spider/wood_spider.png");
	public static final Identifier SPIDER_WOOD_GLOW = of("textures/entity/spider/wood_spider_glow.png");
	public static final Identifier SPIDER_BLACK_WIDOW = of("textures/entity/spider/black_widow.png");
	public static final Identifier SPIDER_BLACK_WIDOW_GLOW = of("textures/entity/spider/black_widow_glow.png");
	public static final Identifier SPIDER_DEMON = of("textures/entity/spider/demon_spider.png");
	public static final Identifier SPIDER_DEMON_GLOW = of("textures/entity/spider/demon_spider_glow.png");
	public static final Identifier SPIDER_PHASE = of("textures/entity/spider/phase_spider.png");
	public static final Identifier SPIDER_PHASE_GLOW = of("textures/entity/spider/phase_spider_glow.png");

	// bgl.java:43,44,45,51 —— 亡灵潜行者族（共用 ModelInvisibleStalker；潜行者复用 wight 贴图 + 0.05 不透明度）
	public static final Identifier GHOUL = of("textures/entity/ghoul.png");
	public static final Identifier WIGHT = of("textures/entity/wight.png");
	public static final Identifier SHADOW = of("textures/entity/shadow.png");

	// bhz.java:25
	public static final Identifier ZOMBIE_REVENANT = of("textures/entity/zombie/revenant.png");
	public static final Identifier ZOMBIE_REVENANT_GLOW = of("textures/entity/zombie/revenant_glow.png");

	// RenderEarthElemental.java:2-11,32-43 —— 土元素/黏土傀儡 10 槽（bgl.java:55,68 同一渲染器）
	public static final Identifier EARTH_ELEMENTAL_STONE = of("textures/entity/earth_elemental/stone/earth_elemental_stone.png");
	public static final Identifier EARTH_ELEMENTAL_STONE_MAGMA = of("textures/entity/earth_elemental/stone/earth_elemental_stone_magma.png");
	public static final Identifier EARTH_ELEMENTAL_OBSIDIAN = of("textures/entity/earth_elemental/obsidian/earth_elemental_obsidian.png");
	public static final Identifier EARTH_ELEMENTAL_OBSIDIAN_MAGMA = of("textures/entity/earth_elemental/obsidian/earth_elemental_obsidian_magma.png");
	public static final Identifier EARTH_ELEMENTAL_NETHERRACK = of("textures/entity/earth_elemental/netherrack/earth_elemental_netherrack.png");
	public static final Identifier EARTH_ELEMENTAL_NETHERRACK_MAGMA = of("textures/entity/earth_elemental/netherrack/earth_elemental_netherrack_magma.png");
	public static final Identifier EARTH_ELEMENTAL_END_STONE = of("textures/entity/earth_elemental/end_stone/earth_elemental_end_stone.png");
	public static final Identifier EARTH_ELEMENTAL_END_STONE_MAGMA = of("textures/entity/earth_elemental/end_stone/earth_elemental_end_stone_magma.png");
	public static final Identifier EARTH_ELEMENTAL_CLAY = of("textures/entity/earth_elemental/clay/earth_elemental_clay.png");
	public static final Identifier EARTH_ELEMENTAL_CLAY_HARDENED = of("textures/entity/earth_elemental/clay/earth_elemental_clay_hardened.png");

	// RenderEarthElemental.java:19-27 第三参 glow_path + bgm.java:26-37 的 `_glow.png` 推导
	public static final Identifier EARTH_ELEMENTAL_GLOW = of("textures/entity/earth_elemental/earth_elemental_glow.png");
	public static final Identifier EARTH_ELEMENTAL_MAGMA_GLOW = of("textures/entity/earth_elemental/earth_elemental_magma_glow.png");

	// RenderFireElemental.java:10 —— 原包无 fire_elemental_glow.png（bgm.java:33 存在性检查 ⇒ 无 glow 层）
	public static final Identifier FIRE_ELEMENTAL = of("textures/entity/fire_elemental.png");

	// RenderGelatinousCube.java:4-8,16-23 —— 凝胶立方体族 5 槽（bgl.java:56-59,72）
	// slime.png 取自 1.6.4-MITE.jar（MITE 资源包内无该文件；两处均为 R196 原包）
	public static final Identifier SLIME = of("textures/entity/slime/slime.png");
	public static final Identifier SLIME_JELLY = of("textures/entity/slime/jelly.png");
	public static final Identifier SLIME_BLOB = of("textures/entity/slime/blob.png");
	public static final Identifier SLIME_OOZE = of("textures/entity/slime/ooze.png");
	public static final Identifier SLIME_PUDDING = of("textures/entity/slime/pudding.png");

	// bgk.java:16-18 `setTexture(0, "textures/entity/enderman/enderman")` + bgm.java:29-38 的 `_glow.png` 推导
	public static final Identifier ENDERMAN_GLOW = of("textures/entity/enderman/enderman_glow.png");
}
