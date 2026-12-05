package com.mite.mixin;

import com.mite.content.MiteVesselInteraction;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code ItemVessel.tryEntityInteraction:96-148} 的端口入口（09 / C4 桶族域；B 窗 roll6b 批次十三）。
 *
 * <p>R196 的实体交互顺序（{@code uf:2469-2477}）是**物品优先**：{@code item_stack.tryEntityInteraction(entity, this)}
 * 为真则结束，否则 {@code entity.onEntityRightClicked(...)}。现代 {@code Player.interactOn} 顺序相同
 * （{@code stack.interactLivingEntity(...)} 先，`entity.interact(...)` 后）⇒ 注入点取
 * {@code Item.interactLivingEntity(ItemStack,Player,LivingEntity,InteractionHand)}（{@code mc-26.3-src Item.java:291-293}，
 * 默认 {@code PASS}）**HEAD + cancellable**，只在**本端口实现的那一支**（水容器对烈焰使/下界幽灵）取消；
 * 其余情形返回 {@code null} ⇒ **不取消**（挤奶等既有分支不受影响）。
 */
@Mixin(Item.class)
public class R196VesselEntityInteractionMixin {
	@Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
	private void mite$r196VesselEntityInteraction(ItemStack itemStack, Player player, LivingEntity target,
			InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		InteractionResult result = MiteVesselInteraction.tryEntityInteraction(itemStack, player, target, hand);

		if (result != null) {
			cir.setReturnValue(result);
		}
	}
}
