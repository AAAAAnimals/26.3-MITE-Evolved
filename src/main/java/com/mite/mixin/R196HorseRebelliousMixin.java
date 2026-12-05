package com.mite.mixin;

import com.mite.content.MiteHorseRebellion;
import com.mite.content.MiteLivestock;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code rs}（EntityHorse）的「拒食 / 拒骑」计数器。
 *
 * <p>canonical 事实：
 * <ul>
 *   <li>{@code rs.java:35-38} 两个 int 字段 {@code rebellious_for_eating_counter} /
 *       {@code rebellious_for_riding_counter}，各配一个 data object id 做客户端同步。</li>
 *   <li>{@code rs.java:60-69} {@code super.a()} 之后用 {@code getNextAvailableId()} 注册两个
 *       <b>Byte</b> 数据项，默认 {@code (byte)0}。</li>
 *   <li>{@code rs.java:89-117} getter/setter：{@code this.q.I ? this.ah.a(id) != 0 : counter > 0}
 *       ——客户端读同步字节、服务端读 int；setter 先记 was、赋新值、再记 is，<b>仅当布尔翻转</b>才
 *       {@code this.ah.b(id, (byte)(is ? -1 : 0))}。</li>
 *   <li>{@code rs.java:745-748}（喂食分支）未驯服且处于拒食期 ⇒ {@code cD()} 并 {@code return true}，
 *       该物品既不被接受也不被消耗（消耗只在 {@code rs.java:789-795} 的 accepted 分支）。</li>
 *   <li>{@code rs.java:768-770} 服务端、未驯服、本次接受了食物、且（本次未治疗或已满血）
 *       ⇒ 拒食计数置 <b>4000</b>。</li>
 *   <li>{@code rs.java:798-806} 未成年或有骑手 ⇒ 父类；拒骑期 ⇒ {@code cD()} 并 {@code return true}；
 *       否则正常上马。</li>
 *   <li>{@code rs.java:858-866} 每 tick 服务端把两个计数各递减 1（&gt;0 时，<b>走 setter</b>）。</li>
 *   <li>{@code rs.java:1229-1231} 从 NBT 读回两个计数（<b>走 setter</b>，因此同时刷新同步字节）；
 *       写侧在 {@code rs.java:1144/1189}。</li>
 *   <li>{@code rs.java:188-194} {@code i(boolean)}（setTamed）：置驯服位后，<b>服务端</b>把两个计数清零。</li>
 *   <li>{@code rs.java:538-543} 拒食音按变体：0 普通马 {@code mob.horse.angry}、
 *       1/2 驴/骡 {@code mob.horse.donkey.angry}、3/4 僵尸/骷髅马为 null（不发声）。</li>
 *   <li>{@code rs.java:1036-1044} {@code cD()} 本体：{@code ay <= 0 && !has_decided_to_flee} 门
 *       （{@code ay} = {@code of:20} 的 hurtTime，见 {@code of:370} 的 {@code "HurtTime"}）⇒
 *       {@code cO()}（服务端 {@code bF = 1}、{@code p(true)} = 清 eating 位 + 置 64「张口」位，
 *       {@code rs.java:904-907} 在 20 tick 后清位）+ {@code cp()} 播音。</li>
 * </ul>
 *
 * <p>端口改动：现代 {@code AbstractHorse} 只有 0..max 的 {@code temper}，没有拒食/拒骑期，
 * 因此未驯服马可被连续喂食刷 temper。本 mixin 补齐计数、衰减、喂食/上马门、NBT、被驯服清零，
 * 并按 canonical 注册两个同步字节，使客户端也能走同一条拒食/拒骑判定（F-0540/F-0463）。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseRebelliousMixin implements com.mite.content.R196HorseRidingRebellion {

	/** {@code rs.java:67} 拒食同步字节（canonical 用 {@code new Byte((byte)0)}，翻转时写 -1/0）。 */
	@Unique
	private static final EntityDataAccessor<Byte> MITE$DATA_REBELLIOUS_FOR_EATING =
			SynchedEntityData.defineId(AbstractHorse.class, EntityDataSerializers.BYTE);

	/** {@code rs.java:68} 拒骑同步字节。 */
	@Unique
	private static final EntityDataAccessor<Byte> MITE$DATA_REBELLIOUS_FOR_RIDING =
			SynchedEntityData.defineId(AbstractHorse.class, EntityDataSerializers.BYTE);

	/** 现代宿主 {@code AbstractHorse:103} 的「张口」标志位（canonical {@code rs:1023} 的 64 位）。 */
	@Unique private static final int MITE$FLAG_OPEN_MOUTH = 64;

	@Unique
	private int mite$rebelliousEating;

	@Unique
	private int mite$rebelliousRiding;

	/** {@code rs:1027-1034} 的 {@code bF}：张口动画剩余 tick（服务端）。 */
	@Unique
	private int mite$rebelliousMouthTicks;

	@Shadow
	protected abstract void setFlag(int flag, boolean value);

	@Shadow
	public abstract void setEating(boolean flag);

	/** rs.o(boolean):989-1017: every hay-eating entry shares these safety gates. */
	@Inject(method = "setEating", at = @At("HEAD"), cancellable = true)
	private void mite$hayEatingSafety(boolean flag, CallbackInfo ci) {
		if (!flag) return;
		AbstractHorse self = (AbstractHorse)(Object)this;
		if (self.hurtTime > 0 || self instanceof com.mite.content.MiteLivestock stock && stock.mite$hasDecidedToFlee()) { ci.cancel(); return; }
		var box = self.getBoundingBox().inflate(16.0, 2.0, 16.0);
		if (!self.isBaby() && !self.isTamed() && self.getTemper() <= 0
				&& !self.level().getEntitiesOfClass(Player.class, box).isEmpty()) { ci.cancel(); return; }
		if (self.getGoalSelector().getAvailableGoals().stream().anyMatch(w -> w.isRunning()
				&& (w.getGoal() instanceof com.mite.content.MiteAvoidPotentialPredatorsGoal
				|| w.getGoal() instanceof com.mite.content.MiteLivestockFleeGoal))
				|| !com.mite.content.MitePredation.getPredatorsWithin(self, box).isEmpty()) ci.cancel();
	}

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineRebelliousData(SynchedEntityData.Builder builder, CallbackInfo ci) {
		// rs:60-69：两个数据项默认 (byte)0。
		builder.define(MITE$DATA_REBELLIOUS_FOR_EATING, (byte) 0);
		builder.define(MITE$DATA_REBELLIOUS_FOR_RIDING, (byte) 0);
	}

	/** {@code rs:89-91}：客户端读同步字节，服务端读字段。 */
	@Unique
	private boolean mite$isRebelliousForEating() {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (self.level().isClientSide()) {
			return self.getEntityData().get(MITE$DATA_REBELLIOUS_FOR_EATING) != 0;
		}
		return this.mite$rebelliousEating > 0;
	}

	/** {@code rs:104-106}。 */
	@Unique
	private boolean mite$isRebelliousForRiding() {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (self.level().isClientSide()) {
			return self.getEntityData().get(MITE$DATA_REBELLIOUS_FOR_RIDING) != 0;
		}
		return this.mite$rebelliousRiding > 0;
	}

	/** {@code rs:93-102}：仅在布尔翻转时写同步字节。 */
	@Unique
	private boolean mite$setRebelliousForEatingCounter(int value) {
		boolean was = this.mite$isRebelliousForEating();
		this.mite$rebelliousEating = value;
		boolean is = this.mite$isRebelliousForEating();
		if (is != was) {
			((AbstractHorse) (Object) this).getEntityData()
					.set(MITE$DATA_REBELLIOUS_FOR_EATING, (byte) (is ? -1 : 0));
		}
		return is;
	}

	/** {@code rs:108-117}。 */
	@Unique
	private boolean mite$setRebelliousForRidingCounter(int value) {
		boolean was = this.mite$isRebelliousForRiding();
		this.mite$rebelliousRiding = value;
		boolean is = this.mite$isRebelliousForRiding();
		if (is != was) {
			((AbstractHorse) (Object) this).getEntityData()
					.set(MITE$DATA_REBELLIOUS_FOR_RIDING, (byte) (is ? -1 : 0));
		}
		return is;
	}

	@Override
	public void mite$setRebelliousForRiding(int value) {
		this.mite$setRebelliousForRidingCounter(value);
	}

	/** {@code rs:858-866}：服务端每 tick 走 setter 递减两个计数；顺带处理 {@code bF} 的 20 tick 张口。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$tickRebelliousCounters(CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		if (this.mite$rebelliousEating > 0) {
			this.mite$setRebelliousForEatingCounter(this.mite$rebelliousEating - 1);
		}
		if (this.mite$rebelliousRiding > 0) {
			this.mite$setRebelliousForRidingCounter(this.mite$rebelliousRiding - 1);
		}
		// rs:904-907：bF > 0 时每 tick ++，超过 20 清张口位（p(false)）。
		if (this.mite$rebelliousMouthTicks > 0 && ++this.mite$rebelliousMouthTicks > 20) {
			this.mite$rebelliousMouthTicks = 0;
			this.setFlag(MITE$FLAG_OPEN_MOUTH, false);
		}
	}

	/**
	 * {@code rs:1036-1044} {@code cD()}：hurtTime/flee 门 ⇒ {@code cO()} +
	 * {@code cp()} 播音。端口把两处调用（拒食 {@code rs:746}、拒骑 {@code rs:801}）都收敛到这里。
	 */
	@Unique
	private void mite$playRebellion(AbstractHorse self) {
		// of:20/370 + rs:1447-1455：受击闪红或已决定逃跑时不发声、不张口。
		if (self.hurtTime > 0) {
			return;
		}
		if (self instanceof MiteLivestock livestock && livestock.mite$hasDecidedToFlee()) {
			return;
		}
		if (!self.level().isClientSide()) {
			// cO(): bF = 1; p(true) → o(false)（清 eating 位）+ b(64, true)（张口位）。
			this.mite$rebelliousMouthTicks = 1;
			this.setEating(false);
			this.setFlag(MITE$FLAG_OPEN_MOUTH, true);
		}
		// cp() + makeSound()：变体映射见 MiteHorseRebellion（僵尸/骷髅马不发声）。
		MiteHorseRebellion.playRebellionSound(self);
	}

	@Inject(method = "setTamed", at = @At("TAIL"))
	private void mite$clearRebellionWhenTamed(boolean tamed, CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		// rs:188-194：置驯服位后，服务端把两个计数器清零。
		if (tamed && !self.level().isClientSide()) {
			this.mite$setRebelliousForEatingCounter(0);
			this.mite$setRebelliousForRidingCounter(0);
		}
	}

	@Unique private boolean mite$foodHealed;
	@Unique private boolean mite$foodRefused;

	@Inject(method = "handleEating", at = @At("HEAD"))
	private void mite$resetFoodResult(Player player, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		this.mite$foodHealed = false;
		this.mite$foodRefused = false;
	}

	/**
	 * {@code rs:741-748}：治疗分支（{@code !(健康 < 上限 && healing > 0)}）之后才是 {@code else if}
	 * 拒食；canonical 不看客户端/服务端，客户端也读同一份同步布尔并同样「不接受、不消耗」。
	 */
	@Inject(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;getHealth()F", ordinal = 0), cancellable = true)
	private void mite$refuseAfterHealingDecision(Player player, ItemStack stack, CallbackInfoReturnable<Boolean> cir,
			@com.llamalad7.mixinextras.sugar.Local float heal) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (!self.isTamed() && this.mite$isRebelliousForEating()
				&& !(self.getHealth() < self.getMaxHealth() && this.mite$r196BreadHeal(heal, player, stack) > 0.0F)) {
			this.mite$foodRefused = true;
			this.mite$playRebellion(self);
			cir.setReturnValue(false); // fedFood 的 consume 只在 ateFood 分支，故拒绝时该物品不被消耗。
		}
	}

	/**
	 * A-362：R196 {@code rs.java:704-739} 食物表＝小麦/糖/面包/干草块/苹果/金胡萝卜/金苹果（含附魔，同一 yc.av）；
	 * 无普通胡萝卜、无红蘑菇。替代现代 HORSE_FOOD 标签。
	 */
	@Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$r196HorseFood(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(stack.is(net.minecraft.world.item.Items.WHEAT) || stack.is(net.minecraft.world.item.Items.SUGAR)
				|| stack.is(net.minecraft.world.item.Items.BREAD) || stack.is(net.minecraft.world.item.Items.HAY_BLOCK)
				|| stack.is(net.minecraft.world.item.Items.APPLE) || stack.is(net.minecraft.world.item.Items.GOLDEN_CARROT)
				|| stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE)
				|| stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE));
	}

	/** A-362：面包 healing=7/growth=180/temper=3（rs.java:712-715）；普通胡萝卜/红蘑菇无分支。 */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;getHealth()F", ordinal = 0), ordinal = 0)
	private float mite$r196BreadHeal(float heal, Player player, ItemStack stack) {
		if (stack.is(net.minecraft.world.item.Items.BREAD)) return 7.0F;
		if (stack.is(net.minecraft.world.item.Items.CARROT) || stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)) return 0.0F;
		return heal;
	}

	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;getHealth()F", ordinal = 0), ordinal = 0)
	private int mite$r196BreadGrowth(int ageUp, Player player, ItemStack stack) {
		if (stack.is(net.minecraft.world.item.Items.BREAD)) return 180;
		if (stack.is(net.minecraft.world.item.Items.CARROT) || stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)) return 0;
		return ageUp;
	}

	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;getHealth()F", ordinal = 0), ordinal = 1)
	private int mite$r196BreadTemper(int temper, Player player, ItemStack stack) {
		if (stack.is(net.minecraft.world.item.Items.BREAD)) return 3;
		if (stack.is(net.minecraft.world.item.Items.CARROT) || stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)) return 0;
		return temper;
	}

	/**
	 * A-361：R196 {@code nk.a(growth)} 把年龄加 {@code growth*5}，不是现代 {@code seconds*20}。
	 * 糖 growth=30 → 150 tick，不是 600。
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;ageUp(I)V"))
	private void mite$r196GrowthTicks(AbstractHorse horse, int seconds,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		int ticks = seconds * 5;
		int age = horse.getAge();
		horse.setAge(age + ticks >= 0 ? 0 : age + ticks);
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;heal(F)V"))
	private void mite$recordFoodHealing(AbstractHorse horse, float amount,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		original.call(horse, amount);
		this.mite$foodHealed = true;
	}

	/** {@code rs:745-748} 返回 true（交互已处理）⇒ 现代侧统一成 SUCCESS_SERVER，且两侧一致。 */
	@Inject(method = "fedFood", at = @At("RETURN"), cancellable = true)
	private void mite$refusalConsumesInteractionOnly(Player player, ItemStack stack,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (this.mite$foodRefused) cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}

	/**
	 * {@code rs.java:768-770}：本次接受了食物、未驯服、且（本次未治疗或已满血）⇒ 拒食 4000。
	 * 端口 {@code handleEating} 返回 true 即「接受了物品」，满血判定用现代 getHealth/getMaxHealth。
	 */
	@Inject(method = "handleEating", at = @At("RETURN"))
	private void mite$beginEatingRebellion(Player player, ItemStack stack,
			CallbackInfoReturnable<Boolean> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		if (!Boolean.TRUE.equals(cir.getReturnValue()) || self.level().isClientSide()) {
			return;
		}
		if (!this.mite$foodRefused && !self.isTamed()
				&& (!this.mite$foodHealed || self.getHealth() >= self.getMaxHealth())) {
			this.mite$setRebelliousForEatingCounter(4000);
		}
	}

	/** {@code rs.java:798-806}：成年且无骑手时，拒骑期不上马（客户端同样由同步字节判定）。 */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$refuseRidingWhileRebellious(Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		// A-364：rs.java:798-800 拒骑门不要求已驯服
		if (self.isVehicle() || self.isBaby()) {
			return;
		}
		if (this.mite$isRebelliousForRiding()) {
			this.mite$playRebellion(self);
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}

	@Redirect(method = "handleEating", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;setInLove(Lnet/minecraft/world/entity/player/Player;)V"),
			require = 2, expect = 2, allow = 2)
	private void mite$r196LoveRequiresFullHealth(AbstractHorse horse, Player player) {
		if (horse.getHealth() >= horse.getMaxHealth()) horse.setInLove(player);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveRebellious(ValueOutput output, CallbackInfo ci) {
		output.putInt("rebellious_for_eating_counter", this.mite$rebelliousEating);
		output.putInt("rebellious_for_riding_counter", this.mite$rebelliousRiding);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadRebellious(ValueInput input, CallbackInfo ci) {
		// rs:1229-1231：读回时走 setter，同步字节随之刷新。
		this.mite$setRebelliousForEatingCounter(input.getIntOr("rebellious_for_eating_counter", 0));
		this.mite$setRebelliousForRidingCounter(input.getIntOr("rebellious_for_riding_counter", 0));
	}
}
