package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-293（FS-BREED-01b）：繁殖冷却 = canonical {@code nk.setGrowingAgeAfterBreeding():55-57} = {@code c(16000)}。
 *
 * <p>现代 {@code Animal.finalizeSpawnChildFromBreeding:221-230} 把双亲设为 {@code 6000}（30 秒），
 * R196 是 {@code 16000}（800 秒）。在 TAIL 覆写回 16000。
 *
 * <p>注：canonical {@code nk.c():31-45} 里"婴儿且 par1&gt;=0 且在 aqz.bL 方块里且上方不通"⇒ 改 -1 的分支，
 * 在繁殖路径上不会触发（双亲都是成年、par1=16000 且 was_child=false），故不需要移植该分支。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Animal.class)
public abstract class R196BreedCooldownMixin {
	@Inject(method = "finalizeSpawnChildFromBreeding", at = @At("TAIL"))
	private void mite$r196BreedingCooldown(ServerLevel level, Animal partner, AgeableMob offspring, CallbackInfo ci) {
		Animal self = (Animal) (Object) this;
		self.setAge(16000);
		partner.setAge(16000);
	}
}
