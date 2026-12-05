package com.mite.mixin;

import com.mite.content.MiteSilverfishReveal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 玩家每 1000 tick 的蠹虫宿主揭露扫描（A-97）。
 *
 * <p>canonical {@code jv.java:648-716}：{@code EntityPlayer.onUpdate} 内
 * {@code if (this.ac % 1000 == 0)} 分支；{@code ac} 是实体 tick 计数（无 id 偏移，
 * 与 {@code getTicksExistedWithOffset()} 不同）。现代 {@code Player.tick()} 每 tick 调用一次，
 * 故注入 TAIL 用 {@code tickCount % 1000} 判定即可对齐相位。
 */
@Mixin(Player.class)
public abstract class R196PlayerSilverfishScanMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196SilverfishScan(CallbackInfo ci) {
		Player self = (Player) (Object) this;

		if (!(self instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
			return;
		}

		if (player.tickCount % 1000 != 0) {
			return;
		}

		MiteSilverfishReveal.scan(level, player);
	}
}