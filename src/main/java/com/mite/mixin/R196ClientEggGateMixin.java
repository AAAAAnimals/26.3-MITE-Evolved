package com.mite.mixin;

import com.mite.content.MiteEggGate;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code ze.tryEntityInteraction:43-52} 的**客户端资格门**：
 *
 * <pre>
 * if (entity instanceof nk) {                                 // 仅 AgeableMob
 *    Class entity_class = nt.a(item_stack.getItemSubtype());
 *    if (entity_class == null || !entity_class.isAssignableFrom(entity.getClass())) return false;  // 不消费交互
 *    if (player.onClient()) return true;                      // 通过则客户端「已处理」（挥手）
 * }
 * return false;
 * </pre>
 *
 * 现代 {@code Mob.checkAndHandleImportantInteractions:1146-1170} 只要手持 {@code SpawnEggItem} 就**无条件**
 * 返回 {@code SUCCESS_SERVER}（客户端也如此）⇒ 蛋不适用时仍挥手/发交互包，与实际流程（服务器返回 PASS）不一致。
 * 本 mixin 在客户端把「非 AgeableMob 或 CANONICAL 资格门不过」的返回值改为 {@code PASS}（= 不消费交互，
 * 与 canonical {@code return false} 一致；此后走物品使用路径，canonical 亦在 {@code onItemRightClick} 处理）。
 *
 * <p>服务器侧无需改动：{@code R196SpawnEggUseMixin} 已使 {@code spawnOffspringFromSpawnEgg} 返回 empty ⇒
 * {@code checkAndHandleImportantInteractions} 自身即返回 {@code PASS}。
 */
@Mixin(Mob.class)
public abstract class R196ClientEggGateMixin {
	@Inject(method = "checkAndHandleImportantInteractions", at = @At("RETURN"), cancellable = true)
	private void mite$r196ClientEggGate(Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Mob self = (Mob) (Object) this;

		// 仅客户端：现代客户端无条件 SUCCESS_SERVER；服务器侧另由 spawnOffspringFromSpawnEgg 返回 empty 表达。
		if (!self.level().isClientSide() || cir.getReturnValue() != InteractionResult.SUCCESS_SERVER) {
			return;
		}

		if (!(self instanceof AgeableMob) || !MiteEggGate.acceptsEggFor(player.getItemInHand(hand), self)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}
}
