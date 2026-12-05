package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.Level;

/** MITE 地狱犬（R83）。出处：{@code EntityHellhound}。 */
public class MiteHellhound extends Wolf {
	/**
	 * canonical {@code EntityHellhound:6-18}：构造期**清空**两套选择器后按 R196 表重注册。
	 *
	 * <pre>
	 * :6  this.c.clear()                                → goalSelector 全清
	 * :7  this.d.clear()                                → targetSelector 全清
	 * :8  c.a(1, new pp(this))                          → FloatGoal（pp:7 另置 k().e(true) = m）
	 * :9  c.a(2, new pw(this, 0.4F))                    → W05R196HellhoundGoals.Leap（pw 无现代等价物）
	 * :10 c.a(3, new qa(this, 1.0, true))               → MiteMeleeAttackGoal（两参构造 = 不限目标类）
	 * :11 c.a(6, new qm(this, 1.0))                     → MiteR196WanderGoal
	 * :12 c.a(7, new px(this, uf.class, 8.0F))          → W07R196GoalSupport.LookPlayer
	 * :13 c.a(7, new ql(this))                          → MiteR196LookAroundGoal
	 * :14 d.a(1, new qx(this, true))                    → W07R196GoalSupport.Retaliate(alert)
	 * :15 d.a(2, new qy(this, uf.class, 0, true))       → MiteNearestAttackableTargetGoal(Player, 0, mustSee)
	 * :16 d.a(4, new qy(this, rp.class, 20, true))      → MiteNearestAttackableTargetGoal(Animal, 20, mustSee)
	 * :17 c.a(4, new EntityAIGetOutOfWater(this,1.0F))  → MiteGetOutOfWaterGoal（端口固定 1.0F）
	 * :18 c.a(4, new EntityAIGetOutOfLava(this,1.0F))   → MiteR196GetOutOfLavaGoal
	 * </pre>
	 *
	 * <p>同优先级 4 的两个 goal 按 canonical 行序（水先、熔岩后）插入；现代 {@code GoalSelector}
	 * 同优先级按插入序执行，与 R196 {@code ps} 表一致。
	 *
	 * <p><b>登记（清空后的后果）</b>：现代 {@code Wolf.registerGoals} 的驯服/求偶/跟随主人/乞食等 goal
	 * 一并清除 —— canonical 地狱犬 {@code bT()} 恒 false（不可驯服）、{@code isFoodItem} 恒 false、
	 * {@code a(rp)} 恒 false（不可求偶），这些 goal 对它本就不该存在（canonical 同样 clear 掉继承表）。
	 */
	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.removeAllGoals(goal -> true);		// EntityHellhound:6
		this.targetSelector.removeAllGoals(goal -> true);	// EntityHellhound:7

