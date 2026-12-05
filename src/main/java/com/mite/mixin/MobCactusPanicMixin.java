package com.mite.mixin;

import com.mite.content.MiteCactusPanicGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Install qm after virtual registerGoals has returned, including subclasses that do not call super. */
@Mixin(Mob.class)
public abstract class MobCactusPanicMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
	private void mite$registerCactusEscape(CallbackInfo ci) {
		Mob mob = (Mob)(Object)this;
		if (!(mob.level() instanceof ServerLevel) || !(mob instanceof PathfinderMob pathfinder)) return;
		int priority = mite$priority(mob);
		if (priority >= 0) {
			var selector = ((MobGoalSelectorAccessor) pathfinder).mite$goalSelector();
			// qm is added alongside qd/other movement goals in the R196 constructors;
			// GoalSelector priority arbitration preserves those existing goals.
			var key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
			double speed = switch (key.toString()) {
				case "mite:ghoul", "minecraft:ocelot", "minecraft:creeper" -> 0.8;
				case "minecraft:skeleton", "minecraft:wither_skeleton" -> 0.75;
				case "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse" -> 0.9;
				case "minecraft:iron_golem", "minecraft:villager" -> 0.6;
				default -> 1.0;
			};
			if (selector.getAvailableGoals().stream().noneMatch(w -> w.getGoal() instanceof MiteCactusPanicGoal))
				selector.addGoal(priority, new MiteCactusPanicGoal(pathfinder, speed));
			// R196 rr:15 / rq:20 / ry:26 / rz:41 / rs:52：this.c.a(1, new EntityAIFleeAttackerOrPanic(this, speed, chance, true))
			// 参数按物种落表（MiteLivestockFleeGoal.paramsFor）：鸡 1.3/0.75、牛 1.6/0.5、猪 1.4/0.5、羊 1.4/0.5。
			if (com.mite.content.MiteLivestock.isR196Livestock(mob)
					|| mob instanceof net.minecraft.world.entity.animal.equine.AbstractHorse
					|| mob instanceof net.minecraft.world.entity.animal.wolf.Wolf) {
				com.mite.content.MiteLivestockFleeGoal.install(pathfinder, 1);
			}
		}
	}

	/** og.l_:200 then of.l_:1903 AI, then og:208-210 decrement. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$decrementFireSpreadBoost(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (self.level().isClientSide()) return;
		com.mite.content.MiteFireSpreadingState state = (com.mite.content.MiteFireSpreadingState) self;
		int remaining = state.mite$increasedFireSpreadTicks();
		if (remaining > 0) state.mite$setIncreasedFireSpreadTicks(remaining - 1);
	}

	@Unique
	private static int mite$priority(Mob mob) {
		var key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
		if (key == null) return -1;
		// Explicit constructors only; a MITE namespace alone does not establish a qm caller.
		return switch (key.toString()) {
			case "minecraft:cow", "minecraft:mooshroom", "minecraft:chicken" -> 5; // rr:12, rq:17
			case "minecraft:pig", "minecraft:sheep" -> 6; // ry:23, rz:36
			case "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse" -> 6; // rs:45-55（马：脱水平台/仙人掌恐慌共用同一载体）
			case "mite:ghoul", "mite:hellhound", "mite:shadow", "mite:fire_elemental",
					"mite:earth_elemental", "mite:wight", "mite:invisible_stalker" -> 6;
			case "minecraft:ocelot" -> 10;
			case "minecraft:snow_golem", "minecraft:witch" -> 2;
			case "minecraft:iron_golem", "minecraft:zombie", "minecraft:zombified_piglin" -> 6;
			case "minecraft:wither", "minecraft:creeper", "minecraft:skeleton", "minecraft:wither_skeleton" -> 5;
			case "minecraft:wolf", "mite:dire_wolf" -> 7;
			case "minecraft:villager" -> 9;
			default -> -1;
		};
	}
}
