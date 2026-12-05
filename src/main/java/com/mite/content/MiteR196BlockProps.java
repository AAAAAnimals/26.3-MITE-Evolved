package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * canonical {@code aqz.is_solid[]}（注册期 per-metadata solid 常量）的运行时查询面。
 *
 * <p>为什么需要它：canonical 的「方块是否 solid」**不是**由碰撞形状推出来的，而是注册期一次算好的
 * 布尔表 —— {@code aqz.java:391-405}：
 * <pre>
 *   for (int metadata = 0; metadata &lt; 16; metadata++) {
 *      if (this.is_solid[metadata] = this.isSolid(this.is_solid, metadata)) { is_never_solid = false; }
 *      else { is_always_solid = false; }
 *   }
 * </pre>
 * 默认实现 {@code aqz.java:2180-2182} 返回 {@code true}；覆写类（{@code BlockPlant} 等 21 个类）另有形状/状态语义。
 * 26.3 的 {@code BlockState.isSolid()} 返回 {@code BlockBehaviour.legacySolid}，那是
 * {@code calculateSolid()} 由 <b>碰撞形状</b>推出来的（{@code BlockBehaviour.java:483-494}、{@code :543-545}），
 * 两者不是同一个语义，不能互相替代。
 *
 * <p>数据源 {@code data/mite/reference/r196_block_solid.tsv}（221 个注册 id × 16 metadata = 3536 数据行，
 * 每行带 canonical 证据列）。经 {@code data/mite/reference/port_to_r196_ids.tsv}（{@code kind=block}）
 * 机械 join 到端口方块 id；**找不到条目一律返回 {@link Solid#UNKNOWN}** 并记一次诊断，
 * 绝不回落到 {@code BlockState.isSolid()} 假装成功（那会把「未知」变成「猜测」）。
 *
 * <p>逐规则出处：
 * <ul>
 *   <li>{@code DEFAULT_TRUE} —— {@code aqz.java:2180-2182}（166/221 个 id）；</li>
 *   <li>{@code FALSE_ALL} —— 21 个覆写类返回 false（{@code BlockPlant.java:82-84}、{@code amx/amy/anf/aoi/apb/apc/aps/aqb/aqe/aqj/aqw/arg/ark/arl/arm/arp/aru} 各自的 {@code isSolid} 行），共 52 个 id；</li>
 *   <li>{@code TRUE_ALL} —— {@code aro.java:56-58}（睡莲 id 111）；</li>
 *   <li>{@code SNOW_DEPTH} —— {@code arf.java:202-204} {@code getDepth(metadata) > 1}（雪层 id 78，{@code getDepth = (metadata &amp; 7) + 1}）；</li>
 *   <li>{@code META_BIT4_CLOSED} —— {@code aog.java:130-132} 栅栏门 id 107：{@code (metadata &amp; 4) == 0}（关闭）时 solid。</li>
 * </ul>
 */
public final class MiteR196BlockProps {

	/** 三态：命中表、或明确未知（未知绝不折算成 true/false）。 */
	public enum Solid {
		TRUE,
		FALSE,
		UNKNOWN
	}

	private enum Rule {
		DEFAULT_TRUE,
		FALSE_ALL,
		TRUE_ALL,
		SNOW_DEPTH,
		META_BIT4_CLOSED
	}

	private static final String SOLID_TABLE = "/data/mite/reference/r196_block_solid.tsv";
	private static final String PORT_IDS = "/data/mite/reference/port_to_r196_ids.tsv";

	/** 端口方块 id → 规则（含 R196 id，供诊断打印）。 */
	private static Map<String, Entry> TABLE;

	private static final AtomicInteger UNKNOWN_HITS = new AtomicInteger();
	private static volatile String lastUnknown = "";
	private static volatile boolean unknownReported;

	private MiteR196BlockProps() {
	}

	private static final class Entry {
		final int r196Id;
		final Rule rule;
		final String evidence;

		Entry(int r196Id, Rule rule, String evidence) {
			this.r196Id = r196Id;
			this.rule = rule;
			this.evidence = evidence;
		}
	}

	private static synchronized Map<String, Entry> table() {
		if (TABLE != null) {
			return TABLE;
		}

		// 1) R196 id -> 规则（同 id 的 16 行只取首行的 rule，metadata 差异由规则函数表达）。
		Map<Integer, Rule> ruleByR196 = rulesByR196();

		// 2) 端口方块 id -> R196 id（kind=block），join 上一步的规则。
		Map<String, Entry> result = new HashMap<>();

		try (InputStream in = MiteR196BlockProps.class.getResourceAsStream(PORT_IDS)) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 3 || !"block".equals(cells[1])) {
						continue;
					}

					int r196 = Integer.parseInt(cells[2].trim());
					Rule rule = ruleByR196.get(r196);

					if (rule != null) {
						result.put(cells[0].trim(), new Entry(r196, rule, cells[0].trim() + " -> " + r196));
					}
				}
			}
		} catch (Exception ignored) {
			// 同上：宁缺勿猜。
		}

		TABLE = result;
		return TABLE;
	}

	private static Rule parseRule(String text) {
		for (Rule rule : Rule.values()) {
			if (rule.name().equals(text)) {
				return rule;
			}
		}

		return null;
	}

	/**
	 * 该方块状态在 canonical {@code aqz.is_solid[metadata]} 下的取值（带 state 级缓存）。
	 *
	 * <p>缓存语义：26.3 的 {@link BlockState} 按方块在注册期一次性创建、全局驻留（无新实例），故用
	 * {@link java.util.IdentityHashMap} 做恒等缓存即可；**只缓存明确的 TRUE/FALSE**，{@code UNKNOWN} 每次重算，
	 * 保证 {@link #unknownHits()} 的计数与 {@link #lastUnknown()} 和未加缓存时逐次一致（不回落、不吞诊断）。
	 */
	public static Solid isSolid(BlockState state) {
		if (state == null) {
			return unknown("<null state>");
		}

		synchronized (STATE_CACHE) {
			Solid cached = STATE_CACHE.get(state);

			if (cached != null) {
				return cached;
			}
		}

		Solid computed = computeSolid(state);

		if (computed != Solid.UNKNOWN) {
			synchronized (STATE_CACHE) {
				STATE_CACHE.put(state, computed);
			}
		}

		return computed;
	}

	/**
	 * 该方块状态在 canonical {@code aqz.is_solid[metadata]} 下的取值。
	 *
	 * @return {@link Solid#UNKNOWN} = 端口方块没有 R196 id 映射、或 R196 id 不在注册表、或状态缺所需属性
	 */
	private static Solid computeSolid(BlockState state) {
		if (state == null) {
			return unknown("<null state>");
		}

		String portId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		Entry entry = table().get(portId);

		if (entry == null) {
			return unknown(portId);
		}

		switch (entry.rule) {
			case DEFAULT_TRUE:
				return Solid.TRUE;
			case FALSE_ALL:
				return Solid.FALSE;
			case TRUE_ALL:
				return Solid.TRUE;
			case SNOW_DEPTH:
				// arf.java:202-204：getDepth(metadata) = (metadata & 7) + 1；solid ⇔ depth > 1。
				if (!state.hasProperty(BlockStateProperties.LAYERS)) {
					return unknown(portId + " (no LAYERS)");
				}

				return state.getValue(BlockStateProperties.LAYERS) > 1 ? Solid.TRUE : Solid.FALSE;
			case META_BIT4_CLOSED:
				// aog.java:130-132：m_(metadata) = (metadata & 4) != 0 = 开；solid ⇔ 关闭。
				if (!state.hasProperty(BlockStateProperties.OPEN)) {
					return unknown(portId + " (no OPEN)");
				}

				return state.getValue(BlockStateProperties.OPEN) ? Solid.FALSE : Solid.TRUE;
			default:
				return unknown(portId);
		}
	}

	/** 便捷布尔口径：只有明确 TRUE 才 true（UNKNOWN 视为「不 solid」但已记诊断，调用方可用 {@link #isSolid} 区分）。 */
	public static boolean isSolidOrFalse(BlockState state) {
		return isSolid(state) == Solid.TRUE;
	}

	/** 按 canonical id + metadata 直接查表（不经过端口映射；供自检/工具使用）。 */
	public static Solid isSolid(int r196Id, int metadata) {
		Map<Integer, Rule> rules = rulesByR196();
		Rule rule = rules.get(r196Id);

		if (rule == null) {
			return unknown("r196 id " + r196Id);
		}

		int meta = metadata & 15;

		switch (rule) {
			case FALSE_ALL:
				return Solid.FALSE;
			case TRUE_ALL:
			case DEFAULT_TRUE:
				return Solid.TRUE;
			case SNOW_DEPTH:
				return ((meta & 7) + 1) > 1 ? Solid.TRUE : Solid.FALSE;
			case META_BIT4_CLOSED:
				return (meta & 4) == 0 ? Solid.TRUE : Solid.FALSE;
			default:
				return unknown("r196 id " + r196Id);
		}
	}

	private static Map<Integer, Rule> RULE_BY_ID;

	/** BlockState 恒等缓存（只存 TRUE/FALSE；UNKNOWN 不缓存，见 {@link #isSolid(BlockState)}）。 */
	private static final Map<BlockState, Solid> STATE_CACHE = new java.util.IdentityHashMap<>();

	/**
	 * canonical {@code aqz.is_solid[metadata]} 的规则表：直接读 {@value #SOLID_TABLE} 的 221 条 id（与端口映射无关），
	 * 因此按 {@code (r196Id, metadata)} 查询时不会因为「该 id 没有端口方块」而被误判成 UNKNOWN。
	 */
	private static synchronized Map<Integer, Rule> rulesByR196() {
		if (RULE_BY_ID != null) {
			return RULE_BY_ID;
		}

		Map<Integer, Rule> rules = new HashMap<>();

		try (InputStream in = MiteR196BlockProps.class.getResourceAsStream(SOLID_TABLE)) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 6) {
						continue;
					}

					int id = Integer.parseInt(cells[0].trim());
					Rule rule = parseRule(cells[5].trim());

					if (rule != null && !rules.containsKey(id)) {
						rules.put(id, rule);
					}
				}
			}
		} catch (Exception ignored) {
			// 资源缺失 ⇒ 空表 ⇒ 所有查询 UNKNOWN（不伪造 true/false）。
		}

		RULE_BY_ID = rules;
		return RULE_BY_ID;
	}

	private static Solid unknown(String what) {
		UNKNOWN_HITS.incrementAndGet();
		lastUnknown = what;

		if (!unknownReported) {
			unknownReported = true;
			com.mite.MiteMod.LOGGER.warn("[mite] MiteR196BlockProps: 未在 r196_block_solid.tsv 命中 solid 规则 -> {}（返回 UNKNOWN；不回落到 BlockState.isSolid()）", what);
		}

		return Solid.UNKNOWN;
	}

	/** 诊断计数（自检/回执用）。 */
	public static int unknownHits() {
		return UNKNOWN_HITS.get();
	}

	/** 最近一次 UNKNOWN 的对象描述。 */
	public static String lastUnknown() {
		return lastUnknown;
	}
}
