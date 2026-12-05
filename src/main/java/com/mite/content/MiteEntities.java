package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;

/** MITE 生物注册。当前：木蜘蛛、食尸鬼、影子潜伏者、地狱苦力怕、地狱犬。 */
public final class MiteEntities {
	private MiteEntities() {
	}

	private static ResourceKey<EntityType<?>> key(String path) {
		return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("mite", path));
	}

	private static <T extends Entity> EntityType<T> reg(ResourceKey<EntityType<?>> k,
			EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, k, builder.build(k));
	}

	public static final EntityType<MiteWoodSpider> WOOD_SPIDER = reg(key("wood_spider"),
			EntityType.Builder.of(MiteWoodSpider::new, MobCategory.MONSTER).sized(1.4F * 0.6F, 0.9F * 0.6F));
	public static final EntityType<MiteGhoul> GHOUL = reg(key("ghoul"),
			EntityType.Builder.of(MiteGhoul::new, MobCategory.MONSTER).sized(0.6F, 1.95F));
	public static final EntityType<MiteShadow> SHADOW = reg(key("shadow"),
			// R196 EntityShadow.isHarmedByFire/Lava:133-139 = false → .fireImmune()
			EntityType.Builder.of(MiteShadow::new, MobCategory.MONSTER).sized(0.6F, 2.9F).fireImmune());
	public static final EntityType<MiteInfernalCreeper> INFERNAL_CREEPER = reg(key("infernal_creeper"),
			EntityType.Builder.of(MiteInfernalCreeper::new, MobCategory.MONSTER).sized(0.6F, 1.7F).fireImmune());
	public static final EntityType<MiteLongdead> LONGDEAD = reg(key("longdead"),
			EntityType.Builder.of(MiteLongdead::new, MobCategory.MONSTER).sized(0.6F, 1.99F));
	public static final EntityType<MiteLongdeadGuardian> LONGDEAD_GUARDIAN = reg(key("longdead_guardian"),
			EntityType.Builder.of(MiteLongdeadGuardian::new, MobCategory.MONSTER).sized(0.6F, 1.99F));
	public static final EntityType<MiteClayGolem> CLAY_GOLEM = reg(key("clay_golem"),
			// R196 EntityClayGolem 继承 EntityEarthElemental.isHarmedByFire/Lava:325-331 = false → .fireImmune()
			EntityType.Builder.of(MiteClayGolem::new, MobCategory.MONSTER).sized(1.4F, 2.9F).fireImmune());
	public static final EntityType<MiteDireWolf> DIRE_WOLF = reg(key("dire_wolf"),
			EntityType.Builder.of(MiteDireWolf::new, MobCategory.CREATURE).sized(0.6F, 0.8F));
	public static final EntityType<MiteHellhound> HELLHOUND = reg(key("hellhound"),
			// canonical EntityHellhound:4 a(0.6F, 0.8F) —— 0.8F 而非 0.85F（普通狼 sf:15 是 0.7F×0.8F）
			EntityType.Builder.of(MiteHellhound::new, MobCategory.CREATURE).sized(0.6F, 0.8F).fireImmune());
	public static final EntityType<MiteBlackWidow> BLACK_WIDOW = reg(key("black_widow"),
			EntityType.Builder.of(MiteBlackWidow::new, MobCategory.MONSTER).sized(1.4F * 0.6F, 0.9F * 0.6F));
	public static final EntityType<MiteDemonSpider> DEMON_SPIDER = reg(key("demon_spider"),
			EntityType.Builder.of(MiteDemonSpider::new, MobCategory.MONSTER).sized(1.4F, 0.9F).fireImmune());
	public static final EntityType<MiteGiantVampireBat> GIANT_VAMPIRE_BAT = reg(key("giant_vampire_bat"),
			EntityType.Builder.of(MiteGiantVampireBat::new, MobCategory.AMBIENT).sized(1.0F, 1.8F));
	public static final EntityType<MiteHoarySilverfish> HOARY_SILVERFISH = reg(key("hoary_silverfish"),
			EntityType.Builder.of(MiteHoarySilverfish::new, MobCategory.MONSTER).sized(0.4F, 0.3F));
	public static final EntityType<MiteCopperspine> COPPERSPINE = reg(key("copperspine"),
			EntityType.Builder.of(MiteCopperspine::new, MobCategory.MONSTER).sized(0.4F, 0.3F));
	public static final EntityType<MiteNetherspawn> NETHERSPAWN = reg(key("netherspawn"),
			EntityType.Builder.of(MiteNetherspawn::new, MobCategory.MONSTER).sized(0.4F, 0.3F).fireImmune());
	public static final EntityType<MitePhaseSpider> PHASE_SPIDER = reg(key("phase_spider"),
			EntityType.Builder.of(MitePhaseSpider::new, MobCategory.MONSTER).sized(1.4F * 0.6F, 0.9F * 0.6F));
	public static final EntityType<MiteSkeletonLord> SKELETON_LORD = reg(key("skeleton_lord"),
			EntityType.Builder.of(MiteSkeletonLord::new, MobCategory.MONSTER).sized(0.6F, 1.99F));
	/**
	 * A-259/A-263：立方体家族的<b>基础</b>物理宽高。canonical {@code EntityCubic.setSize:42} 是
	 * {@code this.a(0.5F * size, 0.5F * size)}（宽高都是 {@code 0.5 * size}），而 26.3 的
	 * {@code AbstractCubeMob.getDefaultDimensions} 是 {@code type.getDimensions().scale(size)}
	 * ⇒ 注册值必须写 {@code 0.5} 才能得到 canonical 的 {@code 0.5 * size}。
	 *
	 * <p>此前沿用原版史莱姆的注册值 {@code 0.52}（{@code EntityType.SLIME} 的 {@code sized(0.52F,0.52F)}），
	 * 导致 ① 碰撞/渲染体宽高为 canonical 的 1.04 倍（A-263）；② 分裂子体水平偏移取
	 * {@code getDimensions(pose).width() / 2}（{@code AbstractCubeMob.java:191}）= {@code 0.26 * size}，
	 * 而 canonical {@code EntityCubic:287-288} 是 {@code (i % 2 - 0.5F) * size / 4.0F} = {@code 0.25 * size}（A-259）。
	 * 改成 0.5 后两者同时归位。
	 */
	private static final float CUBE_BASE_SIZE = 0.5F;

	public static final EntityType<MiteJelly> JELLY = reg(key("jelly"),
			EntityType.Builder.of(MiteJelly::new, MobCategory.MONSTER).sized(CUBE_BASE_SIZE, CUBE_BASE_SIZE));
	public static final EntityType<MiteVampireBat> VAMPIRE_BAT = reg(key("vampire_bat"),
			EntityType.Builder.of(MiteVampireBat::new, MobCategory.AMBIENT).sized(0.5F, 0.9F));
	public static final EntityType<MiteNightwing> NIGHTWING = reg(key("nightwing"),
			// R196 EntityNightwing.isHarmedByFire/Lava():84-92 = false → 现代 .fireImmune()
			//（isImmuneTo 已阻挡其伤害，此处补齐「不着火/不受熔岩」语义）。
			EntityType.Builder.of(MiteNightwing::new, MobCategory.AMBIENT).sized(0.5F, 0.9F).fireImmune());
	public static final EntityType<MiteEarthElemental> EARTH_ELEMENTAL = reg(key("earth_elemental"),
			// R196 EntityEarthElemental.isHarmedByFire/Lava:325-331 = false → .fireImmune()
			EntityType.Builder.of(MiteEarthElemental::new, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune());
	public static final EntityType<MiteWight> WIGHT = reg(key("wight"),
			EntityType.Builder.of(MiteWight::new, MobCategory.MONSTER).sized(0.6F, 1.95F));
	public static final EntityType<MiteInvisibleStalker> INVISIBLE_STALKER = reg(key("invisible_stalker"),
			EntityType.Builder.of(MiteInvisibleStalker::new, MobCategory.MONSTER).sized(0.6F, 1.8F));
	public static final EntityType<MiteAncientSkeletonLord> ANCIENT_SKELETON_LORD = reg(key("ancient_skeleton_lord"),
			EntityType.Builder.of(MiteAncientSkeletonLord::new, MobCategory.MONSTER).sized(0.6F, 1.99F));
	public static final EntityType<MiteFireElemental> FIRE_ELEMENTAL = reg(key("fire_elemental"),
			EntityType.Builder.of(MiteFireElemental::new, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune());
	public static final EntityType<MiteRevenant> REVENANT = reg(key("revenant"),
			EntityType.Builder.of(MiteRevenant::new, MobCategory.MONSTER).sized(0.6F, 1.95F));
	public static final EntityType<MiteBlob> BLOB = reg(key("blob"),
			EntityType.Builder.of(MiteBlob::new, MobCategory.MONSTER).sized(CUBE_BASE_SIZE, CUBE_BASE_SIZE));
	public static final EntityType<MiteOoze> OOZE = reg(key("ooze"),
			EntityType.Builder.of(MiteOoze::new, MobCategory.MONSTER).sized(CUBE_BASE_SIZE, CUBE_BASE_SIZE));
	public static final EntityType<MitePudding> PUDDING = reg(key("pudding"),
			EntityType.Builder.of(MitePudding::new, MobCategory.MONSTER).sized(CUBE_BASE_SIZE, CUBE_BASE_SIZE));
	public static final EntityType<MiteThrownWeb> THROWN_WEB = reg(key("thrown_web"),
			EntityType.Builder.<MiteThrownWeb>of(MiteThrownWeb::new, MobCategory.MISC)
					.noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));
	/** R196 {@code EntityBrick}（投掷砖/地狱砖）——工单 #40 §C。 */
	public static final EntityType<MiteThrownBrick> THROWN_BRICK = reg(key("thrown_brick"),
			EntityType.Builder.<MiteThrownBrick>of(MiteThrownBrick::new, MobCategory.MISC)
					.noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));
	/** R196 {@code EntityGelatinousSphere}（投掷凝胶球，5 子类型）——工单 #40 §C。 */
	public static final EntityType<MiteThrownGelatinousSphere> THROWN_GELATINOUS_SPHERE = reg(
			key("thrown_gelatinous_sphere"),
			EntityType.Builder.<MiteThrownGelatinousSphere>of(MiteThrownGelatinousSphere::new, MobCategory.MISC)
					.noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));

	public static void register() {
		attribute(WOOD_SPIDER, MiteWoodSpider.createAttributes());
		attribute(GHOUL, MiteGhoul.createAttributes());
		attribute(SHADOW, MiteShadow.createAttributes());
		attribute(INFERNAL_CREEPER, MiteInfernalCreeper.createAttributes());
		attribute(HELLHOUND, MiteHellhound.createAttributes());
		attribute(DIRE_WOLF, MiteDireWolf.createAttributes());
		attribute(CLAY_GOLEM, MiteClayGolem.createAttributes());
		attribute(LONGDEAD, MiteLongdead.createAttributes());
		attribute(LONGDEAD_GUARDIAN, MiteLongdeadGuardian.createAttributes());
		attribute(BLACK_WIDOW, MiteBlackWidow.createAttributes());
		attribute(DEMON_SPIDER, MiteDemonSpider.createAttributes());
		attribute(GIANT_VAMPIRE_BAT, MiteGiantVampireBat.createAttributes());
		attribute(HOARY_SILVERFISH, MiteHoarySilverfish.createAttributes());
		attribute(COPPERSPINE, MiteCopperspine.createAttributes());
		attribute(NETHERSPAWN, MiteNetherspawn.createAttributes());
		attribute(PHASE_SPIDER, MitePhaseSpider.createAttributes());
		attribute(SKELETON_LORD, MiteSkeletonLord.createAttributes());
		attribute(JELLY, MiteJelly.createAttributes());
		attribute(VAMPIRE_BAT, MiteVampireBat.createAttributes());
		attribute(NIGHTWING, MiteNightwing.createAttributes());
		attribute(EARTH_ELEMENTAL, MiteEarthElemental.createAttributes());
		attribute(WIGHT, MiteWight.createAttributes());
		attribute(INVISIBLE_STALKER, MiteInvisibleStalker.createAttributes());
		attribute(ANCIENT_SKELETON_LORD, MiteAncientSkeletonLord.createAttributes());
		attribute(FIRE_ELEMENTAL, MiteFireElemental.createAttributes());
		attribute(REVENANT, MiteRevenant.createAttributes());
		attribute(BLOB, MiteBlob.createAttributes());
		attribute(OOZE, MiteOoze.createAttributes());
		attribute(PUDDING, MitePudding.createAttributes());

		spawnEgg("wood_spider", WOOD_SPIDER);
		spawnEgg("ghoul", GHOUL);
		spawnEgg("shadow", SHADOW);
		spawnEgg("infernal_creeper", INFERNAL_CREEPER);
		spawnEgg("hellhound", HELLHOUND);
		spawnEgg("dire_wolf", DIRE_WOLF);
		spawnEgg("black_widow", BLACK_WIDOW);
		spawnEgg("demon_spider", DEMON_SPIDER);
		spawnEgg("giant_vampire_bat", GIANT_VAMPIRE_BAT);
		spawnEgg("hoary_silverfish", HOARY_SILVERFISH);
		spawnEgg("copperspine", COPPERSPINE);
		spawnEgg("phase_spider", PHASE_SPIDER);
		spawnEgg("skeleton_lord", SKELETON_LORD);
		spawnEgg("jelly", JELLY);
		spawnEgg("vampire_bat", VAMPIRE_BAT);
		spawnEgg("nightwing", NIGHTWING);
		spawnEgg("earth_elemental", EARTH_ELEMENTAL);
		spawnEgg("wight", WIGHT);
		spawnEgg("invisible_stalker", INVISIBLE_STALKER);
		spawnEgg("ancient_skeleton_lord", ANCIENT_SKELETON_LORD);
		spawnEgg("fire_elemental", FIRE_ELEMENTAL);
		spawnEgg("revenant", REVENANT);
		spawnEgg("blob", BLOB);
		spawnEgg("ooze", OOZE);
		spawnEgg("pudding", PUDDING);
		// nt:224-225,227,230: entities already registered; restore their missing egg items.
		spawnEgg("longdead", LONGDEAD);
		spawnEgg("longdead_guardian", LONGDEAD_GUARDIAN);
		spawnEgg("netherspawn", NETHERSPAWN);
		spawnEgg("clay_golem", CLAY_GOLEM);

		// canonical ze:45-48（nt:17-21 的 id→Class 表 + isAssignableFrom）的蛋→父体资格门。
		// 机械扫描 canonical `nt.java` 注册表 + 各实体类声明后，**可繁殖**实体中的父子关系只有两条：
		//   sf(Wolf id95) ⊇ EntityDireWolf / EntityHellhound；rr(Cow id92) ⊇ rw(MushroomCow id96)。
		// （其余 MITE 子类关系 —— 黑寡妇⊃木蜘蛛、巨型蝙蝠⊃蝙蝠、守尸⊃尸、粘土傀儡⊃土元素、上古骨王⊃骨王、
		//   幻影蜘蛛⊃木蜘蛛 —— 皆为**非 AgeableMob 的怪物**，不参与蛋→幼体路径。）
		// 现代 26.3：MiteDireWolf/MiteHellhound 仍 extends Wolf（可类比较），但 Cow/MushroomCow 为**并列**
		// （皆 extends AbstractCow）⇒ 只能显式登记。
		MiteEggGate.acceptAlso(net.minecraft.world.entity.EntityTypes.WOLF, DIRE_WOLF, HELLHOUND);
		MiteEggGate.acceptAlso(net.minecraft.world.entity.EntityTypes.COW,
				net.minecraft.world.entity.EntityTypes.MOOSHROOM);
	}

	private static void attribute(EntityType<? extends net.minecraft.world.entity.LivingEntity> type,
			AttributeSupplier.Builder builder) {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(type, builder);
	}

	public static final java.util.Map<String, Item> SPAWN_EGGS = new java.util.LinkedHashMap<>();

	/** Components are bound after data loading, not during item registration. */
	public static void validateSpawnEggs() {
		for (var entry : SPAWN_EGGS.entrySet()) {
			var type = net.minecraft.world.item.SpawnEggItem.getType(new net.minecraft.world.item.ItemStack(entry.getValue()));
			var expected = Identifier.fromNamespaceAndPath("mite", entry.getKey());
			if (!(entry.getValue() instanceof net.minecraft.world.item.SpawnEggItem)
					|| type == null || !expected.equals(BuiltInRegistries.ENTITY_TYPE.getKey(type))) {
				throw new IllegalStateException("Unbound or mismatched spawn egg: " + expected);
			}
		}
	}

	private static void spawnEgg(String name, EntityType<?> type) {
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM,
				Identifier.fromNamespaceAndPath("mite", name + "_spawn_egg"));
		Item egg = new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(eggKey).stacksTo(16).spawnEgg(type));
		Registry.register(BuiltInRegistries.ITEM, eggKey, egg);
		// Entity registration precedes items; item components are finalized later by Minecraft.
		if (BuiltInRegistries.ENTITY_TYPE.getKey(type) == null) {
			throw new IllegalStateException("Invalid spawn egg entity: " + name);
		}
		SPAWN_EGGS.put(name, egg);
	}
}
