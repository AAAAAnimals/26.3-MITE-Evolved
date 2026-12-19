package com.mite.content;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Method-level ports of qd, px(player branch), qx/re(false,false) and rh's non-intensive search. */
public final class W07R196GoalSupport {
	private W07R196GoalSupport() { }

	/** rg:5-35 keeps standard and ignore-leaves results separate until og.l_:199. */
	private static final Map<Mob, VisionCache> VISION = new WeakHashMap<>();
	private static final Map<Witch, LivingEntity> WITCH_RETARGET = new WeakHashMap<>();
	private static final java.util.Set<Witch> WITCH_AI_ASSIGNMENT =
			java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
	private static final class VisionCache {
		final Map<Entity, Boolean> standard = new HashMap<>();
		final Map<Entity, Boolean> ignoreLeaves = new HashMap<>();
	}

	public static void clearVisionCache(Mob observer) {
		if (observer.level().isClientSide()) return; // No client target AI populates these maps.
		VisionCache cache = VISION.get(observer);
		if (cache != null) { cache.standard.clear(); cache.ignoreLeaves.clear(); }
	}

	/** of.canSeeEntity:2223-2237 calls onEntitySeen only on a fresh successful sensing result. */
	public static boolean canSee(Mob observer, Entity target, boolean ignoreLeaves) {
		if (target == null) return false; // rg:22-23; no other target qualification gate.
		VisionCache cache = VISION.computeIfAbsent(observer, ignored -> new VisionCache());
		Map<Entity, Boolean> results = ignoreLeaves ? cache.ignoreLeaves : cache.standard;
		Boolean cached = results.get(target);
		if (cached != null) return cached;
		boolean seen = MiteRaycast.canEntityBeSeenFrom(observer.level(), target,
				observer.getX(), observer.getEyeY(), observer.getZ(), Double.MAX_VALUE, ignoreLeaves);
		// All observers in rg are og/Mob, so the uf-observer branch is unreachable here.
		if (seen && target instanceof Player) MiteDespawnCounter.refresh(observer, -1200);
		results.put(target, seen);
		return seen;
	}

	/** og.setTarget:1577-1587 versus d(target): only external assignment feeds qy.AI_retarget. */
	public static void noteExternalWitchTarget(Mob mob, LivingEntity target) {
		if (mob.level().isClientSide()) return;
		if (mob instanceof Witch witch && !WITCH_AI_ASSIGNMENT.contains(witch) && mob.getTarget() == null) {
			if (target == null || target.isRemoved()) WITCH_RETARGET.remove(witch);
			else WITCH_RETARGET.put(witch, target);
		}
	}

	private static void assignAiTarget(PathfinderMob mob, LivingEntity target) {
		if (!(mob instanceof Witch witch)) { mob.setTarget(target); return; }
		WITCH_AI_ASSIGNMENT.add(witch);
		try { witch.setTarget(target); } finally { WITCH_AI_ASSIGNMENT.remove(witch); }
	}

	/** re.a:106-108: no cursed-state prefilter before the entity RNG draw. */
	private static void curseValidatedTarget(PathfinderMob mob, LivingEntity target) {
		if (mob instanceof Witch && target instanceof ServerPlayer player && mob.getRandom().nextInt(4) == 0) {
			MiteCurses.witchCurse(player, mob, ((MiteWitchCurseHolder) mob).mite$getCurseRandomSeed());
		}
	}

	/** t.e: integer deltas, float multiplication/addition, including overflow semantics of subtraction. */
	public static float homeDistance(PathfinderMob mob, int x, int y, int z) {
		BlockPos home = mob.getHomePosition();
		float dx = home.getX() - x, dy = home.getY() - y, dz = home.getZ() - z;
		return dx * dx + dy * dy + dz * dz;
	}

	public static boolean withinHome(PathfinderMob mob, int x, int y, int z) {
		float radius = mob.getHomeRadius();
		return !mob.hasHome() || homeDistance(mob, x, y, z) < radius * radius;
	}

