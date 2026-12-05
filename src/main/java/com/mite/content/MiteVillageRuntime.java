package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/**
 * R196 村庄运行时（{@code rj.java:6-396}）与村门（{@code ri.java:1-45}）的**纯逻辑 + NBT 形状**移植。
 *
 * <p>R196 {@code rj} 字段 → 现代载体：
 * <ul>
 *   <li>{@code b} 门列表 → {@link Door}（{@code ri}：{@code a/b/c} 方块的 X/Y/Z、{@code d/e} 门朝向偏移 IDX/IDZ、
 *       {@code f} 时间戳 TS、{@code g} 已移除）；</li>
 *   <li>{@code c} 门坐标**累加**、{@code d} 村庄中心（{@code t} 三元组）；</li>
 *   <li>{@code e} 半径、{@code f} 稳定时间戳（Stable）、{@code g} 当前 tick（Tick）、{@code h} 村民数（PopSize）、
 *       {@code l} 铁傀儡数（Golems）、{@code i} 上次效果应用的 tick（MTick）、{@code k} 近期村民（{@code rk}）；</li>
 *   <li>{@code j} 声望 TreeMap（玩家名 → 值）。</li>
 * </ul>
 *
 * <p>本类不依赖 {@code Level}（村民/铁傀儡计数、门有效性由调用方以回调注入），便于离线守卫。
 * 数值/边界/持久化语义严格照抄 canonical：半径 {@code max(32, sqrt(最大门距)+1)}、声望 clamp {@code [-30,10]}、
 * 敌对阈值 {@code ≤ -15}、门过期 {@code 1200} tick、村民记录过期 {@code 300} tick、效果刷新 {@code 3600} tick、
 * 铁傀儡生成 {@code golems < pop/10 && doors > 20 && rand.nextInt(7000)==0}。
 */
public final class MiteVillageRuntime {
	/** R196 {@code ls.a(v, -30, 10)}（{@code rj.a(String,int):304-309}）。 */
	public static final int REPUTATION_MIN = -30;
	public static final int REPUTATION_MAX = 10;
	/** R196 {@code rj.d(String):311-313}：声望 ≤ −15 → 敌对。 */
	public static final int HOSTILE_THRESHOLD = -15;
	/** R196 {@code rj.n():295}：{@code Math.max(32, (int)Math.sqrt(最大门距) + 1)}。 */
	public static final int MIN_RADIUS = 32;
	/** R196 {@code rj.m():262}：{@code Math.abs(tick - door.f) > 1200} → 移除门。 */
	public static final int DOOR_STALE_TICKS = 1200;
	/** R196 {@code rj.l():245}：{@code Math.abs(tick - rk.b) > 300} → 移除村民记录。 */
	public static final int FELLOW_TTL_TICKS = 300;
	/** R196 {@code rj.i():388}：{@code mtick == 0 || tick - mtick >= 3600}。 */
	public static final int EFFECTS_REFRESH_TICKS = 3600;
	/** R196 {@code rj.a(int):44}：{@code rand.nextInt(7000) == 0}。 */
	public static final int GOLEM_SPAWN_RANDOM_BOUND = 7000;
	/** R196 {@code rj.c(...):151}：距离 > 256 时按 {@code ×1000} 惩罚。 */
	public static final int DOOR_FAR_DISTANCE_SQ = 256;

	/** R196 {@code ri}：村庄门。 */
	public static final class Door {
		public final int x;
		public final int y;
		public final int z;
		/** R196 {@code ri.d}/{@code ri.e}：门方块的朝向偏移（配对门的下半/内侧）。 */
		public final int idx;
		public final int idz;
		/** R196 {@code ri.f}：最近一次被村民使用的时间戳。 */
		public int timestamp;
		/** R196 {@code ri.g}：已被移除（供调用方清理）。 */
		public boolean removed;

		private int restrictionCounter;

		public int insideDistanceSq(int px, int py, int pz) {
			int dx = px - this.x - this.idx;
			int dy = py - this.y;
			int dz = pz - this.z - this.idz;
			return dx * dx + dy * dy + dz * dz;
		}

		public boolean isInside(int px, int pz) {
			return (px - this.x) * this.idx + (pz - this.z) * this.idz >= 0;
		}

		public void resetRestrictionCounter() { this.restrictionCounter = 0; }
		public void incrementRestrictionCounter() { this.restrictionCounter++; }
		public int restrictionCounter() { return this.restrictionCounter; }
		public Door(int x, int y, int z, int idx, int idz, int timestamp) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.idx = idx;
			this.idz = idz;
			this.timestamp = timestamp;
		}

