package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * R196 天气事件（canonical {@code abw.generateWeatherEvents:6345-6378}、{@code WeatherEvent.java:1-100}、
 * {@code mergeWeatherEvents:6392-6422}、{@code addRandomWindAndStormsToWeatherEvents:6424-6431}、
 * {@code getWeatherEventsForToday:6437-6449}、{@code getWeatherEventAt:6451-6475}、{@code getDayOfWorld:5214-5216}）。
 *
 * <pre>
 * generateWeatherEvents(day): day&lt;2 → 空；first_tick_of_day = (day-1)*24000 - 6000；
 *    seed = getWorldCreationTime() + 维度 id × 938473 + day；new Random(seed).nextInt()；
 *    for (i=0; i&lt;3 && random.nextInt(4)&lt;=0; i++) { start=first+nextInt(24000); duration=nextInt(12000)+6000;
 *       落在收获之月/血月/蓝月窗口内则丢弃 }；
 *    若 isBloodMoon(first+6000,false)：追加 (first+6000, 13000) 并 setStorm(start,end)。
 * getWeatherEventsForToday() = addRandomWindAndStorms(merge(generate(day-1, day)))
 *   merge: padding=6000，重叠 → 并集 start/end（b.hasStorm && !a.hasStorm → a 继承 b 的雷暴），b.removed，最后按 start 排序；
 *   addRandomWindAndStorms: 每个事件 randomizeType()（有雷暴 → type=3，否则 new Random(start).nextInt(); nextInt(3)）
 *     然后 addStorm()（new Random(start).nextInt(); 若 nextInt(4)&lt;=0 → 雷暴窗口）。
 * </pre>
 *
 * <p><b>登记</b>：R196 种子源为 {@code getWorldCreationTime() + 维度 id × 938473 + day}，其中
 * {@code world_creation_time} = {@link MiteWorldCreationTime}（{@code js:1281} 世界建立时播种，
 * {@code WorldInfoShared:201-206/324-325} **随存档持久**）；{@code generateWeatherEvents} 仅主世界调用 →
 * 维度项为 0。
 * 每日事件表按 canonical {@code abw.getWeatherEventsForToday:6437-6449} **缓存**（{@code weather_events_for_today}/
 * {@code weather_events_for_day} ⇒ 端口 {@link #weatherEventsForToday} 的同名缓存）。
 */
public final class MiteWeather {
	private MiteWeather() {
	}

	/** R196 {@code abw.getAdjustedTotalWorldTime:5210-5212} 的日出偏移。 */
	public static final long SUNRISE_OFFSET_TICKS = 6000L;

	/** R196 {@code WeatherEventComparator:1-14}：按 start 升序，其次 end。 */
	private static int compare(Event a, Event b) {
		return a.start < b.start ? -1 : (a.start > b.start ? 1 : (a.end < b.end ? -1 : (a.end > b.end ? 1 : 0)));
	}

	/**
	 * R196 {@code WeatherEvent}（可变：merge 需 {@code removed}/并集；addStorm 需雷暴窗口与 {@code type}）。
	 * 另保留 {@code start()}/{@code end()}/{@code stormStart()}/{@code stormEnd()} 访问器供 mixin 使用。
	 */
	public static final class Event {
		public int type;
		public long start;
		public int duration;
		public long end;
		public boolean removed;
		public long startOfStorm;
		public int durationOfStorm;
		public long endOfStorm;

		Event(long start, int duration) {
			this.start = start;
			this.duration = duration;
			this.end = start + duration;
		}

		/** R196 {@code WeatherEvent.setStartAndEnd:20-24}。 */
		public void setStartAndEnd(long start, long end) {
			this.start = start;
			this.end = end;
			this.duration = (int) (end - start);
		}

		/** R196 {@code WeatherEvent.randomizeType:26-34}。 */
		public void randomizeType() {
			if (this.hasStorm()) {
				this.type = 3;
			} else {
				Random random = new Random(this.start);
				random.nextInt();
				this.type = random.nextInt(3);
			}
		}

		/** R196 {@code WeatherEvent.setStorm:36-43}。 */
		public void setStorm(long startOfStorm, long endOfStorm) {
			this.startOfStorm = startOfStorm;
			this.endOfStorm = endOfStorm;
			this.durationOfStorm = (int) (endOfStorm - startOfStorm);

			if (this.hasStorm()) {
				this.type = 3;
			}
		}

		/** R196 {@code WeatherEvent.addStorm:45-65}。 */
		public void addStorm() {
			if (this.hasStorm()) {
				return;
			}

			Random random = new Random(this.start);
			random.nextInt();

			if (random.nextInt(4) <= 0) {
				this.durationOfStorm = Math.min(random.nextInt(4000) + 2000, this.duration);

				if (random.nextInt(4) == 0) {
					this.startOfStorm = random.nextBoolean() ? this.start : this.end - this.durationOfStorm;
				} else {
					this.startOfStorm = random.nextInt(this.duration - this.durationOfStorm + 1) + this.start;
				}

				this.endOfStorm = this.startOfStorm + this.durationOfStorm;
				this.type = 3;
			}
		}

		/** R196 {@code WeatherEvent.hasStorm:67-69} = {@code start_of_storm > 0}。 */
		public boolean hasStorm() {
			return this.startOfStorm > 0L;
		}

		/** R196 {@code WeatherEvent.isOccurringAt:71-73}。 */
		public boolean isOccurringAt(long unadjustedTick) {
			return this.start <= unadjustedTick && this.end > unadjustedTick;
		}

		/** R196 {@code WeatherEvent.isStormingAt:83-85}。 */
		public boolean isStormingAt(long unadjustedTick) {
			return this.hasStorm() && this.startOfStorm <= unadjustedTick && this.endOfStorm > unadjustedTick;
		}

		public long start() {
			return this.start;
		}

		public long end() {
			return this.end;
		}

		/** R196 {@code start_of_storm}（mixin 消费）。 */
		public long stormStart() {
			return this.startOfStorm;
		}

		/** R196 {@code end_of_storm}（mixin 消费）。 */
		public long stormEnd() {
			return this.endOfStorm;
		}
	}

	/** R196 {@code abw.getDayOfWorld:5214-5216} = {@code (tick + 6000) / 24000 + 1}。 */
	public static int dayOfWorld(long unadjustedTick) {
		return (int) ((unadjustedTick + SUNRISE_OFFSET_TICKS) / 24000L) + 1;
	}

	/** R196 {@code abw.generateWeatherEvents(int day):6345-6380}。 */
	public static List<Event> generateWeatherEvents(Level level, int day) {
		List<Event> events = new ArrayList<>();

		if (day < 2) {
			return events;
		}

		// canonical abw:6355 —— `long first_tick_of_day = (day - 1) * 24000 - 6000;`
		// 右侧是 **int 运算**（day 为 int，24000/6000 为 int 字面量）后才拓宽为 long：
		// day 足够大时 (day-1)*24000 会按 int32 溢出，随后 signed 拓宽。端口必须保留该溢出语义。
		long firstTickOfDay = (day - 1) * 24000 - 6000;
		Random random = new Random(mite$seed(level) + day);
		random.nextInt();

		for (int i = 0; i < 3 && random.nextInt(4) <= 0; i++) {
			long start = firstTickOfDay + random.nextInt(24000);
			int duration = random.nextInt(12000) + 6000;
			Event event = new Event(start, duration);

			if (!MiteMoon.isHarvestMoon(event.start, true) && !MiteMoon.isHarvestMoon(event.end, true)
					&& !MiteMoon.isHarvestMoon(event.start + 6000L, true) && !MiteMoon.isHarvestMoon(event.end - 6000L, true)
					&& !MiteMoon.isBloodMoon(event.start, false) && !MiteMoon.isBloodMoon(event.end, false)
					&& !MiteMoon.isBlueMoon(event.start, false) && !MiteMoon.isBlueMoon(event.end, false)) {
				events.add(event);
			}
		}

		if (MiteMoon.isBloodMoon(firstTickOfDay + SUNRISE_OFFSET_TICKS, false)) {
			Event event = new Event(firstTickOfDay + SUNRISE_OFFSET_TICKS, 13000);
			event.setStorm(event.start, event.end);
			events.add(event);
		}

		return events;
	}

	/** R196 {@code abw.generateWeatherEvents(int from_day, int to_day):6382-6390}。 */
	public static List<Event> generateWeatherEvents(Level level, int fromDay, int toDay) {
		List<Event> events = new ArrayList<>();

		for (int day = fromDay; day <= toDay; day++) {
			events.addAll(generateWeatherEvents(level, day));
		}

		return events;
	}

	/** R196 {@code abw.mergeWeatherEvents:6392-6422}。 */
	public static List<Event> mergeWeatherEvents(List<Event> events) {
		for (Event a : events) {
			if (a.removed) {
				continue;
			}

			for (Event b : events) {
				if (b == a || b.removed) {
					continue;
				}

				int padding = 6000;

				if (a.end + padding >= b.start && a.start <= b.end + padding) {
					a.setStartAndEnd(Math.min(a.start, b.start), Math.max(a.end, b.end));

					if (b.hasStorm() && !a.hasStorm()) {
						a.setStorm(b.startOfStorm, b.endOfStorm);
					}

					b.removed = true;
				}
			}
		}

		List<Event> merged = new ArrayList<>();

		for (Event event : events) {
			if (!event.removed) {
				merged.add(event);
			}
		}

		merged.sort(MiteWeather::compare);
		return merged;
	}

	/** R196 {@code abw.addRandomWindAndStormsToWeatherEvents:6424-6431}。 */
	public static List<Event> addRandomWindAndStorms(List<Event> events) {
		for (Event event : events) {
			event.randomizeType();
			event.addStorm();
		}

		return events;
	}

	/** R196 {@code abw.getWeatherEventsForToday:6437-6449} 的每日事件表缓存（canonical 字段 {@code weather_events_for_today}/{@code weather_events_for_day}）。 */
	private static final Map<Level, Today> WEATHER_EVENTS_FOR_TODAY = new WeakHashMap<>();

	private static final class Today {
		private final int day;
		private final List<Event> events;

		private Today(int day, List<Event> events) {
			this.day = day;
			this.events = events;
		}
	}

	/**
	 * R196 {@code abw.getWeatherEventsForToday:6437-6449}：按日缓存
	 * {@code addRandomWindAndStorms(merge(generate(day-1, day)))}，仅当缓存的日号变化时重建。
	 *
	 * <p>canonical 用字段 {@code weather_events_for_today}/{@code weather_events_for_day}（挂在世界对象上）；
	 * 端口以按 {@link Level} 的弱引用表承载（同 {@code MiteSpawnRate} 的按世界缓存写法）。缓存内容为
	 * {@code merge}/{@code randomizeType}/{@code addStorm} **完成态**且不消费世界 RNG ⇒ 与逐次重算等价（canonical 同）。
	 */
	public static List<Event> weatherEventsForToday(Level level, long unadjustedTick) {
		int day = dayOfWorld(unadjustedTick);
		Today cached = WEATHER_EVENTS_FOR_TODAY.get(level);

		if (cached != null && cached.day == day) {
			return cached.events;
		}

		List<Event> events = addRandomWindAndStorms(mergeWeatherEvents(generateWeatherEvents(level, day - 1, day)));
		WEATHER_EVENTS_FOR_TODAY.put(level, new Today(day, events));
		return events;
	}

	/** R196 {@code abw.getWeatherEventAt:6451-6475}：读取当日缓存表并返回命中的事件（无雷暴过滤，同 canonical 3 参默认）。 */
	public static Event eventAt(Level level, long unadjustedTick) {
		for (Event event : weatherEventsForToday(level, unadjustedTick)) {
			if (event.isOccurringAt(unadjustedTick)) {
				return event;
			}
		}

		return null;
	}

	/**
	 * R196 {@code abw.getWorldCreationTime():6638-6640} → {@code js.a(WorldSettings):1281}（世界建立时播种
	 * {@code System.currentTimeMillis()}）+ {@code WorldInfoShared:201-206/324-325}（**随存档持久**）
	 * ⇒ 端口载体 = {@link MiteWorldCreationTime}（SavedData；见 {@link #serverWorldCreationTime}）。
	 */

	/** R196 客户端世界由登录/重生包带入 {@code world_creation_time}（{@code bcw:149/848}）——本字段即其端口镜像（A09）。 */
	private static volatile long clientWorldCreationTime;

	/** A09：与客户端同源的登录同步值（canonical {@code hn:81} → {@code bcw:149}）。 */
	public static void setClientWorldCreationTime(long worldCreationTime) {
		clientWorldCreationTime = worldCreationTime;
	}

	/** 断线/换世界清理（客户端世界随连接重建）。 */
	/** R196 WorldInfoShared.random_seed_hashed (getRandomSeedHashed:63) for client fog posts (bfe:1515-1545). */
	public static volatile long clientHashedSeed;

	public static long getClientWorldCreationTime() {
		return clientWorldCreationTime;
	}

	public static void clearClientWorldCreationTime() {
		clientHashedSeed = 0L;
		clientWorldCreationTime = 0L;
	}

	/** A09：服务端世界创建时刻（登录时下发给客户端）。canonical {@code js:1281} 播种 + {@code WorldInfoShared} 持久。 */
	public static long serverWorldCreationTime(ServerLevel level) {
		// 批次十二裁定（#31）：R196 该值**随存档持久**（js:1281 仅世界建立时播种；WorldInfoShared:201-206 加载覆盖、
		// :324-325 写回；aee:217-218 区块校验和亦用它）⇒ 旧 WeakHashMap+currentTimeMillis() 的「每会话重播种」不忠实。
		return MiteWorldCreationTime.of(level);
	}

	/** R196 {@code generateWeatherEvents:6356} 的种子源 {@code getWorldCreationTime() + 维度 id×938473 + day}。 */
	private static long mite$seed(Level level) {
		if (!(level instanceof ServerLevel server)) {
			// A09：客户端用登录同步的会话值（原为恒 0 ⇒ 与服务端不同源）。
			return clientWorldCreationTime;
		}

		// generateWeatherEvents 仅主世界调用（abw:6345-6347），故维度 id 项（×938473）恒为 0。
		return serverWorldCreationTime(server);
	}
}
