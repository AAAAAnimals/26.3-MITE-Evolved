package com.mite.content;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;

/**
 * 普通蠹虫（canonical {@code tq}，{@code tq.e_():23-25 = false} ⇒ 走旧 {@code on.bl} 调度链而非新 AI）
 * 的完整旧 AI 端口，按 {@code on.bl():28-254} 逐段承接，游走承接 {@code on.bK():256-299}，
 * 攻击承接 {@code tq.a(nn,float):73-78}，无路收尾承接 {@code tq.bl():159-165}。
 *
 * <p><b>结构适配说明（唯一组织性偏离，不改语义）</b>：26.3 没有 {@code on.bl} 每 tick 调度器，
 * 现代目标/近战 goals 已摘除（{@code R196SilverfishAttributesMixin.mite$removeModernInfestation}
 * 摘 MergeWithStone/WakeUpFriends；{@code R196SilverfishLegacyAiMixin.mite$addLegacyAi} 摘 targetSelector
 * 全部目标与 MeleeAttackGoal）；本类以一个每 tick 必跑的 Goal 承接整条旧链
 * （{@code canUse() = true} ⇒ GoalSelector 每 tick 调 {@link #tick()} = {@code on.bl} 体）。
 * flee 分支（{@code on.bl:42-56}）对普通蠹虫不可达：{@code tq} 不覆写 {@code considerStopFleeing}/
 * {@code has_decided_to_flee} 触发链且前任已核对 fleeing 对 tq 基本不可达 —— 端口按 false 常量内联，不承载代码。
 *
 * <p><b>收尾次序（同 tick 红线）</b>：canonical {@code tq.bl:116 super.bl()} → {@code :117-157 递减+扫描}
 * → {@code :159-165 收尾}。现代 {@code customServerAiStep} 在 {@code goalSelector.tick()} 之后
 * （{@code Mob:730} vs {@code :738}），故 {@link #bl()} 只打 {@code ranThisTick} 标记，收尾由
 * {@link #runTickTail()} 在 {@code R196SilverfishAttributesMixin#customServerAiStep} 的
 * 「递减 + 扫描」之后回调执行（经 {@code R196SilverfishLegacyAiBridge#mite$runLegacyAiTail()}）。
 *
 * <p><b>API 映射</b>（逐处登记于行注释）：
 * <ul>
 *   <li>{@code on.bl:58 getTicksExistedWithOffset()} → {@code tickCount + getId()*47}（{@code nn:308-310}，
 *       本库既有口径，见 {@code MiteMeleeAttackGoal.java:122}）;</li>
 *   <li>{@code on.bl:36 getMaxTargettingRange() + R100 封顶 24F} → {@link W07R196GoalSupport#targetRange}
 *       （og:1276-1290 + on:36-40）；</li>
 *   <li>{@code on.ab nextFloat/nextInt} → {@code mob.getRandom()};</li>
 *   <li>{@code q.a(this,j,max,!,false,avoidsWater,true)} → {@code createPursuitPath()}
 *       （无 per-call max_path_length 参数，登记为适配近似）；</li>
 *   <li>{@code q.a(this,x,y,z,10.0F,...)} → {@code navigation.createPath(x,y,z, accuracy=1)};</li>
 *   <li>{@code alf.b() 路径走完} → {@code Path.isDone()}; {@code bp.a() 下一节点} → 现代 navigation 内部推进
 *       （端口不复刻逐节点推进，见 followPath 注释）；</li>
 *   <li>{@code og.hasLineOfStrike(nn):1629-1642} → {@link MiteAiWorld#hasLineOfStrike};</li>
 *   <li>{@code tq.aC 攻击冷却} → {@code R196SilverfishLegacyAiMixin} 的 @Unique 字段
 *       {@code mite$legacyAttackCooldown}（经 {@code R196SilverfishLegacyAiBridge} 存取；
 *       与 push 碰撞攻击共用同一冷却，R196 本就是同一 EntityLivingBase.aC 字段）；</li>
 *   <li>{@code on.bl:146 last_tick_harmed_by_cactus} → mixin 侧 @Unique 字段
 *       {@code mite$lastCactusHarmTick}（仙人掌伤害源打点，见 mixin 注释）。</li>
 * </ul>
 *
 * <p><b>RNG 顺序红线</b>：每 tick 的随机调用序列与 canonical 相同 ——
 * 目标分支：{@code nextFloat()<0.01F}（on:75）先于 {@code nextInt(150)}（on:143）；
 * 游走 {@code bK}：10 次 {@code nextInt(13)/nextInt(7)/nextInt(13)}（on:273-275）。
 */
