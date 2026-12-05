package com.mite.mixin;

import com.mite.content.MiteFarmingGate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 FARMING 技能门的**放置路径**适配（canonical {@code yv:19-21} / {@code yw:32-34} / {@code zh:48-49} / {@code zi:15-17}）。
 *
 * <p>canonical 在三处「右键方块放置作物/蘑菇/甘蔗」的入口以 {@code areSkillsEnabled() && !hasSkill(Skill.FARMING)}
 * 直接 {@code return false}（= 不放置、不消耗物品）。26.3 的对应入口是 {@code BlockItem.useOn}
 * （{@code reference/mc-26.3-src/net/minecraft/world/item/BlockItem.java:41}），故在此 HEAD 取消。
 *
 * <p>只拦**服务端**：canonical 的 {@code player.q} 即服务端世界（{@code abw}），客户端那侧本来也只做预测；
 * 端口其余技能门（{@code MiteFishingBite}/{@code MiteProjectileFlight}）同为服务端判定。
 *
 * <p>受门方块集合与 canonical 展开见 {@link MiteFarmingGate}。
 */
@Mixin(BlockItem.class)
public abstract class R196FarmingPlantingGateMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$farmingPlantingGate(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (!(context.getLevel() instanceof ServerLevel server)) {
			return;
		}

		Player player = context.getPlayer();

		if (player == null) {
			return;
		}

		BlockItem self = (BlockItem) (Object) this;

		if (MiteFarmingGate.blocksPlanting(server, player, self.getBlock(), self)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}
}
