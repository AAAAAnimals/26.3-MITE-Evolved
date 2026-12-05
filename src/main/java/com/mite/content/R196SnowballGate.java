package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;

/** R196 canTakeDamageFromPlayerThrownSnowballs() overrides (td/rq/EntityWoodSpider/EntityCubic/EntityFireElemental/EntityNetherspawn). */
public final class R196SnowballGate {
	private R196SnowballGate() { }

	public static boolean canTakePlayerSnowball(Entity entity) {
		return entity instanceof Blaze
				|| entity instanceof MiteFireElemental
				|| entity instanceof Chicken
				|| entity instanceof MiteWoodSpider
				|| entity instanceof MiteNetherspawn
				|| entity instanceof AbstractCubeMob && !(entity instanceof MiteOoze) && !(entity instanceof MitePudding);
	}
}
