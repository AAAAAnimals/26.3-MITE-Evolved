package com.mite.content;

/**
 * R196 射线阻抗（canonical {@code Raycast.java:12/193-218}）——工单 #40 步骤 ③ 基础。
 *
 * <pre>
 * MAX_IMPEDANCE = 100；addImpedance(i) = impedance += i；
 * isFullyImpeded(policy):
 *   policy == -1 (TERMINATE)            → true
 *   policy == 0  (IGNORE)               → false
 *   policy 1..9  (IMPEDE_BY_10/50/90)   → addImpedance(policy*10) >= 100
 *   policy == 11 (TERMINATE_10_PERCENT) → originator==null ? false : RNG.chance_in_10[...] && RNG.chance_in_4[...]
 *   policy == 15 (TERMINATE_50_PERCENT) → originator==null ? false : RNG.chance_in_2[...] && RNG.chance_in_4[...]
 *   其它                                → 报错 + true
 * </pre>
 *
 * <p><b>登记（未做，最小续接点）</b>：{@code 11}/{@code 15} 分支依赖发起实体的
 * {@code raycast_seed_offset} + {@code k} 与 {@code RNG.chance_in_10}/{@code chance_in_4} 表（端口
 * {@code MiteRngTables} 现仅有 {@code chanceIn2}/{@code chanceIn16}）——本类以
 * {@code terminateChance} 谓词承载该分支，表与游标随 `MiteRaycast`/#37 落地。
 */
public final class MiteRaycastImpedance {
	/** canonical {@code Raycast.MAX_IMPEDANCE}。 */
	public static final int MAX_IMPEDANCE = 100;

	private int impedance;

	public int impedance() {
		return this.impedance;
	}

	public void clear() {
		this.impedance = 0;
	}

	/** canonical {@code addImpedance}。 */
	public int add(int amount) {
		this.impedance += amount;
		return this.impedance;
	}

	/** canonical {@code isFullyImpeded(policy)}；{@code terminateChance} 承载 11/15 的发起实体随机分支。 */
	public boolean isFullyImpeded(int policy, java.util.function.IntPredicate terminateChance) {
		if (policy == MiteRaycastPolicies.TERMINATE) {
			return true;
		}

		if (policy == MiteRaycastPolicies.IGNORE) {
			return false;
		}

		if (policy >= MiteRaycastPolicies.IMPEDE_BY_10 && policy <= MiteRaycastPolicies.IMPEDE_BY_90) {
			return this.add(policy * 10) >= MAX_IMPEDANCE;
		}

		if (policy == MiteRaycastPolicies.TERMINATE_10_PERCENT
				|| policy == MiteRaycastPolicies.TERMINATE_50_PERCENT) {
			return terminateChance != null && terminateChance.test(policy);
		}

		return true; // canonical：unhandled policy → 报错 + true
	}
}