public class MiteSilverfishLegacyAiGoal extends Goal {
	/** canonical {@code on.bl:37 use_R100_pathing_adjustments}（R196 恒 true）。 */
	private static final boolean USE_R100_PATHING_ADJUSTMENTS = true;

	private final Silverfish mob;
	/** canonical {@code on.bp}（当前路径）。 */
	private Path path;
	/** canonical {@code on.j}（目标实体）；经 {@code on.bN()/setEntityToAttack:328-350} 语义同步到 modern target。 */
	private LivingEntity target;
	/**
	 * 本 tick 的 {@code bl()} 是否真的跑过。canonical 的 {@code tq.bl:159-165} 收尾由
	 * {@code R196SilverfishAttributesMixin#customServerAiStep} 在「递减 + 扫描」之后回调
	 * （见 {@link #runTickTail()}）；若本 tick goal 被暂停（被更高优先级 MOVE goal 抢占），
	 * 主体未跑则不得单独执行收尾，否则会出现 canonical 不可能的 {@code j=null / bK()}。
	 */
	private boolean ranThisTick;

	public MiteSilverfishLegacyAiGoal(Silverfish mob) {
		this.mob = mob;
		// canonical 旧链无 flag 概念；MOVE+LOOK 由本 goal 独占（on.bl 内转向/移动同 tick 顺序执行）。
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		// 旧 AI 无 canUse；只要服务端存在就每 tick 跑（on.bl 由实体 tick 无条件调用）。
		return !this.mob.level().isClientSide();
	}

	@Override
	public boolean canContinueToUse() {
		return this.canUse();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.path = null;
		this.target = null;
	}

	@Override
	public void stop() {
		this.path = null;
		this.target = null;
		this.ranThisTick = false;
		this.mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		this.bl();
	}

	/**
	 * canonical {@code tq.bl:159-165} 收尾，**由 {@code R196SilverfishAttributesMixin#customServerAiStep}
	 * 在「受击唤醒计数递减 + infested-stone 扫描」之后调用**（canonical 次序：
	 * {@code tq.bl:116 super.bl()} → {@code :117-157 递减+扫描} → {@code :159-165 收尾}）。
	 *
	 * <p>原先在 {@link #bl()} 末尾直接调用 ⇒ 收尾早于扫描，且与扫描共用同一 tick 时
	 * {@code nextInt} 相对顺序与 canonical 相反；现改为外部回调，保「每 tick 恰好一次」。
	 */
	public void runTickTail() {
		if (!this.ranThisTick) {
			return; // 本 tick 主体未执行 ⇒ 不做收尾（见 ranThisTick 注释）。
		}
		this.ranThisTick = false;
		this.tqTail();
	}

	// =========================================================================================
	// on.bl():28-254
	// =========================================================================================

