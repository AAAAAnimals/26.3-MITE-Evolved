package com.mite.content;

/**
 * R196 破坏链的**带位上下文**（2001 事件数据的位 16-20 的服务端一半）。
 *
 * <p>canonical 把「这次破坏是什么性质」编码进 2001 事件数据：
 *
 * <pre>
 * bfl.java:86-90   SFX_2001_WAS_SILK_HARVESTED = 位16
 *                  SFX_2001_SUPPRESS_SOUND    = 位17
 *                  SFX_2001_WAS_NOT_LEGAL     = 位18
 *                  SFX_2001_FOR_AI_BREAK_DOOR = 位19
 *                  SFX_2001_FOR_PARTNER_BLOCK = 位20
 * bfl.java:2591-2634 客户端读位并清位：位16 ⇒ 玻璃步声换石头声、玻璃/冰不画碎块；
 *                    位17 ⇒ **不播**破坏声（碎块照画）；位18 ⇒ 雪块用专用碎屑粒子；
 *                    位19/20 ⇒ 门扇/伙伴方块的特化粒子与重派发。
 * abw.java:1194-1218 通用破坏链 destroyBlock(info, drop_as_item, suppress_sound)：
 *                  `if (suppress_sound) data |= 位17; if (info.wasNotLegal()) data |= 位18;`
 * </pre>
 *
 * <p>26.3 的 2001 数据是**方块状态 id**（{@code LevelEventHandler.java:293 case 2001:}
 * → {@code Block.stateById(data)}），位 16 之上没有空闲位可用（会破坏状态解码），所以本 mod 的
 * 做法是「另发事件 id + 客户端分派」：位16 由 {@link MiteSilkGlassEvent#ID}（20114）承载、
 * 位19 由 {@link MiteR196DoorDamageEvent#ID}（20115）承载。本类是同一个思路的服务端**上下文载体**：
 * 生产端在调 {@code level.destroyBlock(...)} 前后用本类标注「静音 / 非合法破坏」，
 * 供后续把位17/位18 接到 2001 生产漏斗（{@code Block.spawnDestroyByEntityParticles}）的注入点读取。
 *
 * <p>为什么需要上下文而不是参数：26.3 的 {@code Level.destroyBlock(pos, dropBlock, breaker, recursion)}
 * 与 {@code Block.spawnDestroyByEntityParticles(level, entity, pos, state)} 都没有「静音/非合法」参数，
 * 而 canonical 的作者（{@code BlockFalling.java:116} 的沙砾压碎、{@code aqz.java:1097} 的自非法移除）
 * 恰恰是在**调用点**决定这两位的。
 */
public final class MiteBreakContext {
	/** 位17：不播破坏声（碎块照画）。 */
	private static final int SUPPRESS_SOUND = 1;
	/** 位18：非合法破坏（雪块专用碎屑粒子）。 */
	private static final int WAS_NOT_LEGAL = 2;

	private static final ThreadLocal<int[]> CURRENT = ThreadLocal.withInitial(() -> new int[1]);
	private static final ThreadLocal<int[]> SAVED = ThreadLocal.withInitial(() -> new int[1]);
	private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

	private MiteBreakContext() {
	}

	/**
	 * canonical {@code BlockFalling.java:116}：沙砾/沙子落定压碎同格方块时
	 * {@code world.destroyBlock(new BlockBreakInfo(world,x,y,z).setWasNotLegal(), true, true)}
	 * ⇒ {@code drop_as_item=true}、{@code suppress_sound=true}、{@code wasNotLegal=true}（位17+位18）。
	 */
	public static void enterCrushSilentNotLegal() {
		enter(SUPPRESS_SOUND | WAS_NOT_LEGAL);
	}

	/** canonical {@code aqz.java:1097}：方块自行非法移除（{@code setWasNotLegal()}，不静音）。 */
	public static void enterNotLegal() {
		enter(WAS_NOT_LEGAL);
	}

	/** canonical 伙伴方块重派发（{@code bfl.java:2629-2630}）：只静音（位17）。 */
	public static void enterSuppressSound() {
		enter(SUPPRESS_SOUND);
	}

	private static void enter(int mask) {
		int[] depth = DEPTH.get();
		int[] saved = SAVED.get();
		int[] current = CURRENT.get();
		saved[0] = current[0];
		current[0] = mask;
		depth[0]++;
	}

	/** 与 {@code enter*} 成对使用（必须放在 finally 里）。 */
	public static void exit() {
		int[] depth = DEPTH.get();
		if (depth[0] <= 0) {
			return;
		}
		depth[0]--;
		CURRENT.get()[0] = SAVED.get()[0];
	}

	/** 本次破坏是否静音（canonical 位17）。 */
	public static boolean suppressSound() {
		return (CURRENT.get()[0] & SUPPRESS_SOUND) != 0;
	}

	/** 本次破坏是否「非合法」（canonical 位18 ⇒ 雪块专用碎屑粒子）。 */
	public static boolean wasNotLegal() {
		return (CURRENT.get()[0] & WAS_NOT_LEGAL) != 0;
	}
}
