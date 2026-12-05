package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * MITE 恐狼。出处：{@code EntityDireWolf}（{@code extends sf} = Wolf；`nt:210`）。
 *
 * <ul>
 *   <li>构造：尺寸 0.6 × 0.8（{@code EntityDireWolf:4}）；</li>
 *   <li>{@code az():7-12}：maxHealth 未驯服 16、attackDamage 5（+ {@code sf:43-49} speed 0.4、followRange 未驯服 16）；</li>
 *   <li>{@code l_():31-40}：野生、非驯服/非愤怒、非蓝月夜、{@code rand < 0.004F} → 锁定 4 格内最近玩家；</li>
 *   <li>{@code getExperienceValue():61-64} = 基类 ×2（5 → 10）；</li>
 *   <li>掉落承 {@code sf.dropFewItems:157} = 1 皮革。</li>
 * </ul>
 *
 * <p><b>未完成（登记）</b>：{@code getTamingOutcome:42-59}（自定义驯服概率：`roll<0.2→-1`、`<0.4→0`、`>0.95→1`，
 * 否则 `roll += rand * level * 0.02` 再分段）需接管现代 {@code Wolf} 的驯服判定；
 * 生成权重/群系已接（`MiteWorldGen.java:166` Taiga 5/1-3、`:190` Ice Plains 1/1-3，canonical `adj.java:7`/`adb.java:7`）。
 * （{@code r():14-19} 咆哮音条件 / {@code getSoundVolume ×1.5} / {@code getSoundPitch ×0.8} / 远距音 howl **均已落** ——
 * 见 {@link #getAmbientSound()} / {@link #getSoundVolume()} / {@link #getVoicePitch()} / {@link #mite$getLongDistanceSound()}。）
 */
public class MiteDireWolf extends Wolf implements MiteLongDistanceSound {
	public MiteDireWolf(EntityType<? extends Wolf> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196 getExperienceValue():5 × 2
	}

	@Override
	public EntityType<? extends Wolf> getType() {
		return MiteEntities.DIRE_WOLF;
	}

	/**
	 * AI-M11：canonical {@code sf.java:38} {@code this.c.a(4, new EntityAIGetOutOfWater(this, 1.0F))}（恐狼继承 sf 构造）。
	 * 若狼族 mixin（PASSIVE 组）已为 Wolf 补装同 goal，则不重复安装。
	 */
	@Override
	protected void registerGoals() {
		super.registerGoals();
		boolean present = this.goalSelector.getAvailableGoals().stream()
				.anyMatch(w -> w.getGoal() instanceof MiteGetOutOfWaterGoal);
		if (!present) {
			this.goalSelector.addGoal(4, new MiteGetOutOfWaterGoal(this));
		}
	}

	/**
	 * canonical {@code sf.b(nk):504-520}（经 {@code sf.a(nk):571-574} 由繁殖调用）：
	 * 幼体类型 = **父体运行期实际类**（{@code this.getClass().getConstructor(World).newInstance}）；
	 * 仅当父体有主人名时复制主人并置驯服；**不消费任何随机数**（R196 无变种/项圈/声音变种抽取）。
	 *
	 * <p>端口以 {@code getType().create(...)} 等价取得本类实体（{@code MiteEntities.DIRE_WOLF} 工厂 = {@code MiteDireWolf::new}）；
	 * 现代 {@code Wolf.getBreedOffspring:592-612} 会固定创建普通狼并额外调用 {@code nextBoolean} 与
	 * {@code WolfSoundVariants.pickRandomSoundVariant}（与本类不同 ⇒ 随机调用顺序偏移），故必须覆盖。
	 */
	@Override
	public Wolf getBreedOffspring(ServerLevel level, AgeableMob partner) {
		MiteDireWolf baby = MiteEntities.DIRE_WOLF.create(level, EntitySpawnReason.BREEDING);

		if (baby == null) {
			return null;
		}

		// canonical {sf:513-517} + {oq:78-84}：仅复制主人名并置驯服。R196 {@code var2.j(true)} 会**重跑 az()**
		// （{@code sf:336-347}）⇒ 恐狼幼体上限 24 且当前生命同增 8；该副作用由 {@code R196WolfTamedAttributeMixin}
		// 接管（现代 Wolf.applyTamingSideEffects 会错置 40 ⇒ 必须覆盖）。故此处传 {@code true} = canonical 语义。
		if (this.isTame() && this.getOwnerReference() != null) {
			baby.setOwnerReference(this.getOwnerReference());
			baby.setTame(true, true);
		}

		return baby;
	}

	/**
	 * canonical {@code sf.a(rp):530-542}：非自身、**同类**（{@code getClass() ==}）、对方**不在坐姿**，且双方均在求偶。
	 * R196 **不**要求已驯服（现代 {@code Wolf.canMate:620-631} 的两侧驯服门是多出条件）⇒ 不调用 super。
	 */
	@Override
	public boolean canMate(Animal partner) {
		return partner != null && partner != this && partner.getClass() == this.getClass()
				&& !((Wolf) partner).isInSittingPose() && this.isInLove() && partner.isInLove();
	}

	/**
	 * R196 {@code EntityDireWolf.r():14-19}：非幼年、非驯服、非愤怒、非蓝月夜，且
	 * （4 格内无可攻击玩家 **且** {@code rand >= 0.1F}）时用基类环境音；否则 {@code mob.wolf.growl}。
	 *
	 * <p>R196 该分支返回的正是**字面事件名** {@code "mob.wolf.growl"} ⇒ 端口固定事件
	 * {@code minecraft:entity.wolf.growl}（**忠实，非近似**）。
	 *
	 * <p><b>登记（未移植，非近似）</b>：R196 基类 {@code sf.r():118-129} 的分支
	 * （`looksAngry()⇒growl` / `fleeing⇒whine` / `血量<50%⇒whine 否则 panting` / 否则 `panting`）**未逐支移植**，
	 * 端口在非 growl 分支回退现代狼环境音（`WolfSoundVariant` 数据驱动）。落地点见
	 * {@code tasks/b-roll12-sound-batch-open.md}（狼族余项）。
	 */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		boolean growl = !this.isBaby() && !this.isTame() && !this.isInLove()
				&& !MiteMoon.isBlueMoon(this.level().getOverworldClockTime(), true)
				&& (this.mite$closestVulnerablePlayer(4.0) != null
						|| this.random.nextFloat() < 0.1F);
		return growl
				? net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
						net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "entity.wolf.growl"))
				: super.getAmbientSound();
	}

	/** R196 {@code EntityDireWolf.getSoundVolume:21-24} = 基类 ×1.5。 */
	@Override
	protected float getSoundVolume() {
		return super.getSoundVolume() * 1.5F;
	}

	/**
	 * canonical {@code sf:131-134}（`EntityWolf.getLongDistanceLivingSound()`）——R196 的**远距音**：
	 * <pre>
	 * return !this.q.v()(=非白昼) && !this.isAttacking() && !this.fleeing
	 *        && this.ab.nextFloat() < 0.04F && this.isOutdoors() ? "imported.mob.wolf.howl" : null;
	 * </pre>
	 * 音量/音高按 R196 的 per-sound 取值：{@code sf:146-149} `getSoundVolume` = 幼体 0.2F / 成年 0.4F；
	 * {@code of:1524-1526} `getSoundPitch` = {@code nextFloat() - nextFloat()*0.2F + (幼体?1.5F:1.0F)}。
	 * 条件求值顺序与 R196 一致（短路 ⇒ {@code nextFloat()} 只在前面条件全过时消费）。
	 *
	 * <p><b>登记</b>：R196 `sf.fleeing`（狼的逃跑状态）端口**未移植** ⇒ 该项条件缺失（本项如何取值的唯一偏差）。
	 */
	@Override
	public MiteLongDistanceSound.Sound mite$getLongDistanceSound() {
		if (MiteMoon.isDaytime(this.level()) || ((MiteWitchAlly) this).mite$isAttacking()
				|| ((MiteLivestock) this).mite$isFleeing()) {
			return null;
		}

		if (this.getRandom().nextFloat() >= 0.04F || !MiteOutdoors.isOutdoors(this.level(), this.blockPosition())) {
			return null;
		}

		float volume = this.isBaby() ? 0.2F : 0.4F;
		float pitch = (this.getRandom().nextFloat() - this.getRandom().nextFloat()) * 0.2F + (this.isBaby() ? 1.5F : 1.0F);
		return new MiteLongDistanceSound.Sound(MiteSounds.MOB_WOLF_HOWL, volume * 1.5F, pitch * 0.8F);
	}

	/** R196 {@code EntityDireWolf.getSoundPitch:26-29} = 基类 ×0.8。 */
	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * 0.8F;
	}

	/** R196 {@code EntityDireWolf.l_():31-40}。 */
	@Override
	public void aiStep() {
		super.aiStep();

		if (this.level().isClientSide() || this.isBaby() || this.isTame() || this.isInLove()
				|| MiteMoon.isBlueMoon(this.level().getOverworldClockTime(), true)) {
			return;
		}

		if (this.random.nextFloat() < 0.004F) {
			Player player = this.mite$closestVulnerablePlayer(4.0);

			if (player != null) {
				this.setTarget(player);
			}
		}
	}

	/** abw.getClosestVulnerablePlayer:4945-4981, with canonical midpoint and visibility scaling. */
	private Player mite$closestVulnerablePlayer(double range) {
		Player nearest = null;
		double best = -1.0;
		for (Player player : this.level().players()) {
			if (!player.isAlive() || player.isSpectator() || player.getAbilities().invulnerable) continue;
			double distance = player.distanceToSqr(this.getX(), this.getY() + this.getBbHeight() / 2.0F, this.getZ());
			double effective = player.isCrouching() ? range * 0.8F : range;
			if (player.isInvisible()) {
				int slots = 0;
				for (var slot : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.FEET,
						net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.CHEST,
						net.minecraft.world.entity.EquipmentSlot.HEAD}) {
					if (!player.getItemBySlot(slot).isEmpty()) slots++;
				}
				effective *= 0.7F * Math.max(0.1F, slots / 4.0F);
			}
			// AI-M12：abw.java:4974 末项 `!requires_line_of_sight || attacker.l().a(var13)`，og.java:1531-1537 默认 true。
			// （bG.a = capabilities.disableDamage，abw.java:4958，端口以 invulnerable 表达，与创造/无敌同义。）
			if ((range < 0.0 || distance < effective * effective) && (best == -1.0 || distance < best)
					&& this.hasLineOfSight(player)) {
				nearest = player;
				best = distance;
			}
		}
		return nearest;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityDireWolf.az():7-12（extends sf:43-49：speed 0.4、followRange 未驯服 16）
		// + 本类 maxHealth 16、attackDamage 5。
		return Wolf.createAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.FOLLOW_RANGE, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.4)
				.add(Attributes.ATTACK_DAMAGE, 5.0);
	}
}
