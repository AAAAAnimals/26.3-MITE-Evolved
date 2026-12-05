package com.mite.content;

import net.minecraft.world.entity.ai.targeting.TargetingConditions;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

/**
 * canonical {@code px.java}`（R196「按 2% 随机门找最近玩家」）的 goal 载体（O-246 A.1）。
 *
 * <pre>
 * px:9-23   构造：this.e = 0.02F（默认 2% 门）；this.a(2) = mutexBits LOOK
 * px:25-29  a(): if (this.b.aD().nextFloat() &gt;= this.e) return false;      // 每扫描一次 nextFloat
 * px:49-52  c(): this.d = 40 + this.b.aD().nextInt(40)                    // start 时一次 nextInt(40)
 * px:44-47  b(): 目标存活 &amp;&amp; 距离² &lt;= range² &amp;&amp; this.d &gt; 0
 * </pre>
 *
 * <p><b>节拍</b>：{@code canUse()} 由 {@code GoalSelector} 每 **3 tick** 扫描一次（`O-290`/`pt:9/10/57`），
 * 因此这里的 {@code nextFloat()} 与 {@code nextInt(40)} 都是"**每扫描一次**"量级，不是每 tick。
 *
 * <p>为什么不用裸 {@code NearestAttackableTargetGoal}：它没有 2% 门，也没有"保持 40+nextInt(40) 次扫描"的窗口
 * （R196 的 {@code d} 是**扫描计数**，不是 tick 计数）。
 */
public class MiteR196PlayerTargetGoal extends NearestAttackableTargetGoal<Player> {
	/** canonical {@code px:13} {@code this.e = 0.02F}。 */
	public static final float GATE = 0.02F;

	/** canonical {@code px:5} {@code this.d}：剩余保持次数（每次扫描 −1）。 */
	private int keepScans;

	public MiteR196PlayerTargetGoal(Mob mob, boolean mustSee, TargetingConditions.Selector selector) {
		// randomInterval = 0：R196 的门是这个类自己的 nextFloat，不是现代 target goal 的 nextInt(interval)。
		super(mob, Player.class, 0, mustSee, false, selector);
	}

	/** canonical {@code px:25-29}：先抽 nextFloat，未过 2% 门直接 false（不消耗别的随机）。 */
	@Override
	public boolean canUse() {
		if (this.mob.getRandom().nextFloat() >= GATE) {
			return false;
		}

		return super.canUse();
	}

	/** canonical {@code px:49-52}：start 时 {@code d = 40 + nextInt(40)}。 */
	@Override
	public void start() {
		super.start();
		this.keepScans = 40 + this.mob.getRandom().nextInt(40);
	}

	/** canonical {@code px:44-47}：target 仍有效且 {@code d > 0}；这里把 {@code d} 折算成扫描次数。 */
	@Override
	public boolean canContinueToUse() {
		if (this.keepScans <= 0) {
			return false;
		}

		this.keepScans--;
		return super.canContinueToUse();
	}
}
