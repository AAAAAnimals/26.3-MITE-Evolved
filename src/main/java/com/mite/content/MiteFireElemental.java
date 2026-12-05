package com.mite.content;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * MITE 火元素（R196 {@code EntityFireElemental extends tm}，注册名 "FireElemental"）。
 *
 * <ul>
 *   <li>{@code az():19-25} maxHealth 40 / movementSpeed 0.25 / attackDamage 5 / followRange 40。</li>
 *   <li>{@code c():61-89}（服务端）：每 40 tick `attackEntityFrom(water, 1.0F)`；<b>湿</b>（{@code G()} = 水中）
 *       时熄火音（{@code random.fizz} 0.7，pitch {@code 1.6+(r−r)*0.4}）+ 下次 {@code nextInt(7)+2} +
 *       {@code nextInt(ae?1:4)==0} 再受 1 点水伤；否则火焰音（{@code fire.fire} 音量 {@code 1+r}，pitch {@code r*0.7+0.3}）+
 *       下次 {@code nextInt(21)+30} + 若在岩浆（{@code J()}）则 {@code heal(4.0F)}。客户端湿时喷汽（岩浆 10 / 否则 1）。</li>
 *   <li>{@code attackEntityAsMob:97-108}：掉血 → 目标 {@code d(6)}（点燃 6 秒）。</li>
 *   <li>{@code getExperienceValue} ×3；{@code healsWithTime()=false}；{@code isHarmedByFire/Lava()=false}；
 *       {@code canSpawnInShallowWater()=false}；{@code isImmuneTo:33-53}（见 {@link MiteDamageImmunity}）。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：{@code nb.water} **已落为 {@code mite:water}**（canonical 严格；见 {@link MiteDamageSources}）；
 * {@code G()}/{@code H()} 已按材质口径落（NF-017：{@code ae} = {@code MiteFluidQuery.scanWater(skewWaterBox(bbox))}，
 * 雨项 = {@code MiteAiWorld.isInRain} 脚/头两格）；{@code J()}（岩浆）以 {@code MiteFluidQuery.isInLava}；
 * 喷汽粒子以现代 {@code CLOUD} 近似（R196 {@code spawnSteamParticles}，只差粒子身份不差数量与触发）。
 */
public class MiteFireElemental extends IronGolem implements MiteHealsWithTime {
	private int ticksUntilNextFireSound;
	private int ticksUntilNextFizzSound;

	public MiteFireElemental(EntityType<? extends IronGolem> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196 getExperienceValue() ×3（基类 5）
		// AI-M02：canonical EntityFireElemental.java:7 `this.k().a(true)`（rf.java:22-24 → avoid_water）；
		// pp(EntityFireElemental.java:8) 构造内 k().e(true)（pp:7 → can_entity_swim），与 MiteHellhound 同口径。
		MiteNavigatorFlags fireFlags = MiteNavigatorFlags.of(this).install();
		fireFlags.setAvoidsWater(true);
		fireFlags.setCanEntitySwim(true);
	}

	@Override
	public EntityType<? extends IronGolem> getType() {
		return MiteEntities.FIRE_ELEMENTAL;
	}

	/**
	 * R196 `EntityFireElemental.af()` 总是返回 true；现代 fireImmune 会令 isOnFire() 恒 false，
	 * 因此显式保留实体渲染状态的火焰叠层。EntityRenderer 将其写入 displayFireAnimation，
	 * EntityRenderDispatcher 随后提交 FlameFeatureRenderer；身体透明度仍由 renderer 保持 0。
	 */
	@Override
	public boolean displayFireAnimation() {
		return true;
	}


