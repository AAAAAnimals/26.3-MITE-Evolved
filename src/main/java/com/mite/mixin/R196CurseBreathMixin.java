package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 {@code Curse.cannot_hold_breath}：受诅咒玩家呼吸上限降至 90（{@code uf.g:2346-2352}——
 * {@code if (hasCurse(cannot_hold_breath) && par1 &gt; 90) par1 = 90;}）。
 * 端口在 {@code Entity.setAirSupply(int)} 的参数处封顶（仅玩家）。
 */
@Mixin(Entity.class)
public class R196CurseBreathMixin {
	@ModifyVariable(method = "setAirSupply", at = @At("HEAD"), argsOnly = true)
	private int mite$curseBreathCap(int supply) {
		if ((Object) this instanceof Player player && supply > 90
				&& ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_HOLD_BREATH, true)) {
			return 90;
		}

		return supply;
	}
}
