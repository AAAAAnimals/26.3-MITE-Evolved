package com.mite.mixin;

import com.mite.food.MiteActivityHunger;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * {@code ka.java:217-219}：{@code if (this.c.F && !par1Packet10Flying.g && var15 > 0.0) { this.c.addHungerServerSide(
 * this.c.ai() ? 0.8F : 0.2F); }}。
 *
 * <p><b>P2 修正</b>：canonical 这一句**不乘耐力**（原式直接把 0.8F/0.2F 交给 addHungerServerSide，耐力折减只出现在
 * {@code bdc.java:159-161/200-202} 那两处挖方块式子）。旧端口经 {@code MiteActivityHunger.add} 统一乘了
 * {@code enduranceModifier}（{@code aaw.java:401-402}）⇒ 跳跃被多折减一次，故改走 {@link MiteActivityHunger#addRaw}。
 */
@Mixin(targets = "net.minecraft.server.network.ServerGamePacketListenerImpl")
public class ServerJumpHungerMixin {
	// 26.3 release bytecode delegates movement to this private helper.
	@Redirect(method = "handlePlayerPositionChange(DDDFFZZ)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;jumpFromGround()V"))
	private void mite$jumpHunger(ServerPlayer player) {
		player.jumpFromGround();
		MiteActivityHunger.addRaw(player, player.isSprinting() ? 0.8F : 0.2F);
	}
}
