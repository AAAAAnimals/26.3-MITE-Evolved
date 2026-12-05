package com.mite.content;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;

/**
 * R196 村民繁殖目标（canonical {@code pz}，注册于 {@code ub.java:38} 优先级 3）。
 *
 * <pre>
 * pz.a():14-40  shouldExecute
 *   :16  if (villager.b() != 0) return false;          // b() = getGrowingAge：非成年/冷却中
 *   :20  if (random.nextInt(500) != 0) return false;   // 1/500 随机门
 *   :24  village = world.A.a(x,y,z,0);                 // 半径 0：必须落在村庄内
 *   :25  if (village == null) return false;
 *   :29  if (!f()) return false;                       // 门数*0.35 > 人口
 *   :33  partner = world.a(Villager.class, bb.expand(8,3,8), this) // 最近成年村民
 *   :39  return partner.b() == 0;
 * pz.c():42-46  startExecute: 计时 300，villager.i(true)
 * pz.b():55-58  continue: e >= 0 &amp;&amp; f() &amp;&amp; villager.b() == 0
 * pz.e():60-73  tick: e--；看向伙伴(10,30)；距离sq &gt; 2.25 则 moveTo(0.25)；
 *                e==0 且伙伴成年 ⇒ g() 繁殖；每 tick 1/35 概率发 villager_mated 粒子
 * pz.f():75-82  f() = village.i() &amp;&amp; village.e() &lt; (int)(village.c() * 0.35)
 *                （village.c() = 门数、village.e() = 人口）
 * pz.g():84-92  g() = villager.b(partner) 生幼崽；双方 setGrowingAgeAfterBreeding(6000)；
 *                幼崽 setGrowingAgeToNewborn(-24000) 并 moveTo(x,y,z,0,0)；world.d(幼崽)；粒子
 * </pre>
 *
 * <p><b>移植口径</b>：{@code b()}/{@code i(boolean)} 是 R196 村民自己的 int 年龄与“繁殖中”布尔，
 * 现代对应 {@code Villager.getAge()}；端口没有“繁殖中”标志位，本 goal 不加该标志（不影响
 * 外部可见行为：canonical 该标志只在 {@code pz} 内部被 set/清，且 {@code ub} 无其他读取点）。
 * {@code world.A.a(...)} 由 {@link MiteVillageData#get} + {@link MiteVillageManager#nearestVillage}
 * 承担；门数/人口取 {@link MiteVillageRuntime#doorCount()} / {@link MiteVillageRuntime#population()}。
 *
 * <p><b>未游戏验证</b>。
 */
public class MiteVillagerDoorBreedGoal extends Goal {

	private static final int BREEDING_TIME = 300;
	private static final java.util.Set<Villager> MATING = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	private final Villager villager;
	private Villager partner;
	private MiteVillageRuntime village;
	private int breedingTimer;

	public MiteVillagerDoorBreedGoal(Villager villager) {
		this.villager = villager;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!(this.villager.level() instanceof ServerLevel server)) {
			return false;
		}
		// pz.java:16 —— getGrowingAge != 0（未成年或繁殖冷却）直接退出。
		if (this.villager.getAge() != 0) {
			return false;
		}
		// pz.java:20 —— 1/500 随机门。
		if (this.villager.getRandom().nextInt(500) != 0) {
			return false;
		}
		this.village = breedingVillage(server, this.villager);
		if (!hasDoorCapacity(this.village)) return false;
		this.partner = nearestPartner(server, this.villager);
		return this.partner != null && this.partner.getAge() == 0;
	}

	/** Same gates as pz:14-40, without advancing the villager's 1/500 decision RNG. */
	public static boolean canBreedNow(ServerLevel level, Villager villager) {
		if (!villager.isAlive() || villager.getAge() != 0 || !hasDoorCapacity(breedingVillage(level, villager))) return false;
		Villager partner = nearestPartner(level, villager);
		return partner != null && partner.getAge() == 0;
	}

	private static MiteVillageRuntime breedingVillage(ServerLevel level, Villager villager) {
		var pos = villager.blockPosition();
		return MiteVillageData.get(level).manager().nearestVillage(pos.getX(), pos.getY(), pos.getZ(), 0);
	}

	private static Villager nearestPartner(ServerLevel server, Villager villager) {
		AABB box = villager.getBoundingBox().inflate(8.0, 3.0, 8.0);
		List<Villager> candidates = server.getEntitiesOfClass(Villager.class, box, other -> other != villager);
		// canonical `world.a(Class, AABB, this)` 取最近一个（按中心距离），不是列表首元素。
		Villager nearest = null;
		double bestSq = Double.MAX_VALUE;
		for (Villager candidate : candidates) {
			double distSq = villager.distanceToSqr(candidate);
			if (distSq <= bestSq) {
				bestSq = distSq;
				nearest = candidate;
			}
		}
		return nearest;
	}

	@Override
	public void start() {
		this.breedingTimer = BREEDING_TIME;
		MATING.add(this.villager);
	}

	@Override
	public boolean canContinueToUse() {
		// pz.java:55-58
		return this.breedingTimer >= 0
				&& hasDoorCapacity(this.village)
				&& this.partner != null
				&& this.partner.isAlive()
				&& this.villager.getAge() == 0;
	}

	@Override
	public void stop() {
		MATING.remove(this.villager);
		this.village = null;
		this.partner = null;
	}

	@Override
	public void tick() {
		this.breedingTimer--;
		this.villager.getLookControl().setLookAt(this.partner, 10.0F, 30.0F);
		// pz.java:64-68
		if (this.villager.distanceToSqr(this.partner) > 2.25) {
			this.villager.getNavigation().moveTo(this.partner, 0.25);
		} else if (this.breedingTimer == 0 && MATING.contains(this.partner)) {
			this.breed();
		}
		// pz.java:70-72 —— 每 tick 1/35 概率发粒子。
		if (this.villager.getRandom().nextInt(35) == 0) {
			this.mateParticles(this.villager);
		}
	}

	/** pz.java:75-82：门数 × 0.35 &gt; 人口。 */
	private static boolean hasDoorCapacity(MiteVillageRuntime village) {
		return village != null && village.effectsStale() && village.doorCount() > 0
				&& village.population() < (int) (village.doorCount() * 0.35D);
	}

	/** pz.java:84-92。 */
	private void breed() {
		if (!(this.villager.level() instanceof ServerLevel server)) {
			return;
		}
		Villager child = this.villager.getBreedOffspring(server, this.partner);
		if (child == null) {
			return;
		}
		// nk:47-56: parent cooldown 16000, newborn -64000.
		this.partner.setAge(16000);
		this.villager.setAge(16000);
		child.setAge(-64000);
		child.snapTo(this.villager.getX(), this.villager.getY(), this.villager.getZ(), 0.0F, 0.0F);
		server.addFreshEntity(child);
		this.mateParticles(child);
	}

	private void mateParticles(Villager target) {
		if (target.level() instanceof ServerLevel server) {
			server.broadcastEntityEvent(target, net.minecraft.world.entity.EntityEvent.LOVE_HEARTS);
		}
	}
}
