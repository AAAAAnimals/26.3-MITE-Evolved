package com.mite.content;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * R196 {@code EntityLivingBase.AI_retarget} 的端口载体。
 *
 * <p>canonical 依据：
 * <ul>
 *   <li>{@code og.java:38} {@code public of AI_retarget;} —— 挂在活体上的「外部指定目标」字段；</li>
 *   <li>{@code og.java:1577-1596} {@code setTarget(of target)}：
 *       <pre>
 *       if (target != null &amp;&amp; target.M) target = null;      // :1578-1580 死目标清零
 *       if (this.bf()) {
 *           if (this.m() == null) this.AI_retarget = target;  // :1583-1585 仅当前无目标时记下
 *           this.d(target);                                   // :1587 真正写入目标
 *       }
 *       </pre>
 *       —— 关键：只有**外部** {@code setTarget} 才会写 {@code AI_retarget}；目标 AI 自己推进时走的是
 *       {@code d(target)}（{@code qy.java:140} {@code this.c.d(this.g)}），**不**回流；</li>
 *   <li>{@code qy.java:95-113} {@code a()}（canUse）：先看 {@code AI_retarget}，存活则直接取用并返回 true
 *       （{@code :99-101}），死亡则清空后继续；此分支**跳过了** {@code :107-109} 的 {@code nextInt(b)} 抽签
 *       ⇒ 抽签次数必须与 hinted 路径互斥，否则 RNG 序列不同。</li>
 * </ul>
 *
 * <p>端口实现：以 {@link WeakHashMap} 承载（实体存活期内等价于字段），
 * {@link #beginAiAssignment(Mob)}/{@link #endAiAssignment(Mob)} 标记「目标 AI 内部写入」区间，
 * 用来复现 canonical 里 {@code setTarget} 与 {@code d(target)} 两种写入的区分。
 */
public final class MiteAIRetarget {
	private MiteAIRetarget() {
	}

	/** {@code og.java:38}：外部指定目标的待消费槽位。 */
	private static final Map<Mob, LivingEntity> HINT = Collections.synchronizedMap(new WeakHashMap<>());

	/** {@code qy.java:140} 的「目标 AI 内部写入」区间标记；区间内的 {@code setTarget} 不写 {@code AI_retarget}。 */
	private static final Set<Mob> AI_ASSIGNMENT = Collections.newSetFromMap(new WeakHashMap<Mob, Boolean>());

	/**
	 * {@code og.java:1577-1585}：外部 {@code setTarget} 的一次调用。
	 *
	 * @param mob    被设置目标的生物
	 * @param target 传入的目标（可为 null）
	 */
	public static void noteExternalAssignment(Mob mob, LivingEntity target) {
		if (mob.level().isClientSide()) {
			return;
		}
		// canonical `qy:140` 的 `d(g)` 等价路径：目标 AI 自己写入，不回流 AI_retarget。
		if (AI_ASSIGNMENT.contains(mob)) {
			return;
		}
		// `og:1583` —— 只有当前**没有**目标时才记下 hint。
		if (mob.getTarget() != null) {
			return;
		}
		// `og:1578-1580` 死目标清零 + `qy:98` `!this.c.AI_retarget.M`。
		if (target == null || target.isRemoved() || !target.isAlive()) {
			HINT.remove(mob);
			return;
		}
		HINT.put(mob, target);
	}

	/**
	 * {@code qy.java:96-105}：取出并消费 hint；已死/已移除的目标按 canonical 丢弃并返回 null
	 * （随后调用方继续走正常扫描路径）。
	 */
	public static LivingEntity poll(Mob mob) {
		LivingEntity hinted = HINT.remove(mob);
		if (hinted == null) {
			return null;
		}
		if (hinted.isRemoved() || !hinted.isAlive()) {
			return null;
		}
		return hinted;
	}

	/** 进入「目标 AI 内部写入」区间。 */
	public static void beginAiAssignment(Mob mob) {
		AI_ASSIGNMENT.add(mob);
	}

	/** 退出「目标 AI 内部写入」区间。 */
	public static void endAiAssignment(Mob mob) {
		AI_ASSIGNMENT.remove(mob);
	}

	/** 实体卸载/转换时清理残余，避免弱表里留下半状态。 */
	public static void clear(Mob mob) {
		HINT.remove(mob);
		AI_ASSIGNMENT.remove(mob);
	}
}
