package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;

/** MITE 恶魔蜘蛛。出处：{@code EntityDemonSpider}。 */
public class MiteDemonSpider extends Spider {
	public MiteDemonSpider(EntityType<? extends Spider> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196
	}

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(4, new MiteR196GetOutOfLavaGoal(this));
    }

	@Override
	public EntityType<? extends Spider> getType() {
		return MiteEntities.DEMON_SPIDER;
	}

	/**
	 * canonical {@code EntityDemonSpider:15-26}：环境音/受伤音/死亡音分别取 R196
	 * {@code r()}/{@code aO()}/{@code aP()} 的 {@code imported.mob.demonspider.{say,hurt,death}}。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return MiteSounds.MOB_DEMONSPIDER_SAY;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return MiteSounds.MOB_DEMONSPIDER_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MiteSounds.MOB_DEMONSPIDER_DEATH;
	}

	/** R196 {@code EntityDemonSpider.attackEntityAsMob:34-46}：命中伤害 → 中毒 480/0 + 缓慢 50/5。 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);

		if (hurt && target instanceof net.minecraft.world.entity.LivingEntity living) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.POISON, 480, 0), this);
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.SLOWNESS, 50, 5), this);
		}

		return hurt;
	}


	/**
	 * R196 {@code og:891-909}（{@code canSpawnInShallowWater()} = false 分支 = {@code !world.d(bbox)}）：
	 * 该类怪不得在**水中**生成（{@code akc.h} = water）。
	 *
	 * <p><b>登记</b>：R196 	m 基类为 true（浅水额外检查）；末影人（{@code tg}）/恶魂（{@code tj}）同为 false（未接）。
	 */
	@Override
	public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level,
			net.minecraft.world.entity.EntitySpawnReason reason) {
		return super.checkSpawnRules(level, reason)
				&& level instanceof net.minecraft.world.level.ServerLevelAccessor server
				&& MiteWorldGenSpawning.passesR196MobSpace(this, server);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityDemonSpider.az()（基类 EntityArachnid:111-117 = maxHealth 12/followRange 28/speed 1.0/damage 4）：
		// maxHealth 18、attackDamage 5（followRange 28、movementSpeed 1.0 承基类）。
		return Spider.createAttributes()
				.add(Attributes.MAX_HEALTH, 18.0)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 1.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0);
	}
}
