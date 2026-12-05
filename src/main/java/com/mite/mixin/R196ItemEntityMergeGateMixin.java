package com.mite.mixin;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-202：R196 的物品实体**不做**邻近合并。
 *
 * <p>canonical {@code ss} 有私有 {@code e()}（{@code ss.java:140-185}，AABB 扩 X/Z 0.5 找同类实体后
 * {@code a(ss)} 合并），但原始 {@code 1.6.4-MITE.jar} 的 {@code ss} 字节码（{@code javap -c -p}）中
 * 该方法只出现在声明处、无任何 {@code invokevirtual/invokespecial} 调用点 ⇒ 正常 tick 不触发。
 * 26.3 {@code ItemEntity.tick} 每 2 tick（移动）/40 tick（静止）调 {@code mergeWithNeighbours}
 * （{@code ItemEntity.java:169-175}）。此处整体取消。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityMergeGateMixin {
	@Inject(method = "mergeWithNeighbours", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoNeighbourMerge(CallbackInfo ci) {
		ci.cancel();
	}
}