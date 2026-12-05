package com.mite.content;

import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;

/**
 * R196 {@code abw.getPredatorsWithinAABBForEntity:4446-4457}（对盒内每个实体调用 {@code og.preysUpon(prey)}）
 * 与各捕食者覆写的聚合（用于家畜 {@code EntityAIAvoidPotentialPredators}）。
 *
 * <p>canonical {@code preysUpon} 覆写：
 * <ul>
 *   <li>基类 {@code of:2381-2383} = false；</li>
 *   <li>{@code sf}（狼）{@code :576-579} = {@code !baby && !isTamed && entity instanceof rp}（任意真动物）；</li>
 *   <li>{@code tw}（僵尸）{@code :378-381} = {@code entity instanceof rp}；{@code EntityGhoul:103-106} 同（继承 {@code tw}）；</li>
 *   <li>{@code EntityArachnid:155-158}（蜘蛛）{@code = entity instanceof rq}（**仅鸡**）；</li>
 *   <li>{@code tq:38-41}（蠹虫）{@code = entity.isTrueAnimal() || entity instanceof ub}（真实动物或村民）；</li>
 *   <li>{@code EntityNightwing:53-56} = 玩家(非创造) || {@code isTrueAnimal} || 村民；{@code EntityVampireBat:53} 同族条件；</li>
 *   <li>{@code EntityCubic:118-121} = {@code attacksAnimals && isTrueAnimal || attacksVillagers && 村民}；</li>
 *   <li>{@code EntityEarthElemental:269-272} = 仅村民（对家畜恒 false）。</li>
 * </ul>
 *
 * <p><b>登记（适配）</b>：{@code rp}（真年龄动物）映射现代 {@code Animal}；{@code rq}（鸡）→ {@code Chicken}；
 * {@code isTrueAnimal} → {@code Animal && !EntityHellhound}（{@code nn:3096-3098}）；{@code ub} → {@code Villager}。
 * {@code sc}（对真动物）未定位到现代类，暂未纳入；{@code MiteHellhound extends Wolf}、{@code MiteDireWolf extends Wolf}
 * 同享狼判定（与 R196 惧狼/地狱犬可能略有差异，登记）。
 */
public final class MitePredation {
	private MitePredation() {
	}

	/** R196 {@code abw.getPredatorsWithinAABBForEntity:4446-4457}。 */
	public static List<LivingEntity> getPredatorsWithin(LivingEntity prey, AABB box) {
		return prey.level().getEntitiesOfClass(LivingEntity.class, box,
				candidate -> candidate != prey && preysUpon(candidate, prey));
	}

	/** 聚合 R196 {@code preysUpon}（对「家畜」猎物）。 */
	public static boolean preysUpon(Entity predator, LivingEntity prey) {
		// sf:576-579：未驯服、非幼年狼 → 任意 Animal。
		if (predator instanceof Wolf wolf) {
			return !wolf.isBaby() && !wolf.isTame() && prey instanceof Animal;
		}
		// tw:378-381 / EntityGhoul:103-106：僵尸族（含食尸鬼）→ 任意 Animal。
		if (predator instanceof Zombie) {
			return prey instanceof Animal;
		}
		// EntityArachnid:155-158：蜘蛛 → 仅鸡。
		if (predator instanceof Spider) {
			return prey instanceof Chicken;
		}
		// tq:38-41：蠹虫族 → 真动物或村民。
		if (predator instanceof Silverfish) {
			return isTrueAnimal(prey) || prey instanceof Villager;
		}
		// EntityNightwing:53-56。
		if (predator instanceof MiteNightwing) {
			// F5-07: EntityNightwing:54 also preys on non-creative players.
			return prey instanceof net.minecraft.world.entity.player.Player player && !player.isCreative()
					|| isTrueAnimal(prey) || prey instanceof Villager;
		}
		// F5-07: EntityEarthElemental:270 preys on villagers only.
		if (predator instanceof MiteEarthElemental) {
			return prey instanceof Villager;
		}
		// EntityVampireBat:47-50（含 feed_cooldown 门）。
		if (predator instanceof MiteVampireBat bat) {
			return bat.preysUpon(prey);
		}
		// R196 鱿鱼 `sc.java:163-179`：ua(玩家) 非创造且不在船/矿车、且玩家**在深水或深水上方**才捕食；
		// 其余活体走 `isTrueAnimal()`（`sc.java:174`）；蓝月夜不捕食（`sc.java:169-171`）。
		if (predator instanceof net.minecraft.world.entity.animal.squid.Squid squid) {
			if (mite$isBlueMoonNight(squid)) {
				return false;
			}

			if (prey instanceof net.minecraft.world.entity.player.Player player) {
				return !player.isCreative()
                        && (!(player.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat)
                            || !player.level().isBrightOutside())
                        && isInOrAboveDeepWater(player);
			}

			return isTrueAnimal(prey);
		}

		// EntityCubic:118-121。
		if (predator instanceof MiteGelatinousCube cube) {
			return cube.preysUpon(prey);
		}
		return false;
	}

	/** R196 {@code isTrueAnimal()} 映射：{@code nn.isTrueAnimal:3096-3098} = {@code instanceof rp}（= 现代 Animal）**除 EntityHellhound**。 */
	public static boolean isTrueAnimal(LivingEntity entity) {
		return entity instanceof Animal && !(entity instanceof MiteHellhound);
	}


	/** R196 `sc.java:169` / `abw.isBlueMoonNight`：蓝月夜。端口以 `MiteMoon.isBlueMoon(worldTime, true)` 等价。 */
	private static boolean mite$isBlueMoonNight(net.minecraft.world.entity.Entity entity) {
		return !entity.level().isClientSide()
				&& com.mite.content.MiteMoon.isBlueMoon(entity.level().getGameTime(), true);
	}

	/** Negation of sc.isAPlayerThatIsNotInOrAboveDeepWater, including its passenger guard. */
	public static boolean isInOrAboveDeepWater(net.minecraft.world.entity.player.Player player) {
        if (player.isPassenger()) return true;
        var level = player.level();
        var eye = net.minecraft.core.BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        if (level.getBlockState(eye).is(net.minecraft.world.level.block.Blocks.WATER)) return true;
        if (hasRestingBlock(player)) return false;
        for (int depth = 1; depth <= 2; depth++) {
            var probe = eye.below(depth);
            if (level.getBlockState(probe).is(net.minecraft.world.level.block.Blocks.WATER))
                return level.getBlockState(probe.below()).is(net.minecraft.world.level.block.Blocks.WATER);
        }
        return true;
    }

    /** nn.getBlockRestingOn3: only the existence of the selected collision bound is needed. */
    private static boolean hasRestingBlock(net.minecraft.world.entity.player.Player player) {
        if (!player.onGround() || player.isPassenger()) return false;
        var box = player.getBoundingBox();
        var context = net.minecraft.world.phys.shapes.CollisionContext.of(player);
        for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.ceil(box.maxX) - 1; x++) {
            for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.ceil(box.maxZ) - 1; z++) {
                for (int y = net.minecraft.util.Mth.floor(box.minY) - 1; y <= net.minecraft.util.Mth.ceil(box.maxY) - 1; y++) {
                    var pos = new net.minecraft.core.BlockPos(x, y, z);
                    var shape = player.level().getBlockState(pos).getCollisionShape(player.level(), pos, context);
                    if (!shape.isEmpty() && shape.bounds().maxY + y == box.minY) return true;
                }
            }
        }
        return false;
    }
}
