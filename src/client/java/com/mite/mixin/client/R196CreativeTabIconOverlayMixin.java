package com.mite.mixin.client;

import com.mite.client.MiteCreativeTabIcons;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-222：创造栏图标的**完全惰性**覆盖（第二次启动崩溃修复）。
 *
 * <p>26.3 的 {@code CreativeModeTab.getIconItem()}（`CreativeModeTab.java:57-63`）只在创造界面真正要画
 * 图标时被调用；此时数据包早已加载，ItemStack 的组件已绑定。因此在 `getIconItem` 的 HEAD 处按需构造
 * ItemStack，就彻底避开了 `Components not bound yet`（O-221 的 CLIENT_STARTED 时机仍过早）。
 *
 * <p>只对 3 个复用页返回覆盖物品（food/tools/combat，见 {@link MiteCreativeTabIcons#overrideFor}）；
 * 其余页返回 null，走原版 `iconGenerator`。
 */
@Mixin(CreativeModeTab.class)
public abstract class R196CreativeTabIconOverlayMixin {
	@Inject(method = "getIconItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196Icon(CallbackInfoReturnable<ItemStack> cir) {
		Item item = MiteCreativeTabIcons.overrideFor((CreativeModeTab) (Object) this);

		if (item != null) {
			// 调用期构造：此时组件已绑定（O-222）
			cir.setReturnValue(new ItemStack(item));
		}
	}
}
