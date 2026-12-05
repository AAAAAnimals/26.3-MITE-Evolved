package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** sk.aB:426-464: at 155,160,...,200 drop100 before movement; at200 drop200 after it. */
@Mixin(EnderDragon.class)
public class W01DragonDeathXpMixin {
	@WrapOperation(method = "tickDeath", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object mite$xpHasNoMobDropsGate(GameRules rules, GameRule<?> rule, Operation<Object> original) {
		return rule == GameRules.MOB_DROPS ? Boolean.TRUE : original.call(rules, rule);
	}

	@Redirect(method = "tickDeath", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
	private void mite$r196HundredXp(ServerLevel level, Vec3 position, int modernAmount) {
		mite$dropXp(level, position, 100);
	}

	@Redirect(method = "tickDeath", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
	private void mite$r196FinalXp(ServerLevel level, Vec3 position, int modernAmount) {
		if (((EnderDragon) (Object) this).dragonDeathTime == 200) {
			mite$dropXp(level, position, 200);
		}
	}

	@Unique
	private static void mite$dropXp(ServerLevel level, Vec3 position, int remaining) {
		if (com.mite.content.MiteExperienceOrbDrops.awardLargeIfNeeded(level, position, Vec3.ZERO, remaining)) {
			return;
		}
		while (remaining > 0) {
			int value = ExperienceOrb.getExperienceValue(remaining); // oa.a:235-247, exact threshold table.
			remaining -= value;
			ExperienceOrb orb = new ExperienceOrb(EntityTypes.EXPERIENCE_ORB, level);
			orb.setPos(position);
			((W01ExperienceOrbValueAccess) orb).mite$setR196OrbValue(value);
			// oa:19-21: do not use the modern constructor's yaw and entity RNG draws.
			orb.setDeltaMovement((float) (Math.random() * 0.2F - 0.1F) * 2.0F,
					(float) (Math.random() * 0.2) * 2.0F,
					(float) (Math.random() * 0.2F - 0.1F) * 2.0F);
			level.addFreshEntity(orb);
		}
	}
}
