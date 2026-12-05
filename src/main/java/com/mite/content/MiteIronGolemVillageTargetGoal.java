package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;

/**
 * R196 铁傀儡的**选目标任务**（canonical {@code qw extends re}，{@code sd.java:19} 注册于 target selector 优先位 1），
 * O-293 第 1 项。
 *
 * <pre>
 * qw:11-29  public boolean a() {
 *              rj var1 = this.a.bT();                       // 傀儡缓存的村庄（sd.bk:35-49 每 70+rand(50) tick 刷新）
 *              if (var1 == null) return false;
 *              this.b = var1.b(this.a);                     // rj:204-218 = 村庄"被警告敌人"里最近者
 *              if (!this.a(this.b, false)) {                // re:65-125 合法性
 *                 if (this.c.aD().nextInt(20) == 0) {       // 5%（**只在这条分支**抽）
 *                    this.b = var1.c(this.a);               // rj:220-238 = 最近一个声望 ≤ −15 的玩家
 *                    return this.a(this.b, false);
 *                 } else {
 *                    return false;
 *                 }
 *              } else {
 *                 return true;
 *              }
 *           }
 * qw:31-35  public void c() { this.a.d(this.b); super.c(); }   // 选中即设目标
 * </pre>
 *
 * <p><b>RNG（红线）</b>：{@code nextInt(20)} 用**傀儡自己的** {@code getRandom()}，位置固定在
 * "warned 目标不合法"之后、{@code rj.c} 之前，每 tick 至多 1 次；本类是 target goal ⇒ {@code canUse} 随 goal 扫描
 * （{@code O-290}：每 3 tick 一次）。
 *
 * <p><b>合法性判定</b>（{@code re.a(of,false):65-125}）在本类的 {@link #isValidTarget} 里按可移植部分复刻：
 * 非空、非自身、存活、{@code canAttack}（含类别/驯服过滤）、创造模式玩家排除（{@code bG.a} invulnerable）。
 *
 * <p><b>登记（缺口，逐条给 canonical 行号）</b>：
 * <ol>
 *   <li>{@code re:110-122} 的「路径可达性」子检查（{@code this.a==true} 时，{@code a(of):127-142} 先
 *       {@code e = 10 + aD().nextInt(5)}，再按寻路终点与目标的水平距离 ≤ 1.5 判定）——**未复刻**：
 *       它自带一次 {@code nextInt(5)}，且依赖 R196 {@code alf/atc} 的终点语义；现代 {@code Path} 不等价；</li>
 *   <li>{@code re:98} 的 {@code this.c.b(x,y,z)}（活动范围/离巢判定）未接；</li>
 *   <li>{@code re:86-93} 的 {@code ok}（村民类）驯服/主人排除对铁傀儡不适用（{@code sd} 不是 {@code ok}）⇒ 不实现；</li>
 *   <li>{@code re:40-46} 的 sight 记忆（{@code mustSee=false}，{@code qw} 构造传 {@code false}）⇒ 不参与。</li>
 * </ol>
 *
 * <p><b>解除</b>：canonical **没有**"解除"逻辑（每次扫描重新选目标）；现代 {@link TargetGoal#canContinueToUse} 负责
 * 目标存活/可达/队伍检查。上一版端口自加的"只解除自己设的目标"安全网**已删除**（canonical 无）。
 */
public class MiteIronGolemVillageTargetGoal extends TargetGoal {
	private final IronGolem golem;

	/** canonical {@code qw:3} {@code of b}：本 tick 选中的目标。 */
	private LivingEntity selected;

	private int reachCache;
	private int reachCacheTime;

	public MiteIronGolemVillageTargetGoal(IronGolem golem) {
		super(golem, false, true);   // canonical qw:6 `super(var1, false, true)`（mustSee=false）
		this.golem = golem;
		this.setFlags(java.util.EnumSet.of(Goal.Flag.TARGET));   // canonical qw:8 `this.a(1)`
	}

	/** canonical {@code qw.a():11-29}。 */
	@Override
	public boolean canUse() {
		this.selected = null;

		MiteVillageRuntime village = ((MiteGolemVillageAccess) (Object) this.golem).mite$village();   // bT()

		if (village == null) {
			return false;
		}

		LivingEntity warned = (LivingEntity) village.nearestFellow(
				(left, right) -> distanceSq((net.minecraft.world.entity.Entity) left,
						(net.minecraft.world.entity.Entity) right),
				this.golem);   // rj:204-218

		if (!this.isValidTarget(warned)) {
			if (this.golem.getRandom().nextInt(20) != 0) {   // qw:20（5%，**仅此分支**）
				return false;
			}

			LivingEntity hostile = (LivingEntity) village.nearestHostilePlayer(
					name -> villagePlayer(this.golem, name),
					(player, from) -> distanceSq((net.minecraft.world.entity.Entity) player,
							(net.minecraft.world.entity.Entity) from),
					this.golem);   // rj:220-238

			if (!this.isValidTarget(hostile)) {
				return false;
			}

			this.selected = hostile;
			this.targetMob = hostile;
			return true;
		}

		this.selected = warned;
		this.targetMob = warned;
		return true;
	}

	/** canonical {@code qw.c():31-35}：{@code this.a.d(this.b)}。 */
	@Override
	public void start() {
		this.golem.setTarget(this.selected);
		this.reachCache = 0;
		this.reachCacheTime = 0;
		super.start();
	}

	/** canonical {@code re.a(of,false):65-125} 的可移植部分（见类注释「登记」）。 */
	private boolean isValidTarget(LivingEntity target) {
		if (target == null || target == this.golem) {
			return false;
		}

		if (!target.isAlive()) {
			return false;
		}

		if (!this.golem.canAttack(target)) {   // re:78 `this.c.a(class)`
			return false;
		}

		if (target instanceof Player player && player.isCreative()) {   // re:94 `bG.a`（invulnerable）
			return false;
		}

		if (!this.golem.isWithinHome(target.blockPosition())) return false;
		if (--this.reachCacheTime <= 0) this.reachCache = 0;
		if (this.reachCache == 0) {
			this.reachCacheTime = 10 + this.golem.getRandom().nextInt(5);
			net.minecraft.world.level.pathfinder.Path path = this.golem.getNavigation().createPath(target, 0);
			net.minecraft.world.level.pathfinder.Node end = path == null ? null : path.getEndNode();
			int dx = end == null ? 0 : end.x - target.getBlockX();
			int dz = end == null ? 0 : end.z - target.getBlockZ();
			this.reachCache = end != null && dx * dx + dz * dz <= 2.25 ? 1 : 2;
		}
		return this.reachCache != 2;
	}

	private static double distanceSq(net.minecraft.world.entity.Entity a, net.minecraft.world.entity.Entity b) {
		return a.distanceToSqr(b);
	}

	private static Object villagePlayer(IronGolem golem, String name) {
		if (!(golem.level() instanceof ServerLevel level) || level.getServer() == null) {
			return null;
		}

		return level.getServer().getPlayerList().getPlayerByName(name);
	}
}
