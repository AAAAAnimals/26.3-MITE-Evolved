package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * MITE 暗影蝙蝠（R196）。出处：{@code EntityNightwing}（{@code extends ro}）。
 *
 * <ul>
 *   <li>{@code az():9-12} attackDamage = 1.0 × getScaleFactor()（非巨型 = 1.0）；</li>
 *   <li>{@code isImmuneTo:14-17}：仅银/魔法/阳光可伤；</li>
 *   <li>{@code preysUpon:53-56}：玩家（非创造）|| 真动物 || 村民；</li>
 *   <li>{@code l_():24-34}：冷却递减；每 20 tick 取 {@code getClosestPrey(this, 32, true, false)}；</li>
 *   <li>{@code n(nn):58-72}：冷却 ≤0 且目标一致且包围盒 **XZ ×0.5** 相交 → 攻击；
 *       掉血且受击方为玩家 → {@code vision_dimming += getAmountAfterResistance(1.25F, 4)}；每次攻击后 {@code attack_cooldown = 20}。</li>
 *   <li>{@code c():36-51}：阳光 1000 伤害 / 黑暗中回血（{@link MiteShadowSunlight}）。</li>
 *   <li>{@code bv():74-77} = 8（生成组大小）；{@code isHarmedByFire/Lava():84-92} = false。</li>
 * </ul>
 *
 * <p>接触与 offset20 目标重选由原版候选/时序单独承载，基础 ro 飞行由 R196BatAttributesMixin 提供。
 * 该类保留自身阳光/回血 c() 前置逻辑；通用 tm 近战与 EntityDamageResult 负效果合同仍是独立源码依赖。
 * oj.b 亡灵身份与火/熔岩免疫由共享身份表/实体登记承载。
 */
public class MiteNightwing extends Bat {
	private int attackCooldown;
	private final W07R196BatPredation.State contactState = new W07R196BatPredation.State();

	public MiteNightwing(EntityType<? extends Bat> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196 ro.getExperienceValue(): nightwing 10
	}

	@Override
	public EntityType<? extends Bat> getType() {
		return MiteEntities.NIGHTWING;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityNightwing.az():9-12：attackDamage = 1.0 × getScaleFactor()（非巨型 = 1.0）。
		return Bat.createAttributes().add(Attributes.ATTACK_DAMAGE, 1.0);
	}

	/** R196 {@code bv():74-77} = 8。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 8;
	}

	/** R196 {@code preysUpon:53-56}：玩家（非创造）|| 真动物 || 村民。 */
	public boolean preysUpon(LivingEntity entity) {
		boolean player = entity instanceof Player p && !p.isCreative();
		return player || MitePredation.isTrueAnimal(entity) || entity instanceof Villager;
	}

	@Override
	protected void registerGoals() {
		// EntityNightwing chooses prey in l_; no modern target goal consumes extra RNG.
		super.registerGoals();
	}

	@Override
	public void aiStep() {
		MiteShadowSunlight.tick(this); // EntityNightwing.c:37-50, before super.c.
		super.aiStep();
	}

	@Override
	public void tick() {
		super.tick();
		this.contactState.afterBaseTick();
		if (this.attackCooldown > 0) this.attackCooldown--;
		if ((this.tickCount + this.getId() * 47) % 20 == 0) this.setTarget(this.mite$findClosestPrey());
	}

	@Override
	protected void pushEntities() {
		if (!(this.level() instanceof ServerLevel)) return;
		for (Entity entity : this.level().getEntities(this, this.getBoundingBox().inflate(0.2F, 0.0, 0.2F), candidate -> true)) {
			if (W07R196BatPredation.canBePushed(entity)) this.doPush(entity);
		}
	}

	@Override
	protected void doPush(Entity entity) {
		if (!(this.level() instanceof ServerLevel server)) return;
		this.contactState.onContact(this);
		if (this.attackCooldown <= 0 && entity == this.getTarget()) {
			if (W07R196BatPredation.halfXZ(this.getBoundingBox()).intersects(entity.getBoundingBox())) this.doHurtTarget(server, entity);
			this.attackCooldown = 20;
		}
	}



	private LivingEntity mite$findClosestPrey() {
		return W07R196BatPredation.closestPrey(this, this::preysUpon);
	}

	/** 供守卫/外部读取攻击冷却（R196 {@code EntityNightwing.attack_cooldown}）。 */
	public int mite$getAttackCooldown() {
		return this.attackCooldown;
	}

	/**
	 * canonical {@code EntityNightwing.n:61-71}：判据是**结果对象**而不是宿主布尔
	 * {@code :64 result != null && result.entityWasNegativelyAffected() && entity instanceof uf}。
	 * 七位 OR 见 {@code EntityDamageResult.java:20-28}：只被打退、只掉装备耐久也算负面作用，
	 * 而 {@code doHurtTarget} 的 boolean 只表示「有伤害被接受」。
	 *
	 * <p>观测由全局 {@code hurtServer} 包装器（{@code R196WeakStrikeTargetMixin}）产生；这里
	 * **总是消费**一次，避免把上一次受伤的观测配到本次调用。
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hurt = super.doHurtTarget(level, target);
		if (!(target instanceof LivingEntity prey)) return hurt;

		R196HurtObservation.Observation observation = R196HurtObservation.take(prey);
		if (observation == null || !observation.entityWasNegativelyAffected()) return hurt;

		if (prey instanceof net.minecraft.server.level.ServerPlayer player) {
			((com.mite.player.MitePlayerData) player).mite$addVisionDimming(
					MiteSilverArmorCoverage.shadowAfterResistance(player, 1.25F));
		}

		return hurt;
	}
}
