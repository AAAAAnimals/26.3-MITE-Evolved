package com.mite.mixin;

import com.mite.content.MiteSilverfishHost;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code aqs.spawnSilverfishEntity:87-101}：破坏蠹虫宿主时先做成脉转换、再按 metadata 出对应虫
 * （下界 netherspawn / Copperspine / 地下世界 hoary / 主世界普通）。
 *
 * <p>现代 {@code InfestedBlock.spawnAfterBreak:48-54} 恒生成普通 {@code Silverfish}，且只认「精准采集无」；
 * 这里整体接管。端口自建的 {@code MiteInfestedNetherrackBlock} 覆写了该方法（自行处理），不受此注入影响。
 */
@Mixin(InfestedBlock.class)
public class R196InfestedSpawnMixin {
	/**
	 * aqs metadata 0/4 share stone appearance, but metadata 4 is not the default stone infestation.
	 * Keep the first (vanilla metadata-0) entry when the copper variant registers another stone host.
	 * The variant retains its own hostBlock, reverse-state conversion and metadata-based spawn path.
	 */
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE",
			target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object mite$preserveNormalStoneHost(Map<Object, Object> hosts, Object host, Object infested,
			Operation<Object> original) {
		if (host == Blocks.STONE && hosts.containsKey(host)) {
			return hosts.get(host);
		}
		return original.call(hosts, host, infested);
	}

	@Inject(method = "spawnAfterBreak", at = @At("HEAD"), cancellable = true)
	private void mite$spawnR196Silverfish(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool,
			boolean dropExperience, CallbackInfo ci) {
		// The generic callback is also used for explosions and non-player block removal.
		// R196BlockDropPosMixin handles player harvesting; the mob and reveal paths have their own entry points.
		if (MiteSilverfishHost.isHost(state)) {
			ci.cancel();
		}
	}
}
