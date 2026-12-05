package com.mite.mixin;

import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mite.content.MiteLivestock;

/** R196 rz.isFoodItem():263-266: only wheat. */
@Mixin(Sheep.class)
public class SheepFoodMixin {
	/** rz.n():216-222: eating grass restores wool, ages lambs, then adds food. */
	@Inject(method = "ate", at = @At("TAIL"))
	private void mite$grassFood(CallbackInfo ci) {
		Sheep sheep = (Sheep)(Object)this;
		if (!sheep.level().isClientSide()) ((MiteLivestock)sheep).mite$addFood(0.5F);
	}

	/**
	 * canonical {@code rz.java:216-223}：{@code if (g_()) a(60);} 而
	 * {@code nk.java:21-25} 的 {@code a(int)} = {@code age += par1 * 5} ⇒ 幼崽吃草只长
	 * **300 tick**。26.3 {@code Sheep.ate()} 叫 {@code ageUp(60)}，而
	 * {@code AgeableMob.ageUp(int):123-126} 是 {@code age += seconds * 20} ⇒ 1200 tick，
	 * 比 canonical 快 4 倍。这里把 60 秒改成 15 秒（15*20=300 tick），保持原版
	 * 的 {@code canAgeUp()} 门与夹取逻辑不动。
	 */
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "ate", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/sheep/Sheep;ageUp(I)V"))
	private int mite$r196LambGrowth(int seconds) {
		return 15;
	}

	@Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$exactSheepFood(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(stack.is(Items.WHEAT));
	}

	/** yx:45-68: all eight canonical shears, adult/unshorn gate, wool then cost50 then sound. */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$r196ShearsInteraction(net.minecraft.world.entity.player.Player player,
			net.minecraft.world.InteractionHand hand, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		Sheep self = (Sheep) (Object) this;
		ItemStack tool = player.getItemInHand(hand);
		if (!(tool.getItem() instanceof net.minecraft.world.item.ShearsItem)
				|| !(tool.is(Items.SHEARS) || com.mite.content.MiteTools.TOOLS.containsValue(tool.getItem()))) return;
		if (self.isBaby() || self.isSheared()) {
			cir.setReturnValue(net.minecraft.world.InteractionResult.PASS);
			return;
		}
		if (self.level() instanceof net.minecraft.server.level.ServerLevel server) {
			mite$dropWool(server, self);
			tool.hurtAndBreak(50, player, hand.asEquipmentSlot());
			self.playSound(net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, 1.0F, 1.0F);
		}
		cir.setReturnValue(net.minecraft.world.InteractionResult.SUCCESS);
	}

	/** yx:49-61: state first, entity RNG count, then y/x/z in exactly that order. */
	@Inject(method = "shear", at = @At("HEAD"), cancellable = true)
	private void mite$r196Shear(net.minecraft.server.level.ServerLevel level,
			net.minecraft.sounds.SoundSource source, ItemStack tool, CallbackInfo ci) {
		Sheep self = (Sheep) (Object) this;
		mite$dropWool(level, self);
		self.playSound(net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, 1.0F, 1.0F);
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.Unique
	private static void mite$dropWool(net.minecraft.server.level.ServerLevel level, Sheep self) {
		self.setSheared(true);
		int count = 1 + self.getRandom().nextInt(3);
		for (int i = 0; i < count; i++) {
			var item = self.spawnAtLocation(level, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
					net.minecraft.resources.Identifier.withDefaultNamespace(self.getColor().getName() + "_wool"))), 1.0F);
			float dy = self.getRandom().nextFloat() * 0.05F;
			float dx = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.1F;
			float dz = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.1F;
			if (item != null) item.setDeltaMovement(item.getDeltaMovement().add(dx, dy, dz));
		}
	}
}
