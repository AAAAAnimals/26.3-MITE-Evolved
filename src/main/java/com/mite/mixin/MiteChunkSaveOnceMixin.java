package com.mite.mixin;

import com.mite.content.MiteChunkTimeForwarding;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #48 接线步骤 ⑤（补完即存）的**标志复位**：canonical {@code jr.a(boolean,lx):160-180} 存盘循环——
 * 对每个区块求 {@code adr.a(par1)}（{@code adr:1490-1512}，含 {@code adr:1499} 的
 * {@code should_be_saved_once_time_forwarding_is_completed && I()-last < 100}），为真则写盘并**清零**
 * {@code var5.l} 与该标志（{@code jr:171-172}）。
 *
 * <p>现代对应：{@code ChunkMap.saveChunkIfNeeded(ChunkHolder,long)}（门 = {@code ChunkAccess.isUnsaved()}）→
 * {@code ChunkMap.save(ChunkAccess)}（写盘，内部 {@code tryMarkSaved()}）。故在现代写盘返回处清零本模组附加标志。
 *
 * <p>置位/求值点见 {@link com.mite.content.MiteTimeForwardingRuntime}（{@code js:768-770} 置位 + {@code adr:1499} 门）。
 */
@Mixin(ChunkMap.class)
public abstract class MiteChunkSaveOnceMixin {
	@Inject(method = "save", at = @At("RETURN"))
	private void mite$clearSaveOnceFlag(ChunkAccess chunk, CallbackInfoReturnable<Boolean> cir) {
		if (MiteChunkTimeForwarding.shouldBeSavedOnce(chunk)) {
			MiteChunkTimeForwarding.setShouldBeSavedOnce(chunk, false);
		}
	}
}
