package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** ang.a and nn.getBlockRestingOn3: slow, unforced side contact causes no damage. */
public final class MiteCactusContact {
	private MiteCactusContact() {}
	public static boolean canHarm(Level level, LivingEntity entity) {
		// R196 nn:1667 `damage_source.isCactus() && !this.canBeDamagedByCacti()`（EntityCubic:469-472 = false，**全族**：
		// 原版史莱姆/Jelly/Blob/Ooze/Pudding/岩浆怪 tl）。
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob) return false;
		if (entity.getDeltaMovement().length() > 0.2F) return true;
		if (standingOnCactus(level, entity)) return true;
		if (((MiteCactusContactState)entity).mite$collidedWithEntities()) return true;
		return !level.noBlockCollision(entity, entity.getBoundingBox());
	}
	private static boolean standingOnCactus(Level level, LivingEntity entity) {
		if (!entity.onGround() || entity.isPassenger()) return false;
		AABB box = entity.getBoundingBox();
		BlockPos selected = null;
		double highest = 0.0, closest = 0.0;
		CollisionContext context = CollisionContext.of(entity);
		for (int x = Mth.floor(box.minX); x <= Mth.ceil(box.maxX) - 1; x++) {
			for (int z = Mth.floor(box.minZ); z <= Mth.ceil(box.maxZ) - 1; z++) {
				for (int y = Mth.floor(box.minY) - 1; y <= Mth.ceil(box.maxY) - 1; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
					if (shape.isEmpty()) continue;
					double top = shape.bounds().maxY + y;
					if (top != box.minY) continue;
					double dx = x + 0.5 - entity.getX(), dz = z + 0.5 - entity.getZ();
					double distance = dx * dx + dz * dz;
					if (selected == null || top > highest || top == highest && distance < closest) {
						selected = pos;
						highest = top;
						closest = distance;
					}
				}
			}
		}
		return selected != null && level.getBlockState(selected).is(Blocks.CACTUS);
	}
}
