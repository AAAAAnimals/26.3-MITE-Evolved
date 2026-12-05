package com.mite.mixin;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodValues;
import com.mite.food.MiteIngestion;
import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 用 MITE 的进食/饮用门槛替换原版（{@code uf.java:1902-1914 canIngest}，入口 {@code uf.java:2481-2495 checkForIngestion}）。
 *
 * <p>顺序严格对齐原版：
 * <ol>
 *   <li>先限定**摄入动作**（EAT/DRINK，{@code uf.java:2487}），避免拦截其它可消耗物品；</li>
 *   <li>再判**共同门槛** {@code canEatAndDrink}（{@code uf.java:1903/1917} 首行，先于食物数值表）——
 *       药水/饮品不在 MITE 食物表，也必须受此门槛约束；</li>
 *   <li>最后才查 MITE 食物数值表并做饱食/营养判定。</li>
 * </ol>
 */
@Mixin(Consumable.class)
public class ConsumableMixin {
	/** Local prediction rejection does not stop the controller sending its use packet. */
	@Inject(method = "startConsuming", at = @At("HEAD"), cancellable = true)
	private void mite$serverIngestionWait(LivingEntity user, ItemStack stack,
			net.minecraft.world.InteractionHand hand,
			CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		Consumable self = (Consumable) (Object) this;
		if (user instanceof net.minecraft.server.level.ServerPlayer player
				&& (self.animation() == ItemUseAnimation.EAT || self.animation() == ItemUseAnimation.DRINK)
				&& self.canConsume(user, stack)
				&& !com.mite.food.MiteIngestionCooldown.enabled(player.getUUID(), System.currentTimeMillis())) {
			// uf:2491-2493 consumes the right-click during the wait; do not fall through to egg throwing.
			cir.setReturnValue(net.minecraft.world.InteractionResult.CONSUME);
		}
	}

	/** Start the server wait only after consumption actually succeeds, including instant consumables. */
	@Inject(method = "onConsume", at = @At("RETURN"))
	private void mite$ingestionCompleted(net.minecraft.world.level.Level level, LivingEntity user,
			ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
		Consumable self = (Consumable) (Object) this;
		if (user instanceof net.minecraft.server.level.ServerPlayer player
				&& (self.animation() == ItemUseAnimation.EAT || self.animation() == ItemUseAnimation.DRINK)) {
			com.mite.food.MiteIngestionCooldown.completed(player.getUUID(), System.currentTimeMillis());
		}
	}

	/** R196原食物副作用已由MiteFoodApplication执行，不能再叠加现代效果/随机抽取。 */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "onConsume", at = @At(value = "INVOKE",
			target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V", ordinal = 0))
	private void mite$foodEffects(java.util.List<?> effects, java.util.function.Consumer<Object> action,
			net.minecraft.world.level.Level level, LivingEntity user, ItemStack stack) {
		if (user instanceof Player && (stack.is(net.minecraft.world.item.Items.CHICKEN)
				|| stack.is(net.minecraft.world.item.Items.ROTTEN_FLESH)
				|| stack.is(net.minecraft.world.item.Items.POISONOUS_POTATO)
				|| stack.is(net.minecraft.world.item.Items.SPIDER_EYE)
				|| stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE)
				|| stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)
				|| stack.is(net.minecraft.world.item.Items.BROWN_MUSHROOM)
				|| stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)
				|| stack.is(net.minecraft.world.item.Items.MILK_BUCKET)
				|| BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("bowl_milk"))) return;
		for (Object effect : effects) action.accept(effect);
	}

	/** uf.c:496-515: exact ingestion animation draws, including the separate Math.random particle vertical draw. */
	@Inject(method = "emitParticlesAndSounds", at = @At("HEAD"), cancellable = true)
	private void mite$ingestionEffects(net.minecraft.util.RandomSource random, LivingEntity user, ItemStack stack,
			int count, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (!(user instanceof Player) || MiteFoodValues.get(BuiltInRegistries.ITEM.getKey(stack.getItem())) == null) return;
		Consumable self = (Consumable) (Object) this;
		if (self.animation() == ItemUseAnimation.DRINK) {
			user.playSound(net.minecraft.sounds.SoundEvents.GENERIC_DRINK.value(), 0.5F,
					user.level().getRandom().nextFloat() * 0.1F + 0.9F);
		} else if (self.animation() == ItemUseAnimation.EAT) {
			for (int i = 0; i < count; i++) {
				var velocity = new net.minecraft.world.phys.Vec3((random.nextFloat() - 0.5) * 0.1,
						Math.random() * 0.1 + 0.1, 0.0)
						.xRot(-user.getXRot() * (float) Math.PI / 180.0F)
						.yRot(-user.getYRot() * (float) Math.PI / 180.0F);
				var origin = new net.minecraft.world.phys.Vec3((random.nextFloat() - 0.5) * 0.3,
						-random.nextFloat() * 0.6 - 0.3, 0.6)
						.xRot(-user.getXRot() * (float) Math.PI / 180.0F)
						.yRot(-user.getYRot() * (float) Math.PI / 180.0F)
						.add(user.getX(), user.getEyeY(), user.getZ());
				user.level().addParticle(new net.minecraft.core.particles.ItemParticleOption(
						net.minecraft.core.particles.ParticleTypes.ITEM,
						net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(stack)),
						origin.x, origin.y, origin.z, velocity.x, velocity.y + 0.05, velocity.z);
			}
			user.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT.value(), 0.5F + 0.5F * random.nextInt(2),
					(random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
		} else return;
		ci.cancel();
	}

	@Inject(method = "canConsume", at = @At("HEAD"), cancellable = true)
	private void mite$canConsume(LivingEntity user, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (!(user instanceof Player player) || !(player instanceof MitePlayerData data)
				|| !(player.getFoodData() instanceof MiteFoodData foodData)) {
			return;
		}

		// 1) 仅限摄入动作（uf.java:2487 action.isIngestion() = EAT/DRINK）。
		Consumable self = (Consumable) (Object) this;
		ItemUseAnimation animation = self.animation();

		if (animation != ItemUseAnimation.EAT && animation != ItemUseAnimation.DRINK) {
			return;
		}

		// 2) 共同门槛先于食物表分支（uf.java:1903/1917 首行）：反胃/眼浸水时，任何摄入（含药水）都拒绝。
		if (!MiteIngestion.canEatAndDrink(player)) {
			cir.setReturnValue(false);
			return;
		}

		Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		MiteFoodValues.Value value = MiteFoodValues.get(itemId);

		if (value == null) {
			return; // 非 MITE 食物：共同门槛已过，其余交给原版
		}

		// 3) MITE 食物数值判定：alwaysEdible 优先（uf:1907-1908），其后营养不良/饱食营养上限。
		cir.setReturnValue(MiteIngestion.canIngestValue(player, data, foodData.mite$stats(), value));
	}
}