	/**
	 * Candidate weight for rh's non-intensive search. R196 has exactly five {@code a(int,int,int)} overrides and
	 * dispatches them by class hierarchy, so this mirrors the hierarchy from the most specific class down.
	 * <p>
	 * Public because qm:8-62 (MiteCactusPanicGoal) and any other rh caller must weigh candidates with the same chain;
	 * a caller-local weight silently forks canon, e.g. rained-on villagers weighing 0.0F instead of the
	 * rp:173-176 grass/light value that ub:544 returns through {@code super.a(x, y, z)}.
	 */
	public static float walkTargetWeight(PathfinderMob mob, int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		// EntityHellhound.java:87-90 overrides the rp chain; checked first because the port class extends Wolf.
		if (mob instanceof MiteHellhound) {
			return MiteMoon.isDaytime(mob.level()) && mob.level().canSeeSky(pos) ? -0.5F : 10.0F;
		}
		// tq.java:169-172 (EntitySilverfish and EntityHoarySilverfish); before the mob branch because Silverfish is a Monster.
		if (mob instanceof MiteSilverfish) {
			return mob.level().getBlockState(pos.below()).is(Blocks.STONE) ? 10.0F : mobWeight(mob, pos);
		}
		// ub.java:542-545 (EntityVillager): a candidate whose cell above is rained on weighs -1.0F,
		// otherwise the villager falls through to super.a(), i.e. the EntityAnimal branch below
		// (rp.java:173-176). W04 cross-check: without this override the villager family silently
		// inherits the Animal weight and no candidate is ever penalised during rain.
		if (mob instanceof AbstractVillager) {
			return MiteR196Weather.isInRain(mob.level(), x, y + 1, z) ? -1.0F : animalWeight(mob, pos);
		}
		// rp.java:173-176 (EntityAnimal; in R196 it also covers livestock and horses).
		if (mob instanceof Animal) {
			return animalWeight(mob, pos);
		}
		// tm.java:185-187 (EntityMob and subclasses, including the two R196 mobs the port bases on IronGolem).
		if (mob instanceof Monster || mob instanceof MiteEarthElemental || mob instanceof MiteFireElemental) {
			return mobWeight(mob, pos);
		}
		// on.java:304-306 (plain EntityCreature descendants weigh every candidate equally).
		return 0.0F;
	}

	/** rp.java:173-176: grass below weighs 10.0F, otherwise the R196 brightness table value minus 0.5F. */
	private static float animalWeight(PathfinderMob mob, BlockPos pos) {
		return mob.level().getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
				? 10.0F
				: W07R196Light.brightnessAt(mob.level(), pos) - 0.5F;
	}

	/**
	 * canonical {@code og.java:1276-1290 getMaxTargettingRange()}：目标搜索半径取 follow_range 属性（缺省 16.0F）。
	 *
	 * <p>canonical 同法里还有 {@code if (this.aT > 0) max_range *= 2.0F;}（og:1285，{@code aT} 是"被激怒/复仇"计时器，
	 * 另见 og:1389、og:1509）。26.3 的同源承载是 {@code LivingEntity.getLastHurtByPlayerMemoryTime()}：受伤时置 100
	 * （LivingEntity.java:1368-1371）、每 tick 递减（:484-488），与 canonical 的 {@code aT = 100} 同源同寿命；端口在
	 * {@link #alertedTargetRange} / {@link #witchTargetRange} 已按同一口径放大，此处补齐最后一个使用点（F-0863 / W04）。
	 */
	public static float maxTargettingRange(Mob mob) {
		float range = 16.0F;
		var attribute = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
		if (attribute != null) {
			range = (float) attribute.getValue();
		}
		if (mob.getLastHurtByPlayerMemoryTime() > 0) {
			range *= 2.0F;
		}
		return range;
	}

	/**
	 * canonical {@code on.java:36-40}：R100 寻路修正下候选半径封顶 24.0F（{@code var21 > 24.0F ⇒ var21 = 24.0F}）。
	 * {@code on.java:70/76} 的"先玩家、后非玩家"单值选择与 {@code on.java:245} 的寻路半径共用同一个 {@code var21}。
	 */
	public static float targetRange(Mob mob) {
		return Math.min(maxTargettingRange(mob), 24.0F);
	}
	/** tm.java:185-187: 0.7F for spawner origin else 0.5F, minus the R196 brightness table value at the candidate. */
	private static float mobWeight(PathfinderMob mob, BlockPos pos) {
		return (mob.getAttached(MiteAttachments.SPAWNER_ORIGIN) != null ? 0.7F : 0.5F)
				- W07R196Light.brightnessAt(mob.level(), pos);
	}

	/** rh:24-79. The candidate weight adapter remains the caller's existing per-species weight. */
	public static Vec3 randomPosition(PathfinderMob mob, int horizontal, int vertical, Vec3 direction) {
		int ox = Mth.floor(mob.getX()), oy = Mth.floor(mob.getY()), oz = Mth.floor(mob.getZ());
		double radius = (float) mob.getHomeRadius() + horizontal;
		boolean nearHome = mob.hasHome() && homeDistance(mob, ox, oy, oz) + 4.0F < radius * radius;
		float best = -100.0F;
		int bx = ox, by = oy, bz = oz;
		for (int attempt = 0; attempt < 10; attempt++) {
			int x = mob.getRandom().nextInt(2 * horizontal + 1) - horizontal;
			int y = mob.getRandom().nextInt(2 * vertical + 1) - vertical;
			int z = mob.getRandom().nextInt(2 * horizontal + 1) - horizontal;
			if (direction != null && !(x * direction.x + z * direction.z >= 0.0)) continue;
			x += ox; y += oy; z += oz;
			if (nearHome && !withinHome(mob, x, y, z)) continue;
			float weight = walkTargetWeight(mob, x, y, z);
			if (weight > best) { best = weight; bx = x; by = y; bz = z; }
		}
		return best > -100.0F ? new Vec3(bx, by, bz) : null;
	}

