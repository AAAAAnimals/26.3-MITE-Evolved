package com.mite.mixin;

import com.mite.content.MiteEntities;
import com.mite.content.MiteWorldGenSpawning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F-0261: installs the missing modern placement metadata without adding a
 * second species/light RNG gate.  Species rules remain in post-create checks.
 */
@Mixin(SpawnPlacements.class)
public abstract class R196SpawnPlacementsMixin {
	@Invoker("register")
	private static <T extends Mob> void mite$register(EntityType<T> type,
			SpawnPlacementType placementType, Heightmap.Types heightmap,
			SpawnPlacements.SpawnPredicate<T> predicate) {
		throw new AssertionError("mixin invoker");
	}

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void mite$registerR196Placements(CallbackInfo ci) {
		mite$registerType(MiteEntities.EARTH_ELEMENTAL);
		mite$registerType(MiteEntities.CLAY_GOLEM);
		mite$registerType(MiteEntities.FIRE_ELEMENTAL);
		mite$registerType(MiteEntities.JELLY);
		mite$registerType(MiteEntities.BLOB);
		mite$registerType(MiteEntities.OOZE);
		mite$registerType(MiteEntities.PUDDING);
		// 2026-11-12：吸血蝙蝠/夜翼/巨型吸血蝙蝠均是 R196 ro 子类，自然（AMBIENT）生成必须走
		// ro.getCanSpawnHere:317-347（主世界 y>=63 拒绝 + 亮度/万圣节门），宿主此前未登记 ⇒ 无任何门、可刷在地表。
		// 复用已忠实化的 Bat.checkBatSpawnRules（R196BatSpawnRulesMixin）；夜翼另加 MITE 日照门（同 canR196MobSpawn:461）。
		mite$registerBat(MiteEntities.VAMPIRE_BAT);
		mite$registerBat(MiteEntities.GIANT_VAMPIRE_BAT);
		mite$registerBat(MiteEntities.NIGHTWING);
		// 2026-11-12 全模组刷怪审计：恐狼（R196 EntityDireWolf extends sf extends oq extends rp）在
		// 针叶林/冰原 CREATURE 表（adj:7 / adb:7），宿主未登记 ⇒ 默认谓词恒真（任意方块、黑暗处都可刷）。
		// rp.getCanSpawnHere:217-225 非地狱犬分支：脚下方块 == 草方块(aqz.z) && 原始亮度 abw.m(x,y,z) > 8
		// （abw:1354 = chunk.c(x,y,z,0) 不减天空变暗）== 宿主 Animal.checkAnimalSpawnRules（grass_block + rawBrightness(pos,0)>8）。
		mite$register(MiteEntities.DIRE_WOLF, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			net.minecraft.world.entity.animal.Animal::checkAnimalSpawnRules);
	}

	@Unique
	@SuppressWarnings("unchecked")
	private static <T extends Mob> void mite$registerBat(EntityType<T> type) {
		mite$register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			(type1, level, reason, pos, random) -> {
				if (type1 == MiteEntities.NIGHTWING && level instanceof net.minecraft.server.level.ServerLevel server
						&& com.mite.content.MiteShadowSunlight.isInSunlight(server, pos)) return false;
				return net.minecraft.world.entity.ambient.Bat.checkBatSpawnRules(
					(EntityType<net.minecraft.world.entity.ambient.Bat>) (EntityType<?>) type1, level, reason, pos, random);
			});
	}

	@Unique
	private static <T extends Mob> void mite$registerType(EntityType<T> type) {
		mite$register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			(type1, level, reason, pos, random) -> mite$position(type1, level, pos));
	}

	@Unique
	private static boolean mite$position(EntityType<?> type, ServerLevelAccessor level, BlockPos pos) {
		MiteWorldGenSpawning.Type category = switch (type.getCategory()) {
			case MONSTER -> MiteWorldGenSpawning.Type.MONSTER;
			case CREATURE -> MiteWorldGenSpawning.Type.ANIMAL;
			case AMBIENT -> MiteWorldGenSpawning.Type.AMBIENT;
			case WATER_CREATURE -> MiteWorldGenSpawning.Type.AQUATIC;
			default -> null;
		};
		return category == null || MiteWorldGenSpawning.canCreatureTypeSpawnAtLocation(category,
				level, pos.getX(), pos.getY(), pos.getZ(), false, null);
	}
}
