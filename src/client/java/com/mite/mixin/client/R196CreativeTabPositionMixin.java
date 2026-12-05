package com.mite.mixin.client;

import com.mite.client.MiteCreativeTabPositions;

import net.minecraft.world.item.CreativeModeTab;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-226：在**读取期**接管创造栏位置，恢复 R196 单页 6+6。
 *
 * <p>为什么是 getter：Fabric `paginateTabs` 用 `row()` / `column()` / `fabric_getPage()` 建
 * `(row,column,page)` 表（字节码见报告），所以覆盖 getter 即可同时影响「建表」与「渲染」。
 *
 * <p>priority = 1500：SpongePowered Mixin 的 {@code @Mixin.priority} javadoc 原文：
 * "Priorities sort mixins into natural order with <b>LOWER priority mixins being applied FIRST</b>."
 * fabric-creative-tab-api 的 {@code fabric-creative-tab-api-v1.mixins.json} **没有声明 priority** ⇒ 默认 1000。
 * 因此本混入必须用 **> 1000** 的优先级，才能在 Fabric 的 {@code CreativeModeTabMixin} 之后应用，
 * 否则 {@code fabric_getPage} 尚未加到目标类上，{@code @Inject} 找不到目标（required=true ⇒ 启动崩溃）。
 */
@Mixin(value = CreativeModeTab.class, priority = 1500)
public abstract class R196CreativeTabPositionMixin {
	@Inject(method = "row", at = @At("HEAD"), cancellable = true)
	private void mite$r196Row(CallbackInfoReturnable<CreativeModeTab.Row> cir) {
		MiteCreativeTabPositions.Position position =
				MiteCreativeTabPositions.of((CreativeModeTab) (Object) this);

		if (position != null) {
			cir.setReturnValue(position.row());
		}
	}

	@Inject(method = "column", at = @At("HEAD"), cancellable = true)
	private void mite$r196Column(CallbackInfoReturnable<Integer> cir) {
		MiteCreativeTabPositions.Position position =
				MiteCreativeTabPositions.of((CreativeModeTab) (Object) this);

		if (position != null) {
			cir.setReturnValue(position.column());
		}
	}

	@Inject(method = "fabric_getPage", at = @At("HEAD"), cancellable = true)
	private void mite$r196Page(CallbackInfoReturnable<Integer> cir) {
		MiteCreativeTabPositions.Position position =
				MiteCreativeTabPositions.of((CreativeModeTab) (Object) this);

		if (position != null) {
			cir.setReturnValue(position.page());
		}
	}
}
