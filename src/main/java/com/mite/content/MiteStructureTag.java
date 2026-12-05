package com.mite.content;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * S1-066 结构准备：最小 NBT 记录模型（canonical {@code by}/{@code cl}/{@code cg}/{@code ce} 的等价真实记录）。
 *
 * <p>承载类型：int / boolean / String / int[] / 子 compound / compound 列表 / **int[] 列表**（canonical {@code ce} 列表，
 * 如矿井 Entrances，STR-PREP-04：不得用 compound 包 BB 冒充原类型）。{@code contains} 语义同 canonical {@code b(name)}。
 * 深度 {@code equals} 用于原记录模型的往返断言。实际磁盘边界见 {@link MiteR196StructureNbtCodec}；
 * native 未知字段的其余 R196 标量/数组通过底层 compound 保留，旧文本 codec 仅供调试。
 */
public final class MiteStructureTag {
	private final Map<String, Object> values = new HashMap<>();

	public boolean contains(String key) {
		return this.values.containsKey(key);
	}

	public void putInt(String key, int value) {
		this.values.put(key, value);
	}

	public void putBoolean(String key, boolean value) {
		this.values.put(key, value);
	}

	public void putString(String key, String value) {
		if (value == null) throw new IllegalArgumentException("Empty string not allowed"); // ck:15-16
		this.values.put(key, value);
	}

	public void putIntArray(String key, int[] value) {
		this.values.put(key, value.clone());
	}

	public void putCompound(String key, MiteStructureTag value) {
		this.values.put(key, value);
	}

	public void putList(String key, List<MiteStructureTag> value) {
		this.values.put(key, new ArrayList<>(value));
	}

	/** canonical {@code cg} of {@code ce}（int[6] 列表，如 Entrances）——真实类型保持。 */
	public void putIntArrayList(String key, List<int[]> value) {
		List<int[]> copy = new ArrayList<>(value.size());
		for (int[] a : value) {
			copy.add(a.clone());
		}
		this.values.put(key, copy);
	}

	public int getInt(String key) {
		Object v = this.values.get(key);
		return v instanceof Integer i ? i : 0;
	}

	public boolean getBoolean(String key) {
		Object v = this.values.get(key);
		return v instanceof Boolean b ? b : v instanceof Byte byteValue ? byteValue != 0 : false;
	}

	public String getString(String key) {
		Object v = this.values.get(key);
		return v instanceof String s ? s : "";
	}

	public int[] getIntArray(String key) {
		Object v = this.values.get(key);
		return v instanceof int[] a ? a.clone() : new int[0];
	}

	public MiteStructureTag getCompound(String key) {
		return this.values.get(key) instanceof MiteStructureTag t ? t : null;
	}

	@SuppressWarnings("unchecked")
	public List<MiteStructureTag> getList(String key) {
		Object v = this.values.get(key);
		return v instanceof List<?> l && (l.isEmpty() || l.get(0) instanceof MiteStructureTag) ? (List<MiteStructureTag>) l : new ArrayList<>();
	}

	@SuppressWarnings("unchecked")
	public List<int[]> getIntArrayList(String key) {
		Object v = this.values.get(key);
		if (v instanceof List<?> l) {
			List<int[]> out = new ArrayList<>(l.size());
			for (Object o : l) {
				out.add(((int[]) o).clone());
			}
			return out;
		}
		return new ArrayList<>();
	}

	Map<String, Object> rawValues() {
		return this.values;
	}

	// ===== 类型检查 / 严格读取（STR-PREP-03 修复：反序列化路径必须类型严格，不静默默认） =====
	public boolean isInt(String key) {
		return this.values.get(key) instanceof Integer;
	}

	public boolean isBoolean(String key) {
		Object value = this.values.get(key);
		return value instanceof Boolean || value instanceof Byte; // native bx stores boolean as a byte
	}

	public boolean isString(String key) {
		return this.values.get(key) instanceof String;
	}