		this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.FloatGoal(this));	// :8 pp
		this.goalSelector.addGoal(2, new W05R196HellhoundGoals.Leap(this, 0.4F));				// :9 pw
		// :10 qa(this, 1.0, true)：qa 的两参构造没有目标类 ⇒ 攻击当前目标（不限类型）。
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this,
				net.minecraft.world.entity.LivingEntity.class, 1.0, true));
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 1.0));						// :11 qm
		this.goalSelector.addGoal(7, new W07R196GoalSupport.LookPlayer(this, 8.0F));			// :12 px
		this.goalSelector.addGoal(7, new MiteR196LookAroundGoal(this));							// :13 ql
		this.targetSelector.addGoal(1, new W07R196GoalSupport.Retaliate(this, true));			// :14 qx
		this.targetSelector.addGoal(2, new MiteNearestAttackableTargetGoal<>(this,
				net.minecraft.world.entity.player.Player.class, 0, true, false, null));			// :15 qy(uf)
		this.targetSelector.addGoal(4, new MiteNearestAttackableTargetGoal<>(this,
				net.minecraft.world.entity.animal.Animal.class, 20, true, false, null));		// :16 qy(rp)
		this.goalSelector.addGoal(4, new MiteGetOutOfWaterGoal(this));							// :17
		this.goalSelector.addGoal(4, new MiteR196GetOutOfLavaGoal(this));						// :18
	}

	public MiteHellhound(EntityType<? extends Wolf> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196
		// R196 EntityHellhound.java:5 `this.k().a(true)`（rf.java:22-24 → l = avoid_water）。
		// 经 MiteNavigatorFlags 落地：现代 canFloat=false（水格不可入）+ WATER malus=-1（alg.java:229-231 同向）。
		// 另 canonical EntityHellhound:8 注册的 `pp` 在其构造里 `par1EntityLiving.k().e(true)`（pp:7 ⇒
		// rf.java:50-52 → m = can_entity_swim；alg.java:36-56 据此允许"在水里抬到水面上方再寻路"）。
		// 编译修复（主窗）：setAvoidsWater/setCanEntitySwim 在 MiteNavigatorFlags 里返回 void（:125/:135），不可链式。
		MiteNavigatorFlags hellhoundFlags = MiteNavigatorFlags.of(this).install();
		hellhoundFlags.setAvoidsWater(true);
		hellhoundFlags.setCanEntitySwim(true);
	}

	@Override
	public EntityType<? extends Wolf> getType() {
		return MiteEntities.HELLHOUND;
	}

	/**
	 * canonical {@code sf.b(nk):504-520}：幼体 = **父体实际类**（{@code EntityHellhound extends sf} ⇒ 地狱犬生地狱犬）；
	 * 仅复制主人（若有）并置驯服；**不消费随机数**。现代 {@code Wolf.getBreedOffspring} 固定生普通狼并抽变种/声音 ⇒ 覆盖。
	 */
	@Override
	public Wolf getBreedOffspring(ServerLevel level, AgeableMob partner) {
		MiteHellhound baby = MiteEntities.HELLHOUND.create(level, EntitySpawnReason.BREEDING);

		if (baby == null) {
			return null;
		}

		// canonical {sf:513-517} + {oq:78-84}：仅复制主人名并置驯服。R196 {@code var2.j(true)} 会重跑 az()
		// （{@code EntityHellhound.az():22-27} ⇒ 上限恒 20，无驯服态差异）；现代 Wolf.applyTamingSideEffects 会错置 40
		// ⇒ 由 {@code R196WolfTamedAttributeMixin} 接管，故此处传 {@code true} = canonical 语义。
		if (this.isTame() && this.getOwnerReference() != null) {
			baby.setOwnerReference(this.getOwnerReference());
			baby.setTame(true, true);
		}

		return baby;
	}

	/**
	 * canonical {@code EntityHellhound.a(rp):78-80}：**恒 false** ⇒ 地狱犬不可求偶。
	 * R196 地狱犬 {@code bT()} 恒 false（不可驯服）、{@code isFoodItem} 恒 false（不可喂食求偶）⇒
	 * 幼体只能由刷怪蛋路径（{@code ze.tryEntityInteraction → sf.b}）产生，不经过繁殖。
	 */
	@Override
	public boolean canMate(Animal partner) {
		return false;
	}

	/** Canonical EntityHellhound.isFoodItem:98-99: no item is food for a hellhound. */
	@Override
	public boolean isFood(net.minecraft.world.item.ItemStack stack) {
		return false;
	}


	/**
	 * R196 {@code og:891-909}（{@code canSpawnInShallowWater()} = false 分支 = {@code !world.d(bbox)}）：
	 * 该类不许在**液体**中生成。{@code abw:2793-2812 d(AABB)} 逐格取方块材质并判 {@code akc.d()}
	 * （= is_liquid，水**与**岩浆都算，{@code akc.java:192-194}）；材质口径下 waterlogged 方块不算液体，
	 * 故这里直接取 {@code Blocks.WATER} / {@code Blocks.LAVA} 方块本体，而不是宿主 {@code Entity.isInWater()}
	 * （流体态：会把 waterlogged 算成水、又完全漏掉岩浆）。
	 *
	 * <p><b>登记</b>：R196 基类为 true（浅水额外检查）；末影人（{@code tg}）/恶魂（{@code tj}）同为 false（未接）。
	 */
	@Override
	public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level,
			net.minecraft.world.entity.EntitySpawnReason reason) {
		return !isInLiquidBlockCells() && super.checkSpawnRules(level, reason);
	}

	/** {@code abw:2793-2812 + akc:192-194}：包围盒覆盖的每一格里是否有水/岩浆**方块**。 */
	private boolean isInLiquidBlockCells() {
		net.minecraft.world.phys.AABB box = this.getBoundingBox();
		int minX = net.minecraft.util.Mth.floor(box.minX);
		int maxX = net.minecraft.util.Mth.floor(box.maxX);
		int minY = net.minecraft.util.Mth.floor(box.minY);
		int maxY = net.minecraft.util.Mth.floor(box.maxY);
		int minZ = net.minecraft.util.Mth.floor(box.minZ);
		int maxZ = net.minecraft.util.Mth.floor(box.maxZ);
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					net.minecraft.world.level.block.state.BlockState state =
							this.level().getBlockState(new net.minecraft.core.BlockPos(x, y, z));
					if (state.is(net.minecraft.world.level.block.Blocks.WATER)
							|| state.is(net.minecraft.world.level.block.Blocks.LAVA)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** R196 {@code bv()} 承 {@code sf.bv()} = 8（生成组大小）。 */
	@Override
	public int getMaxSpawnClusterSize() {
		return 8;
	}

	/** R196 {@code a(int,int,int):88-90}：白天且可见天空 → −0.5（回避），否则 10.0（吸引）。 */
	@Override
	public float getWalkTargetValue(net.minecraft.core.BlockPos pos, net.minecraft.world.level.LevelReader level) {
		return level instanceof net.minecraft.world.level.Level world && MiteMoon.isDaytime(world) && MiteAiWorld.canSeeSky(world, pos)
				? -0.5F
				: 10.0F;
	}

	/**
	 * R196 {@code EntityHellhound:53-66}（在 {@code sf:306-321} 的攻击之上叠加吐息点燃）：
	 *
	 * <pre>
	 * :55 EntityDamageResult result = super.attackEntityAsMob(target);
	 * :56 if (result != null &amp;&amp; !result.entityWasDestroyed()) {
	 * :57    if (result.entityWasNegativelyAffected() &amp;&amp; this.aD().nextFloat() &lt; 0.4F) {
	 * :58       this.makeSound("imported.mob.hellhound.breath", 4.0F, 1.0F);
	 * :59       target.d(1 + this.ab.nextInt(8));
	 * :60    }
	 * :61    return result;
	 * :62 } else return result;
	 * </pre>
	 *
	 * <p>关键在**结果对象本身**而不是宿主布尔：{@code result == null}（被拒/免疫）或
	 * {@code entityWasDestroyed()} 时**一次随机数都不消耗**（{@code :56} 直接跳过 {@code :57} 的
	 * {@code nextFloat} 与 {@code :59} 的 {@code nextInt}）。旧实现用 {@code doHurtTarget} 的 boolean +
	 * {@code isAlive()/isRemoved()} 代理，既不能表达 {@code destroyed}，也把「只被打退」误判成「无效」。
	 * 本轮改为消费 W08 载体 {@link R196HurtObservation} 的冻结观测（同一次 hurt 调用的七位 OR：
	 * {@code EntityDamageResult.java:20-28}，destroyed 计入 negative，故 {@code :56} 的排除必须先于 {@code :57}）。
	 *
	 * <p>{@code hurt} 先判是必要的防陈旧门：只有 {@code doHurtTarget} 真的施加了这次伤害，
	 * {@code target} 的 {@code LivingEntity.hurtServer} 才会跑（即观测必然属于本次调用）；否则
	 * {@code take} 可能取到该目标上一次受伤留下的观测。
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);
		if (!(target instanceof net.minecraft.world.entity.LivingEntity prey)) return hurt;

		// Always consume, so a later call can never pair a flag set with the wrong invocation.
		R196HurtObservation.Observation observation = R196HurtObservation.take(prey);
		if (!hurt || observation == null || observation.entityWasDestroyed()) return hurt;

		if (observation.entityWasNegativelyAffected() && this.getRandom().nextFloat() < 0.4F) {
			this.level().playSound(null, this, net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
					net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "mob.hellhound.breath")),
					net.minecraft.sounds.SoundSource.HOSTILE, 4.0F, 1.0F);
			// :59 target.d(1 + this.ab.nextInt(8)) = canonical nn.d(int):618-627 (×20+10、防火附魔缩短、取 max).
			MiteMobAttack.ignite(prey, 1 + this.getRandom().nextInt(8));
		}

		return hurt;
	}

	/**
	 * canonical {@code EntityHellhound:29-31 r()} = {@code imported.mob.hellhound.say}
	 * （R196 原包字节已按 {@code random.level_drain} 同模式拷入 `assets/mite/sounds/imported/mob/hellhound/say{1,2,3}.ogg`
	 * 并经 `sounds.json` 的 `mob.hellhound.say` 登记；三变体由现代随机抽取，与 R196 同名多变体同向）。
	 *
	 * <p>R196 {@code getLongDistanceLivingSound():43-45} = **null** ⇒ 现代 {@code WolfSoundVariants} 的嚎叫由本覆写一并排除（无现代对应方法，登记）。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "mob.hellhound.say"));
	}

	/** canonical {@code EntityHellhound:34-36 aO()} = {@code imported.mob.hellhound.hurt}（hurt1/hurt2 两变体）。登记：R196 无狼铠 ⇒ 不取 {@code Wolf.canArmorAbsorb} 分支。 */
	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "mob.hellhound.hurt"));
	}

	/** canonical {@code EntityHellhound:39-41 aP()} = {@code imported.mob.hellhound.death}。 */
	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "mob.hellhound.death"));
	}

	public static AttributeSupplier.Builder createAttributes() {		// R196 EntityHellhound.az()（extends sf）：movementSpeed 0.4、maxHealth 20、attackDamage 4；
		// followRange 承 sf:43-49（未驯服 16）。
		return Wolf.createAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.FOLLOW_RANGE, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.4)
				.add(Attributes.ATTACK_DAMAGE, 4.0);
	}
}
