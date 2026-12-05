package com.mite.content;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.AABB;

/** Contact and prey-query branches of of.bj/ro.n/abw.getClosestPrey, shared by owned bat subclasses. */
public final class W07R196BatPredation {
	private W07R196BatPredation() { }

	/** ro.sound_cooldown is transient and deliberately absent from NBT. */
	public static final class State {
		private int soundCooldown;
		public void afterBaseTick() { if (soundCooldown > 0) soundCooldown--; }
		public void onContact(Mob bat) {
			if (soundCooldown <= 0) {
				// R196 1015 is bat takeoff; the semantic host event is 1025, not host 1015.
				bat.level().levelEvent(null, 1025, new BlockPos((int) bat.getX(), (int) bat.getY(), (int) bat.getZ()), 0);
				soundCooldown = bat.getRandom().nextInt(31) + 30;
			}
		}
	}

	/** nn.M=false; of.M=not removed && health>0; ro.M=false; rs.M=no rider; sq/st.M=true. */
	public static boolean canBePushed(Entity entity) {
		if (entity instanceof Bat) return false;
		if (entity instanceof AbstractHorse) return entity.getFirstPassenger() == null;
		if (entity instanceof LivingEntity living) return !living.isRemoved() && living.getHealth() > 0.0F;
		return entity instanceof AbstractBoat || entity instanceof AbstractMinecart;
	}

	/** EntityVampireBat/EntityNightwing: E.c().scaleXZ(.5), preserving center/half-width order. */
	public static AABB halfXZ(AABB box) {
		double centerX = (box.minX + box.maxX) * 0.5, centerZ = (box.minZ + box.maxZ) * 0.5;
		return new AABB(centerX + (box.minX - centerX) * 0.5, box.minY,
				centerZ + (box.minZ - centerZ) * 0.5, centerX + (box.maxX - centerX) * 0.5,
				box.maxY, centerZ + (box.maxZ - centerZ) * 0.5);
	}

	/**
	 * aci:79-97, prepared for a restored outer spawn invocation. The boolean is that invocation's
	 * single world.nextBoolean (aci:125/311), never a per-chunk/per-candidate draw or a cached guess.
	 * Current modern outer spawning does not supply it, so this helper is deliberately not wired there.
	 */
	public static float tryHangFromCeiling(net.minecraft.server.level.ServerLevel world, Bat bat,
			boolean tryToHang, int x, int y, int z, float posX, float posY, float posZ) {
		if (!tryToHang) return posY;
		MiteBatHanging hanging = (MiteBatHanging) bat;
		int dy = 0;
		while (++dy < 16) {
			if (!world.isEmptyBlock(new BlockPos(x, y + dy, z))) {
				if (hanging.mite$canHangFromBlock(x, y + dy, z)) {
					// int-float-float first, then widen to double, as in aci:86.
					bat.setPosRaw(posX, y + dy - bat.getBbHeight() - 0.01F, posZ);
					hanging.mite$setBlockHangingFromY(y + dy);
					bat.setResting(true); // invokes ro.setHangingPosition before returning posY.
					hanging.mite$setInitialHangAttempted();
					posY = (float) bat.getY();
				}
				break; // first non-air always terminates, including rejected supports.
			}
		}
		return posY;
	}

	/** abw:5046-5069: AABB range, health/predation/sight before float distance; no spherical range gate. */
	public static LivingEntity closestPrey(Mob bat, Predicate<LivingEntity> preysUpon) {
		LivingEntity closest = null;
		float closestDistance = 0.0F;
		for (LivingEntity candidate : bat.level().getEntitiesOfClass(LivingEntity.class,
				bat.getBoundingBox().inflate(32.0), entity -> true)) {
			if (candidate.isRemoved() || candidate.getHealth() <= 0.0F || !preysUpon.test(candidate)
					|| !bat.getSensing().hasLineOfSight(candidate)) continue;
			float dx = (float) (bat.getX() - candidate.getX());
			float dy = (float) (bat.getY() - candidate.getY());
			float dz = (float) (bat.getZ() - candidate.getZ());
			float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (closest == null || distance < closestDistance) { closest = candidate; closestDistance = distance; }
		}
		return closest;
	}
}