	@Override
	public void aiStep() {
		// SF-0023（2026-10-25 修）+ F-0022（2026-10-27 修）：canonical `nn.java:1364-1366` **G()** =
		//   `this.ae || world.F(floor(x), floor(y), floor(z)) || world.F(floor(x), floor(y + P), floor(z))`
		//   （`F` = `abw:5317-5332`，不是现代 `Level.isRainingAt`）
		// 即「浸水 **或** 脚/头位置正在下雨」；`H()`(:1368-1370) 只返回 `ae`（纯浸水）。
		// 端口原先把 wet 简化为 isInWater、且把 `ae` 的 10/1 与 1/4 两个分支误用 isInLava ⇒ 纯雨天不熄火、
		// 站在岩浆里反而当成“浸水”取 10 粒子/必伤。此处按 canonical 拆成 submerged(=ae) 与 wet(=G()) 两个量。
		// NF-017（2026-10-27）：canonical 的 `ae` 由 `nn.I():1388-1407` 以**水方块材质**（`akc.h`）写入，
		// 平台 `Entity.isInWater()` 是流体态口径（waterlogged 方块、流动水高度都算）⇒ 改走 MiteFluidQuery 的材质扫描。
		// 传 entity=null ⇒ push=false，只读判定，不产生 `ax()` 推流副作用（与 `ae` 的写入语义一致）。
		boolean submerged = MiteFluidQuery.scanWater(MiteFluidQuery.skewWaterBox(this.getBoundingBox()), null,
				this.level(), false);
		// canonical `abw:5317-5332` **F(x,y,z)** 才是 `G()` 用的降雨判定（`isInRain:5308-5314` 与之同值）：
		//   `isPrecipitating(true)`(= rainLevel > 0.2) && canSeeSky(x,y,z) && h(x,z) <= y
		//   && `!biome.c()`(非雪 biome) && `biome.canSpawnLightningBolt(bloodMoon)`；
		// 现代 `Level.isRainingAt` 无血月项、且走 MOTION_BLOCKING 高度图，故改用本仓 canonical 适配器。
		boolean wet = submerged
				|| MiteAiWorld.isInRain(this.level(), Mth.floor(this.getX()), Mth.floor(this.getY()), Mth.floor(this.getZ()))
				// canonical `nn:1365`：`ls.c(this.v + this.P)` = floor(y + 身高)，不是 floor(y) + ceil(身高)。
				|| MiteAiWorld.isInRain(this.level(), Mth.floor(this.getX()),
						Mth.floor(this.getY() + this.getBbHeight()), Mth.floor(this.getZ()));

		if (this.level().isClientSide()) {
			// canonical `EntityFireElemental.java:62-64`：`if (world.I && this.G()) spawnSteamParticles(this.ae ? 10 : 1)`
			if (wet) {
				int count = submerged ? 10 : 1;

				for (int i = 0; i < count; i++) {
					this.level().addParticle(ParticleTypes.CLOUD, this.getRandomX(0.5), this.getRandomY(),
							this.getRandomZ(0.5), 0.0, 0.1, 0.0);
				}
			}
		} else if (this.level() instanceof ServerLevel level) {
			// R196 c():67-69 每 40 tick 受 1 点水伤。
			if ((this.tickCount + this.getId() * 47) % 40 == 0) {   // O-292: getTicksExistedWithOffset() = nn:308-310
				this.hurtServer(level, MiteDamageSources.water(level), 1.0F);
			}

			if (wet) {
				// R196 c():71-78 熄火音 + 概率再受水伤（`:75` 分母 `this.ae ? 1 : 4`）。
				if (--this.ticksUntilNextFizzSound <= 0) {
					// canonical EntityFireElemental.java:73 `this.a("random.fizz", 0.7F, 1.6F + (ab.nextFloat()-ab.nextFloat())*0.4F)`
					// ⇒ mite:random.fizz（MiteSounds.RANDOM_FIZZ）；分类沿用 hostile（playSoundAtEntity 走实体音源）。
					level.playSound(null, this.getX(), this.getY(), this.getZ(), MiteSounds.RANDOM_FIZZ,
							SoundSource.HOSTILE, 0.7F,
							1.6F + (this.getRandom().nextFloat() - this.getRandom().nextFloat()) * 0.4F);
					this.ticksUntilNextFizzSound = this.getRandom().nextInt(7) + 2;

					if (this.getRandom().nextInt(submerged ? 1 : 4) == 0) {
						this.hurtServer(level, MiteDamageSources.water(level), 1.0F);
					}
				}
			} else if (--this.ticksUntilNextFireSound <= 0) {
				// R196 c():79-85 火焰音 + 岩浆中回血 4。
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE,
						1.0F + this.getRandom().nextFloat(), this.getRandom().nextFloat() * 0.7F + 0.3F);
				this.ticksUntilNextFireSound = this.getRandom().nextInt(21) + 30;

				if (this.isInLava()) {
					this.heal(4.0F);
				}
			}
		}