	private void bl() {
		// on.bl:30-33 bo 逃跑加速倒计时：fleeing 恒 false ⇒ 不会被置位，端口不承载（fleeing 分支同理）。

		// on.bl:35 this.bn = this.bJ();  on.bJ():19-21 = false，tq 不覆写 ⇒ 恒 false。
		final boolean bn = false;
		// on.bl:36-40：var21 = getMaxTargettingRange()；R100 修正下 >24 取 24。
		final float var21 = W07R196GoalSupport.targetRange(this.mob);
		// on.bl:58 int ticks_existed_with_offset = this.getTicksExistedWithOffset();（nn:308-310）。
		final int ticks = this.mob.tickCount + this.mob.getId() * 47;

		// on.bl:59-61 target_entity_item 段：tq 不覆写 findTargetEntityItem（on 默认 null）⇒ 恒 null，整段不承载。

		// on.bl:63-126 —— 目标段（!fleeing 恒真）。
		// on.bl:64-66：目标死/亡则清空。
		if (this.target != null && (this.target.isRemoved() || this.target.isDeadOrDying())) {
			this.target = null;
			this.syncTargetToModern();
		}

		if (this.target == null) {
			// on.bl:68-71：tq 非 tg ⇒ 无 instanceof 短路，%10==0 才 findPlayerToAttack。
			if (ticks % 10 == 0) {
				this.target = this.findPlayerToAttack();
				if (this.target != null) {
					this.syncTargetToModern();
				}
			}

			// on.bl:73-74：找到玩家 ⇒ 立即给路径。
			if (this.target != null) {
				this.path = this.createPursuitPath();
			} else if (this.mob.getRandom().nextFloat() < 0.01F) {
				// on.bl:75-77：1% 概率找非玩家 prey（RNG 顺序：此前的玩家搜索无 RNG）。
				// 注意 canonical 此处**只赋值 j，不建路**：on:74 的建路在 `if (this.j != null)` 里，
				// 已在 else-if 之前执行，prey 分支没有自己的建路；路径只会在本 tick 的
				// :129-142（%8）或后续 tick 的跟路段重取时产生。（原端口在此多建一条路 ⇒ 偏差，已删。）
				this.target = this.findNonPlayerToAttack(var21);
				if (this.target != null) {
					this.syncTargetToModern();
				}
			}
		} else if (this.target.isAlive()) {
			// on.bl:110-122 —— 已存在目标：**每 tick** 打击线确认后 a(target, dist)。
			// （canonical 原文 `else if (this.j.T())`，与「本 tick 刚获得目标」完全无关；
			//  原端口把本段写在 if (target == null) 内 ⇒ 目标存活期间永不攻击，属 P0 行为错误。）
			float dist = this.mob.distanceTo(this.target);
			if (MiteAiWorld.hasLineOfStrike(this.mob, this.target)) {
				// on.bl:121 ⇒ tq.a:73-78。
				this.strikeTarget(this.target, dist);
			}
		} else {
			// on.bl:123-125：T() 失败 ⇒ j = null（顶部 :64-66 已清活体目标，此处兜底同 tick 死亡）。
			this.target = null;
			this.syncTargetToModern();
		}

		// on.bl:128-151 —— 路径重取 / 1/150 游走 / 仙人掌触发游走。
		if (!bn && this.target != null && ticks % 8 == 0) {
			// on.bl:129-142：每 8 tick 重取目标路径。
			float maxPathLength = Math.min(this.mob.distanceTo(this.target) * 2.0F, var21);
			if (maxPathLength < 4.0F) {
				maxPathLength = 4.0F;
			}
			if (ticks % 40 == 0) {
				maxPathLength = var21;
			}
			// on.bl:139-142：path != null 才赋 bp（无 per-call max_length，登记适配近似）。
			Path refreshed = this.createPursuitPath();
			if (refreshed != null) {
				this.path = refreshed;
			}
		} else if (!bn && this.path == null && this.target == null && this.mob.getRandom().nextInt(150) == 0) {
			// on.bl:143（!fleeing 内联为真）。
			this.bK();
		} else {
			// on.bl:146-150：仙人掌窗口（ticks_since ∈ [0,10) 且 bp==null||bp.b()）。
			long ticksSinceCactus = this.cactusWindowTicks();
			boolean promptedByCactus = ticksSinceCactus >= 0L && ticksSinceCactus < 10L
					&& (this.path == null || this.path.isDone());
			if (promptedByCactus) {
				this.bK();
			}
		}

		// on.bl:153-253 —— 跟路推进段。
		// on.bl:157：bp != null && nextInt(fleeing?1000:100) > 0 && (!R100 || !bp.b())。
		// 端口承载：随机跳过 tick 的 RNG 消耗保留（顺序红线），移动本体交给现代 navigation
		// （逐节点 atc 推进/转身/跳判是导航器职责，登记为适配近似——见 followPath）。
		if (this.path != null && this.mob.getRandom().nextInt(100) > 0
				&& (!USE_R100_PATHING_ADJUSTMENTS || !this.path.isDone())) {
			this.followPath();
		} else {
			// on.bl:237-253 else 分支：bp != null 时先重找目标。
			boolean returnedAfterSuper = false;
			if (this.path != null) {
				this.target = this.findPlayerToAttack();
				if (this.target == null) {
					this.target = this.findNonPlayerToAttack(var21);
				}
				if (this.target != null) {
					this.syncTargetToModern();
					// on.bl:245：bp = q.a(this, j, var21, true, false, avoidsWater, true)
					this.path = this.createPursuitPath();
					// on.bl:246-247：super.bl() 后 **return** —— 但 canonical 的 super.bl() 只是
					// on.bl 的父段（of.bl 对 tq 为空），返回后 tq.bl 自己的收尾 :159-165 **照样执行**；
					// 故本端口的「return」等于「跳过 :251-252 的 bp=null，但收尾照跑」。
					returnedAfterSuper = true;
				}
			}
			if (!returnedAfterSuper) {
				// on.bl:251-252：super.bl() + bp = null（of.bl 段由实体 tick 承接，这里只置 bp）。
				this.path = null;
			}
		}

		// tq.bl():159-165（super 链返回后的收尾，服务端）：!bM() ⇒ j==null ? bK() : j=null。
		// bM():316-318 = bp != null。canonical 无论 on.bl 从哪条路径返回，本段都执行一次。
		// **调用点已外移**：canonical 的「递减 + 扫描」（tq.bl:117-157）在现代端口由
		// R196SilverfishAttributesMixin#customServerAiStep 承载（Mob.serverAiStep 内、goal 之后），
		// 本段若在此直接执行就会早于扫描、并与扫描倒置 nextInt 次序 ⇒ 只打标记，
		// 由 runTickTail() 在扫描之后回调执行。
		this.ranThisTick = true;
	}

