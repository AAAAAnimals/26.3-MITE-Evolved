package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * adr.s / adr.a(x,z,acv), aee 的 Biomes 保存：每区块256列，x+z*16，服务器与客户端同源。
 *
 * <p><b>canonical 哨兵语义（逐行核对）</b>：
 * <ul>
 *   <li>{@code adr:65} {@code this.s = new byte[256]}；{@code adr:81} {@code Arrays.fill(this.s,(byte)-1)}
 *       ⇒ 未解析列 = {@code 0xFF} = 无符号 255；列索引 {@code z << 4 | x}（{@code adr:1752}）；</li>
 *   <li>{@code adr:1752-1757} 惰性解析：读到 255 时用 {@code par3WorldChunkManager.a(worldX,worldZ).N}
 *       取真实群系 id 并写回该列；</li>
 *   <li>{@code adr:1759} 唯一按 id 解引用处：{@code acq.a[id] == null ? acq.c : acq.a[id]}，
 *       {@code acq.c} = {@code new adf(1)…"Plains"}（{@code acq:10}）⇒ 未知/未解析 id 的规范兜底是**平原**；</li>
 *   <li>{@code adr:1728} 区块反序列化 {@code System.arraycopy(par1ArrayOfByte, var5, this.s, 0, 256)}、
 *       {@code adr:1762-1768} {@code m()/a(byte[])} 存档↔内存**原样往返 255**，不做校验也不重算。</li>
 * </ul>
 * 端口对应：服务端在 {@code BiomeManagerColumnsMixin} 里对 255 用**世界自身种子**的采样器解析并写回
 * （等价 {@code adr:1754} 的 WorldChunkManager 查询）；客户端**不做任何种子采样**，255/未知 id 走
 * {@code MiteBiomeSource.keyFor} 的平原兜底（等价 {@code adr:1759} 的 {@code acq.c}）；存档/网络同步
 * 原样携带 255。差异（登记）：canonical 对损坏数据会在 {@code System.arraycopy} 抛越界，端口选择丢弃
 * 长度≠256 的附件并由现代噪声源兜底。
 */
public final class MiteBiomeColumns {
	private static final Codec<List<Integer>> CODEC = Codec.INT.listOf().validate(ids -> {
		if (ids.size() != 256) return DataResult.error(() -> "R196 biome columns must contain 256 ids");
		for (int id : ids) {
			if (id < 0 || id > 255) return DataResult.error(() -> "R196 biome column id must be an unsigned byte");
		}
		return DataResult.success(ids);
	});
	public static final AttachmentType<List<Integer>> TYPE = AttachmentRegistry.<List<Integer>>builder()
			.persistent(CODEC)
			.syncWith(new StreamCodec<RegistryFriendlyByteBuf, List<Integer>>() {
				@Override
				public List<Integer> decode(RegistryFriendlyByteBuf buf) {
					Integer[] ids = new Integer[256];
					for (int i = 0; i < ids.length; i++) {
						ids[i] = (int) buf.readUnsignedByte();
					}
					return List.of(ids);
				}
				@Override
				public void encode(RegistryFriendlyByteBuf buf, List<Integer> ids) {
					if (ids.size() != 256) throw new IllegalArgumentException("R196 biome column length");
					for (int id : ids) buf.writeByte(id);
				}
			}, MiteBiomeColumns::clientHasChunk)
			.buildAndRegister(Identifier.fromNamespaceAndPath("mite", "biome_columns"));

	/**
	 * E-04：只把列变更同步给**已收到该区块**的客户端。ProtoChunk→LevelChunk 转移（以及服务端惰性解析 255）
	 * 发生在区块包发出之前时，原 {@code AttachmentSyncPredicate.all()} 会先发附件包 ⇒ 客户端
	 * “收到未知目标的负载 mite:biome_columns” 并丢弃（新区块大量刷 WARN）。区块尚未发出时由 Fabric 的
	 * 初始同步（区块随包附带当前附件）负责，数据不丢；纯网络时序修正，与 R196 玩法无关。
	 */
	private static boolean clientHasChunk(net.fabricmc.fabric.api.attachment.v1.AttachmentTarget target,
			net.minecraft.server.level.ServerPlayer player) {
		if (!(target instanceof net.minecraft.world.level.chunk.LevelChunk chunk)
				|| !(chunk.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
				|| player.connection == null) {
			return false;
		}
		net.minecraft.world.level.ChunkPos pos = chunk.getPos();
		return level.getChunkSource().getChunkNow(pos.x(), pos.z()) == chunk
				&& !player.connection.chunkSender.isPending(net.minecraft.world.level.ChunkPos.pack(pos.x(), pos.z()));
	}

	public static void register() { }
	private MiteBiomeColumns() { }
}