	/** qd is movement towards the home restriction; qc is the separate village-door goal. */
	public static final class Home extends Goal {
		private final PathfinderMob mob;
		private final double speed;
		private Vec3 destination;
		public Home(PathfinderMob mob, double speed) {
			this.mob = mob; this.speed = speed; setFlags(EnumSet.of(Flag.MOVE));
		}
		@Override public boolean canUse() {
			if (withinHome(mob, Mth.floor(mob.getX()), Mth.floor(mob.getY()), Mth.floor(mob.getZ()))) return false;
			BlockPos home = mob.getHomePosition();
			destination = randomPosition(mob, 16, 7,
					new Vec3(home.getX() - mob.getX(), home.getY() - mob.getY(), home.getZ() - mob.getZ()));
			return destination != null;
		}
		@Override public boolean canContinueToUse() { return !mob.getNavigation().isDone(); }
		@Override public void start() { mob.getNavigation().moveTo(destination.x, destination.y, destination.z, speed); }
	}

	/** px:25-62: closest player at body coordinates, no alive/creative/rider/visibility filter. */
	public static final class LookPlayer extends Goal {
		private final PathfinderMob mob;
		private final float distance;
		private Player target;
		private int ticks;
		public LookPlayer(PathfinderMob mob, float distance) {
			this.mob = mob; this.distance = distance; setFlags(EnumSet.of(Flag.LOOK));
		}
		@Override public boolean canUse() {
			if (mob.getRandom().nextFloat() >= 0.02F) return false;
			target = null;
			double best = -1.0;
			for (Player player : mob.level().players()) {
				if (player.isSpectator()) continue; // R196 ghost.
				double square = player.distanceToSqr(mob.getX(), mob.getY(), mob.getZ());
				if ((distance < 0.0F || square < distance * distance) && (best == -1.0 || square < best)) {
					best = square; target = player;
				}
			}
			return target != null;
		}
		@Override public boolean canContinueToUse() {
			return target.isAlive() && !(mob.distanceToSqr(target) > distance * distance) && ticks > 0;
		}
		@Override public void start() { ticks = 40 + mob.getRandom().nextInt(40); }
		@Override public void stop() { target = null; }
		@Override public boolean requiresUpdateEveryTick() { return true; }
		@Override public void tick() {
			// 10.0F = px:61 的 yaw 速度；40.0F = canonical og:839-841 bp() 的常量 40（不是现代 maxHeadXRot）。
			mob.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), 10.0F, 40.0F);
			ticks--;
		}
	}

	/** qx plus re(false,false): retaliation has no sight, path, team, invisibility or range acquisition gate. */
	public static final class Retaliate extends Goal {
		private final PathfinderMob mob;
		private final boolean alert;
		private int timestamp;
		public Retaliate(PathfinderMob mob, boolean alert) {
			this.mob = mob; this.alert = alert; setFlags(EnumSet.of(Flag.TARGET));
		}
		@Override public boolean canUse() {
			if (mob.getLastHurtByMobTimestamp() == timestamp) return false;
			LivingEntity target = mob.getLastHurtByMob();
			if (target == null || target == mob || !target.isAlive()) return false;
			// og.a(Class) excludes exactly Creeper and Ghast; these three carriers are not tameables.
			if (target.getType() == EntityTypes.CREEPER || target.getType() == EntityTypes.GHAST) return false;
			if (target instanceof Player player && player.getAbilities().invulnerable) return false;
			if (!withinHome(mob, Mth.floor(target.getX()), Mth.floor(target.getY()), Mth.floor(target.getZ()))) return false;
			curseValidatedTarget(mob, target);
			return true;
		}
		private double range() {
			float range = mob.getAttribute(Attributes.FOLLOW_RANGE) == null ? 16.0F : (float) mob.getAttributeValue(Attributes.FOLLOW_RANGE);
			if (mob.getLastHurtByPlayerMemoryTime() > 0) range *= 2.0F;
			return range;
		}
		@Override public boolean canContinueToUse() {
			LivingEntity target = mob.getTarget();
			double range = range();
			return target != null && target.isAlive() && !(mob.distanceToSqr(target) > range * range);
		}
		@Override public void start() {
			LivingEntity target = mob.getLastHurtByMob();
			assignAiTarget(mob, target);
			timestamp = mob.getLastHurtByMobTimestamp();
			if (alert) {
				double range = range();
				AABB area = new AABB(mob.getX(), mob.getY(), mob.getZ(), mob.getX() + 1.0, mob.getY() + 1.0, mob.getZ() + 1.0).inflate(range, 10.0, range);
				// qx:27（re 的 alert 分支）：var5.m() == null && !var5.c(attacker)；c() 是 nn.canEntityBeSeen，不是队伍判定。
				for (Entity entity : mob.level().getEntities(mob, area, entity -> mob.getClass().isInstance(entity))) {
					if (entity instanceof PathfinderMob other && other.getTarget() == null
							&& !other.hasLineOfSight(target)) {
						other.setTarget(target);
					}
				}
			}
			MiteDespawnCounter.refresh(mob, -1200);
		}
		@Override public void stop() { assignAiTarget(mob, null); }
	}

	/** tv.d:43 -> qy(this,uf.class,0,true), re(false path-check): no modern target conditions. */
	public static final class WitchNearestTarget extends Goal {
		private final Witch mob;
		private LivingEntity target;
		private LivingEntity previousTarget;
		private int unseenTicks;

		public WitchNearestTarget(Witch mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.TARGET));
		}

		private double range() {
			float distance = mob.getAttribute(Attributes.FOLLOW_RANGE) == null ? 16.0F
					: (float) mob.getAttributeValue(Attributes.FOLLOW_RANGE);
			if (mob.getLastHurtByPlayerMemoryTime() > 0) distance *= 2.0F;
			return distance;
		}

		/** re:144-169; successful bat sight writes the same target-owned 20-tick state. */
		private boolean shouldCheckSight(LivingEntity candidate) {
			W07R196WitchSightState state = (W07R196WitchSightState) candidate;
			if (state.mite$getSeenByBatCountdown() > 0) return false;
			for (Bat bat : mob.level().getEntitiesOfClass(Bat.class,
					mob.getBoundingBox().inflate(32.0, 32.0, 32.0), entity -> true)) {
				if (canSee(bat, candidate, false)) {
					state.mite$setSeenByBatCountdown(20);
					return false;
				}
			}
			return true;
		}

		/** qz -> re.a:65-108, in that order; the curse draw precedes qy's final ghost filter. */
		private boolean valid(Player candidate) {
			if (!candidate.isAlive() || candidate.isCreative()) return false;
			if (!withinHome(mob, Mth.floor(candidate.getX()), Mth.floor(candidate.getY()), Mth.floor(candidate.getZ()))) return false;
			if (shouldCheckSight(candidate) && !canSee(mob, candidate, previousTarget == candidate)) return false;
			curseValidatedTarget(mob, candidate);
			return true;
		}

		private static LivingEntity attackableMount(LivingEntity entity) {
			return entity != null && entity.getVehicle() instanceof LivingEntity mount && !mount.isInvulnerable() ? mount : entity;
		}

		private LivingEntity nearest() {
			double range = range();
			java.util.List<Player> candidates = mob.level().getEntitiesOfClass(Player.class,
					mob.getBoundingBox().inflate(range, 6.0F, range), this::valid);
			// ra:10-16: keep the first equal-distance player from the original valid list.
			Player nearest = null;
			double best = 0.0;
			for (Player candidate : candidates) {
				if (candidate.isSpectator()) continue;
				double distance = mob.distanceToSqr(candidate);
				if (nearest == null || distance < best) {
					nearest = candidate;
					best = distance;
				}
			}
			return nearest == null ? null : attackableMount(nearest);
		}

		@Override public boolean canUse() {
			LivingEntity hinted = WITCH_RETARGET.remove(mob);
			if (hinted != null && !hinted.isRemoved()) { target = hinted; return true; }
			// qy:107 skips the scan-chance RNG entirely because tv passes chance=0.
			target = nearest();
			return target != null;
		}

		@Override public boolean canContinueToUse() {
			LivingEntity current = mob.getTarget();
			if (current == null || !current.isAlive()) return false;
			double range = range();
			if (mob.distanceToSqr(current) > range * range) return false;
			if (shouldCheckSight(current)) {
				if (canSee(mob, current, false)) unseenTicks = 0;
				else if (++unseenTicks > 60) return false;
			}
			return true;
		}

		@Override public void start() {
			target = attackableMount(target);
			assignAiTarget(mob, target);
			unseenTicks = 0;
			MiteDespawnCounter.refresh(mob, -1200);
		}

		@Override public void stop() {
			previousTarget = mob.getTarget();
			assignAiTarget(mob, null);
		}

		@Override public boolean requiresUpdateEveryTick() { return true; }

		@Override public void tick() {
			if (mob.getRandom().nextInt(40) == 0) {
				LivingEntity nearest = nearest();
				if (nearest != null && nearest != target && canSee(mob, nearest, false)) {
					stop(); target = nearest; start(); return;
				}
			}
			target = attackableMount(target);
		}
	}
}
