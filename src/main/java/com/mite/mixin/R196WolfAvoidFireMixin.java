package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToFoodItemGoal;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.wolf.Wolf;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 第三步：R196 {@code sf}（狼）经 `oq → rp:8` 装配
 * {@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}。
 *
 * <p>**继承面已核**：R196 `EntityDireWolf extends sf`、`EntityHellhound extends sf` ⇒ 两者同样带该 goal；
 * 端口 `MiteDireWolf` / `MiteHellhound` 都 `extends Wolf` ⇒ 注入 `Wolf` 覆盖集合一致。
 * （恐狼**不是**另一个 canonical 类，它本身就是 `sf` 的子类；Hellhound 的 `isHarmedByFire=false`
 * 由 `canUse` 自身门挡掉，与 R196 同。）**未游戏验证**。
 */
@Mixin(Wolf.class)
public class R196WolfAvoidFireMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$avoidFire(CallbackInfo ci) {
		MiteMoveToFoodItemGoal.install((PathfinderMob) (Object) this, 1); // canonical rp:7
		MiteAvoidFireGoal.install((PathfinderMob) (Object) this);           // canonical rp:8
	}
}
