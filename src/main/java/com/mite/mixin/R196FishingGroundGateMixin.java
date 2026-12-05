package com.mite.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A499: restore the ground prerequisite of R196 xv:28-31 / uf:2813-2822.
 *
 * <p>The gate precedes the host's sound RNG, hook construction and world insertion on both sides.
 * An existing hook bypasses this cast-only gate. The mapped sq/rs identities are oak boat and
 * horse/donkey/mule/zombie horse/skeleton horse (rs:125-137), not all modern base-class descendants.
 * No hand or secondary-use restriction is added. FAIL is non-success: the air-use consumer still
 * tries the next hand and still sends its normal use packet (Minecraft:1865-1873).
 *
 * <p>This hook closes only the ground prerequisite. It does not implement or certify uf:2821's
 * remaining liquid/head-material checks, nor replace the host's allowed cast/retrieve behavior.
 */
@Mixin(FishingRodItem.class)
public abstract class R196FishingGroundGateMixin {
	@Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196CastGroundGate(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		// xv:29 short-circuits the whole cast predicate when retrieving an existing hook.
		if (player.fishing != null) return;
		// uf:2816-2819; rs:125-137 splits into five modern horse identities.
		// Do not extend sq/rs exemptions to modern chest boats, rafts, camels or llamas.
		Entity vehicle = player.getVehicle();
		if (vehicle != null) {
			EntityType<?> type = vehicle.getType();
			if (type == EntityTypes.OAK_BOAT || type == EntityTypes.HORSE
					|| type == EntityTypes.DONKEY || type == EntityTypes.MULE
					|| type == EntityTypes.ZOMBIE_HORSE || type == EntityTypes.SKELETON_HORSE) return;
		}
		// uf:2821 asks akc.d() == is_liquid, not material solidity or collision.
		var head = level.getBlockState(net.minecraft.core.BlockPos.containing(player.getX(), player.getY() + 1.0E-4F + player.getBbHeight(), player.getZ()));
		boolean headLiquid = head.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock;
		if (!player.onGround() || com.mite.content.MiteWaterfall.isSuspendedInLiquid(player) || headLiquid) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