		super.aiStep();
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
		return level instanceof ServerLevelAccessor server
				&& MiteSpawnLight.passesR196SpeciesRules(this, server, true)
				&& MiteWorldGenSpawning.passesR196MobSpace(this, server);
	}

	/**
	 * canonical {@code EntityFireElemental:8-16} 的 AI 表（**覆写**，不继承铁傀儡护村/献花表）：
	 * <ul>
	 *   <li>{@code c(0)=pp}=FloatGoal；{@code c(2)=qa(uf,1.0,false)} / {@code c(3)=qa(ub,1.0,true)}=近战追击
	 *       （现代 {@link MeleeAttackGoal}，both 走 {@code followTargetEvenIfNotSeen=true}：canonical 的 uf 分支不要求视线）；
	 *       {@code c(4)=qd}=每刻走向目标（{@link W07R196GoalSupport.Home}：16/7 home-directed random-position search）；
	 *       {@code c(6)=qm}=RandomStrollGoal(1.0)（qm 内含 0.3 速度上限与 120 刻抽样，现代 RandomStrollGoal 语义最近）；</li>
	 *   <li>{@code c(1)=EntityAIGetOutOfWater(1.0F)} / {@code c(2)=EntityAISeekShelterFromRain(1.0F,true)}
	 *       = {@link MiteGetOutOfWaterGoal} / {@link MiteSeekShelterFromRainGoal}；</li>
	 *   <li>{@code d(1)=qx(this,true)}=HurtByTargetGoal（canonical 会把攻击者广播给 16 格同类）；
	 *       {@code d(2)=qy(uf,0,true)}=NearestAttackableTargetGoal(Player)。</li>
	 * </ul>
	 */
	@Override
	protected void registerGoals() {
		this.goalSelector.removeAllGoals(goal -> true);
		this.targetSelector.removeAllGoals(goal -> true);

		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new MiteGetOutOfWaterGoal(this));
		this.goalSelector.addGoal(2, new MiteSeekShelterFromRainGoal(this));
		this.goalSelector.addGoal(2, new MiteMeleeAttackGoal(this, Player.class, 1.0, false));
		// AI-M01：canonical EntityFireElemental.java:10 `c.a(3, new qa(this, ub.class, 1.0, true))`（ub=EntityVillager）
		this.goalSelector.addGoal(3, new MiteMeleeAttackGoal(this,
				net.minecraft.world.entity.npc.villager.Villager.class, 1.0, true));
		this.goalSelector.addGoal(4, new W07R196GoalSupport.Home(this, 1.0));
		this.goalSelector.addGoal(6, new MiteR196WanderGoal(this, 1.0));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		this.targetSelector.addGoal(2, new com.mite.content.MiteNearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
	}

	/**
	 * canonical {@code tm:116-139}：伤害 = 攻击力属性**原值**（铁傀儡的
	 * {@code (int)attack/2 + nextInt((int)attack)} 与上抛击退都不属于 R196）；
	 * 狂暴（{@code tm:118-120}）加 50% 基值；命中后点燃 6 秒（{@code EntityFireElemental:99-102}）。
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		float base = (float) this.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
		float amount = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);

		if (MiteFrenzy.isFrenzied(this)) {
			amount += base * 0.5F;
		}

		float oldHealth = target instanceof LivingEntity living ? living.getHealth() : Float.NaN;
		int fireAspect = MiteEnchantments.itemLevel(this.getMainHandItem(), "minecraft:fire_aspect");
		net.minecraft.world.damagesource.DamageSource source = level.damageSources().mobAttack(this);
		if (fireAspect > 0) source = MiteDamageImmunity.withFireAspect(source);
		boolean hurt = target.hurtServer(level, source, amount);
		float inflicted = target instanceof LivingEntity living ? Math.max(oldHealth - living.getHealth(), 0.0F) : 0.0F;

		if (hurt) {
			// tm:75-95: fire aspect -> burning attacker -> thorns -> stun/vampiric.
			// EntityFireElemental:99-102 adds its own six-second ignition after super.
			MiteMobAttack.beforeThorns(level, this, target, fireAspect);

			if (target instanceof LivingEntity living) {
				net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(level, target, source);
				MiteMobAttack.stunAndVampiric(level, this, target, inflicted);
				if (living.isAlive() && living.getHealth() < oldHealth) {
					MiteMobAttack.ignite(living, 6); // EntityFireElemental:99-101 `target.d(6)`
				}
			}

			this.setLastHurtMob(target);
		}

		return hurt;
	}

	/** canonical {@code EntityFireElemental:1 extends tm} 不含铁傀儡的 {@code mobInteract} 铁锭治疗 ⇒ 一律 PASS。 */
	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	/** canonical {@code EntityFireElemental:110-127}：受伤/死亡/脚步声全为 null（silent）。 */
	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
		return null;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return null;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return null;
	}
	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityFireElemental（`extends tm`）.az():20-24：followRange 40、movementSpeed 0.25、attackDamage 5；
		// **没有 tp.a**（maxHealth 走 of 默认 20）。
		// MOB-AUDIT 修复（2026-10-29，属性核定）：旧代码写 40，注释还伪引 az() 的 maxHealth。
		return LivingEntity.createLivingAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 5.0);
	}

	/** canonical {@code EntityFireElemental.java:155-157}：火元素不回血。 */
	@Override
	public boolean mite$healsWithTime() {
		return false;
	}
}
