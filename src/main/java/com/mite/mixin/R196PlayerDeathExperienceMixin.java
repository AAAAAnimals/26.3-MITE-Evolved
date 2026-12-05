package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家死亡掉落的经验值：canonical {@code uf.getExperienceValue}（{@code uf.java:1994-1996}）
 * 为 {@code keepInventory ? 0 : totalExperience / 3}。
 *
 * <p>26.3 宿主 {@code Player.getBaseExperienceReward}（{@code Player.java:1610-1612}）返回
 * {@code min(experienceLevel * 7, 100)}——与 R196 的「总经验的三分之一」完全不同（低等级更少、
 * 高等级封顶 100）。这里直接按 canonical 取值。
 *
 * <p>canonical 同时为玩家死亡掉落的经验球设置 player owner 与 {@code age=-18000}（20 分钟，{@code of.java:265-285}）；
 * 年龄由 {@link com.mite.content.MitePlayerDeathExperience} 在球构造上下文中设定，不改变其他来源经验球。
 */
@Mixin(Player.class)
public abstract class R196PlayerDeathExperienceMixin {

	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void mite$r196DeathExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
		Player self = (Player) (Object) this;

		if (level.getGameRules().get(GameRules.KEEP_INVENTORY) || self.isSpectator()) {
			cir.setReturnValue(0);
			return;
		}

		cir.setReturnValue(self.totalExperience / 3);
	}
}
