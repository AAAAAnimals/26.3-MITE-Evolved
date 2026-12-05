package com.mite.mixin;

import com.mite.content.MiteEndChunkGenerator;
import com.mite.content.MiteEndEntryState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 ael.h:70-73 -> hn.a:421-456 -> acj.placeInPortal:24-44. */
@Mixin(EndPortalBlock.class)
public abstract class MiteEndPortalMixin {
	/** aqw.a:29-32 -> jv.b:980-984: every End exit uses the credits/respawn path. */
	@Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
	private void mite$exitThroughRespawn(BlockState state, Level level, BlockPos pos, Entity entity,
			InsideBlockEffectApplier effects, boolean precise, CallbackInfo ci) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (level.dimension().equals(Level.END)) {
			if (!(serverLevel.getChunkSource().getGenerator() instanceof MiteEndChunkGenerator)
					|| !(entity instanceof ServerPlayer player)) return;
			// aqw checks both riding links, without the modern seenCredits shortcut.
			if (player.isPassenger() || player.isVehicle()) return;
			player.showEndCredits();
			ci.cancel();
			return;
		}
		// A-288 (aqw.a:29-32): the callback fires on the collision itself for every entity
		// (`nn`), not only for ServerPlayer; with both riding links empty the entity is moved
		// to the End immediately. Modern EndPortalBlock#entityInside routes everything through
		// setAsInsidePortal, and Entity#canUsePortal rejects projectiles, so a thrown gel ball
		// hitting the portal directly had no R196 path at all. Players keep the modern portal
		// processor so the saved-position/credits behaviour stays in one place.
		if (entity instanceof ServerPlayer || entity.isPassenger() || entity.isVehicle()) return;
		TeleportTransition nonPlayerTransition = mite$r196EndTransition(serverLevel, entity);
		if (nonPlayerTransition == null) return;
		entity.teleport(nonPlayerTransition);
		ci.cancel();
	}

	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void mite$enterEnd(ServerLevel currentLevel, Entity entity, BlockPos entry,
			CallbackInfoReturnable<TeleportTransition> cir) {
		// R196 players exit through aqw -> jv.b -> ka.a -> hn.a(player,0,true),
		// which DOES consult the saved bed (hn:288,320-324). Do not replace
		// that with a forced world-spawn transition. Modern return remains an
		// adaptation pending exact bed/fallback/credits parity, not proven equal.
		if (currentLevel.dimension().equals(Level.END)) return;
		TeleportTransition transition = mite$r196EndTransition(currentLevel, entity);
		if (transition != null) cir.setReturnValue(transition);
	}

	/** aqw.a:29-32 -> acj.placeInPortal:24-44 (ael.h:70-73 supplies (100,50,0)). */
	@Unique
	private static TeleportTransition mite$r196EndTransition(ServerLevel currentLevel, Entity entity) {
		ServerLevel destination = currentLevel.getServer().getLevel(Level.END);
		if (destination == null || !(destination.getChunkSource().getGenerator() instanceof MiteEndChunkGenerator)) return null;
		// jv.b:995-997 sets the provider flag before player transfer. Non-player
		// entities do not enter jv.b, and a dragon need not be loaded yet.
		if (entity instanceof ServerPlayer && destination.players().isEmpty()) {
			((MiteEndEntryState) destination).mite$requestDragonHeal();
		}
		// ael.h supplies (100,50,0); acj floors Y then subtracts one.
		// Preserve the original write order and abw.c's flags=3, including air writes.
		for (int across = -2; across <= 2; across++) {
			for (int along = -2; along <= 2; along++) {
				for (int dy = -1; dy < 3; dy++) {
					destination.setBlock(new BlockPos(100 + along, 49 + dy, -across),
							(dy < 0 ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState(), 3);
				}
			}
		}
		// No relative flags: acj clears all velocity and pitch; hn sets yaw=90.
		return new TeleportTransition(destination, new Vec3(100.0, 49.0, 0.0),
				Vec3.ZERO, 90.0F, 0.0F, TeleportTransition.DO_NOTHING);
	}
}
