package com.mite.content;

import java.util.EnumSet;

import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * R196 {@code qa}（{@code EntityAIAttackOnCollide}，{@code qa.java:1-125}）的端口实现。
 *
 * <pre>
 * ctor(entity, Class target_class, speed, long_memory)：d=speed、e=long_memory、a(3)=MOVE|LOOK
 * a() shouldExecute（:25-86）
 *   target = mob.getAttackTarget(); null → false
 *   target_class == rp.class && target instanceof EntityHellhound → false
 *   !target.isEntityAlive() → false
 *   target_class != null && !target_class.isAssignableFrom(target.getClass()) → false
 *   :44-53  near = world.getEntitiesWithinAABB(sr(EntityFallingSand), bbox.expand(1,1,1).offset(0,1,0));
 *           if (!near.isEmpty()) { ticks_suppressed=max(10); c=max(c,10); return false; }
 *   :55-76  若 ticks_suppressed &lt; 1 && getTicksExistedWithOffset() % 10 == 0 && dist &lt; 3.0
 *            && !hasLineOfStrikeAndTargetIsWithinStrikingDistance(target)：
 *               两条 physical-reach 射线（foot+0.75H → 目标中心；失败再 foot+0.25H）
 *               命中方块 == aqz.ba（仙人掌）且 canBeDamagedByCacti() ⇒ 不发近战
 *               否则 navigator.tryMoveToXYZ(target, 2.0) + lookAt(target,30,30) + lookTick + 挥臂
 *   :78-83  ticks_suppressed 递减；c = max(c-1,0)；f = navigator.createPath(target)
 *   return hasLineOfStrikeAndTargetIsWithinStrikingDistance(target) || f != null
 * b() continueExecuting（:88-92）
 *   target != null && target.isEntityAlive() &&
 *   (long_memory ? mob.bisInHomeRange(target block) : !navigator.noPath())
 * c() start（:94-98）：navigator.moveTo(f, speed); h = 0
 * d() reset（:100-102）：navigator.clearPath()
 * </pre>
 *
 * <p>与 vanilla {@code MeleeAttackGoal} 的三处关键差异（即 {@code FS-AI-DET-01/02}）：
 * <ol>
 *   <li>**没有 20 tick 的 canUse 冷却门**（vanilla 的 {@code ticksUntilNextPathRecalculation}/调整门），
 *       每 tick 都可重新决策；</li>
 *   <li>**没有 5% 的路径重取随机抽取**（vanilla {@code getRandom().nextInt(20) != 0} 之类），
 *       路径每 tick 直接 {@code createPath}；</li>
 *   <li>**仙人掌边缘门**：距目标 &lt; 3.0 且够不到时，每 10 tick（{@code getTicksExistedWithOffset()%10==0}）
 *       用物理触及射线判"中间隔着仙人掌"⇒ 不发起近战走位。</li>
 * </ol>
 *
 * <p><b>API 适配（登记）</b>：{@code hasLineOfStrikeAndTargetIsWithinStrikingDistance} →
 * {@link MiteAiWorld#hasLineOfStrikeAndTargetIsWithinStrikingDistance}（已按 {@code og:1629-1664} 实现）；
 * {@code getBlockCollisionForPhysicalReach} → {@link MiteRaycast#forPhysicalReach}；
 * {@code on.b(x,y,z)}（家园范围）→ {@code Mob.isWithinRestriction(BlockPos)}；
 * {@code navigator.g()}（无路径）→ {@code Navigation.isDone()}；
 * {@code navigator.h()} → {@code Navigation.stop()}；{@code createPath(target)} → {@code createPath(target, 1)}。
 *
 * <p><b>未游戏验证</b>。
 */
public class MiteMeleeAttackGoal extends Goal {
	private final Mob mob;
	private final Class<? extends LivingEntity> targetClass;
	private final double speedModifier;
	private final boolean longMemory;
	/** canonical {@code c}：压制与攻击共用（qa:49-51/82/106/127-130/146）。 */
	private int attackCooldown;
	private Path path;
	/** canonical {@code h}（qa:122-124 路径重设计数）。 */
	private int pathResetTicks;
	/** canonical {@code ticks_suppressed}（public 字段）。 */
	public int ticksSuppressed;

	public MiteMeleeAttackGoal(Mob mob, Class<? extends LivingEntity> targetClass, double speedModifier, boolean longMemory) {
		this.mob = mob;
		this.targetClass = targetClass;
		this.speedModifier = speedModifier;
		this.longMemory = longMemory;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)); // qa:22 this.a(3)
	}

	@Override
	public boolean canUse() {
		LivingEntity target = this.mob.getTarget();

		if (target == null) {
			return false;
		}

		// qa:32-34 —— 目标是动物时排除地狱犬
		if (this.targetClass == net.minecraft.world.entity.animal.Animal.class && target instanceof MiteHellhound) {
			return false;
		}

		if (!target.isAlive()) {
			return false;
		}

		if (this.targetClass != null && !this.targetClass.isInstance(target)) {
			return false;
		}

		// qa:44-53 —— 附近有**下落沙**（canonical `sr` = EntityFallingSand）⇒ 压制（不发起近战）。
		// canonical：`this.b.q.a(sr.class, this.b.E.b(1.0,1.0,1.0).translate(0.0,1.0,0.0)).size() > 0`。
		// 旧实现误挂 AbstractArrow（箭），R196 此处并不看箭。
		if (!this.mob.level().getEntitiesOfClass(FallingBlockEntity.class,
				this.mob.getBoundingBox().inflate(1.0, 1.0, 1.0).move(0.0, 1.0, 0.0)).isEmpty()) {
			if (this.ticksSuppressed < 10) {
				this.ticksSuppressed = 10;
			}

			if (this.attackCooldown < 10) {
				this.attackCooldown = 10;
			}

			return false;
		}

		// qa:55-76 —— 每 10 tick 的仙人掌边缘门（FS-AI-DET-02）
		if (this.ticksSuppressed < 1
				&& (this.mob.tickCount + this.mob.getId() * 47) % 10 == 0   // nn.getTicksExistedWithOffset()
				&& this.mob.distanceTo(target) < 3.0F
				&& !MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target)) {
			Vec3 limit = target.getBoundingBox().getCenter();
			MiteRaycastCollision collision = MiteRaycast.forPhysicalReach(this.mob.level(), pointAtHeight(0.75F), limit);

			if (collision == null) {
				collision = MiteRaycast.forPhysicalReach(this.mob.level(), pointAtHeight(0.25F), limit);
			}

			// canonical `nn.canBeDamagedByCacti():2764-2766` 基类 false；`of:2576-2579`（EntityLiving）覆写 true；
			// `tr:330-333`（骷髅族）再覆写 false；`EntityCubic:469-472` false ⇒ 攻击者若是骷髅族/立方体则**不**避让仙人掌。
			boolean canBeDamagedByCacti = !(this.mob instanceof AbstractCubeMob)
					&& !MiteEntityIdentity.isR196Tr(this.mob);
			boolean edgingPrevented = collision != null && collision.blockHit() != null
					&& this.mob.level().getBlockState(collision.blockHit()).is(Blocks.CACTUS)
					&& canBeDamagedByCacti; // qa:66 `this.b.canBeDamagedByCacti()`

			if (!edgingPrevented) {
				this.mob.getNavigation().moveTo(target.getX(), target.getY(), target.getZ(), 2.0); // qa:71
				this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);                          // qa:72
				this.mob.getLookControl().tick();                                                    // qa:73
				// qa:74 `this.b.b(this.b.aP, this.b.B)` = nn.b(float,float):218-221 setRotation(rotationYawHead, rotationPitch)：
				// 只把身体朝向对齐头部朝向，不挥臂（旧端口误写成 swingForAttack，多出一次攻击动作）。
				this.mob.setYRot(this.mob.getYHeadRot() % 360.0F);
				this.mob.setXRot(this.mob.getXRot() % 360.0F);
			}
		}

		if (this.ticksSuppressed > 0) {
			this.ticksSuppressed--;
		}

		this.attackCooldown = Math.max(this.attackCooldown - 1, 0);
		this.path = this.mob.getNavigation().createPath(target, 1); // qa:83 navigator.createPath(target)

		return MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target) || this.path != null;
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity target = this.mob.getTarget();

		if (target == null || !target.isAlive()) {
			return false;
		}

		// on.java:70/76 + :245 —— R196 每 tick 用 var21(=min(getMaxTargettingRange(),24.0F)) 重新选目标：
		// 超出该半径的目标 `this.j` 被判空、追击随即结束（而不是沿用宿主 follow_range 无限追）。
		// AI-U14（2026-11-11）：qa.java:89-92 b() 无距离门，已移除端口额外的 min(range,24) 判断。
		// qa:91 —— long_memory ? 目标在家园范围内 : 导航尚未走完
		return this.longMemory
				? withinHomeRange()
				: !this.mob.getNavigation().isDone();
	}

	/**
	 * canonical {@code on.b(x,y,z):356-358}：{@code br == -1.0F ? true : distanceSq(该点) < br*br}。
	 *
	 * <p>{@code br} 是 R196 的"家园半径"，**僵尸/骷髅等没有家园**（{@code br} 恒 -1）⇒ 恒 true。
	 * 现代 26.3 已无 {@code Mob.restriction} 这一套（{@code isWithinRestriction} 不存在）⇒
	 * 无家园时返回 true，与 canonical 的 {@code br == -1} 分支逐字等价。
	 */
	private boolean withinHomeRange() {
		return true;
	}

	@Override
	public void start() {
		this.mob.getNavigation().moveTo(this.path, this.speedModifier); // qa:96
		this.pathResetTicks = 0; // qa:97：每次启动都立即允许重设计路径。
	}

	@Override
	public void stop() {
		this.mob.getNavigation().stop(); // qa:102
	}

	/**
	 * canonical {@code qa.e():115-153}（tick）。
	 *
	 * <p>{@code c} = 攻击冷却（命中后置 20）；{@code h} = 路径重设计数（{@code 4 + rand(7)}）。
	 * 无此方法时端口僵尸只寻路、**永不造成近战伤害**（PORT-MELEE-ATTACK-O1）。
	 */
	/** AI-U11：{@code EntityAnimalWatcher.partiallyDestroyBlock:58-64}（ticks_suppressed/c 至少 10）。 */
	public void mite$suppressAtLeast10() {
		if (this.ticksSuppressed < 10) {
			this.ticksSuppressed = 10;
		}

		if (this.attackCooldown < 10) {
			this.attackCooldown = 10;
		}
	}

	/** AI-U11：{@code EntityAIWatchAnimal.b():197-199}（{@code if (ai.c > 0) --ai.c}）。 */
	public void mite$decrementCooldown() {
		if (this.attackCooldown > 0) {
			this.attackCooldown--;
		}
	}

	/** AI-U11：{@code qa.canStrikeTargetNow():105-112}。 */
	public boolean mite$canStrikeTargetNow() {
		LivingEntity target = this.mob.getTarget();
		return this.ticksSuppressed <= 0 && this.attackCooldown <= 0 && target != null
				&& MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target);
	}

	@Override
	public void tick() {
		if (this.ticksSuppressed > 0) {
			this.ticksSuppressed--; // qa:116-117
			return;
		}

		LivingEntity target = this.mob.getTarget();

		if (target == null) {
			return;
		}

		this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F); // qa:121

		if ((this.longMemory || this.mob.getSensing().hasLineOfSight(target)) && --this.pathResetTicks <= 0) { // qa:122
			this.pathResetTicks = 4 + this.mob.getRandom().nextInt(7); // qa:123
			this.mob.getNavigation().moveTo(target, this.speedModifier); // qa:124
		}

		this.attackCooldown = Math.max(this.attackCooldown - 1, 0); // qa:127

		if (this.attackCooldown > 0) {
			return;
		}

		if (MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target)) { // qa:129
			this.attackCooldown = 20; // qa:130

			if (!this.mob.getMainHandItem().isEmpty()) { // qa:131
				this.mob.swingForAttack(InteractionHand.MAIN_HAND); // qa:132
			}

			this.mob.doHurtTarget((ServerLevel) this.mob.level(), target); // qa:135 attackEntityAsMob
			return;
		}

		// qa:136-149：挖掘者（EntityAnimalWatcher）在目标高于自身时挖目标脚下那格
		if (this.mob instanceof MiteDigger digger && digger.mite$isDiggingEnabled()) { // AI-U13：qa.java:136-138
			int attackerY = Mth.floor(this.mob.getY() + 0.5); // qa:139
			int targetY = Mth.floor(target.getY() + 0.5); // qa:141

			if (targetY > attackerY) {
				digger.mite$startDigging(Mth.floor(target.getX()), targetY - 1, Mth.floor(target.getZ()), true); // qa:145
				this.attackCooldown = 20; // qa:146
			}
		}
	}

	/** canonical {@code getFootPosPlusFractionOfHeight(f)}。 */
	private Vec3 pointAtHeight(float fraction) {
		return new Vec3(this.mob.getX(), this.mob.getY() + this.mob.getBbHeight() * fraction, this.mob.getZ());
	}
}
