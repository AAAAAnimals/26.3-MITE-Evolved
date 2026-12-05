package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 are:34-46: center uses int+.5F; short fuse draw follows the constructor. */
@Mixin(TntBlock.class)
public abstract class R196TntBlockPrimingMixin {
	@Redirect(method = "wasExploded", at = @At(value = "NEW", target = "net/minecraft/world/entity/item/PrimedTnt"))
	private PrimedTnt mite$explodedCenter(Level level, double x, double y, double z, LivingEntity owner,
			ServerLevel host, BlockPos pos, Explosion explosion) {
		return new PrimedTnt(level, pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F, owner);
	}

	@Redirect(method = "prime(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
			at = @At(value = "NEW", target = "net/minecraft/world/entity/item/PrimedTnt"))
	private static PrimedTnt mite$ignitedCenter(Level level, double x, double y, double z, LivingEntity owner,
			Level host, BlockPos pos, LivingEntity source, ItemStack itemStack) {
		return new PrimedTnt(level, pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F, owner);
	}

	@Redirect(method = "wasExploded", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/PrimedTnt;getRandomShortFuse(ILnet/minecraft/util/RandomSource;)I"))
	private int mite$shortFuse(int fuse, RandomSource random) {
		return random.nextInt(fuse / 4) + fuse / 8;
	}

	/** xw:76-98: Flint reaches its item helper instead of the host TNT item handler. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mite$flintUsesItemPath(ItemStack stack, net.minecraft.world.level.block.state.BlockState state,
			Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
			net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		if (stack.is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) {
			cir.setReturnValue(net.minecraft.world.InteractionResult.PASS);
		}
	}
}