	/** canonical {@code tq.bl():159-165}：{@code if (!bM()) { j == null ? bK() : j = null; }}。 */
	private void tqTail() {
		if (this.path == null) {
			if (this.target == null) {
				this.bK();
			} else {
				this.target = null;
				this.syncTargetToModern();
			}
		}
	}

	// =========================================================================================
	// 攻击（tq.a:73-78）与目标查找（tq:28-41 / og:1539-1545 / abw:4945-4983 / abw:4128-4143）
	// =========================================================================================

	/** canonical {@code tq.a(nn,float):73-78}；{@code aC} 复用 MiteSilverfish 的攻击冷却字段。 */
	private void strikeTarget(LivingEntity entity, float distance) {
		if (((com.mite.content.R196SilverfishLegacyAiBridge) this.mob).mite$getLegacyAttackCooldown() > 0) {
			return;
		}
		if (distance >= 1.2F) {
			return;
		}
		// tq:74 垂直重叠：par1.E.e > this.E.b && par1.E.b < this.E.e。
		if (!(entity.getBoundingBox().maxY > this.mob.getBoundingBox().minY
				&& entity.getBoundingBox().minY < this.mob.getBoundingBox().maxY)) {
			return;
		}
		((com.mite.content.R196SilverfishLegacyAiBridge) this.mob).mite$setLegacyAttackCooldown(20); // tq:75 aC=20
		if (this.mob.level() instanceof ServerLevel server) {
			// tq:76 attackEntityAsMob ⇒ modern doHurtTarget(server, target)。
			this.mob.doHurtTarget(server, entity);
		}
	}

