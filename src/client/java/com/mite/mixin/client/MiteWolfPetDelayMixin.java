package com.mite.mixin.client;

import com.mite.client.MiteUseButtonDelay;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #4（独立小项）：R196 {@code sf:427-435}——**本地客户端右键自养狼**（走完前序喂食/项圈/护甲分支均未消费
 * 后的「坐下/站起」路径，{@code player.ownsEntity(this) && player.onClient() && player.isLocalClient()}）
 * → {@code atv.getClientPlayerController().setUseButtonDelayOverride(600)}。
 *
 * <p>26.3 对应分支 = {@code Wolf.mobInteract} 内 {@code TamableAnimal.mobInteract} 未消费且
 * {@code isOwnedBy(player)} 后的 {@code setOrderedToSit(...)}（该分支唯一）⇒ 注入该 INVOKE 调用点。
 *
 * <p>canonical 的 {@code isLocalClient()} 以「交互者 == 本地玩家」表达：该分支已要求
 * {@code player} owns 本狼 ⇒ 用 {@code isOwnedBy(本地玩家)} 等价判定（**不捕获 INVOKE 处局部量**，
 * 见 {@code MixinInjectLocalCaptureCheck}）。**未游戏验证。**
 */
@Mixin(Wolf.class)
public abstract class MiteWolfPetDelayMixin {
	@Inject(method = "mobInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/wolf/Wolf;setOrderedToSit(Z)V"))
	private void mite$wolfPetUseButtonDelay(CallbackInfoReturnable<InteractionResult> cir) {
		Player local = Minecraft.getInstance().player;

		if (local != null && ((Wolf) (Object) this).isOwnedBy(local)) {
			MiteUseButtonDelay.setUseButtonDelayOverride(600);
		}
	}
}
