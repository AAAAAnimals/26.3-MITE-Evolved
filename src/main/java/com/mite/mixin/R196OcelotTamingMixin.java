package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteFoods;
import com.mite.content.MiteNavigatorFlags;
import com.mite.content.MiteOcelotTemptGoal;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.CatVariant;
import net.minecraft.world.entity.animal.feline.CatVariants;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * rx:9-11/148-172/187-194: two real qu tasks, the SECOND task's running gate, both literal
 * raw fish items, a single taming draw and success-only cat-type draw. R196 changed rx in
 * place; the existing modern Ocelot-to-Cat allocation remains a documented PARTIAL adapter.
 */
@Mixin(Ocelot.class)
public abstract class R196OcelotTamingMixin extends Animal {
	protected R196OcelotTamingMixin(EntityType<? extends Animal> type, Level level) { super(type, level); }

	@Shadow private boolean isTrusting() { throw new AssertionError(); }
	@Shadow private void setTrusting(boolean trusting) { throw new AssertionError(); }

	@Unique private int mite$tamingCooldown;
	@Unique private int mite$lastCooldownTick;
	@Unique private MiteOcelotTemptGoal mite$codTempt;
	@Unique private MiteOcelotTemptGoal mite$largeFishTempt;

	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
	private void mite$r196CatXp(CallbackInfo ci) {
		((MobXpRewardAccessor) (Object) this).mite$setXpReward(5); // of:2521, retained.
		MiteNavigatorFlags.of((Ocelot) (Object) this).setAvoidsWater(true); // rx:7, before either tempt task starts.
	}

	/** Actual registerGoals offset46/ordinal1: keep task order cod first, large raw fish second. */
	@WrapOperation(method = "registerGoals", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V",
			ordinal = 1), require = 1)
	private void mite$r196TemptTasks(GoalSelector selector, int priority, Goal unusedNativeTempt,
			Operation<Void> original) {
		Ocelot self = (Ocelot) (Object) this;
		this.mite$codTempt = new MiteOcelotTemptGoal(self, Items.COD);
		original.call(selector, priority, this.mite$codTempt);
		this.mite$largeFishTempt = new MiteOcelotTemptGoal(self, MiteFoods.FISH_LARGE_RAW);
		original.call(selector, priority, this.mite$largeFishTempt);
	}

	@Inject(method = "isFood(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196Food(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(mite$isFood(stack)); // rx:187-194, also covers the virtual parent food check.
	}

	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196Taming(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		Ocelot self = (Ocelot) (Object) this;
		ItemStack stack = player.getItemInHand(hand);
		this.mite$decayCooldown(self);
		if (!this.isTrusting() && this.mite$largeFishTempt != null && this.mite$largeFishTempt.isRunning()
				&& mite$isFood(stack) && MiteOcelotTemptGoal.distanceSquared(self, player) < 9.0) {
			if (!self.level().isClientSide() && this.mite$tamingCooldown == 0) {
				if (self.getRandom().nextInt(3) == 0) {
					this.setTrusting(true); // rx:156 precedes the success-only flower/color draw.
					int catType = 1 + self.getRandom().nextInt(3);
					Cat cat = mite$prepareCat(self, player, catType);
					mite$tamingParticles(self, true); // oq:43-60: 21 Gaussian + 21 float, before sit/state.
					if (cat != null) {
						cat.setOrderedToSit(true);
						cat.setInSittingPose(true);
					}
					self.level().broadcastEntityEvent(self, (byte) 7);
					if (cat != null) {
						self.level().addFreshEntity(cat);
						self.discard();
					}
				} else {
					mite$tamingParticles(self, false);
					self.level().broadcastEntityEvent(self, (byte) 6);
					this.mite$tamingCooldown = 400; // rx:152-154: only an actual failed attempt writes this.
				}
				if (!player.getAbilities().instabuild) stack.shrink(1); // rx:164-166: inside server/cooldown-zero, last.
			}
			cir.setReturnValue(InteractionResult.SUCCESS);
			return;
		}
		// rx:170 -> rp:275-297. Prevent modern juvenile growth where canonical canEat rejects it.
		cir.setReturnValue(mite$isFood(stack) && !mite$canEat(self)
				? InteractionResult.PASS : super.mobInteract(player, hand));
	}

	@Unique
	private void mite$decayCooldown(Ocelot self) {
		int now = self.tickCount, elapsed = now - this.mite$lastCooldownTick;
		if (elapsed > 0) {
			this.mite$tamingCooldown = Math.max(0, this.mite$tamingCooldown - elapsed);
			this.mite$lastCooldownTick = now;
		}
	}

	@Unique
	private static boolean mite$isFood(ItemStack stack) {
		return stack.is(Items.COD) || stack.is(MiteFoods.FISH_LARGE_RAW);
	}

	@Unique
	private static boolean mite$canEat(Ocelot self) {
		boolean ageAllows = self.level().isClientSide() ? !self.isBaby() : self.getAge() == 0;
		return !self.isInLove() && ageAllows && !self.isBaby() && !self.isRemoved() && self.getHealth() > 0.0F;
	}

	@Unique
	private static void mite$tamingParticles(Ocelot self, boolean success) {
		RandomSource random = self.getRandom();
		float scale = self.isBaby() ? 0.5F : 1.0F;
		float width = 0.6F * scale, height = 0.8F * scale; // rx:6 + nk:97-112; host height is only 0.7F.
		for (int i = 0; i < 7; ++i) {
			double vx = random.nextGaussian() * 0.02;
			double vy = random.nextGaussian() * 0.02;
			double vz = random.nextGaussian() * 0.02;
			double x = self.getX() + random.nextFloat() * width * 2.0F - width;
			double y = self.getY() + 0.5 + random.nextFloat() * height;
			double z = self.getZ() + random.nextFloat() * width * 2.0F - width;
			self.level().addParticle(success ? ParticleTypes.HEART : ParticleTypes.SMOKE, x, y, z, vx, vy, vz);
		}
	}

	/** Existing cross-type adapter; allocation/UUID/bed/age/attributes/NBT parity is not an in-place rx port. */
	@Unique
	private static Cat mite$prepareCat(Ocelot ocelot, Player player, int catType) {
		ResourceKey<CatVariant> key = switch (catType) {
			case 1 -> CatVariants.BLACK;
			case 2 -> CatVariants.RED;
			default -> CatVariants.SIAMESE;
		};
		Cat cat = EntityTypes.CAT.create(ocelot.level(), EntitySpawnReason.MOB_SUMMONED);
		if (cat == null) return null;
		cat.snapTo(ocelot.getX(), ocelot.getY(), ocelot.getZ(), ocelot.getYRot(), ocelot.getXRot());
		cat.setDeltaMovement(ocelot.getDeltaMovement());
		cat.setYHeadRot(ocelot.getYHeadRot());
		cat.tame(player);
		cat.setPersistenceRequired();
		cat.setComponent(DataComponents.CAT_VARIANT, cat.level().registryAccess()
				.lookupOrThrow(Registries.CAT_VARIANT).getOrThrow(key));
		return cat;
	}
}
