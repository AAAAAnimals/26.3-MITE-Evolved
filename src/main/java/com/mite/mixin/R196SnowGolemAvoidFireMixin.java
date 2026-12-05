package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToRepairItemGoal;

import net.minecraft.world.entity.animal.golem.SnowGolem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237：R196 雪傀儡自带的两条 goal（**canonical 顺序 = 先 {@code :13} 再 {@code :14}**）：
 * <pre>
 * sb:13  this.c.a(2, new EntityAIMoveToRepairItem(this, 1.0F, true));   // 修理物（雪球）
 * sb:14  this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));         // 躲火
 * </pre>
 *
 * <p><b>为什么两条放在同一个 mixin</b>：两者**同为 priority 2**，R196 里"先加的排在前面"决定同优先级内的
 * 评估顺序；若拆成两个 mixin 注入同一个 {@code registerGoals}，应用顺序取决于 mixin 装配次序而非 canonical。
 * 放在同一处按 canonical 顺序调用即可确定性复现。
 *
 * <p>本类原名只装 avoid-fire（O-237 步 3 已交付）；B 段把 {@code sb:13} 也收进来，文件名保留以避免
 * 包内类名漂移（守卫按文件名钉装配点）。**未游戏验证**。
 */
@Mixin(SnowGolem.class)
public class R196SnowGolemAvoidFireMixin {
	/** sb:89 random.bow; original client OGG copied unchanged into the approved private namespace. */
	@org.spongepowered.asm.mixin.Unique
	private static final net.minecraft.sounds.SoundEvent mite$r196BowSound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
			net.minecraft.resources.Identifier.fromNamespaceAndPath("mite_w06", "random.bow"));

	/**
	 * sb:6-15 的完整注册表（clear + rebuild，F-0824）。canonical 顺序与 tie-break 逐条：
	 * <pre>
	 * sb:6  c.a(0, pp)                        = FloatGoal
	 * sb:7  c.a(1, qn(this,1.25,20,10.0F))    = MiteR196RangedAttackGoal（间隔 20、射程 10 ⇒ j=400）
	 * sb:8  c.a(2, qm(this,1.0))              = MiteR196WanderGoal
	 * sb:9  c.a(3, px(this, uf.class, 6.0F))  = LookAtPlayerGoal(Player, 6.0F)（0.02 / 40+nextInt(40) / 10.0F 为现代默认）
	 * sb:10 c.a(4, ql(this))                  = RandomLookAroundGoal
	 * sb:11 d.a(1, qy(this, og.class, 0, true, false, th.a)) = NearestAttackableTargetGoal(Monster, 0, true, false, th 白名单)
	 * sb:12 c.a(4, EntityAISeekShelterFromRain)  sb:13 c.a(2, EntityAIMoveToRepairItem)
	 * sb:14 c.a(2, EntityAIAvoidFire)            sb:15 c.a(1, EntityAIGetOutOfWater)
	 * </pre>
	 * 注意 sb:10 与 sb:12 同为 priority 4、sb:8/13/14 同为 priority 2 ⇒ 同优先级内按插入序（tie-break），
	 * 现代 GoalSelector.addGoal 同为「每 priority 一个 List 追加」，语义一致。
	 * HEAD + cancel：现代 {@code SnowGolem.registerGoals} 的 RangedAttackGoal(1)/WaterAvoidingRandomStrollGoal(2)/
	 * LookAtPlayerGoal(3, 8.0F)/RandomLookAroundGoal(4) 与 NearestAttackableTargetGoal(Monster,10,true,false,null)
	 * 全部不注册（否则会与 canonical 表重复且参数不同）。
	 */
	@Inject(method = "registerGoals", at = @At("HEAD"), cancellable = true)
	private void mite$snowGolemGoals(CallbackInfo ci) {
		SnowGolem self = (SnowGolem) (Object) this;
		net.minecraft.world.entity.ai.goal.GoalSelector goals = ((MobGoalSelectorAccessor) self).mite$goalSelector();
		net.minecraft.world.entity.ai.goal.GoalSelector targets = ((MobGoalSelectorAccessor) self).mite$targetSelector();
		goals.getAvailableGoals().clear();
		targets.getAvailableGoals().clear();

		goals.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(self)); // sb:6
		goals.addGoal(1, new com.mite.content.MiteR196RangedAttackGoal<>(self, 1.25D, 20, 10.0F)); // sb:7
		goals.addGoal(2, new com.mite.content.MiteR196WanderGoal(self, 1.0D)); // sb:8
		goals.addGoal(3, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(self,
				net.minecraft.world.entity.player.Player.class, 6.0F)); // sb:9
		goals.addGoal(4, new net.minecraft.world.entity.ai.goal.RandomLookAroundGoal(self)); // sb:10
		targets.addGoal(1, new com.mite.content.MiteNearestAttackableTargetGoal<net.minecraft.world.entity.monster.Monster>(self,
				net.minecraft.world.entity.monster.Monster.class, 0, true, false,
				(target, level) -> com.mite.content.MiteR196ThTargets.isThTarget(target))); // sb:11
		goals.addGoal(4, new com.mite.content.MiteSeekShelterFromRainGoal(self)); // sb:12
		MiteMoveToRepairItemGoal.install(self, 2); // sb:13
		MiteAvoidFireGoal.install(self);           // sb:14
		goals.addGoal(1, new com.mite.content.MiteGetOutOfWaterGoal(self)); // sb:15

		ci.cancel(); // 不让宿主再追加现代 goal
	}

	/** sb:82-90: create/aim, one shooter pitch draw, then spawn. */
	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void mite$r196Snowball(net.minecraft.world.entity.LivingEntity target, float power, CallbackInfo ci) {
		SnowGolem self = (SnowGolem) (Object) this;
		if (self.level() instanceof net.minecraft.server.level.ServerLevel level) {
			// uq:29-61: avoid the modern owner constructor's approximate double-trig offset.
			float yaw = self.getYRot() / 180.0F * (float) Math.PI;
			var ball = new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level,
					self.getX() - com.mite.content.MiteR196Math.cos(yaw) * 0.16F,
					self.getY() + (double) (1.8F * 0.85F) - 0.1F, // sb:4 + of:2302; float eye height before widening
					self.getZ() - com.mite.content.MiteR196Math.sin(yaw) * 0.16F,
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL));
			ball.setOwner(self);
			// uq's owner constructor performs one throw before sb overwrites its motion/rotation.
			// Its three Gaussian calls still advance this same projectile RNG, including its cache.
			ball.getRandom().nextGaussian();
			ball.getRandom().nextGaussian();
			ball.getRandom().nextGaussian();
			double x = target.getX() - self.getX();
			double y = target.getY() + mite$r196EyeOffset(target) - 1.1F - ball.getY();
			double z = target.getZ() - self.getZ();
			float lift = (float) Math.sqrt(x * x + z * z) * 0.2F;
			mite$launchSnowball(ball, x, y + lift, z, 1.6F, 12.0F);
			self.playSound(mite$r196BowSound, 1.0F,
					1.0F / (self.getRandom().nextFloat() * 0.4F + 0.8F));
			level.addFreshEntity(ball);
		}
		ci.cancel();
	}

	/**
	 * canonical {@code of:2301-2303 f() = this.P * 0.85F}（P = 身高）及其两处覆写：
	 * <ul>
	 *   <li>{@code uf:1038-1040}（玩家）{@code f() = ah() ? -0.1185F : 0.12F}，{@code ah()=f(1)} 即潜行；</li>
	 *   <li>{@code sf:273-275}（史莱姆）{@code f() = this.P * 0.8F}。</li>
	 * </ul>
	 * 现代 {@code LivingEntity.getEyeHeight()} 是逐物种写死的常量（僵尸 1.74、骷髅 1.74 …），
	 * 与 R196 统一按身高换算的口径不同，故此处按 canonical 公式回算。
	 */
	@org.spongepowered.asm.mixin.Unique
	private static float mite$r196EyeOffset(net.minecraft.world.entity.LivingEntity target) {
		if (target instanceof net.minecraft.world.entity.player.Player player) {
			return player.isShiftKeyDown() ? -0.1185F : 0.12F;
		}
		if (target instanceof net.minecraft.world.entity.monster.cubemob.Slime) {
			return target.getBbHeight() * 0.8F;
		}
		return target.getBbHeight() * 0.85F;
	}
	/** uq:84-102; retain float square roots and promoted float 0.0075F exactly. */
	@org.spongepowered.asm.mixin.Unique
	private static void mite$launchSnowball(net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball ball,
			double x, double y, double z, float speed, float wander) {
		float length = (float) Math.sqrt(x * x + y * y + z * z);
		x /= length;
		y /= length;
		z /= length;
		x += ball.getRandom().nextGaussian() * 0.0075F * wander;
		y += ball.getRandom().nextGaussian() * 0.0075F * wander;
		z += ball.getRandom().nextGaussian() * 0.0075F * wander;
		x *= speed;
		y *= speed;
		z *= speed;
		ball.setDeltaMovement(x, y, z);
		float horizontal = (float) Math.sqrt(x * x + z * z);
		ball.setYRot((float) (Math.atan2(x, z) * 180.0 / Math.PI));
		ball.setXRot((float) (Math.atan2(y, horizontal) * 180.0 / Math.PI));
		ball.yRotO = ball.getYRot();
		ball.xRotO = ball.getXRot();
		ball.needsSync = true;
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "addAdditionalSaveData",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/ValueOutput;putBoolean(Ljava/lang/String;Z)V"))
	private void mite$noPumpkinSave(net.minecraft.world.level.storage.ValueOutput output, String key, boolean value,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (!key.equals("Pumpkin")) original.call(output, key, value);
	}

	@Inject(method = "setPumpkin", at = @At("HEAD"), cancellable = true)
	private void mite$noPumpkinState(boolean pumpkin, CallbackInfo ci) { ci.cancel(); }

	@Inject(method = "hasPumpkin", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalPumpkin(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	@Inject(method = "readyForShearing", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoShearing(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}

	@Inject(method = "shear", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoShearLoot(net.minecraft.server.level.ServerLevel level, net.minecraft.sounds.SoundSource source,
			net.minecraft.world.item.ItemStack tool, CallbackInfo ci) {
		ci.cancel();
	}
}