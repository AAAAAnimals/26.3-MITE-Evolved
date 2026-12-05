package com.mite.content;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * R196 爆炸坐标集合的**顺序载体**。
 *
 * <p>canonical 依据（{@code reference/MITE-R196-verified-src}）：</p>
 * <ul>
 *   <li>{@code abr.java:20} {@code public List h = new ArrayList();}、{@code abr.java:94}
 *       {@code HashSet var2 = new HashSet();}、{@code abr.java:135} {@code var2.add(new aco(var22, var23, var24));}、
 *       {@code abr.java:148} {@code this.h.addAll(var2);} ——主趟收集的是 {@code HashSet<aco>}，
 *       冻结成 {@code ArrayList} 后的迭代序 = {@code HashSet} 桶序。</li>
 *   <li>{@code aco.java:1-30}：方块整数坐标三元组，{@code equals} 逐字段比较，
 *       <b>{@code hashCode = a * 8976890 + b * 981131 + c}</b>（{@code aco.java:27-29}）。</li>
 *   <li>消费点：{@code abr.java:217}（主趟逐块破坏）与 {@code abr.java:261}（火循环）。
 *       火循环对每个候选位置才抽一次私有 {@code Random.nextInt(3)}（{@code abr.java:267}），
 *       故**候选顺序**决定同一随机流下哪个位置被点燃 —— 顺序必须与 canonical 逐位一致。</li>
 * </ul>
 *
 * <p>26.3 的 {@code HashSet<BlockPos>}（{@code ServerExplosion.toBlowSet}）用的是
 * {@code BlockPos.hashCode}，与 {@code aco.hashCode} 不同值 ⇒ 桶序不同 ⇒
 * 不能直接复用宿主集合的顺序。此类用 canonical 的 hashCode 公式重建同一个集合：
 * 插入顺序 = 预趟射线遍历顺序（与 canonical {@code var2.add} 同序），
 * 迭代顺序 = JDK {@code HashSet} 的桶序（容量增长点与 canonical 完全相同），
 * 因此 {@link #ordered()} 给出的位置序列与 canonical {@code this.h} 逐位一致。</p>
 *
 * <p>本类只做顺序还原，不改变任何数值/概率/时序语义。</p>
 */
public final class MiteR196ExplosionOrder {
	/** canonical {@code aco}：方块整数坐标 + {@code aco.java:27-29} 的 hashCode 公式。 */
	private static final class Key {
		private final int x;
		private final int y;
		private final int z;

		private Key(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof Key key)) {
				return false;
			}

			return key.x == this.x && key.y == this.y && key.z == this.z;
		}

		@Override
		public int hashCode() {
			// canonical aco.java:27-29：a * 8976890 + b * 981131 + c（a=x，b=y，c=z）。
			return this.x * 8976890 + this.y * 981131 + this.z;
		}

		private BlockPos toPos() {
			return new BlockPos(this.x, this.y, this.z);
		}
	}

	private final Set<Key> keys = new HashSet<>();

	/** 等价于 canonical {@code var2.add(new aco(x, y, z))}；重复坐标只保留首次。 */
	public boolean add(BlockPos pos) {
		return this.keys.add(new Key(pos.getX(), pos.getY(), pos.getZ()));
	}

	public boolean isEmpty() {
		return this.keys.isEmpty();
	}

	public int size() {
		return this.keys.size();
	}

	/** 等价于 canonical {@code new ArrayList<>(var2)} 的迭代序（{@code HashSet} 桶序）。 */
	public List<BlockPos> ordered() {
		List<BlockPos> out = new ArrayList<>(this.keys.size());
		for (Key key : this.keys) {
			out.add(key.toPos());
		}

		return out;
	}
}
