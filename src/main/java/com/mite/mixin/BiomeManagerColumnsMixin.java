package com.mite.mixin;

import com.mite.content.MiteBiomeColumns;
import com.mite.content.MiteBiomeSource;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** adr.a(x,z,acv)：有R196列数据时直接点查，不再进行现代三维群系抖动。
 *
 * <p><b>哨兵 255 的客户端/服务端分派（canonical adr:1752-1759；逐行核对见 {@link MiteBiomeColumns}）</b>：
 * 服务端用**世界自身种子**的采样器解析并写回列（等价 {@code adr:1754} 的 WorldChunkManager 查询）；
 * 客户端**不做任何种子采样**（{@code level} 不是 {@code ServerLevel} ⇒ 不进解析分支），255 与任何未知 id
 * 都由 {@code MiteBiomeSource.keyFor} 落到平原，等价 {@code adr:1759} 的 {@code acq.a[id]==null ? acq.c}。
 * 存档/同步由 {@link MiteBiomeColumns} 原样携带 255（canonical {@code adr:1728/1762-1768} 同样不重算）。
 */
@Mixin(BiomeManager.class)
public abstract class BiomeManagerColumnsMixin {
	@Shadow @Final private BiomeResolver noiseBiomeSource;

	@Inject(method = "getBiome(III)Lnet/minecraft/core/Holder;", at = @At("HEAD"), cancellable = true)
	private void mite$columnBiome(int x, int y, int z, CallbackInfoReturnable<Holder<Biome>> cir) {
		if (!(this.noiseBiomeSource instanceof LevelReader level)) return;
		// abw.a -> adr.a/acv：生成期没有可读列时仍按真实种子查询细群系列，
		// 不让现代quart抖动请求超出当前生成阶段依赖的远区块。
		if (level instanceof WorldGenRegion region
				&& region.getLevel().getChunkSource().getGenerator().getBiomeSource() instanceof MiteBiomeSource source) {
			int id = source.samplePointId(region.getSeed(), x, z);
			cir.setReturnValue(level.registryAccess().lookupOrThrow(Registries.BIOME)
					.getOrThrow(MiteBiomeSource.keyFor(id)));
			return;
		}
		ChunkAccess chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.BIOMES, false);
		if (chunk == null) return;
		List<Integer> ids = ((AttachmentTarget) chunk).getAttached(MiteBiomeColumns.TYPE);
		if (ids != null) {
			int index = (x & 15) + (z & 15) * 16;
			int id = ids.get(index);
			if (id == 255 && level instanceof net.minecraft.server.level.ServerLevel server) {
				Integer sampled = MiteBiomeSource.fallbackPointBiomeId(server, x, z);
				if (sampled != null) {
					id = sampled;
					List<Integer> resolved = new java.util.ArrayList<>(ids);
					resolved.set(index, id);
					((AttachmentTarget) chunk).setAttached(MiteBiomeColumns.TYPE, List.copyOf(resolved));
				}
			}
			cir.setReturnValue(level.registryAccess().lookupOrThrow(Registries.BIOME)
					.getOrThrow(MiteBiomeSource.keyFor(id)));
		}
	}
}