	/**
	 * canonical {@code tq.findPlayerToAttack:28-31} = {@code super(8.0F)} = og:1539-1545
	 * → {@code abw.getClosestVulnerablePlayer(this, 8.0, requiresLineOfSight=true)}（og:1535-1537 默认 true）。
	 * abw:4956-4979 过滤：非 ghost/观众、非无敌宽限、可受击（非创造/旁观）、存活、
	 * 距离 ≤ max（蹲伏 ×0.8、隐身 ×0.7×可见度，abw:4961-4972）、视线（og:1535）。
	 */
	private LivingEntity findPlayerToAttack() {
		if (!(this.mob.level() instanceof ServerLevel server)) {
			return null;
		}
		// abw:4956-4979 的全部过滤由 26.3 TargetingConditions.test 承接（TargetingConditions:59-96）：
		// - :60 targeter==target；:64 !canBeSeenByAnyone（= !spectator && isAlive ⇒ canonical 的 T()）；
		// - :77 combat ⇒ !targeter.canAttack(target) || isAlliedTo ⇒ LivingEntity.canAttack:946-948
		//   （和平难度玩家 & canBeSeenAsEnemy = !invulnerable && !spectator && isAlive；
		//    Player.canBeSeenAsEnemy:718-719 再排除创造 ⇒ canonical 的「非创造/旁观/可受击」）；
		// - :81-88 距离：range(8.0) × getVisibilityPercent（LivingEntity:915-928 内建
		//   蹲伏 isDiscrete ×0.8、隐身 ×0.7×护甲可见度，与 abw:4961-4972 同形）；
		// - :90-92 视线：combat 默认 checkLineOfSight=true ⇒ Mob.getSensing().hasLineOfSight
		//   （与 canonical requires_line_of_sight=true 同）。
		// 说明：canonical 的 !isImmuneByGrace / isZevimrgvInTournament 是 MITE 专属概念，26.3 无对应
		// 字段（登记为不可移植差异，不伪造）。
		TargetingConditions conditions = TargetingConditions.forCombat().range(8.0);
		// abw:4947 距离中心取 y = v + P/2（实体中心）；TargetingConditions 内部用实体位置（脚底），
		// 故「是否入选」由 test 判定（与 canonical 同形），「谁最近」按 canonical 的中心 y 口径比较
		// （蠹虫高度 0.3 ⇒ 差异 ≤0.15，登记为数值近似）。
		double centerY = this.mob.getY() + this.mob.getBbHeight() / 2.0;
		LivingEntity closest = null;
		double closestDistanceSqr = -1.0;
		for (Player player : server.players()) {
			if (!conditions.test(server, this.mob, player)) {
				continue;
			}
			// abw:4973 (par7<0 || var14 < var16*var16) 已由 test 的 range 承接；
			// abw:4974 (var9==-1 || var14 < var9) 严格 <，平局保先见者。
			double distanceSqr = player.distanceToSqr(this.mob.getX(), centerY, this.mob.getZ());
			if (closest != null && !(distanceSqr < closestDistanceSqr)) {
				continue;
			}
			closest = player;
			closestDistanceSqr = distanceSqr;
		}
		return closest;
	}

