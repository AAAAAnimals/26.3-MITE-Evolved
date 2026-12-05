package com.mite.mixin;

import com.mite.content.MiteLivestock;
import com.mite.content.MiteNavigatorFlags;
import com.mite.content.MiteSeekFoodIfHungryGoal;
import com.mite.content.MiteSeekWaterIfThirstyGoal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code EntityLivestock} 构造注册的家畜 AI（{@code EntityLivestock.java:17-22}）：
 * <pre>
 *   this.c.a(2, new EntityAISeekFoodIfHungry(this, 1.0F, true));
 *   this.c.a(2, new EntityAISeekWaterIfThirsty(this, 1.0F, false));
 *   this.c.a(3, new EntityAISeekOpenSpaceIfCrowded(this, 1.0F));
 *   this.c.a(2, new EntityAIAvoidPotentialPredators(this, 1.0F, true));
 *   this.c.a(4, new EntityAISeekShelterFromRain(this, 1.0F, true));
 *   this.c.a(4, new EntityAIGetOutOfWater(this, 1.0F));
 * </pre>
 * 目标在 {@code Mob.<init>}（{@code registerGoals()} 之后）注入，与 {@code MobCactusPanicMixin}
 * 的 {@code MiteLivestockFleeGoal}（优先级 1）一致；仅服务端安装。
 */
@Mixin(Mob.class)
public abstract class MiteLivestockGoalsMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
	private void mite$registerLivestockGoals(CallbackInfo ci) {
		Mob mob = (Mob) (Object) this;
		if (!(mob.level() instanceof ServerLevel) || !(mob instanceof PathfinderMob pathfinder)) {
			return;
		}
		if (!MiteLivestock.isR196Livestock(mob)) {
			return;
		}

		// rq:13 / rr:8 / ry:8 / rz:31 construct pp; pp:7 enables in-liquid navigation.
		MiteNavigatorFlags.of(pathfinder).install().setCanEntitySwim(true);
		var selector = ((MobGoalSelectorAccessor) pathfinder).mite$goalSelector();
		selector.addGoal(2, new MiteSeekFoodIfHungryGoal(pathfinder));
		selector.addGoal(2, new MiteSeekWaterIfThirstyGoal(pathfinder));
		selector.addGoal(2, new com.mite.content.MiteAvoidPotentialPredatorsGoal(pathfinder));
		selector.addGoal(3, new com.mite.content.MiteSeekOpenSpaceIfCrowdedGoal(pathfinder));
		selector.addGoal(4, new com.mite.content.MiteSeekShelterFromRainGoal(pathfinder));
		selector.addGoal(4, new com.mite.content.MiteGetOutOfWaterGoal(pathfinder));
	}
}
