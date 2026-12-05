package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;

/** MITE 隐蔽潜伏者。出处：{@code EntityInvisibleStalker}。 */
public class MiteInvisibleStalker extends Enderman {
	public MiteInvisibleStalker(EntityType<? extends Enderman> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196 getExperienceValue() ×2（基类 5）
		// R196 EntityInvisibleStalker:4 `this.k().b(true)`（rf.java:30-32 → k = can_path_through_closed_wooden_doors）。
		this.getNavigation().setCanOpenDoors(true);
	}

	@Override
	public EntityType<? extends Enderman> getType() {
		return MiteEntities.INVISIBLE_STALKER;
	}

	/** R196 {@code EntityInvisibleStalker.getSoundVolume:60-63} = 0.2F（所有音效极轻）。 */
	@Override
	protected float getSoundVolume() {
		return 0.2F;
	}

	/**
	 * canonical {@code EntityInvisibleStalker:41-53}：环境音/受伤音/死亡音取 {@code r()}/{@code aO()}/{@code aP()}
	 * 的 {@code imported.mob.invisiblestalker.{say,hurt,death}}。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return MiteSounds.MOB_INVISIBLESTALKER_SAY;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return MiteSounds.MOB_INVISIBLESTALKER_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MiteSounds.MOB_INVISIBLESTALKER_DEATH;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityInvisibleStalker.az()：followRange 40、movementSpeed 0.23、attackDamage 4；maxHealth 未设 → 默认 20。
		return Enderman.createAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.23F)
				.add(Attributes.ATTACK_DAMAGE, 4.0);
	}

	/** R196 EntityInvisibleStalker:15 `new EntityAISeekLitTorch(this, 1.0F)`。 */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.player.Player.class, 1.0, false));
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true));
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 1.0));
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));
		this.goalSelector.addGoal(7, new MiteR196LookAroundGoal(this));
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.player.Player.class, 0, true, false, null));
		this.goalSelector.addGoal(4, new MiteSeekLightSourceGoal(this, 1.0F));
	}

	@Override
	protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		// EntityInvisibleStalker:57-58: intentionally empty.
	}

	@Override
	public boolean isSensitiveToWater() {
		return false; // tm/of chain has no Enderman water sensitivity.
	}

	/** R196 EntityInvisibleStalker.c():37 每 tick `tryDisableNearbyLightSource()`。 */
	@Override
	public void aiStep() {
		MiteLightSources.tryDisableNearby(this);
		super.aiStep();
	}

	/**
	 * canonical {@code EntityInvisibleStalker.java:65-69}：{@code s()} 返回 -1（无默认掉落），
	 * 且未覆写 {@code dropFewItems} ⇒ 不掉任何物品；26.3 末影人的战利品表与「搬运方块掉落」
	 * 都要关掉（MOB-AUDIT 2026-10-29，undead 链）。
	 */
	@Override
	protected void dropFromLootTable(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, boolean playerKilled) {
		// canonical 无掉落：连战利品表也不执行（{@code Mob#getLootTable} 在 26.3 是 final，不能覆写）。
	}

	@Override
	protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, boolean killedByPlayer) {
		// canonical 无掉落，故意不调用 super。
	}
}