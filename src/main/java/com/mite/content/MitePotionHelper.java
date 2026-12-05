package com.mite.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * R196 {@code zp}（PotionHelper）等效：把药水 subtype(damage) 解码为 {@code nj} 效果列表
 * {@code {effectId, durationTicks, amplifier}}，用于神庙/沼泽小屋宝箱的药水条目。
 *
 * <p>仅收录 {@code zp:428-448} 中 {@code m} 有条件式、因而可能被激活的效果（按 R196 {@code ni.a[]} 的 id 顺序迭代）。
 * 条件解析器 {@link #eval(String, int, int, int)} 与 {@code zp.a(String,int,int,int):166-288} 逐式等价；
 * 时长/等级按 {@code zp.b(int,boolean):290-335}。
 */
public final class MitePotionHelper {
	private MitePotionHelper() { }

	/** {id, name, instant, durationMultiplier}（instant=ni.b()，mult=ni.g()）。 */
	private static final Object[][] EFFECTS = {
			{1, "potion.moveSpeed", false, 1.0},
			{2, "potion.moveSlowdown", false, 0.5},
			{5, "potion.damageBoost", false, 1.0},
			{6, "potion.heal", true, 1.0},
			{7, "potion.harm", true, 0.5},
			{10, "potion.regeneration", false, 0.25},
			{12, "potion.fireResistance", false, 1.0},
			{14, "potion.invisibility", false, 1.0},
			{16, "potion.nightVision", false, 1.0},
			{18, "potion.weakness", false, 0.5},
			{19, "potion.poison", false, 0.25},
	};

	/** canonical {@code zp.m:428-439}（键为 ni.X.c()）。 */
	private static final Map<String, String> M = new LinkedHashMap<>();
	/** canonical {@code zp.n:440-448}。 */
	private static final Map<String, String> DUR = new HashMap<>();
	static {
		M.put("potion.regeneration", "0 & !1 & !2 & !3 & 0+6");
		M.put("potion.moveSpeed", "!0 & 1 & !2 & !3 & 1+6");
		M.put("potion.fireResistance", "0 & 1 & !2 & !3 & 0+6");
		M.put("potion.heal", "0 & !1 & 2 & !3");
		M.put("potion.poison", "!0 & !1 & 2 & !3 & 2+6");
		M.put("potion.weakness", "!0 & !1 & !2 & 3 & 3+6");
		M.put("potion.harm", "!0 & !1 & 2 & 3");
		M.put("potion.moveSlowdown", "!0 & 1 & !2 & 3 & 3+6");
		M.put("potion.damageBoost", "0 & !1 & !2 & 3 & 3+6");
		M.put("potion.nightVision", "!0 & 1 & 2 & !3 & 2+6");
		M.put("potion.invisibility", "!0 & 1 & 2 & 3 & 2+6");
		DUR.put("potion.moveSpeed", "5");
		DUR.put("potion.digSpeed", "5");
		DUR.put("potion.damageBoost", "5");
		DUR.put("potion.regeneration", "5");
		DUR.put("potion.harm", "5");
		DUR.put("potion.heal", "5");
		DUR.put("potion.resistance", "5");
		DUR.put("potion.poison", "5");
	}

	public record Effect(int id, int duration, int amplifier) { }

	/** canonical {@code zp.b(int,boolean):290-335}（{@code var1} 忽略：无隐藏效果）。 */
	public static List<Effect> decode(int damage) {
		List<Effect> result = new ArrayList<>();
		for (Object[] e : EFFECTS) {
			String name = (String) e[1];
			String cond = M.get(name);
			if (cond == null) continue;
			int level = eval(cond, 0, cond.length(), damage);
			if (level <= 0) continue;
			int amplifier = 0;
			String dcond = DUR.get(name);
			if (dcond != null) {
				amplifier = eval(dcond, 0, dcond.length(), damage);
				if (amplifier < 0) amplifier = 0;
			}
			boolean instant = (Boolean) e[2];
			double mult = (Double) e[3];
			int duration;
			if (instant) {
				duration = 1; // zp:308-310
			} else {
				duration = 1200 * (level * 3 + (level - 1) * 2);
				duration >>= amplifier;
				duration = (int) Math.round(duration * mult);
				if ((damage & 16384) != 0) duration = (int) Math.round(duration * 0.75 + 0.5);
			}
			result.add(new Effect((Integer) e[0], duration, amplifier));
		}
		return result;
	}

	/** canonical {@code zp.a(String,int,int,int):166-288}。 */
	private static int eval(String s, int start, int end, int damage) {
		if (start >= s.length() || end < 0 || start >= end) return 0;
		int bar = s.indexOf('|', start);
		if (bar >= 0 && bar < end) {
			int left = eval(s, start, bar - 1, damage);
			if (left > 0) return left;
			int right = eval(s, bar + 1, end, damage);
			return right > 0 ? right : 0;
		}
		int amp = s.indexOf('&', start);
		if (amp >= 0 && amp < end) {
			int left = eval(s, start, amp - 1, damage);
			if (left <= 0) return 0;
			int right = eval(s, amp + 1, end, damage);
			if (right <= 0) return 0;
			return Math.max(left, right);
		}
		boolean negate = false, star = false, subtract = false, has = false;
		int op = -1, bit = 0, starBit = 0, acc = 0;
		for (int i = start; i < end; i++) {
			char c = s.charAt(i);
			if (c >= '0' && c <= '9') {
				if (star) { starBit = c - '0'; has = true; }
				else { bit = bit * 10 + (c - '0'); has = true; }
			} else if (c == '*') {
				star = true;
			} else if (c == '!') {
				if (has) { acc += clause(negate, star, subtract, op, bit, starBit, damage); negate = star = subtract = has = false; starBit = 0; bit = 0; op = -1; }
				negate = true;
			} else if (c == '-') {
				if (has) { acc += clause(negate, star, subtract, op, bit, starBit, damage); negate = star = subtract = has = false; starBit = 0; bit = 0; op = -1; }
				subtract = true;
			} else if (c == '=' || c == '<' || c == '>') {
				if (has) { acc += clause(negate, star, subtract, op, bit, starBit, damage); negate = star = subtract = has = false; starBit = 0; bit = 0; op = -1; }
				op = c == '=' ? 0 : c == '<' ? 2 : 1;
			} else if (c == '+') {
				if (has) { acc += clause(negate, star, subtract, op, bit, starBit, damage); negate = star = subtract = has = false; starBit = 0; bit = 0; op = -1; }
			}
		}
		if (has) acc += clause(negate, star, subtract, op, bit, starBit, damage);
		return acc;
	}

	/** canonical {@code zp.a(boolean,boolean,boolean,int,int,int,int):130-155}。 */
	private static int clause(boolean negate, boolean and, boolean subtract, int op, int bit, int starBit, int damage) {
		int v = 0;
		if (negate) {
			v = bitSet(damage, bit) ? 0 : 1;
		} else if (op != -1) {
			if (op == 0 && popcount(damage) == bit) v = 1;
			else if (op == 1 && popcount(damage) > bit) v = 1;
			else if (op == 2 && popcount(damage) < bit) v = 1;
		} else {
			v = bitSet(damage, bit) ? 1 : 0;
		}
		if (and) v *= starBit;
		if (subtract) v *= -1;
		return v;
	}

	private static boolean bitSet(int damage, int bit) {
		return (damage & (1 << bit)) != 0;
	}

	/** canonical {@code zp.h(int):157-164}。 */
	private static int popcount(int v) {
		int n;
		for (n = 0; v > 0; n++) v &= v - 1;
		return n;
	}

	/** canonical {@code zp.a(int,String):357-420}：酿造材料位运算（+置位 -清位 !翻转 &要求）。 */
	public static int applyIngredient(int subtype, String rule) {
		int n = 0;
		boolean has = false, flip = false, clear = false, require = false;
		for (int i = 0; i < rule.length(); i++) {
			char c = rule.charAt(i);
			if (c >= '0' && c <= '9') {
				n = n * 10 + (c - '0');
				has = true;
			} else if (c == '!' || c == '-' || c == '+' || c == '&') {
				if (has) {
					subtype = bitOp(subtype, n, clear, flip, require);
					flip = clear = require = has = false;
					n = 0;
				}
				if (c == '!') flip = true;
				else if (c == '-') clear = true;
				else if (c == '&') require = true;
			}
		}
		if (has) subtype = bitOp(subtype, n, clear, flip, require);
		return subtype & 32767;
	}

	/** canonical {@code zp.a(int,int,boolean,boolean,boolean):337-355}。 */
	private static int bitOp(int v, int bit, boolean clear, boolean flip, boolean require) {
		if (require) {
			if (!bitSet(v, bit)) return 0;
		} else if (clear) {
			v &= ~(1 << bit);
		} else if (flip) {
			v ^= 1 << bit;
		} else {
			v |= 1 << bit;
		}
		return v;
	}

	/** R196 {@code yc.w()} 药水材料串（yc.java:37,72,89,94,114,116,123,125-127,131,155）；非材料返回 null。 */
	public static String ingredientRule(String itemId) {
		return switch (itemId) {
			case "minecraft:sugar" -> "-0+1-2-3&4-4+13";
			case "minecraft:ghast_tear" -> "+0-1-2-3&4-4+13";
			case "minecraft:spider_eye" -> "-0-1+2-3&4-4+13";
			case "minecraft:fermented_spider_eye" -> "-0+3-4+13";
			case "minecraft:glistering_melon_slice" -> "+0-1+2-3&4-4+13";
			case "minecraft:blaze_powder" -> "+0-1-2+3&4-4+13";
			case "minecraft:magma_cream" -> "+0+1-2-3&4-4+13";
			case "minecraft:redstone" -> "-5+6-7";
			case "minecraft:glowstone_dust" -> "+5-6-7";
			case "minecraft:gunpowder" -> "+14&13-13";
			case "minecraft:golden_carrot" -> "-0+1+2-3+13&4-4";
			case "minecraft:nether_wart" -> "+4";
			default -> null;
		};
	}

	/** R196 {@code yp.c(int)}：无效果时为 null（zp.b:291 初值 null）。 */
	public static List<Effect> effectsOrNull(int subtype) {
		List<Effect> list = decode(subtype);
		return list.isEmpty() ? null : list;
	}

	/** canonical {@code arx.l()/u()} 单瓶判定：返回新 subtype，未改变返回 -1。 */
	public static int brewResult(int old, String rule) {
		int next = applyIngredient(old, rule);
		boolean oldSplash = (old & 16384) != 0, nextSplash = (next & 16384) != 0;
		List<Effect> a = effectsOrNull(old), b = effectsOrNull(next);
		boolean differentLists = old != next && (a != null || b != null); // yp.c caches non-null lists per subtype; null == null // yp.a 缓存：不同 subtype → 不同引用
		if ((old <= 0 || differentLists) && (a == null || !a.equals(b) && b != null)) {
			return old != next ? next : -1;
		}
		if (!oldSplash && nextSplash) return next;
		return -1;
	}
}