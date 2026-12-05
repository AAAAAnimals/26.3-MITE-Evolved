package com.mite.content;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.entity.player.Player;

/**
 * R196 {@code of.collided_with_gelatinous_cube}（{@code Boolean} 瞬时字段）的端口载体。
 *
 * <p><b>canonical 三件套</b>（三处必须成对，否则标志永远不清或永远不置）：
 * <ol>
 *   <li><b>置位</b>（立方体侧）：{@code EntityCubic.java:320-330 b_(uf player)} —— 通过
 *       {@code e(player) <= getReachSquared() && canSeeEntity(player)} 门后，
 *       {@code if (this.slowsPlayerOnContact()) player.collided_with_gelatinous_cube = true;}
 *       （{@code :322-324}）。注意这两行**在** {@code if (this.onServer()) attackEntityAsMob(player)}
 *       （{@code :326-328}）之外 ⇒ 只要接触就置位，与是否造成伤害无关、也不消耗随机数。
 *       {@code slowsPlayerOnContact()} 默认 {@code true}（{@code EntityCubic.java:376-378}），
 *       <b>岩浆怪覆写为 false</b>（{@code tl.java:146-148}）。</li>
 *   <li><b>清位</b>（玩家侧）：{@code uf.java:712}，在 {@code moveEntityWithHeading} 的
 *       {@code List var5 = this.q.b(this, var4)} 实体扫描**之前**无条件置 {@code false}
 *       （{@code :711} 先按乘客/自身算 {@code var4} 搜索盒：有乘客时 {@code E.a(o.E).b(1.0,0.0,1.0)}，
 *       否则 {@code E.b(1.0,0.5,1.0)}）。</li>
 *   <li><b>消费</b>（玩家侧）：{@code uf.java:1630-1633}，按位把水平输入
 *       {@code par1 *= 0.4F; par2 *= 0.4F}（前后 + 左右），再 {@code super.e(par1, par2)}。</li>
 * </ol>
 *
 * <p><b>契约</b>（与主窗/W01 约定）：
 * <ul>
 *   <li>{@link #mark(Player)}：只置位，<b>不抽随机、不写 NBT</b>（canonical 是 {@code of} 的瞬时字段，
 *       既不入存档也不参与任何随机流）。</li>
 *   <li>{@link #slowDown(Player)}：读位并清位（原子「读后清」），W01 在
 *       {@code travel}/{@code moveEntityWithHeading} 等价点用它决定是否 ×0.4。</li>
 *   <li>{@link #clear(Player)}：单独清位，供 W01 在「实体扫描之前」按 {@code uf:712} 主动清。</li>
 *   <li>{@link #isMarked(Player)}：只读，仅供断言/回执核对，<b>不得</b>用于行为分支。</li>
 * </ul>
 *
 * <p><b>登记</b>：canonical 两侧（客户端与服务端）都会各自置位——{@code b_} 在客户端同样被调用，
 * 而 {@code uf:1630-1633} 的输入缩放在两端都生效。端口目前只在服务端 {@code dealDamage} 路径置位
 * （26.3 的 {@code AbstractCubeMob.dealDamage} 由 {@code hurtServer} 驱动），因此客户端标志恒为 false；
 * 服务端移动判定不受影响（客户端只是没有预测性的减速手感），属已登记差异。
 */
public final class MiteGelatinousContact {

	private static final Map<Player, Boolean> MARKED = Collections.synchronizedMap(new WeakHashMap<>());

	private MiteGelatinousContact() {
	}

	/** 立方体侧置位（{@code EntityCubic:322-324}）。不抽随机、不写 NBT。 */
	public static void mark(Player player) {
		if (player != null) {
			MARKED.put(player, Boolean.TRUE);
		}
	}

	/** 读位并清位（{@code uf:1630-1633} 的消费点）；未标记时返回 false。 */
	public static boolean slowDown(Player player) {
		if (player == null) {
			return false;
		}
		return Boolean.TRUE.equals(MARKED.remove(player));
	}

	/** 只清位（{@code uf:712} 的「扫描前清」）。 */
	public static void clear(Player player) {
		if (player != null) {
			MARKED.remove(player);
		}
	}

	/** 只读，仅供断言/回执核对。 */
	public static boolean isMarked(Player player) {
		return player != null && Boolean.TRUE.equals(MARKED.get(player));
	}
}
