package com.mite.mixin;

import com.mite.food.MiteActivityHunger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 主循环里拉弓期间的活动饥饿。
 *
 * <p>canonical {@code jv.java:630-632}（玩家 tick）：
 * {@code if (this.f != null && this.f.b() instanceof wp) { this.addHungerServerSide(0.01F * aaw.getEnduranceModifier(this)); }}
 * —— 每 tick 0.01F（耐力附魔线性削减）。端口此前**没有**这条来源（主线 03 审计 P1-2），
 * 导致拉弓不产生任何饥饿压力。
 *
 * <p>{@link MiteActivityHunger#add} 内部已乘 {@code enduranceModifier}（{@code aaw.getEnduranceModifier}），
 * 故此处传未乘耐力的 {@code 0.01F}，避免与 canonical 的双重乘算。
 */
@Mixin(ServerPlayer.class)
public class R196BowHungerMixin {

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$bowActivityHunger(CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer)(Object)this;
		if (player.level().isClientSide() || player.isSpectator()) return;
		if (!player.isUsingItem()) return;
		if (player.getUseItem().getItem() instanceof BowItem) {
			MiteActivityHunger.add(player, 0.01F);
		}
	}
}
