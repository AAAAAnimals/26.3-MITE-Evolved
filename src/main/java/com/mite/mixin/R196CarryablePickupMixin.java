package com.mite.mixin;

import com.mite.content.MiteBlockCarryable;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-272 消费点 ④（物品实体）：canonical {@code ss.canBePickedUpBy:209-214} —— 物品是**不可携带方块**时，
 * 非创造模式玩家**不能拾取**；创造模式例外。
 *
 * <p>创造位口径：canonical {@code ss:211} 调 {@code entity_living_base.isPlayerInCreative()}
 * （{@code uf.java:2133-2134} 读 {@code bG.d}），写盘键是 {@code instabuild}（{@code uc.java:20/33}）；
 * 26.3 的同一位是 {@code Abilities.instabuild}，由 {@code Player.hasInfiniteMaterials()} 暴露
 * （{@code Player.java:1305-1307}），{@code isCreative()} 则来源是游戏模式枚举（{@code Player.java:1672-1674}）。
 * 故此处用 {@code hasInfiniteMaterials()}，与 {@code uf:2354-2356} 同源。
 */
@Mixin(ItemEntity.class)
public class R196CarryablePickupMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mite$r196BlockPickup(Player player, CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;

		if (player.hasInfiniteMaterials()) {
			return;
		}

		if (MiteBlockCarryable.isNonCarryableBlockItem(self.getItem())) {
			ci.cancel();
		}
	}
}
