package com.mite.mixin.client;

import com.mite.content.MiteCreativeTabs;

import net.minecraft.world.item.CreativeModeTab;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * SC-04 批次 3c（O-215）：隐藏 R196 没有对应页的 4 个现代页
 * （COLORED_BLOCKS / NATURAL_BLOCKS / FUNCTIONAL_BLOCKS / SPAWN_EGGS）。
 *
 * <p>原版 {@code CreativeModeTab.shouldDisplay()}（26.3 `CreativeModeTab.java:89-91`）决定
 * {@code CreativeModeTabs.tabs()}（`:1797-1799`）返回哪些页签；这里只对上述 4 页返回 false，
 * **不注销**注册项（搜索等其它逻辑仍可访问），也不影响 R196 的 12 页。
 *
 * <p>批次 1/2 期间本混入还负责"空页也显示"；批次 3b 注入物品后 5 个新页均非空，
 * 该职责已不需要（O-215 §1-4），故只保留隐藏职责。
 */
@Mixin(CreativeModeTab.class)
public abstract class R196CreativeTabDisplayMixin {
	@Inject(method = "shouldDisplay", at = @At("HEAD"), cancellable = true)
	private void mite$hideModernPages(CallbackInfoReturnable<Boolean> cir) {
		if (MiteCreativeTabs.isHiddenModernPage((CreativeModeTab) (Object) this)) {
			cir.setReturnValue(false);
		}
	}

	/**
	 * 缺陷 #2 追加（2026-10-22 董事长上机）：**整体替换** R196 十页的内容。
	 *
	 * <p>只在 R196 十页生效；其它页（搜索/物品栏/被隐藏的现代页）返回 {@code null} 不动。
	 * 这样才能清掉 26.3 默认塞进「食物与饮品」的药水、保持 R196 顺序，并展开 53 瓶药水与 53 个刷怪蛋。
	 */
	@Inject(method = "getDisplayItems", at = @At("RETURN"), cancellable = true)
	private void mite$replaceDisplayItems(CallbackInfoReturnable<java.util.Collection<net.minecraft.world.item.ItemStack>> cir) {
		java.util.List<net.minecraft.world.item.ItemStack> replacement =
				com.mite.client.MiteCreativeTabStacks.forTab((CreativeModeTab) (Object) this);

		if (replacement != null) {
			cir.setReturnValue(replacement);
		}
	}

	@Inject(method = "getSearchTabDisplayItems", at = @At("RETURN"), cancellable = true)
	private void mite$replaceSearchTabItems(CallbackInfoReturnable<java.util.Collection<net.minecraft.world.item.ItemStack>> cir) {
		CreativeModeTab tab = (CreativeModeTab) (Object) this;
		if (MiteCreativeTabs.isHiddenModernPage(tab)) {
			cir.setReturnValue(java.util.List.of());
			return;
		}
		java.util.List<net.minecraft.world.item.ItemStack> replacement = com.mite.client.MiteCreativeTabStacks.forTab(tab);
		if (replacement != null) {
			cir.setReturnValue(replacement);
		}
	}
}
