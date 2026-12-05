package com.mite.mixin;

import com.mite.content.MiteFurnaceSizzleState;

import net.minecraft.world.inventory.AbstractContainerMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code vp.b:65-80}（熔炉容器「肉类烹饪滋滋声」）的驱动点。
 *
 * <p>canonical 覆写的是 {@code uy.b()}（1.6.4 {@code Container.detectAndSendChanges}，
 * 由 {@code EntityPlayerMP} 每 tick 调用）⇒ 现代等价入口 = {@code AbstractContainerMenu.broadcastChanges()}
 * （本仓既有先例：{@code MiteCraftingTickMixin} 同点注入）。canonical 方法体先做槽位增量同步（{@code uy.b:64-77}）
 * 再做 sizzle 逻辑 ⇒ 端口注入在 **TAIL**。
 *
 * <p>本 mixin 只做分发：逐容器状态与逻辑在 {@code AbstractFurnaceMenuMixin}
 * （其 {@link MiteFurnaceSizzleState} 实现持有 {@code @Unique} 的
 * {@code prevent_sizzle_sound} / {@code sizzle_sound_cooldown}）。
 */
@Mixin(AbstractContainerMenu.class)
public class MiteFurnaceSizzleMixin {
	@Inject(method = "broadcastChanges", at = @At("TAIL"))
	private void mite$furnaceSizzle(CallbackInfo ci) {
		if ((Object) this instanceof MiteFurnaceSizzleState state) {
			state.mite$furnaceSizzleTick();
		}
	}
}
