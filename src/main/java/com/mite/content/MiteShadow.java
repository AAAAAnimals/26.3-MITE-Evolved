package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;

/** MITE 影子潜伏者（R71）。出处：{@code EntityInvisibleStalker}。 */
public class MiteShadow extends Enderman {
	public MiteShadow(EntityType<? extends Enderman> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196
	}

	@Override
	public EntityType<? extends Enderman> getType() {
		return MiteEntities.SHADOW;
	}

	/**
	 * canonical {@code EntityShadow:73-85}：环境音/受伤音/死亡音取 {@code r()}/{@code aO()}/{@code aP()}
	 * 的 {@code imported.mob.shadow.{say,hurt,death}}（death 有 2 个变体，由原版随机抽取）。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return MiteSounds.MOB_SHADOW_SAY;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return MiteSounds.MOB_SHADOW_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MiteSounds.MOB_SHADOW_DEATH;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityShadow.az():19-23：followRange 40、movementSpeed 0.23、attackDamage 5；maxHealth 未设 → 默认 20。
		return Enderman.createAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.23F)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 0.0);
	}

	/**
	 * AI-U01/U02/U03（2026-11-11）：canonical {@code EntityShadow.java:4-15} 逐项登记；不再调用 super
	 * （Enderman.registerGoals 的现代末影人 goal 全部不属于 tm）。
	 */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));                       // :4 pp
		this.goalSelector.addGoal(2, new MiteR196RestrictSunGoal(this));                                            // :5 qp
		this.goalSelector.addGoal(3, new MiteRandomWanderGoal(this, 1.0));                                          // :6 po
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.player.Player.class, 1.0, false)); // :7
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true)); // :8
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));                                       // :9 qd
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 1.0));                                            // :10 qm
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));                                // :11 px
		this.goalSelector.addGoal(7, new MiteR196LookAroundGoal(this));                                             // :12 ql
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));                               // :13 qx(true)
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.player.Player.class, 0, true, false, null)); // :14 qy
		this.goalSelector.addGoal(3, new MiteSeekLightSourceGoal(this, 1.0F));                                     // :15
	}

	/** AI-U04：tm 无末影人遇水伤害（EntityShadow.java:1 extends tm；EnderMan.java:242 isSensitiveToWater 为现代独有）。 */
	@Override
	public boolean isSensitiveToWater() {
		return false;
	}

	/** R196 EntityShadow.c():50 每 tick `tryDisableNearbyLightSource()`（服务端 + 无目标 + 玩家>4）。 */
	@Override
	public void aiStep() {
		MiteLightSources.tryDisableNearby(this);
		MiteShadowSunlight.tick(this); // R196 EntityShadow.c():44-53 阳光伤害 / 黑暗中回血
		super.aiStep();
	}

	/**
	 * R196 {@code EntityShadow.attackEntityAsMob}：受击方为玩家时
	 * {@code vision_dimming += getAmountAfterResistance(2.0F, 4)}（银甲覆盖抗性）；
	 * 受击方掉血且为生物时加 {@code ni.t=weakness 600 tick 等级 0}。
	 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);

		// MOB-AUDIT 修复（2026-10-29）：canonical `EntityShadow.java:60-64` 的视觉变暗在
		// `result.entityWasNegativelyAffected()` 之内；旧代码对任何 ServerPlayer 无条件扣视觉，
		// 打空/被银甲与免疫挡下/闪避时也会扣。现代 `doHurtTarget` 的 true 即「本次造成伤害」，
		// 与 `entityWasNegativelyAffected()` 等价 ⇒ 与下方 weakness 同门。
		if (hurt && target instanceof net.minecraft.server.level.ServerPlayer player) {
			((com.mite.player.MitePlayerData) player).mite$addVisionDimming(
					MiteSilverArmorCoverage.shadowAfterResistance(player, 2.0F));
		}

		livingEffect(target, hurt);

		return hurt;
	}

	/** canonical `EntityShadow.java:66-68`：`entityLostHealth()` 时给 weakness 600 tick 等级 0。 */
	private void livingEffect(net.minecraft.world.entity.Entity target, boolean hurt) {
		if (hurt && target instanceof net.minecraft.world.entity.LivingEntity living) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.WEAKNESS, 600, 0), this);
		}
	}

	/**
	 * canonical {@code EntityShadow.java:97-101}：{@code s()} 返回 -1（无默认掉落），且未覆写
	 * {@code dropFewItems} ⇒ 影子死亡**不掉任何物品**。26.3 的末影人走战利品表（末影珍珠）+
	 * 「搬运方块自定义掉落」，两条都要在这里关掉（MOB-AUDIT 2026-10-29，undead 链）。
	 */
	@Override
	protected void dropFromLootTable(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, boolean playerKilled) {
		// canonical 无掉落：连战利品表也不执行（{@code Mob#getLootTable} 在 26.3 是 final，不能覆写）。
	}

	@Override
	protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, boolean killedByPlayer) {
		// canonical 无掉落，故意不调用 super（吞掉末影人搬运方块的自定义掉落）。
	}
}
