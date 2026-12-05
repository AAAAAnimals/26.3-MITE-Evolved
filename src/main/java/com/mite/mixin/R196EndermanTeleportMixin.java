package com.mite.mixin;

import com.mite.content.MiteAiWorld;
import com.mite.content.MiteBlockSolidity;
import com.mite.content.MiteInvisibleStalker;
import com.mite.content.W01EndermanAccess;
import com.mite.content.W01EndermanTrailPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ordinary tg:240-379. Host collision geometry and the absent decoy producer remain explicit residuals. */
@Mixin(Enderman.class)
public class R196EndermanTeleportMixin implements W01EndermanAccess {
	@Inject(method = "teleport()Z", at = @At("HEAD"), cancellable = true)
	private void mite$r196RandomTeleport(CallbackInfoReturnable<Boolean> cir) {
		Enderman self = (Enderman)(Object)this;
		if (self instanceof MiteInvisibleStalker || self.getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN) {
			cir.setReturnValue(mite$enderRandomTeleport()); return;
		}
		// Preserve the pre-existing random-teleport hook for nonordinary port subclasses.
		var valuable = MiteAiWorld.valuableTeleportTarget(self, R196EndermanTeleportMixin::mite$valuable);
		if (valuable != null && self.teleport(valuable.x, valuable.y, valuable.z)) { cir.setReturnValue(true); return; }
		double x = self.getX() + (self.getRandom().nextDouble() - 0.5) * 64.0;
		int dy = self.getRandom().nextInt(64) - 32;
		double z = self.getZ() + (self.getRandom().nextDouble() - 0.5) * 64.0;
		cir.setReturnValue(self.teleport(x, self.getY() + dy, z));
	}

	@Inject(method = "teleportTowards", at = @At("HEAD"), cancellable = true)
	private void mite$r196Towards(Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (((Enderman)(Object)this).getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN) cir.setReturnValue(mite$enderTeleportTowards(target));
	}

	@Inject(method = "teleport(DDD)Z", at = @At("HEAD"), cancellable = true)
	private void mite$r196Landing(double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (((Enderman)(Object)this).getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN) cir.setReturnValue(mite$enderTeleport(x, y, z));
	}

	@Override public boolean mite$enderRandomTeleport() {
		Enderman self = (Enderman)(Object)this;
		if (self instanceof MiteInvisibleStalker || !(self.level() instanceof ServerLevel)) return false;
		// tg:290 decoy requires the separate canonical decoy producer; ordinary entities have no guessed flag.
		if (mite$enderTeleportToValuable()) return true;
		double x = self.getX() + (self.getRandom().nextDouble() - 0.5) * 64.0;
		double y = self.getY() + (self.getRandom().nextInt(64) - 32);
		double z = self.getZ() + (self.getRandom().nextDouble() - 0.5) * 64.0;
		return mite$enderTeleport(x, y, z);
	}

	@Override public boolean mite$enderTeleportTowards(Entity target) {
		Enderman self = (Enderman)(Object)this;
		if (self instanceof MiteInvisibleStalker || !(self.level() instanceof ServerLevel level)) return false;
		int x = Mth.floor(target.getX()) + self.getRandom().nextInt(7) - 3;
		int y = Mth.floor(target.getY()) + 3;
		int z = Mth.floor(target.getZ()) + self.getRandom().nextInt(7) - 3;
		for (int dy = 0; dy >= -6 && MiteBlockSolidity.isAirOrPassableBlock(level, new BlockPos(x, y - 1, z), false); dy--) y--;
		return mite$enderTeleport(x + 0.5F, y + 0.1F, z + 0.5F);
	}

	@Override public boolean mite$enderTeleportToValuable() {
		Enderman self = (Enderman)(Object)this;
		if (self instanceof MiteInvisibleStalker || !(self.level() instanceof ServerLevel level)
				|| com.mite.content.MiteWetTicks.isWet(self) || self.isOnFire()) return false;
		ItemEntity nearest = null;
		double distance = 0.0;
		// Canonical query is unsorted; strict '<' retains the first equal-distance item.
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, self.getBoundingBox().inflate(16.0, 8.0, 16.0))) {
			if (item.isRemoved() || com.mite.content.MiteWetTicks.isWet(item) || item.isOnFire() && !self.fireImmune()) continue;
			if (!mite$valuable(item.getItem())) continue;
			BlockPos pos = item.blockPosition();
			if (!MiteBlockSolidity.isAirOrPassableBlock(level, pos.above(), false)
					|| !MiteBlockSolidity.isAirOrPassableBlock(level, pos.above(2), false)) continue;
			double candidateDistance = self.distanceToSqr(item);
			if (nearest == null || candidateDistance < distance) { nearest = item; distance = candidateDistance; }
		}
		if (nearest == null) return false;
		BlockPos pos = nearest.blockPosition();
		return mite$enderTeleport(pos.getX() + 0.5, MiteAiWorld.blockCollisionTopY(level, pos.getX(), pos.getY(), pos.getZ()), pos.getZ() + 0.5);
	}

	@Override public boolean mite$enderTeleport(double x, double y, double z) {
		Enderman self = (Enderman)(Object)this;
		if (self instanceof MiteInvisibleStalker || !(self.level() instanceof ServerLevel level)) return false;
		double oldX = self.getX(), oldY = self.getY(), oldZ = self.getZ();
		int blockX = Mth.floor(x), blockY = Mth.floor(y), blockZ = Mth.floor(z);
		boolean supported = false;
		// abw.f checks legacy 0..255 and an already-loaded chunk; this must not force a chunk load.
		if (blockY >= 0 && blockY < 256 && level.hasChunkAt(new BlockPos(blockX, blockY, blockZ))) {
			while (!supported && blockY > 0) {
				if (MiteBlockSolidity.isSolid(level.getBlockState(new BlockPos(blockX, blockY - 1, blockZ)))) supported = true;
				else { y--; blockY--; }
			}
		}
		if (!supported) return false;
		self.setPos(x, y, z);
		if (!level.noCollision(self, self.getBoundingBox()) || level.containsAnyLiquid(self.getBoundingBox())) {
			self.setPos(oldX, oldY, oldZ);
			return false;
		}
		int newX = Mth.floor(x), newY = Mth.floor(y), newZ = Mth.floor(z);
		double dx = x - oldX, dy = y - oldY, dz = z - oldZ;
		int count = (int)(8.0 * Math.sqrt(dx * dx + dy * dy + dz * dz));
		W01EndermanTrailPayload.send(level, newX, newY, newZ, count, Mth.floor(oldX), Mth.floor(oldY), Mth.floor(oldZ));
		W01EndermanTrailPayload.send(level, newX, newY + 1, newZ, count, Mth.floor(oldX), Mth.floor(oldY + 1.0), Mth.floor(oldZ));
		// tg:377 exactly one sound at the departed point, no host destination sound, game event or fall reset.
		level.playSound(null, oldX, oldY, oldZ, SoundEvents.ENDERMAN_TELEPORT, self.getSoundSource(), 1.0F, 1.0F);
		return true;
	}

	@Unique private static boolean mite$valuable(ItemStack stack) {
		return !stack.isDamaged() && (stack.is(Items.ENDER_PEARL) || stack.is(Items.ENDER_EYE));
	}
}
