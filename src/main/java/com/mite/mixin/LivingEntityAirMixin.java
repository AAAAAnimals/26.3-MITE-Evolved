package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 出水回复空气（canonical {@code of.java:167-208}）：
 * <ul>
 *   <li>{@code of.java:203-205} 玩家 → {@code g(ls.a(al()+10, 0, 300))}：每 tick +10，夹在 [0,300]；</li>
 *   <li>{@code of.java:206-208} 非玩家 → {@code g(300)}：一行直接置满 300（不是 +10）。</li>
 * </ul>
 * 26.3 原版对两者都 +4（{@code increaseAirSupply}），这里按玩家/非玩家分别对齐 R196。
 */
@Mixin(LivingEntity.class)
public class LivingEntityAirMixin {
	@ModifyReturnValue(method = "increaseAirSupply", at = @At("RETURN"))
	private int mite$airRefill(int original, int currentSupply) {
		LivingEntity self = (LivingEntity) (Object) this;

		// of.java:203-205 玩家：+10，夹在 [0,300]（上限硬编码 300，不是 maxAirSupply）
		if (self instanceof Player) {
			return Mth.clamp(currentSupply + 10, 0, 300);
		}

		// of.java:206-208 非玩家：直接 300
		return 300;
	}
}
