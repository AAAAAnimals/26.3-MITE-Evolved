package com.mite.content;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * qu:25-124, specialized to rx's two tempt tasks. The second instance's actual start/stop
 * state is the taming gate. No item tags, offhand search or reducedTickDelay is used.
 * Navigation still uses the documented modern backend in MiteNavigatorFlags.findPath;
 * player bed coordinates and full selector scheduling are not claimed equivalent.
 */
public final class MiteOcelotTemptGoal extends Goal {
	private final Ocelot ocelot;
	private final Item food;
	private Player player;
	private double px, py, pz, pRotX, pRotY;
	private int calmDown;
	private boolean running;
	private boolean savedAvoidsWater;

	public MiteOcelotTemptGoal(Ocelot ocelot, Item food) {
		this.ocelot = ocelot;
		this.food = food;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)); // qu:21 mutex 3.
	}

	/** uf:82/1043-1055: raw server v, not the crouch-dependent eye position. Beds remain a boundary. */
	public static double playerRawY(Player player) {
		return player.getY() + (double) MiteBedRecovery.R196_EYE_HEIGHT;
	}

	/** nn.e(nn):1561-1574 server branch; rx:148 and qu:73/116 use raw-coordinate double squares. */
	public static double distanceSquared(Ocelot ocelot, Player player) {
		double dx = ocelot.getX() - player.getX();
		double dy = ocelot.getY() - playerRawY(player);
		double dz = ocelot.getZ() - player.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	private float distance(Player player) {
		// nn.d(nn):1527-1531 -> ls.c(float):14-15: round each delta before float arithmetic.
		float dx = (float) (this.ocelot.getX() - player.getX());
		float dy = (float) (this.ocelot.getY() - playerRawY(player));
		float dz = (float) (this.ocelot.getZ() - player.getZ());
		return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private boolean canPathTo(Player player) {
		int x = Mth.floor(player.getX()), z = Mth.floor(player.getZ());
		double footY = playerRawY(player) - (double) MiteBedRecovery.R196_EYE_HEIGHT;
		int truncated = (int) footY;
		if (footY < truncated && truncated - footY < 1.0E-4F) footY = truncated; // uf:1043-1048.
		int y = Mth.floor(footY + 1.0E-4F); // of:2309-2310: getFootBlockPosY adds epsilon after uf's foot snap.
		Path path = MiteNavigatorFlags.of(this.ocelot).findPath(x, y, z, 16);
		if (path == null) return false;
		Node end = path.getEndNode();
		return end != null && end.x == x && end.y == y && end.z == z; // og:1464-1471, not merely nonnull.
	}

	@Override
	public boolean canUse() {
		if (this.calmDown > 0) {
			--this.calmDown;
			return false;
		}
		if (!(this.ocelot.level() instanceof ServerLevel level)) return false;
		Player closest = null;
		double closestDistance = 0.0;
		for (Player candidate : level.players()) {
			double distance = this.distance(candidate);
			if (distance > 10.0) continue; // qu:43 is !(distance > 10), including its NaN behavior.
			if (W07R196GoalSupport.canSee(this.ocelot, candidate, true)) {
				if (candidate.getMainHandItem().is(this.food)) {
					if (candidate == this.player) distance -= 4.0;
					if (closest == null || distance < closestDistance) {
						closest = candidate;
						closestDistance = distance;
					}
				}
			} else if (candidate == this.player && this.canPathTo(candidate)) {
				// qu:56-61 deliberately does not recheck the old player's held item in this branch.
				distance += 4.0;
				if (closest == null || distance < closestDistance) {
					closest = candidate;
					closestDistance = distance;
				}
			}
		}
		this.player = closest;
		return this.player != null;
	}

	@Override
	public boolean canContinueToUse() {
		if (distanceSquared(this.ocelot, this.player) < 36.0) {
			double dx = this.player.getX() - this.px;
			double dy = playerRawY(this.player) - this.py;
			double dz = this.player.getZ() - this.pz;
			if (dx * dx + dy * dy + dz * dz > 0.010000000000000002) return false;
			if (Math.abs(this.player.getXRot() - this.pRotX) > 5.0
					|| Math.abs(this.player.getYRot() - this.pRotY) > 5.0) return false;
		} else {
			this.px = this.player.getX();
			this.py = playerRawY(this.player);
			this.pz = this.player.getZ();
		}
		this.pRotX = this.player.getXRot();
		this.pRotY = this.player.getYRot();
		return this.canUse();
	}

	@Override
	public void start() {
		this.px = this.player.getX();
		this.py = playerRawY(this.player);
		this.pz = this.player.getZ();
		this.running = true;
		MiteNavigatorFlags flags = MiteNavigatorFlags.of(this.ocelot);
		this.savedAvoidsWater = flags.avoidsWater();
		flags.setAvoidsWater(false);
	}

	@Override
	public void stop() {
		this.player = null;
		this.ocelot.getNavigation().stop();
		this.calmDown = 100; // qu:108: exact canUse invocation count, not 50 or a new wall-clock timer.
		this.running = false;
		MiteNavigatorFlags.of(this.ocelot).setAvoidsWater(this.savedAvoidsWater);
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true; // pt:97-99 ticks each running task every selector tick.
	}

	@Override
	public void tick() {
		this.ocelot.getLookControl().setLookAt(this.player, 30.0F, 40.0F); // qu:115, og.bp:839-840.
		if (distanceSquared(this.ocelot, this.player) < 6.25) this.ocelot.getNavigation().stop();
		else this.ocelot.getNavigation().moveTo(this.player, 0.6);
	}

	public boolean isRunning() {
		return this.running;
	}
}