	/**
	 * canonical {@code tq.findNonPlayerToAttack:34-36} = {@code q.getClosestPrey(this, max, true, true)}
	 * （abw:4128-4143）：of 类实体（活体玩家/生物），过滤死/亡、!preysUpon、视线（true）、
	 * 可寻路（true，abw:4136 canPathTo）；取最近者（严格 <，平局保先见者，abw:4138）。
	 * prey 谓词 {@code tq.preysUpon:39-41} = {@code isTrueAnimal() || instanceof ub}。
	 * <p>登记适配近似：{@code canPathTo}（requires_path=true）以导航器可达性近似。
	 */
	private LivingEntity findNonPlayerToAttack(float maxDistance) {
		double maxDistanceSq = (double) maxDistance * maxDistance;
		List<LivingEntity> candidates = this.mob.level().getEntitiesOfClass(LivingEntity.class,
				this.mob.getBoundingBox().inflate(maxDistance, maxDistance, maxDistance),
				entity -> entity != this.mob && entity.isAlive() && !entity.isSpectator()
						&& this.preysUpon(entity)
						&& this.mob.getSensing().hasLineOfSight(entity));
		LivingEntity closest = null;
		float closestDistance = 0.0F;
		for (LivingEntity entity : candidates) {
			float distance = this.mob.distanceTo(entity);
			if (distance > maxDistance) {
				continue;
			}
			if (this.mob.getNavigation().createPath(entity, 1) == null) {
				continue; // abw:4136 requires_path=true 的 canPathTo 过滤（适配近似：现代 createPath 不可达时返回 null）。
			}
			if (closest != null && !(distance < closestDistance)) {
				continue; // abw:4138 严格 <。
			}
			closest = entity;
			closestDistance = distance;
		}
		// maxDistanceSq 仅作双保险（上方已按 maxDistance 过滤）。
		if (closest != null && this.mob.distanceToSqr(closest) > maxDistanceSq) {
			return null;
		}
		return closest;
	}

	/**
	 * canonical {@code tq.preysUpon:39-41}：{@code entity.isTrueAnimal() || entity instanceof ub}。
	 * {@code isTrueAnimal()}（{@code nn:3096-3098}）= {@code instanceof rp && !(instanceof EntityHellhound)}
	 * ⇒ 用本库既有等价实现 {@link MitePredation#isTrueAnimal}（注释即标 {@code nn:3096-3098}），
	 * 而不是 {@code instanceof Animal}（后者会把 MiteHellhound 也算作猎物，属忠实性偏差）。
	 */
	private boolean preysUpon(LivingEntity entity) {
		return MitePredation.isTrueAnimal(entity) || entity instanceof Villager;
	}

	// =========================================================================================
	// 跟路推进（on.bl:157-236）——适配承载
	// =========================================================================================

	private Path createPursuitPath() {
		// alg:68-72 reaches the target node itself. Accuracy 1 can stop a block early,
		// outside tq:74's 1.2-block strike range even on an unobstructed path.
		return this.mob.getNavigation().createPath(this.target, 0);
	}

	/**
	 * canonical {@code on.bl:157-236} 逐节点推进/转身/跳判在现代由 {@code Navigation}+
	 * {@code MoveControl} 承接（端口不逐节点复刻——{@code Path.isDone()} 与导航器内部状态同源，
	 * 逐节点重写反而会双重推进。登记为「适配近似：机制等价、实现路径不同」）。
	 * <p>保留的 canonical 语义：
	 * <ul>
	 *   <li>on.bl:214-218 移动驱动：canonical 直接写 moveForward/转向 ⇒ 现代以
	 *       {@code navigation.moveTo(path, 1.0)} 承接（原实现漏了 moveTo ⇒ 追击完全不移动）；</li>
	 *   <li>on.bl:161-177 路径终点重取：canonical 在循环内推进节点，走完即 bp=null 并重取；
	 *       现代节点推进在 {@code navigation.tick()}（goal 之后）⇒ 由 on.bl:157 的 !bp.b()
	 *       在下一 tick 转入 else 分支重取（时序差 ≤1 tick，登记为适配差异）；</li>
	 *   <li>on.bl:228-230 on-ground 且无路 ⇒ 跳（现代 MoveControl 自带 jump 判定）；</li>
	 *   <li>on.bl:232-234 nextFloat&lt;0.8 且在液体/在攀 ⇒ 跳（tq 非水中生物，此处对普通蠹虫影响为零，
	 *       且该 RNG 抽取在 canonical 每 tick 跟路段执行一次——**顺序红线**：本端口在跟路分支显式消耗它）。</li>
	 * </ul>
	 */
	private void followPath() {
		// on.bl:232：this.ab.nextFloat() < 0.8F && (var3 || var4) —— RNG 顺序保留（var3/var4 对 tq 恒 false，
		// 故条件恒假，抽取无行为影响，但必须消耗以对齐随机序列）。
		// AI-A19：FloatGoal 已摘除，液体中上浮唯一来源即 on.bl:232-234：nextFloat()<0.8F && (inWater||inLava) ⇒ 跳。
		if (this.mob.getRandom().nextFloat() < 0.8F && (this.mob.isInWater() || this.mob.isInLava())) {
			this.mob.getJumpControl().jump();
		}
		// on.bl:214-218：canonical 在跟路分支直接写 moveForward/转向（«bf = this.a(tp.d).e()» 即移动速度
		// 属性值）；现代等价 = 把已建好的路径交给导航器驱动移动（**原实现只 createPath 而从不 moveTo，
		// 导致蠹虫拿到路径后原地不动 —— 属 P0 行为错误**）。
		// 速度参数取 1.0：canonical 的 moveForward = 基础移动速度（属性值），现代 moveTo 的 speed
		// 即以属性值为基准的倍率，1.0 与之等价（与 bK 收尾的 moveTo(path, 1.0) 同口径）。
		this.mob.getNavigation().moveTo(this.path, 1.0D);
		// on.bl:161-177 的路径终点重取在 canonical 是「循环内推进节点 → 走完即 bp=null 并重取」；
		// 现代节点推进发生在 goal 之后的 navigation.tick()，故路径完成只能下一 tick 由 on.bl:157 的
		// !bp.b() 判出并进入 else 分支重取（on.bl:237-247）—— 端口不在此处重复 isDone 判断
		// （原实现留着这段 ⇒ 不可达死代码，删除以免误导）。
	}

