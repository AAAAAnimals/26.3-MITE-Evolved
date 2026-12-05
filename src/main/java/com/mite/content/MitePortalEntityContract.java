package com.mite.content;

/** R196 nn.setInPortal:2117-2129 state semantics, pending modern entity bridge. */
public final class MitePortalEntityContract {
	public record State(boolean insidePortal, int destinationDimension, int direction,
			int portalCooldown, boolean serverSide) { }

	private MitePortalEntityContract() { }

	private static final java.util.Map<net.minecraft.world.entity.Entity, Integer> ENTRY_DIRECTIONS =
			java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	/** nn:2121-2125 records prev-current before the host updates its per-tick inside flag. */
	public static void recordEntry(net.minecraft.world.entity.Entity entity, net.minecraft.world.level.block.Portal portal) {
		if (entity.level().isClientSide() || entity.getPortalCooldown() > 0) return;
		var processor = entity.portalProcess;
		if (processor == null || !processor.isSamePortal(portal) || !processor.isInsidePortalThisTick()) {
			ENTRY_DIRECTIONS.put(entity, directionFromMovement(entity.xOld - entity.getX(), entity.zOld - entity.getZ()));
		}
	}

	public static int savedDirection(net.minecraft.world.entity.Entity entity) {
		return ENTRY_DIRECTIONS.getOrDefault(entity, 0);
	}

	/** The canonical entity's current portal cooldown reset branch. */
	public static State enter(State state, int destinationDimension, double movementX, double movementZ) {
		if (state.portalCooldown() > 0) {
			return new State(state.insidePortal(), state.destinationDimension(), state.direction(),
					MitePortalContract.PORTAL_COOLDOWN, state.serverSide());
		}
		int direction = state.direction();
		if (state.serverSide() && !state.insidePortal()) {
			direction = directionFromMovement(movementX, movementZ);
		}
		return new State(true, destinationDimension, direction, state.portalCooldown(), state.serverSide());
	}

	/** Canonical r.a(double,double): dominant axis and sign, including zero boundaries. */
	public static int directionFromMovement(double x, double z) {
		if (Math.abs((float) x) > Math.abs((float) z)) return x > 0.0 ? 1 : 3;
		return z > 0.0 ? 2 : 0;
	}
}
