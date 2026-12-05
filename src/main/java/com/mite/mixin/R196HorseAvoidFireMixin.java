package com.mite.mixin;

import com.mite.content.MiteAvoidFireGoal;
import com.mite.content.MiteMoveToFoodItemGoal;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-237 第三步：R196 {@code rs`（马）直接 `extends rp` ⇒ `rp:8` 装配
 * {@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}。
 *
 * <p><b>为什么注入 `AbstractHorse` 并加类型门</b>：`Horse` 自身不声明 `registerGoals()`（在
 * `AbstractHorse` 上），Mixin 不能注入继承方法。但 `AbstractHorse` 还有 Donkey / Mule / Llama 等子类，
 * 而 **R196 只有 `rs` 一个马类** ⇒ 用 `getType() == EntityType.HORSE` 把作用面**收回到具体生物**，
 * 不按 `AbstractHorse` 基类泛接。**未游戏验证**。
 */
@Mixin(AbstractHorse.class)
public class R196HorseAvoidFireMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$avoidFire(CallbackInfo ci) {
		AbstractHorse self = (AbstractHorse) (Object) this;

		// R196 无驴/骡/羊驼的马科分支 ⇒ 只对"马"装配
		if (self.getType() != EntityTypes.HORSE && self.getType() != EntityTypes.DONKEY && self.getType() != EntityTypes.MULE && self.getType() != EntityTypes.SKELETON_HORSE && self.getType() != EntityTypes.ZOMBIE_HORSE) { // J11-12: all rs types 0-4
			return;
		}

		MiteMoveToFoodItemGoal.install((PathfinderMob) (Object) this, 1); // canonical rp:7
		MiteAvoidFireGoal.install((PathfinderMob) (Object) this);           // canonical rp:8
	}
}