		/** R196 {@code ri.b(x,y,z)}：与门方块的平方距离。 */
		public int distanceSq(int px, int py, int pz) {
			int dx = px - this.x;
			int dy = py - this.y;
			int dz = pz - this.z;
			return dx * dx + dy * dy + dz * dz;
		}
	}

	/** R196 {@code rk}：近期在该村庄活动的村民（弱引用 + 时间戳）。 */
	public static final class Fellow {
		public final Object villager;
		public int timestamp;

		public Fellow(Object villager, int timestamp) {
			this.villager = villager;
			this.timestamp = timestamp;
		}
	}

	private final List<Door> doors = new ArrayList<>();
	private final List<Fellow> fellows = new ArrayList<>();
	private final Map<String, Integer> reputation = new TreeMap<>();

	private int accumulatorX;
	private int accumulatorY;
	private int accumulatorZ;

	private int centerX;
	private int centerY;
	private int centerZ;

	private int radius;
	private int stable;
	private int tick;
	private int effectTick;
	private int population;
	private int golems;

	public List<Door> doors() {
		return this.doors;
	}

	public int centerX() {
		return this.centerX;
	}

	public int centerY() {
		return this.centerY;
	}

	public int centerZ() {
		return this.centerZ;
	}

	public int radius() {
		return this.radius;
	}

	public int population() {
		return this.population;
	}

	public void setPopulation(int population) {
		this.population = population;

		// R196 rj.k():97-99：村民数为 0 时清空声望表（无人可记恨）。
		if (population == 0) {
			this.reputation.clear();
		}
	}

	public int golems() {
		return this.golems;
	}

	public void setGolems(int golems) {
		this.golems = golems;
	}

	public int tick() {
		return this.tick;
	}

	public int stableTimestamp() {
		return this.stable;
	}

	public int doorCount() {
		return this.doors.size();
	}

	/** R196 {@code rj.c():111}。 */
	public boolean isEmpty() {
		return this.doors.isEmpty();
	}

	/** R196 {@code rj.a(x,y,z):122-124}：{@code center.distanceSq < radius²}。 */
	public boolean contains(int x, int y, int z) {
		int dx = x - this.centerX;
		int dy = y - this.centerY;
		int dz = z - this.centerZ;
		return dx * dx + dy * dy + dz * dz < this.radius * this.radius;
	}

	/** R196 {@code rj.e(x,y,z):166-178}：范围内且 X/Z 相同、|ΔY| ≤ 1 的门。 */
	public Door doorAt(int x, int y, int z) {
		if (this.distanceSqToCenter(x, y, z) > this.radius * this.radius) {
			return null;
		}

		for (Door door : this.doors) {
			if (door.x == x && door.z == z && Math.abs(door.y - y) <= 1) {
				return door;
			}
		}

		return null;
	}

	/** R196 {@code rj.b(x,y,z):130-143}：最近的门。 */
	public Door nearestDoor(int x, int y, int z) {
		Door best = null;
		int bestDistance = Integer.MAX_VALUE;

		for (Door door : this.doors) {
			int distance = door.distanceSq(x, y, z);

			if (distance < bestDistance) {
				best = door;
				bestDistance = distance;
			}
		}

		return best;
	}

	/** R196 {@code rj.c(x,y,z):145-164}：给村民分配门——距离 > 256 时按 {@code ×1000} 惩罚，否则用瞬态使用限制计数。 */
	public Door doorForVillager(int x, int y, int z) {
		Door best = null;
		int bestValue = Integer.MAX_VALUE;

		for (Door door : this.doors) {
			int value = door.distanceSq(x, y, z);
			value = value > DOOR_FAR_DISTANCE_SQ ? value * 1000 : door.restrictionCounter();

			if (value < bestValue) {
				best = door;
				bestValue = value;
			}
		}

		return best;
	}

	/** R196 {@code rj.a(ri):180-187}：加入门 → 累加坐标 → 重算中心/半径 → {@code stable = 门时间戳}。 */
	public void addDoor(Door door) {
		this.doors.add(door);
		this.accumulatorX += door.x;
		this.accumulatorY += door.y;
		this.accumulatorZ += door.z;
		this.recomputeCenter();
		this.stable = door.timestamp;
	}

	/** R196 {@code rj.n():282-297}。 */
	public void recomputeCenter() {
		int count = this.doors.size();

		if (count == 0) {
			this.centerX = 0;
			this.centerY = 0;
			this.centerZ = 0;
			this.radius = 0;
			return;
		}

		this.centerX = this.accumulatorX / count;
		this.centerY = this.accumulatorY / count;
		this.centerZ = this.accumulatorZ / count;

		int maxDistance = 0;

		for (Door door : this.doors) {
			maxDistance = Math.max(door.distanceSq(this.centerX, this.centerY, this.centerZ), maxDistance);
		}

		this.radius = Math.max(MIN_RADIUS, (int) Math.sqrt((double) maxDistance) + 1);
	}

	/**
	 * R196 {@code rj.m():251-275}：门失效（回调 {@code isValid} 为 false）或过期（{@code |tick-door.f| > 1200}）时移除。
	 * {@code alsoUseDoors}（= {@code rand.nextInt(50) == 0}）为 true 时清零瞬态使用限制计数；扫描时间戳保持不变。
	 */
	public boolean removeUnstableDoors(boolean alsoUseDoors, DoorValidator isValid) {
		boolean removedAny = false;

		for (int i = this.doors.size() - 1; i >= 0; i--) {
			Door door = this.doors.get(i);

			if (alsoUseDoors) {
				door.resetRestrictionCounter();
			}

			if (!isValid.isValidDoor(door) || Math.abs(this.tick - door.timestamp) > DOOR_STALE_TICKS) {
				this.accumulatorX -= door.x;
				this.accumulatorY -= door.y;
				this.accumulatorZ -= door.z;
				removedAny = true;
				door.removed = true;
				this.doors.remove(i);
			}
		}

		if (removedAny) {
			this.recomputeCenter();
		}

		return removedAny;
	}

	/** R196 {@code rj.l():240-249}：移除已失效或超过 300 tick 未刷新的村民记录。 */
	public void pruneFellows(java.util.function.Predicate<Object> stillValid) {
		this.fellows.removeIf(fellow ->
				!stillValid.test(fellow.villager) || Math.abs(this.tick - fellow.timestamp) > FELLOW_TTL_TICKS);
	}

	/** R196 {@code rj.a(of):193-202}：登记/刷新村民记录（按 tick）。 */
	public void trackFellow(Object villager) {
		for (Fellow fellow : this.fellows) {
			if (fellow.villager == villager) {
				fellow.timestamp = this.tick;
				return;
			}
		}

		this.fellows.add(new Fellow(villager, this.tick));
	}

	/** R196 {@code rj.b(of):204-218}：最近的村民（{@code ≤} 比较 → 后者胜出）。 */
	public Object nearestFellow(java.util.function.ToDoubleBiFunction<Object, Object> distance, Object from) {
		double best = Double.MAX_VALUE;
		Object result = null;

		for (Fellow fellow : this.fellows) {
			double value = distance.applyAsDouble(fellow.villager, from);

			if (value <= best) {
				result = fellow.villager;
				best = value;
			}
		}

		return result;
	}

	/** R196 {@code rj.c(of):220-238}：最近的**敌对**玩家（声望 ≤ −15）。 */
	public Object nearestHostilePlayer(java.util.function.Function<String, Object> playerByName,
			java.util.function.ToDoubleBiFunction<Object, Object> distance, Object from) {
		double best = Double.MAX_VALUE;
		Object result = null;

		for (String name : this.reputation.keySet()) {
			if (!isHostile(name)) {
				continue;
			}

			Object player = playerByName.apply(name);

			if (player != null) {
				double value = distance.applyAsDouble(player, from);

				if (value <= best) {
					result = player;
					best = value;
				}
			}
		}

		return result;
	}

	/** R196 {@code rj.a(String):299-302}。 */
	public int reputation(String name) {
		Integer value = this.reputation.get(name);
		return value == null ? 0 : value;
	}

	/** R196 {@code rj.a(String,int):304-309}：clamp 到 {@code [-30,10]}。 */
	public int addReputation(String name, int delta) {
		int value = clamp(this.reputation(name) + delta);
		this.reputation.put(name, value);
		return value;
	}

	/** R196 {@code rj.b(int):391-395}：全村声望集体增减。 */
	public void addReputationToAll(int delta) {
		for (String name : new ArrayList<>(this.reputation.keySet())) {
			this.addReputation(name, delta);
		}
	}

	/** R196 {@code rj.d(String):311-313}。 */
	public boolean isHostile(String name) {
		return this.reputation(name) <= HOSTILE_THRESHOLD;
	}

	public static int clamp(int value) {
		return Math.max(REPUTATION_MIN, Math.min(REPUTATION_MAX, value));
	}

	/**
	 * R196 {@code rj.a(int tick):31-53} 的“每 tick 三段”：
	 * {@code tick % 20 == 0 → k()}（统计村民）、{@code tick % 30 == 0 → j()}（统计铁傀儡）、
	 * 铁傀儡生成条件 {@code golems < population/10 && doors > 20 && rand.nextInt(7000) == 0}。
	 *
	 * <p><b>随机流</b>：canonical 为短路求值，前两项不满足时**不消费** {@code nextInt(7000)}；故此处取
	 * {@code IntSupplier} 而非预算值，保持同样的消费语义。返回 true 表示应尝试生成铁傀儡。
	 */
	public boolean tickAndShouldSpawnGolem(int tick, java.util.function.IntSupplier randomValue, Runnable recountVillagers,
			Runnable recountGolems, Runnable maintainDoorsAndFellows) {
		this.tick = tick;
		maintainDoorsAndFellows.run(); // rj.a:33-34, before recount and spawn RNG.

		if (tick % 20 == 0) {
			recountVillagers.run();
		}

		if (tick % 30 == 0) {
			recountGolems.run();
		}

		int threshold = this.population / 10;
		return this.golems < threshold && this.doors.size() > 20
				&& randomValue.getAsInt() == 0;
	}

	/** R196 {@code rj.i():387-389}。 */
	public boolean effectsStale() {
		return this.effectTick == 0 || this.tick - this.effectTick >= EFFECTS_REFRESH_TICKS;
	}

	/** R196 {@code rj.h():383-385}。 */
	public void markEffectsApplied() {
		this.effectTick = this.tick;
	}

	/** R196 {@code rj.b(by):344-381}：写入 NBT（键名逐字一致）。 */
	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("PopSize", this.population);
		tag.putInt("Radius", this.radius);
		tag.putInt("Golems", this.golems);
		tag.putInt("Stable", this.stable);
		tag.putInt("Tick", this.tick);
		tag.putInt("MTick", this.effectTick);
		tag.putInt("CX", this.centerX);
		tag.putInt("CY", this.centerY);
		tag.putInt("CZ", this.centerZ);
		tag.putInt("ACX", this.accumulatorX);
		tag.putInt("ACY", this.accumulatorY);
		tag.putInt("ACZ", this.accumulatorZ);

		ListTag doorList = new ListTag();

		for (Door door : this.doors) {
			CompoundTag doorTag = new CompoundTag();
			doorTag.putInt("X", door.x);
			doorTag.putInt("Y", door.y);
			doorTag.putInt("Z", door.z);
			doorTag.putInt("IDX", door.idx);
			doorTag.putInt("IDZ", door.idz);
			doorTag.putInt("TS", door.timestamp);
			doorList.add(doorTag);
		}

		tag.put("Doors", doorList);

		ListTag playerList = new ListTag();

		for (Map.Entry<String, Integer> entry : this.reputation.entrySet()) {
			CompoundTag playerTag = new CompoundTag();
			playerTag.putString("Name", entry.getKey());
			playerTag.putInt("S", entry.getValue());
			playerList.add(playerTag);
		}

		tag.put("Players", playerList);
		return tag;
	}

	/** R196 {@code rj.a(by):315-342}。 */
	public void load(CompoundTag tag) {
		this.population = tag.getIntOr("PopSize", 0);
		this.radius = tag.getIntOr("Radius", 0);
		this.golems = tag.getIntOr("Golems", 0);
		this.stable = tag.getIntOr("Stable", 0);
		this.tick = tag.getIntOr("Tick", 0);
		this.effectTick = tag.getIntOr("MTick", 0);
		this.centerX = tag.getIntOr("CX", 0);
		this.centerY = tag.getIntOr("CY", 0);
		this.centerZ = tag.getIntOr("CZ", 0);
		this.accumulatorX = tag.getIntOr("ACX", 0);
		this.accumulatorY = tag.getIntOr("ACY", 0);
		this.accumulatorZ = tag.getIntOr("ACZ", 0);

		this.doors.clear();
		// R196 用旧式列表（cg = 带名字的 List<NBT>），现代 ListTag 直接按下标读取。
		ListTag doorList = tag.getListOrEmpty("Doors");

		for (int i = 0; i < doorList.size(); i++) {
			CompoundTag doorTag = doorList.getCompoundOrEmpty(i);
			this.doors.add(new Door(doorTag.getIntOr("X", 0), doorTag.getIntOr("Y", 0), doorTag.getIntOr("Z", 0),
					doorTag.getIntOr("IDX", 0), doorTag.getIntOr("IDZ", 0), doorTag.getIntOr("TS", 0)));
		}

		this.reputation.clear();
		ListTag playerList = tag.getListOrEmpty("Players");

		for (int i = 0; i < playerList.size(); i++) {
			CompoundTag playerTag = playerList.getCompoundOrEmpty(i);
			// R196 写入 { Name: 玩家名, S: 声望 }；名称同时是列表项的名字。
			this.reputation.put(playerTag.getStringOr("Name", ""), playerTag.getIntOr("S", 0));
		}
	}

	private int distanceSqToCenter(int x, int y, int z) {
		int dx = x - this.centerX;
		int dy = y - this.centerY;
		int dz = z - this.centerZ;
		return dx * dx + dy * dy + dz * dz;
	}

	/** 门有效性回调（R196 {@code rj.f(x,y,z):277-280}：方块 id 为门）。 */
	public interface DoorValidator {
		boolean isValidDoor(Door door);
	}
}
