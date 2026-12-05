package com.mite.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 熔炉界面标题 = 方块名：{@code asg.getUnlocalizedInvName:68-70} 返回 {@code this.q().a() + ".name"}
 * （所在方块的 unlocalized 名），{@code axs.b:14} 再翻译。故粘土炉/沙石炉/硬化粘土炉/地狱岩熔炉/黑曜石熔炉
 * 各自显示自己的名字；26.3 {@code FurnaceBlockEntity.DEFAULT_NAME} 固定为 {@code container.furnace}（「熔炉」）。
 * 2026-11-12 总测发现：MITE 炉子界面一律显示「熔炉」。原版熔炉方块名「熔炉」不受影响。
 */
@Mixin(FurnaceBlockEntity.class)
public abstract class R196FurnaceTitleMixin {
	@Inject(method = "getDefaultName", at = @At("HEAD"), cancellable = true)
	private void mite$r196BlockName(CallbackInfoReturnable<Component> cir) {
		FurnaceBlockEntity self = (FurnaceBlockEntity) (Object) this;
		cir.setReturnValue(self.getBlockState().getBlock().getName());
	}
}
