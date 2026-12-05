package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;

/** MITE 食尸鬼（R80）。出处：{@code EntityGhoul}。 */
public class MiteGhoul extends Zombie {
	public MiteGhoul(EntityType<? extends Zombie> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196
	}

	@Override
	public EntityType<? extends Zombie> getType() {
		return MiteEntities.GHOUL;
	}

	/** EntityGhoul -> EntityAnimalWatcher -> og:1116-1118, not modern Zombie's initialization. */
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

	@Override protected boolean convertsInWater() { return false; }

	/**
	 * canonical {@code EntityGhoul:53-65}：环境音/受伤音/死亡音取 {@code r()}/{@code aO()}/{@code aP()}
	 * 的 {@code imported.mob.ghoul.{say,hurt,death}}。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return MiteSounds.MOB_GHOUL_SAY;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return MiteSounds.MOB_GHOUL_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MiteSounds.MOB_GHOUL_DEATH;
	}

	/**
	 * R196 {@code EntityGhoul:16} {@code c.a(1, new EntityAIMoveToFoodItem(this, 1.0F, true))}
	 * （{@code isFoodItem:109-111} = {@code ItemMeat}）——走向最近肉类物品并食用：
	 * {@code EntityAIMoveToFoodItem.a():24-40} 门（冷却 0 / {@code rand.nextInt(40) == 0} / {@code canEat()}）、
	 * {@code willPickUp} = {@code willEat}；食用 {@code og.onFoodEaten:1308-1314} 非亡灵 → {@code healByPercentage(0.5F)}。
	 *
	 * <p><b>登记</b>：R196 用 {@code ItemMeat} 类判定，端口以现代 {@code #minecraft:meat} 标签近似；
	 * 拾取经 {@code ss.canBePickedUpBy} 判定——其中「可射线到达」（{@code canRaycastToEntity}，0.25/0.5/0.75 三档
	 * `for_entity_item_pickup`）已接入，**拾取延迟（{@code b}）/着火（{@code af()}）两门未接**；
	 * `food_or_repair_item_pickup_cooldown` 未接。
	 */
	/**
	 * O-157 (09-10): R196 {@code EntityGhoul.isFoodItem:109-111} = {@code item_stack.b() instanceof ItemMeat}
	 * -- a CLASS check, not the modern {@code #minecraft:meat} tag. Ids below are the canonical ItemMeat
	 * instances (yc.java:60/61/90/91/104-111/399/400/499/500/512/513) mapped through
	 * {@code port_to_r196_ids.tsv} (both namespaces where the port registers an alias).
	 */
	private static final java.util.Set<String> R196_MEAT = java.util.Set.of(
			"minecraft:porkchop", "minecraft:porkchop_raw", "mite:porkchop_raw",
			"minecraft:cooked_porkchop", "minecraft:porkchop_cooked", "mite:porkchop_cooked",
			"minecraft:cod", "minecraft:fish_raw", "mite:fish_raw",
			"minecraft:cooked_cod", "minecraft:fish_cooked", "mite:fish_cooked",
			"minecraft:beef", "minecraft:beef_raw", "mite:beef_raw",
			"minecraft:cooked_beef", "minecraft:beef_cooked", "mite:beef_cooked",
			"minecraft:chicken", "minecraft:chicken_cooked", "minecraft:cooked_chicken", "mite:chicken_cooked",
			"minecraft:rotten_flesh", "mite:rotten_flesh",
			"minecraft:mutton", "minecraft:lambchop_raw", "mite:lambchop_raw",
			"minecraft:cooked_mutton", "minecraft:lambchop_cooked", "mite:lambchop_cooked",
			"minecraft:fish_large_raw", "mite:fish_large_raw",
			"minecraft:fish_large_cooked", "mite:fish_large_cooked",
			"minecraft:worm_raw", "mite:worm_raw",
			"minecraft:worm_cooked", "mite:worm_cooked");

	public static boolean isR196Meat(net.minecraft.world.item.Item item) {
		net.minecraft.resources.Identifier id =
				net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
		return id != null && R196_MEAT.contains(id.toString());
	}

	// Food and repair share Mob's og.c() cooldown; no separate ghoul counter or tick decrement.


	/**
	 * R196 {@code EntityGhoul:4-18} 目标/攻击集（相较现代 {@code Zombie} 的增量）：
	 * {@code c.a(1, new EntityAIMoveToFoodItem(this, 1.0F, true))}（食肉，见 {@link MiteMoveToFoodItemGoal}）、
	 * {@code c.a(4, new qa(this, rp.class, 1.0, true))}（近战攻击家畜）、
	 * {@code d.a(3, new qy(this, rp.class, 10, true))}（锁定家畜，`rp` = R196 动物基类 ↔ 现代 {@code Animal}）。
	 */
	@Override
	protected void registerGoals() {
		// EntityGhoul:4-18 is an independent table; modern Zombie's goals are not inherited.
		((net.minecraft.world.entity.ai.navigation.GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
		// AI-U11：EntityGhoul extends EntityAnimalWatcher ⇒ EntityAnimalWatcher.java:12 c.a(1, EntityAIWatchAnimal) 先登记。
		this.goalSelector.addGoal(1, new MiteWatchAnimalGoal(this, ((MiteDigger) (Object) this).mite$watcher()));
		this.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
		// R196 EntityGhoul:5 c.a(1, new pj(this))：破木门/栅栏门/活板门（pj+pm 全时序，见 MiteBreakWoodenDoorGoal）。
		this.goalSelector.addGoal(1, new MiteBreakWoodenDoorGoal(this));
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.player.Player.class, 1.0, false));
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true));
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 0.8));
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));
		this.goalSelector.addGoal(7, new MiteR196LookAroundGoal(this));
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.player.Player.class, 0, true, false, null));
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.npc.villager.Villager.class, 0, false, false, null));
		MiteMoveToFoodItemGoal.install(this, 1);
		this.goalSelector.addGoal(4, new MiteMeleeAttackGoal(this, net.minecraft.world.entity.animal.Animal.class, 1.0, true));
		this.targetSelector.addGoal(3, new MiteNearestAttackableTargetGoal<>(this, net.minecraft.world.entity.animal.Animal.class, 10, true, false, null));
	}

	/**
	 * R196 {@code EntityGhoul.attackEntityAsMob:40-51}：命中造成伤害时对目标施加
	 * {@code nj(ni.d.H, 50, 5)}（{@code ni.d} = {@code potion.moveSlowdown}）→ 现代
	 * {@code SLOWNESS} 50 tick、amplifier 5。
	 *
	 * <p><b>未完成（登记）</b>：{@code preysUpon(rp)} 的精确猎物集、{@code s()=-1}（无掉落 ✓）、
	 * {@code getCooloffForBlock()/2}。
	 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		float healthBefore = target instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : 0.0F;
		boolean hurt = super.doHurtTarget(level, target);

		if (hurt && target instanceof net.minecraft.world.entity.LivingEntity living
				&& living.isAlive() && living.getHealth() < healthBefore) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.SLOWNESS, 50, 5), this);
		}

		return hurt;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityGhoul.az():22-26：followRange 40、movementSpeed 0.28、attackDamage 5；maxHealth 未设 → 默认 20。
		// 保留 Zombie 特有属性（SPAWN_REINFORCEMENTS_CHANCE 等）；覆写 R196 值并把护甲归零（R196 无护甲属性）。
		return Zombie.createAttributes()
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28F)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