	// =========================================================================================
	// 游走（on.bK():256-299）
	// =========================================================================================

	/**
	 * canonical {@code on.bK():256-299}：10 次采样（x/z: nextInt(13)-6、y: nextInt(7)-3），
	 * 非 intensive（on:269）⇒ 只记录最重评分候选（on:277-289 else 支），结束后统一建路
	 * （on:294-295，heaviest > -100 才建）。评分 {@code this.a(x,y,z)} ⇒ {@code tq.a:169-172}
	 * 脚下 stone 得 10.0F 否则 {@code tm:185-187} 链（= 本库 {@link W07R196GoalSupport#walkTargetWeight}）。
	 * <p>RNG：每采样 3 次 nextInt，顺序 x、y、z（on:273-275）；评分无 RNG。
	 */
	private void bK() {
		Path pathEntity = null;                 // on:258 alf path_entity = null
		float heaviestWeight = -100.0F;         // on:259
		int entityX = net.minecraft.util.Mth.floor(this.mob.getX());   // on:260-262
		int entityY = net.minecraft.util.Mth.floor(this.mob.getY());
		int entityZ = net.minecraft.util.Mth.floor(this.mob.getZ());
		int selectedX = entityX;                // on:263-265
		int selectedY = entityY;
		int selectedZ = entityZ;
		final int attempts = 10;                // on:266
		final int horizontalRange = 6;          // on:267
		final int verticalRange = 3;            // on:268
		final boolean intensiveSearch = false;  // on:269
		final float maxPathDistance = 10.0F;    // on:270

		for (int i = 0; i < attempts; i++) {
			// on:273-275 —— nextInt(2*6+1)=nextInt(13) − 6；nextInt(2*3+1)=nextInt(7) − 3；顺序 x→y→z。
			int x = entityX + this.mob.getRandom().nextInt(horizontalRange * 2 + 1) - horizontalRange;
			int y = entityY + this.mob.getRandom().nextInt(verticalRange * 2 + 1) - verticalRange;
			int z = entityZ + this.mob.getRandom().nextInt(horizontalRange * 2 + 1) - horizontalRange;
			float weight = this.walkWeight(x, y, z);   // on:276 ⇒ tq.a:169-172
			if (pathEntity == null || weight > heaviestWeight) {
				if (intensiveSearch) {
					// on:278-282：intensive 分支对 tq 不可达（恒 false），保留结构注释。
					pathEntity = this.mob.getNavigation().createPath(x, y, z, 1);
					if (pathEntity != null) {
						heaviestWeight = weight;
					}
				} else {
					// on:283-288：非 intensive ⇒ 只记坐标与评分。
					heaviestWeight = weight;
					selectedX = x;
					selectedY = y;
					selectedZ = z;
				}
			}
		}

		if (pathEntity != null) {
			// on:292-293（intensive 分支，恒不可达）。
			this.path = pathEntity;
		} else if (!intensiveSearch && heaviestWeight > -100.0F) {
			// on:294-295：q.a(this, x, y, z, 10.0F, true, false, avoidsWater, true) ⇒ createPath(x,y,z,1)。
			Path path = this.mob.getNavigation().createPath(selectedX, selectedY, selectedZ, 1);
			if (path != null) {
				this.path = path;
				this.mob.getNavigation().moveTo(path, 1.0D); // canonical 速度 1.0（on.bs = qd(this,1.0)）。
			}
		}
		// on:298 this.q.C.b(); 性能探针，不承载。
	}

