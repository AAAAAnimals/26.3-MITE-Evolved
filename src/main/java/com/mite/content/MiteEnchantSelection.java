package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.RandomSource;

/**
 * R196 附魔选择算法（{@code aaw.b(random, stack, enchantment_levels):265-325}），参数化 by 候选元数据。
 *
 * <p>流程：{@code randomness=1+(rand.nextFloat()-0.5)*0.5}，{@code adjusted=(int)(levels*randomness)}（&lt;1→1）；
 * 循环直到 {@code adjusted>0}：取候选（每个附魔取「minCost(level)&le;adjusted」的最大等级）→ 去冲突（默认同 id 互斥，
 * 子类可覆盖）→ 按权重选取 → 若 {@code chosen<2 && 候选>1 && hasLevels && rand.nextInt(2)==0} 则等级降为
 * {@code rand.nextInt(level)+1} → 加入并扣 {@code minCost(level)}（无等级附魔扣 minCost(3)）再 {@code -5}；
 * 若 {@code adjusted<5 || chosen>2} 结束；末尾固定槽数抽取，已选槽置 null 后重抽。
 *
 * <p>元数据（difficulty/numLevels/hasLevels/weight/冲突）由调用方（逐附魔表）提供；本类只含算法。
 */
public final class MiteEnchantSelection {
	private MiteEnchantSelection() {
	}

	/** 单个附魔元数据。{@code weight} = R196 {@code aau.c()}（= 稀有度 standard_weight）。 */
	public record Candidate(int id, int difficulty, int numLevels, boolean hasLevels, int weight) {
		public int minCost(int level) {
			return MiteEnchantLevels.minEnchantmentLevelsCost(level, this.difficulty, this.numLevels, this.hasLevels);
		}
	}

	/** 选中结果：附魔 id 与等级。 */
	public record Selected(int id, int level) {
	}

	/** 默认冲突：同一附魔不重复（R196 {@code aau.a(other) = this != other} → 仅去除自身重复）。 */
	public static boolean defaultConflict(int chosenId, int candidateId) {
		return chosenId == candidateId;
	}

	/**
	 * R196 {@code aaw.b}。{@code conflict} 返回 true 表示候选与已选互斥（默认 {@link #defaultConflict}）。
	 */
	public static List<Selected> select(RandomSource random, List<Candidate> allCandidates, int enchantmentLevels,
			Conflict conflict) {
		float randomness = 1.0F + (random.nextFloat() - 0.5F) * 0.5F;
		int adjusted = (int) (enchantmentLevels * randomness);

		if (adjusted < 1) {
			adjusted = 1;
		}

		List<Selected> chosen = new ArrayList<>();

		while (adjusted > 0) {
			List<Candidate> possible = candidatesFor(adjusted, allCandidates);

			if (possible.isEmpty()) {
				break;
			}

			possible.removeIf(candidate -> {
				for (Selected c : chosen) {
					if (conflict.isConflict(c.id(), candidate.id())) {
						return true;
					}
				}
				return false;
			});

			if (possible.isEmpty()) {
				break;
			}

			Candidate pick = weightedPick(random, possible);
			int level = topLevel(pick, adjusted);

			if (chosen.size() < 2 && possible.size() > 1 && pick.hasLevels() && random.nextInt(2) == 0) {
				level = random.nextInt(level) + 1;
			}

			chosen.add(new Selected(pick.id(), level));
			adjusted -= pick.minCost(pick.hasLevels() ? level : 3);
			adjusted -= 5;

			if (adjusted < 5 || chosen.size() > 2) {
				break;
			}
		}

		// R196 aaw.b:311-324: bound stays fixed; a previously selected null slot consumes a draw.
		List<Selected> shuffled = new ArrayList<>(chosen);
		List<Selected> result = new ArrayList<>();
		int remaining = shuffled.size();

		while (remaining > 0) {
			int index = random.nextInt(shuffled.size());
			Selected selected = shuffled.get(index);
			if (selected != null) {
				result.add(selected);
				shuffled.set(index, null);
				remaining--;
			}
		}

		return result.isEmpty() ? null : result;
	}

	private static List<Candidate> candidatesFor(int adjusted, List<Candidate> all) {
		// aaw.b(levels,stack): HashMap<Integer,abb>, inserted in aau.b numeric order.
		// Its bucket iteration drives weighted choice; registry/list order changes both picks and RNG.
		java.util.Map<Integer, Candidate> possible = new java.util.HashMap<>();

		for (Candidate candidate : all) {
			if (topLevel(candidate, adjusted) > 0) {
				possible.put(candidate.id(), candidate);
			}
		}

		return new ArrayList<>(possible.values());
	}

	/** R196 {@code aaw.b(levels, stack)}：取「minCost(level)&le;levels」的最大等级；无候选返回 0。 */
	private static int topLevel(Candidate candidate, int levels) {
		if (candidate.hasLevels()) {
			for (int level = candidate.numLevels(); level > 0; level--) {
				if (candidate.minCost(level) <= levels) {
					return level;
				}
			}
			return 0;
		}

		return candidate.minCost(3) <= levels ? 1 : 0;
	}

	/** R196 {@code mi.a(random, values)}：按权重选取，消费一次 {@code nextInt(Σweight)}。 */
	private static Candidate weightedPick(RandomSource random, List<Candidate> values) {
		int total = 0;

		for (Candidate c : values) {
			total += c.weight();
		}

		int r = random.nextInt(total);

		for (Candidate c : values) {
			r -= c.weight();

			if (r < 0) {
				return c;
			}
		}

		return values.get(values.size() - 1);
	}

	/** 冲突判定接口。 */
	public interface Conflict {
		boolean isConflict(int chosenId, int candidateId);
	}
}