	public boolean isIntArray(String key) {
		return this.values.get(key) instanceof int[];
	}

	public boolean isCompoundList(String key) {
		Object v = this.values.get(key);
		if (!(v instanceof List<?> l)) {
			return false;
		}
		for (Object o : l) {
			if (!(o instanceof MiteStructureTag)) {
				return false;
			}
		}
		return true;
	}

	public boolean isIntArrayList(String key) {
		Object v = this.values.get(key);
		if (!(v instanceof List<?> l)) {
			return false;
		}
		for (Object o : l) {
			if (!(o instanceof int[])) {
				return false;
			}
		}
		return true;
	}

	public int requireInt(String key) {
		if (!this.contains(key)) return 0;
		if (!this.isInt(key)) {
			throw new ClassCastException("MiteStructureTag: expected int at '" + key + "'");
		}
		return this.getInt(key);
	}

	public boolean requireBoolean(String key) {
		if (!this.contains(key)) return false;
		if (!this.isBoolean(key)) {
			throw new ClassCastException("MiteStructureTag: expected boolean at '" + key + "'");
		}
		return this.getBoolean(key);
	}

	public String requireString(String key) {
		if (!this.contains(key)) return "";
		if (!this.isString(key)) {
			throw new ClassCastException("MiteStructureTag: expected string at '" + key + "'");
		}
		return this.getString(key);
	}

	public int[] requireIntArray(String key) {
		if (!this.contains(key)) return new int[0];
		if (!this.isIntArray(key)) {
			throw new ClassCastException("MiteStructureTag: expected int[] at '" + key + "'");
		}
		return this.getIntArray(key);
	}

	/** by.m checks the list container; callers cast each cg.b element only as they consume it. */
	@SuppressWarnings("unchecked")
	public List<MiteStructureTag> requireCompoundList(String key) {
		if (!this.contains(key)) return new ArrayList<>();
		if (!(this.values.get(key) instanceof List<?> list)) {
			throw new ClassCastException("MiteStructureTag: expected list at '" + key + "'");
		}
		return (List<MiteStructureTag>) list;
	}

	@SuppressWarnings("unchecked")
	public List<int[]> requireIntArrayList(String key) {
		if (!this.contains(key)) return new ArrayList<>();
		if (!(this.values.get(key) instanceof List<?> list)) {
			throw new ClassCastException("MiteStructureTag: expected list at '" + key + "'");
		}
		return (List<int[]>) list;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof MiteStructureTag other)) {
			return false;
		}
		if (!this.values.keySet().equals(other.values.keySet())) {
			return false;
		}
		for (Map.Entry<String, Object> e : this.values.entrySet()) {
			if (!valueEquals(e.getValue(), other.values.get(e.getKey()))) {
				return false;
			}
		}
		return true;
	}

	private static boolean valueEquals(Object a, Object b) {
		if (a instanceof int[] ia) {
			return b instanceof int[] ib && Arrays.equals(ia, ib);
		}
		if (a instanceof List<?> la) {
			if (!(b instanceof List<?> lb) || la.size() != lb.size()) {
				return false;
			}
			for (int i = 0; i < la.size(); i++) {
				if (!valueEquals(la.get(i), lb.get(i))) {
					return false;
				}
			}
			return true;
		}
		return Objects.equals(a, b);
	}

	@Override
	public int hashCode() {
		int h = 0;
		for (Map.Entry<String, Object> e : this.values.entrySet()) {
			h = h * 31 + e.getKey().hashCode();
			h = h * 31 + valueHash(e.getValue());
		}
		return h;
	}

	private static int valueHash(Object v) {
		if (v instanceof int[] a) {
			return Arrays.hashCode(a);
		}
		if (v instanceof List<?> l) {
			int h = 1;
			for (Object o : l) {
				h = h * 31 + valueHash(o);
			}
			return h;
		}
		return Objects.hashCode(v);
	}
}