	/**
	 * canonical {@code this.a(int,int,int)} 对 tq = {@code tq.a:169-172}：
	 * {@code q.a(x, y-1, z) == stone ? 10.0F : super.a(x,y,z)}；
	 * {@code super}（tm:185-187）链在本库由 {@link W07R196GoalSupport#walkTargetWeight} 按
	 * 类层级等价承接（MiteSilverfish 分支与 tq 完全一致）。普通 Silverfish 走 Monster 分支，同样一致。
	 */
	private float walkWeight(int x, int y, int z) {
		BlockPos below = new BlockPos(x, y - 1, z);
		if (this.mob.level().getBlockState(below).is(net.minecraft.world.level.block.Blocks.STONE)) {
			return 10.0F;
		}
		return W07R196GoalSupport.walkTargetWeight(this.mob, x, y, z);
	}

	// =========================================================================================
	// 仙人掌窗口（on.bl:146-147）
	// =========================================================================================

	/**
	 * canonical {@code on.bl:146}：
	 * {@code ticks_since = last_tick_harmed_by_cactus < 1 ? -1 : level.time - last_tick_harmed_by_cactus}。
	 * 打点在 {@code R196SilverfishLegacyAiMixin#mite$noteCactusHarm}（hurtServer 且 source 为仙人掌）。
	 */
	private long cactusWindowTicks() {
		if (!(this.mob.level() instanceof ServerLevel server)) {
			return -1L;
		}
		long last = ((com.mite.content.R196SilverfishLegacyAiBridge) this.mob).mite$getLastCactusHarmTick();
		if (last < 1L) {
			return -1L;
		}
		return server.getGameTime() - last;
	}

	// =========================================================================================
	// 目标同步（on.bN:328-338 / setEntityToAttack:340-350 / og.setTarget on 分支:1588-1590）
	// =========================================================================================

	/**
	 * canonical {@code on.j} 即 {@code getTarget()} 的真身（og:1560-1568 on 分支直读 {@code bN()}）。
	 * 端口把 {@code j} 写入 modern {@code Mob.setTarget} 供渲染/索敌/其他系统消费；
	 * {@code bN():333-335} 的死目标自清由 {@link #bl()} 顶部 :64-66 承接。
	 */
	private void syncTargetToModern() {
		LivingEntity current = this.mob.getTarget();
		if (current == this.target) {
			return;
		}
		// 目标 AI 内部写入不回流 AI_retarget（qy:140 语义，见 MiteAIRetarget 注释）。
		MiteAIRetarget.beginAiAssignment(this.mob);
		try {
			this.mob.setTarget(this.target);
		} finally {
			MiteAIRetarget.endAiAssignment(this.mob);
		}
	}

	/** 供 mixin 查询（普通 Silverfish 的 AI 归属判断）。 */
	Mob owner() {
		return this.mob;
	}
}
