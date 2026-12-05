package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code bcw.handleEntityFX} 的 {@code EnumEntityFX.crafting} 分支（{@code bcw:1844-1852}）在端口的适配：
 * 合成台粒子（“手边碎屑”）。
 *
 * <p>canonical 链路：{@code MITEContainerCrafting.onUpdate:80-91}（**客户端**、每 tick 在
 * {@code crafting_proceed && hasFoodEnergy()} 内判定：`product.hasCraftingEffect() && player.ac % 5 == 0 &&
 * player.ab.nextInt(5) == 0`）⇒ `sendPacket(Packet90BroadcastToAssociatedPlayers(
 * Packet85SimpleSignal(entity_fx, crafting).setEntityID(player.k).setShort(item_stack.d), false))`
 * ⇒ 收到包的客户端在 {@code bcw:1844-1852} 按**实体 id + 物品 id** 生成 {@code bdo}（icon-crack）粒子，
 * 位置/速度由实体朝向算出，尺寸由 {@code bfl:2439-2445} 的 `RNG.float_1` 循环决定。
 *
 * <p>端口：服务端在 {@code MiteCraftingTickMixin} 的合成循环里复现该判定并广播本包（携带**实体 id + 产物 ItemStack**，
 * 取代 R196 的 item id short）；客户端按 R196 的位置/速度公式生成 {@code ItemParticleOption(ParticleTypes.ITEM, stack)}。
 *
 * <p><b>登记差异</b>：① 26.3 {@code ItemParticleOption} **无尺寸入参** ⇒ R196 {@code while(h>0.7F)
 * h=(float_1[++idx]+1)*0.5F} 的尺寸环**不可复现**（该次 {@code float_1} 读在端口不存在；粒子尺寸取现代默认）；
 * ② R196 判定在**客户端**（`player.ab` 客户端实体随机）⇒ 端口在服务端取 `player.getRandom()`（同为 per-entity
 * 随机，但两侧序列独立）；③ 广播对象按 R196「associated players」（端口取同维度 <64 格、**不含合成者本人**）。
 */
public record MiteCraftingFXPayload(int entityId, ItemStack stack) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteCraftingFXPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "crafting_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteCraftingFXPayload> CODEC =
			CustomPacketPayload.codec(MiteCraftingFXPayload::write, MiteCraftingFXPayload::new);

	private MiteCraftingFXPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), ItemStack.STREAM_CODEC.decode(buf));
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.entityId);
		ItemStack.STREAM_CODEC.encode(buf, this.stack);
	}

	@Override
	public CustomPacketPayload.Type<MiteCraftingFXPayload> type() {
		return TYPE;
	}
}
