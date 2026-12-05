package com.mite.mixin;

import com.mite.content.MiteAttachments;
import com.mite.content.MiteBlazeAttackGoal;
import com.mite.content.MiteBlazeState;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * B 裁决：R196 **没有**自造 Blaze——堡垒刷怪笼写的是 {@code "Blaze"}（{@code ahb.java:62}），
 * 注册表也是原版 {@code td}→"Blaze"（{@code nt.java:187}）。因此 R196 {@code td} 行为改在
 * **原版 {@code Blaze}** 上实现（**不直接复用**现代 Blaze 的攻击机），端口自造的
 * {@code mite:mite_blaze} 已移除。
 *
 * <ul>
 *   <li>{@code td.az:11-15}：{@code tp.e}(attackDamage) = 6.0（{@code tp.java:9} 确认 {@code e} 为
 *       {@code generic.attackDamage}，**不是** maxHealth——端口旧实现误读为血量 6，已纠正；R196 血量承
 *       {@code tp.a} 默认 20）；</li>
 *   <li>{@code td.getExperienceValue:179-181} = {@code super × 4}，R196 基础 {@code of:2521} = 5 → 20；</li>
 *   <li>{@code td.af:142-145}：{@code isOnFire()} 返回蓄力态 {@code bT()}（复用现代 Blaze 的私有
 *       {@code isCharged}/{@code setCharged}，使原版渲染同步显示蓄力）；</li>
 *   <li>{@code td.a(nn,float):89-130}：近战 &lt;2 格；远程预判 {@code pow(distSq,0.42)*2.0}、
 *       连发（6 tick 间隔至 4 发）、高斯散布（{@link MiteBlazeAttackGoal} 替换现代 60/6/100 节拍）；</li>
 *   <li>{@code td.c:46-66}：每 100 tick 重掷 {@code bp = 0.5F + nextGaussian() * 3.0F}；目标高于
 *       {@code v + f() + bp} 时 {@code y += (0.3 - y) * 0.3}（上浮）；每 24 tick 火焰声；未落地且
 *       {@code y < 0} 时 {@code y *= 0.6}；水中每 tick 1.0 伤害（现代 {@code isSensitiveToWater} 等价）；</li>
 *   <li>{@code og:31,336-345,397-405,1499-1505}：{@code came_from_spawner}/{@code came_from_spawn_block}
 *       + 刷怪块坐标（经 {@link MiteAttachments#SPAWNER_ORIGIN} 持久化）。</li>
 * </ul>
 *
 * <p><b>登记（未完成）</b>：{@code td.c} 的 {@code largesmoke} 粒子（客户端视觉）未接；
 * 火免疫/岩浆舒适由现代 Blaze 自身提供（与 R196 一致）。
 */
@Mixin(Blaze.class)
public abstract class R196BlazeMixin implements MiteBlazeState {

	@Invoker("isCharged")
	protected abstract boolean mite$invokeIsCharged();

	@Invoker("setCharged")
	protected abstract void mite$invokeSetCharged(boolean charged);

	/** R196 {@code td.bp}（初始 0.5F）。 */
	@Unique private float mite$bobOffset = 0.5F;

	/** R196 {@code td.bq}（每 100 tick 重掷）。 */
	@Unique private int mite$bobTimer;

	/** R196 {@code td.getExperienceValue:179-181}：5 × 4 = 20。 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
	private void mite$r196BlazeXp(CallbackInfo ci) {
		((com.mite.mixin.MobXpRewardAccessor) (Object) this).mite$setXpReward(20);
	}

	@Override
	public void mite$markSpawnerSpawn(BlockPos pos) {
		((Blaze) (Object) this).setAttached(MiteAttachments.SPAWNER_ORIGIN, pos);
	}

	@Override
	public boolean mite$cameFromSpawner() {
		return ((Blaze) (Object) this).getAttached(MiteAttachments.SPAWNER_ORIGIN) != null;
	}

	@Override
	public boolean mite$cameFromSpawnBlock() {
		return this.mite$cameFromSpawner();
	}

	@Override
	public boolean mite$isCharged() {
		return this.mite$invokeIsCharged();
	}

	@Override
	public void mite$setCharged(boolean charged) {
		this.mite$invokeSetCharged(charged);
	}

	/** R196 {@code td.af:142-145}：{@code isOnFire()} 返回蓄力态。 */
	@ModifyReturnValue(method = "isOnFire", at = @At("RETURN"))
	private boolean mite$r196OnFire(boolean original) {
		return this.mite$invokeIsCharged();
	}

	/**
	 * R196 {@code td.java:11-15}：{@code tp.e}(attackDamage) = 6.0；{@code td} **不写** {@code tp.d}
	 * ⇒ 移速取 {@code of.java:98-105} 的 bf()==false 默认 **0.1**；followRange 取
	 * {@code tm.java:237-241} 重写的 **32**（不是 24）。
	 *
	 * <p><b>MOB-AUDIT 修复（2026-10-29，属性核定）</b>：旧代码写 {@code FOLLOW_RANGE 24} 且缺移速。
	 */
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196BlazeAttributes(AttributeSupplier.Builder original) {
		return original.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.MOVEMENT_SPEED, 0.1);
	}

	/** R196 {@code td.a(nn,float):89-130}：替换现代 {@code BlazeAttackGoal}。 */
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196BlazeGoals(CallbackInfo ci) {
		Blaze self = (Blaze) (Object) this;
		// AI-M14：R196 td 为旧式 AI（on.bl:28-254，无 tasks 表）⇒ 清掉宿主 MoveTowardsRestriction/WaterAvoidingRandomStroll/
		// LookAtPlayer/RandomLookAround/HurtByTarget(alertOthers)；漫游改由 on.java:143+256-299 的 bK 承接。
		((MobGoalSelectorAccessor) (Object) this).mite$goalSelector().removeAllGoals(goal -> true);
		((MobGoalSelectorAccessor) (Object) this).mite$goalSelector().addGoal(4, new MiteBlazeAttackGoal(self, this));
		((MobGoalSelectorAccessor) (Object) this).mite$goalSelector().addGoal(5, new com.mite.content.MiteR196LegacyStrollGoal(self));
		((MobGoalSelectorAccessor) (Object) this).mite$targetSelector().removeAllGoals(goal -> true);
		// AI-M14：tm.java:23-31 受负面伤害 → j = 责任实体（非骑乘关系、非自身），无距离门、无同伴广播。
		((MobGoalSelectorAccessor) (Object) this).mite$targetSelector().addGoal(1, new net.minecraft.world.entity.ai.goal.Goal() {
			private int stamp;
			{ this.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.TARGET)); }
			@Override public boolean canUse() {
				if (self.getLastHurtByMobTimestamp() == this.stamp) return false;
				this.stamp = self.getLastHurtByMobTimestamp();
				LivingEntity attacker = self.getLastHurtByMob();
				if (attacker == null || attacker == self || attacker == self.getVehicle() || self.hasPassenger(attacker)) return false;
				self.setTarget(attacker);
				return false;
			}
		});
		((MobGoalSelectorAccessor) (Object) this).mite$targetSelector().addGoal(2,
				new com.mite.content.MiteNearestAttackableTargetGoal<net.minecraft.world.entity.player.Player>(self,
						net.minecraft.world.entity.player.Player.class, 0, true, false, null) {
					@Override protected double getFollowDistance() { return 24.0; }
					@Override public boolean canUse() {
						if (self.getTarget() != null) return false;
						if ((self.tickCount + self.getId() * 47) % 10 == 0 && super.canUse()) return true;
						self.getRandom().nextFloat();
						return false;
					}
				});
	}

	/**
	 * R196 {@code td.c:48-86}（服务器侧部分：`bq/bp` 摆动、上浮门槛、{@code td:65-67} 音效）。
	 * <p><b>O-178 D7-2 处置</b>：① `td:69-71` 的 `if (!F && y < 0) y *= 0.6` **与** 现代 {@code Blaze.aiStep:86-88}
	 * 完全同条件 ⇒ 端口原先在此再乘一次（净 ×0.36）⇒ **已删除本处副本，只保留现代那一次**；
	 * ② `td:60-62` 的上浮门槛用 `target.v + target.f()`，而 `of:2301-2302 f() = P * 0.85F` ⇒ 已把 `getBbHeight()`
	 * 改为 `getBbHeight() * 0.85F`（现代自己另有一套门槛 `Blaze:127`，登记为残余差异）；
	 * ③ `td:65-67` 的 `nextInt(24)`+`"fire.fire"` 由本注入承担（canonical 两侧皆跑）；现代 `Blaze.aiStep:90-91`
	 * 在客户端**又**抽一次并播 {@code BLAZE_BURN} ⇒ 见 {@code mite$r196SuppressModernBurnSound}（短路为非 0、不消费）。
	 */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$r196BlazeTick(CallbackInfo ci) {
		Blaze self = (Blaze) (Object) this;

		if (!self.level().isClientSide()) {
			this.mite$bobTimer--;

			if (this.mite$bobTimer <= 0) {
				this.mite$bobTimer = 100;
				this.mite$bobOffset = 0.5F + (float) self.getRandom().nextGaussian() * 3.0F;
			}

			LivingEntity target = self.getTarget();

			if (target != null
					&& target.getY() + target.getBbHeight() * 0.85F
							> self.getY() + self.getBbHeight() * 0.85F + this.mite$bobOffset) {
				double motionY = self.getDeltaMovement().y;
				motionY += (0.3 - motionY) * 0.3;
				self.setDeltaMovement(self.getDeltaMovement().x, motionY, self.getDeltaMovement().z);
			}
		}

		if (self.getRandom().nextInt(24) == 0) {
			self.level().playSound(null, self.getX() + 0.5, self.getY() + 0.5, self.getZ() + 0.5,
					SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE,
					1.0F + self.getRandom().nextFloat(), self.getRandom().nextFloat() * 0.7F + 0.3F);
		}
	}

	/**
	 * O-178 D7-2③：现代 {@code Blaze.aiStep:90-91} 只在**客户端**抽 `nextInt(24)` 并播 {@code BLAZE_BURN}
	 * （与 canonical 的 `"fire.fire"` 不同音效）⇒ 客户端每 tick 消费两次并把 RNG 流错位。
	 * 本 redirect 使现代那次**返回非 0 且不消费**（`isSilent` 分支因此永不进入），canonical 的那一次由
	 * {@link #mite$r196BlazeTick} 承担（两侧都跑，与 `td.c` 一致）。
	 */
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
	private int mite$r196SuppressModernBurnSound(net.minecraft.util.RandomSource random, int bound) {
		return 1;
	}
}
