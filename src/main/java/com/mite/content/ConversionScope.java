package com.mite.content;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 转换作用域（S1-038）：把**感染/治愈**两条 {@code convertTo} 链的"源效果/吸收继承抑制"限定到精确调用。
 *
 * <p>依据：{@code reviews/S1-036-review.md}、{@code reviews/S1-037-review.md}、{@code reviews/S1-037-R1-review.md}；
 * 技术验证见 {@code reference/single-port/features/S1-037-conversion-scope-probe.md}（隔离逻辑 62/62）。
 *
 * <p><b>本类不含 Minecraft 依赖</b>（字段均为 {@link Object}），故可被隔离回归测试直接编译运行（生产 helper 本体）。
 *
 * <h2>机制</h2>
 * <ol>
 *   <li><b>请求 token</b>：caller 包装在 {@code original.call} 周围
 *       {@link #markNextConversion(Request)} / {@link #restorePending(Request)}（finally）。
 *       只保证<b>当前已核委托链</b>（3 参委托 4 参，原样传递 {@code type/params/after}）；
 *       <b>不</b>承诺外部以完全相同四引用抢先调用也能精准（{@code spawnReason} 不在匹配内）。</li>
 *   <li><b>frame（身份 token）</b>：{@code Mob.convertTo(4 参)} 的<b>方法级</b>包装
 *       {@link #enterConversion} → {@code try} 原调用 → {@code finally} {@link #exitConversion(Frame)}，
 *       使**每次**调用（含未标记/独立/异常）自清理。</li>
 *   <li><b>短作用域绑定</b>：{@code ConversionType.convert(from,to,params)} 调用点
 *       {@link #bindTarget(Frame, Object)} 返回旧 target，{@code finally} {@link #restoreTarget(Frame, Object)}
 *       按**捕获的 frame** 恢复（不读 {@link #current()}）。</li>
 *   <li><b>判定</b>：{@link #suppressFor(Object, Object)} 仅看**顶层** frame，且 {@code marked} 且
 *       {@code from==frame.source && to==frame.target}（精确引用）。未标记嵌套（同源/异源/构造器/回调重入）
 *       其 frame 未标记 → 遮蔽外层，不误命中。</li>
 * </ol>
 *
 * <p><b>边界</b>：不吞异常；未匹配的公共调用按原样执行；{@code pending}/{@code frame} 空时移除 ThreadLocal，
 * 不保留实体引用。frame 的"按身份移除"是**防御分支**，不是严格 LIFO 校验。
 */
public final class ConversionScope {
	/** 请求 token：标识"预期由某 caller 发起的一次转换"。 */
	public static final class Request {
		private final Object source;
		private final Object type;
		private final Object params;
		private final Object after;

		public Request(Object source, Object type, Object params, Object after) {
			this.source = source;
			this.type = type;
			this.params = params;
			this.after = after;
		}

		/** 仅比较引用；{@code spawnReason} 不参与（见类注释）。 */
		boolean matches(Object source, Object type, Object params, Object after) {
			return this.source == source && this.type == type && this.params == params && this.after == after;
		}
	}

	/** 单次转换 frame（身份 token）。 */
	public static final class Frame {
		private final Object source;
		private final Object type;
		private final Object params;
		private final Object after;
		private final boolean marked;
		private Object target;

		Frame(Object source, Object type, Object params, Object after, boolean marked) {
			this.source = source;
			this.type = type;
			this.params = params;
			this.after = after;
			this.marked = marked;
		}

		/** frame 的源实体引用（供 {@code type.convert} 调用点核对）。 */
		public Object source() {
			return this.source;
		}
	}

	private static final ThreadLocal<Deque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);
	private static final ThreadLocal<Request> PENDING = ThreadLocal.withInitial(() -> null);

	private ConversionScope() {
	}

	/** caller 包装：设置请求 token；返回原 pending（供 finally 恢复，不覆盖外层请求）。 */
	public static Request markNextConversion(Request req) {
		Request prev = PENDING.get();
		PENDING.set(req);
		return prev;
	}

	/** caller finally：恢复原 pending；为 {@code null} 时移除 ThreadLocal（不保留引用）。 */
	public static void restorePending(Request prev) {
		if (prev == null) {
			PENDING.remove();
		} else {
			PENDING.set(prev);
		}
	}

	/**
	 * {@code Mob.convertTo(4 参)} 方法级包装入口：仅当 pending 请求与本次调用的
	 * {@code source/type/params/after} **全部匹配**时消费之并标记本 frame；不匹配则保留 pending。
	 */
	public static Frame enterConversion(Object source, Object type, Object params, Object after) {
		Request req = PENDING.get();
		boolean marked = false;
		if (req != null && req.matches(source, type, params, after)) {
			PENDING.remove();
			marked = true;
		}
		Frame f = new Frame(source, type, params, after, marked);
		FRAMES.get().push(f);
		return f;
	}

	/**
	 * 方法级 finally：退出本 frame。栈顶为本次 frame 时弹出；否则**防御性**按身份移除该实例
	 * （不是严格 LIFO 校验，只是避免误弹栈顶遗留对象）。栈空则移除 ThreadLocal。
	 */
	public static void exitConversion(Frame frame) {
		Deque<Frame> d = FRAMES.get();
		if (d.peek() == frame) {
			d.pop();
		} else {
			d.removeFirstOccurrence(frame);
		}
		if (d.isEmpty()) {
			FRAMES.remove();
		}
	}

	/** {@code type.convert} 短作用域：绑定目标，返回捕获 frame 的旧 target。 */
	public static Object bindTarget(Frame frame, Object target) {
		Object prev = frame.target;
		frame.target = target;
		return prev;
	}

	/** 短作用域 finally：按**捕获的 frame** 恢复旧 target（不读 {@link #current()}）。 */
	public static void restoreTarget(Frame frame, Object prev) {
		frame.target = prev;
	}

	/** 顶层 frame；无则 {@code null}。 */
	public static Frame current() {
		return FRAMES.get().peek();
	}

	/** 抑制判定：仅**顶层** frame 且 {@code marked} 且 {@code from}/{@code to} 精确引用匹配。 */
	public static boolean suppressFor(Object from, Object to) {
		Frame f = FRAMES.get().peek();
		return f != null && f.marked && f.source == from && f.target == to;
	}
}
