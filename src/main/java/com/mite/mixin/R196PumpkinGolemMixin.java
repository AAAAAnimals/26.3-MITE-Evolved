package com.mite.mixin;

import com.mite.content.MitePumpkinGolem;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code apy.java:48-118} 的接线：R196 的南瓜（点亮 {@code aqz.bk} / 未点亮 {@code aqz.bf}，
 * 同属 {@code apy}）在放置时按"下方两层雪 / 两层铁 + 手臂"造傀儡，并**每次造傀儡抽 360 次世界 RNG**。
 *
 * <p>现代 {@code CarvedPumpkinBlock.onPlace → trySpawnGolem} 用 pattern 匹配（0 次 RNG），且多了 R196 没有的
 * **铜傀儡** pattern。因此这里在 {@code trySpawnGolem} 的 HEAD 处整体接管并 {@code cancel()}：
 * 由 {@link MitePumpkinGolem#trySpawn} 按 R196 的两条规则执行（含 360 次 RNG 与粒子），
 * 无论是否命中都取消原版 pattern 路径。
 *
 * <p>取消不影响南瓜灯熄灭逻辑：那是 {@code JackOLanternPlaceMixin} 在 {@code onPlace} 的 TAIL 注入，
 * 与 {@code trySpawnGolem} 的 HEAD 互不重叠。
 */
@Mixin(CarvedPumpkinBlock.class)
public class R196PumpkinGolemMixin {
	@Inject(method = "trySpawnGolem", at = @At("HEAD"), cancellable = true)
	private void mite$r196GolemSpawn(Level level, BlockPos pos, CallbackInfo ci) {
		MitePumpkinGolem.trySpawn(level, pos);
		ci.cancel();
	}
}
