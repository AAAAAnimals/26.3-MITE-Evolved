package com.mite.mixin;

import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 关闭现代「恋爱/食物点」驱动的村民繁殖行为，改由 R196 的门驱动目标
 * {@link com.mite.content.MiteVillagerDoorBreedGoal} 承担（canonical {@code pz}）。
 *
 * <p>canonical {@code pz.java:14-40} 的 {@code shouldExecute} 里没有食物要求，只要求
 * 「成年 + 1/500 随机门 + 在村庄内 + 门数×0.35&gt;人口 + 8×3×8 内有成年村民」；
 * 现代 {@code VillagerMakeLove} 走 {@code Villager.canBreed()}
 * （26.3 {@code Villager.java:635-637}：{@code foodLevel + 食物点 >= 12}）与
 * {@code BREED_TARGET} 记忆，与 R196 语义完全不同。因此这里让该行为恒不启动。
 *
 * <p><b>登记</b>：{@code Villager.canBreed()} 本身未改写（本 mixin 后它不再被
 * {@code VillagerMakeLove} 消费）；{@code MEET} 活动的其它行为（社交/交易）不受影响。
 * <b>未游戏验证</b>。
 */
@Mixin(VillagerMakeLove.class)
public abstract class R196VillagerBreedSuppressionMixin {

	@Inject(method = "canStillUse", at = @At("HEAD"), cancellable = true)
	private void mite$disableModernBreeding(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
