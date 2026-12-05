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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * MITE 吸血蝙蝠（R196 {@code EntityVampireBat}，注册名 "VampireBat"）。
 *
 * <ul>
 *   <li>{@code az():10-13} attackDamage = 1.0 × getScaleFactor()（巨型 = 2.0）。</li>
 *   <li>{@code preysUpon:47-50}：{@code feed_cooldown > 0} 时**仅**玩家（非创造）；否则 玩家/真动物/村民。</li>
 *   <li>{@code n(nn):57-77} 命中：攻击冷却 ≤0 且目标一致且包围盒半宽相交 → 攻击；
 *       掉血则 {@code heal(掉血量)}；非巨型且满血 → {@code feed_cooldown = 1200}；每次攻击后 {@code attack_cooldown = 20}。</li>
 *   <li>{@code l_():31-45}：冷却递减；{@code feed_cooldown} 期间受伤即清零，否则递减且若当前目标不再可捕食则清除；
 *       每 20 tick 重新取 32 格内最近猎物。</li>
 *   <li>{@code bv():80-82} = 8（生成组大小）。NBT 持久 {@code feed_cooldown}。</li>
 * </ul>
 *
 * <p>接触候选、声音随机冷却、半宽命中及目标接触后无条件20冷却由 pushEntities/doPush 承载；
 * 整 tick 末尾递减冷却、按 offset20 取带视线的盒内最近猎物，移除了现代随机目标 goal。
 * rx 映射覆盖现代 Ocelot 与 Cat。通用 tm 近战/负效果结果与吸血 FX 的完整语义仍需独立闭合。
 */
public class MiteVampireBat extends Bat {
	private int attackCooldown;
	private int feedCooldown;
	private final W07R196BatPredation.State contactState = new W07R196BatPredation.State();

	public MiteVampireBat(EntityType<? extends Bat> type, Level level) {
		super(type, level);
		this.xpReward = 5; // R196 ro.getExperienceValue(): vampire 5
	}

	@Override
	public EntityType<? extends Bat> getType() {
		return MiteEntities.VAMPIRE_BAT;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityVampireBat.az():10-13：attackDamage = 1.0 × getScaleFactor()（ro:37-39，非巨型 = 1.0）。
		return Bat.createAttributes().add(Attributes.ATTACK_DAMAGE, 1.0);
	}

	/** R196 {@code bv():80-82} = 8。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 8;
	}

	/** R196 {@code preysUpon:47-50}。 */
	public boolean preysUpon(LivingEntity entity) {
		boolean player = entity instanceof Player p && !p.isCreative();

		if (this.feedCooldown > 0) {
			return player;
		}

		return player || MitePredation.isTrueAnimal(entity) || entity instanceof Villager;
	}

	@Override
	protected void registerGoals() {
		// EntityVampireBat has no modern target-goal table; l_ alone selects prey every offset20.
		super.registerGoals();
	}

	/**
	 * canonical {@code EntityVampireBat.n:60-82}：判据是 {@code tm:65 result.entityLostHealth()}
	 * （**掉血**才算，与 Nightwing 的 negativelyAffected 不同），吸血量取
	 * {@code result.getAmountOfHealthLost()}（{@code tm:66}）。
	 *
	 * <p>旧实现用「调用前后 {@code getHealth()} 差」代理：被拒/免疫时会读到 0，但目标在两次
	 * 取值之间被其它来源补血、或恰好被本次击杀（R196 的 {@code entityLostHealth} 与
	 * {@code destroyed} 是两个独立位）都会错判。现改为消费全局 {@code hurtServer} 包装器
	 * （{@code R196WeakStrikeTargetMixin}）冻结的观测，并**总是消费**一次以防陈旧配对。
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hurt = super.doHurtTarget(level, target);
		if (!(target instanceof LivingEntity living)) return hurt;

		R196HurtObservation.Observation observation = R196HurtObservation.take(living);
		// MOB-AUDIT P1-6：canonical `EntityVampireBat.java:65` 判据是 `result.entityLostHealth()`——
		// **包含目标被打死**（entityWasDestroyed 也算），不能用 entityLostHealthButWasNotDestroyed()。
		if (observation == null || !observation.entityLostHealth()) return hurt;

		this.heal(observation.amountOfHealthLost());
		// rx is the original ocelot and its tamed cat form; modern split carriers both qualify.
		if ((living instanceof net.minecraft.world.entity.animal.feline.Ocelot
				|| living instanceof net.minecraft.world.entity.animal.feline.Cat)
				&& living instanceof net.minecraft.world.entity.Mob cat
				&& cat.getHealth() > 0.0F && cat.getTarget() == null) cat.setTarget(this);
		if (!(this instanceof MiteGiantVampireBat) && this.getHealth() >= this.getMaxHealth()) this.feedCooldown = 1200;
		return hurt;
	}

	@Override
	public void tick() {
		super.tick();
		this.contactState.afterBaseTick();
		if (this.attackCooldown > 0) this.attackCooldown--;
		if (this.feedCooldown > 0) {
			if (this.getHealth() < this.getMaxHealth()) this.feedCooldown = 0;
			else if (--this.feedCooldown > 0) {
				LivingEntity target = this.getTarget();
				if (target != null && !this.preysUpon(target)) this.setTarget(null);
			}
		}
		if ((this.tickCount + this.getId() * 47) % 20 == 0) this.setTarget(this.mite$findClosestPrey());
	}

	/** ro.bj delegates of.bj only for vampire/nightwing; restore its .2F horizontal candidate box. */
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
		this.contactState.onContact(this); // ro.n always precedes the subclass attack gate.
		if (this.attackCooldown <= 0 && entity == this.getTarget()) {
			if (W07R196BatPredation.halfXZ(this.getBoundingBox()).intersects(entity.getBoundingBox())) this.doHurtTarget(server, entity);
			this.attackCooldown = 20; // outside half-box test, inside current-target contact.
		}
	}


	private LivingEntity mite$findClosestPrey() {
		return W07R196BatPredation.closestPrey(this, this::preysUpon);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);

		if (this.feedCooldown > 0) {
			output.putShort("feed_cooldown", (short) this.feedCooldown);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.feedCooldown = input.getShortOr("feed_cooldown", (short) 0);
	}
}
