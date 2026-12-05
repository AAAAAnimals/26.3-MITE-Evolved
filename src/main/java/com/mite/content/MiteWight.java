package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;

/** MITE 亡魂（R127）。出处：{@code EntityWight}。 */
public class MiteWight extends Zombie {
	public MiteWight(EntityType<? extends Zombie> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196
	}

	@Override
	public EntityType<? extends Zombie> getType() {
		return MiteEntities.WIGHT;
	}

	/** EntityWight:4-13: no Zombie/pj/animal/food goals. */
	@Override
	protected void registerGoals() {
		((net.minecraft.world.entity.ai.navigation.GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
		this.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.player.Player.class, 1.0, false));
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true));
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 1.0));
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));
		this.goalSelector.addGoal(7, new MiteR196LookAroundGoal(this));
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.player.Player.class, 0, true, false, null));
	}

	/** EntityWight extends tm, not tw: no drowned conversion. */
	@Override protected boolean convertsInWater() { return false; }

	/** of:148-150 and EntityWight:105-107: undead does not consume air. */
	@Override public boolean canBreatheUnderwater() { return true; }

	private int mite$ticksSinceLastWet;

	/** nn:527-531: update before og.c's sunlight branch; the predicate is nn.G:1364-1366, not abw.isInRain. */
	@Override
	public void baseTick() {
		super.baseTick();
		if (MiteR196Weather.isWet(this)) this.mite$ticksSinceLastWet = 0;
		else ++this.mite$ticksSinceLastWet;
	}

	/** og:593-609: independent of the host BURN_IN_DAYLIGHT tag and helmet-damage branch. */
	@Override
	public void aiStep() {
		if (this.level() instanceof net.minecraft.server.level.ServerLevel level
				&& MiteMoon.isDaytime(level.getOverworldClockTime()) && !this.isBaby()
				&& this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
				&& !MiteAiWorld.isInRain(level, net.minecraft.util.Mth.floor(this.getX()),
						net.minecraft.util.Mth.floor(this.getY()), net.minecraft.util.Mth.floor(this.getZ()))
				&& !MiteR196Weather.isSkyOvercast(level, net.minecraft.util.Mth.floor(this.getX()),
						net.minecraft.util.Mth.floor(this.getZ()))
				&& !this.isRemoved()) {
			float brightness = W07R196Light.entityBrightness(this);
			if (brightness > 0.5F && this.random.nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F
					&& MiteAiWorld.canSeeSky(level, net.minecraft.core.BlockPos.containing(
							this.getX(), this.getY() + this.getBbHeight(), this.getZ()))) {
				if (this.mite$ticksSinceLastWet < 3) MiteEntityFX.steamWithHiss(level, this);
				else this.igniteForSeconds(8.0F);
			}
		}
		super.aiStep();
	}

	/** EntityWight:125-126 -> og:1116-1118, with no tw/modern Zombie initialization. */
	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.EntitySpawnReason reason,
			net.minecraft.world.entity.SpawnGroupData incoming) {
		this.getAttribute(Attributes.FOLLOW_RANGE).addOrReplacePermanentModifier(
				new net.minecraft.world.entity.ai.attributes.AttributeModifier(
						net.minecraft.resources.Identifier.withDefaultNamespace("random_spawn_bonus"),
						this.random.nextGaussian() * 0.05,
						net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		return incoming;
	}

	/**
	 * canonical {@code EntityWight:54-66}：环境音/受伤音/死亡音取 {@code r()}/{@code aO()}/{@code aP()}
	 * 的 {@code imported.mob.wight.{say,hurt,death}}。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return MiteSounds.MOB_WIGHT_SAY;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return MiteSounds.MOB_WIGHT_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MiteSounds.MOB_WIGHT_DEATH;
	}

	/**
	 * R196 {@code EntityWight.attackEntityAsMob:40-51}：命中玩家且 {@code rand < 0.4F} →
	 * 抽取经验 {@code drain = max((level + 1) * 10, 20)}，再经
	 * {@code getDrainAfterResistance(drain)}（银甲覆盖 × 0.5 抗性）减免。
	 *
	 * <p>银甲覆盖：{@code of.getSilverArmorCoverage:1186-1205} + {@code wh.getCoverage:347-353}
	 * + {@code wh.getDamageFactor:216-231}，见 {@link MiteSilverArmorCoverage}。
	 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		float healthBefore = target instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0.0F;
		boolean hurt = super.doHurtTarget(level, target);

		if (hurt && target instanceof net.minecraft.world.entity.player.Player player
				&& player.isAlive() && player.getHealth() < healthBefore && this.random.nextFloat() < 0.4F) {
			int drain = Math.max((player.experienceLevel + 1) * 10, 20);
			player.giveExperiencePoints(-MiteSilverArmorCoverage.drainAfterResistance(player, drain));
		}

		return hurt;
	}

	/** EntityWight:80-101; use entity RNG, not LootContext RNG. */
	@Override
	protected void dropFromLootTable(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.damagesource.DamageSource source, boolean recentlyHit) {
		super.dropFromLootTable(level, source, recentlyHit);
		if (Boolean.TRUE.equals(this.getAttached(MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) return;
		if (this.random.nextFloat() < (recentlyHit ? 0.5F : 0.25F)) {
			MiteMobLoot.dropAtHalfHeight(level, this, net.minecraft.world.item.Items.ROTTEN_FLESH);
		}
		if (recentlyHit && !Boolean.TRUE.equals(this.getAttached(MiteAttachments.MASSIVE_FALL_DAMAGE))
				&& this.random.nextInt(200) < 5 + MiteLooting.modifier(source) * 2) {
			String id = switch (this.random.nextInt(4)) {
				case 0 -> "mite:copper_nugget";
				case 1 -> "mite:silver_nugget";
				case 2 -> "minecraft:gold_nugget";
				default -> "minecraft:iron_nugget";
			};
			MiteMobLoot.dropAtHalfHeight(level, this, net.minecraft.core.registries.BuiltInRegistries.ITEM
					.getValue(net.minecraft.resources.Identifier.parse(id)));
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityWight.az():17-21：followRange 40、movementSpeed 0.25、attackDamage 5；maxHealth 未设 → 默认 20。
		return Zombie.createAttributes()
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
