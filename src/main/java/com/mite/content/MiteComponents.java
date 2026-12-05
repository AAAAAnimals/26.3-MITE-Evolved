package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

/** MITE 自定义数据组件。 */
public final class MiteComponents {
	private MiteComponents() {
	}

	/** 硬币中储存的经验值。 */
	public static final DataComponentType<Integer> STORED_XP = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "stored_xp"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/** R196 物品品质（{@code ye} 的 quality 字段，NBT byte 序；见 {@code ey:192/211}）。 */
	public static final DataComponentType<MiteQuality> QUALITY = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "quality"),
			DataComponentType.<MiteQuality>builder()
					.persistent(MiteQuality.CODEC)
					.networkSynchronized(MiteQuality.STREAM_CODEC)
					.build());

	/** R196 蓝莓丛物品副类型（`BlockBush.getMetadataForPlacement:160-163` 的 `item_stack.getItemSubtype()`）。 */
	public static final DataComponentType<Integer> BUSH_GROWTH = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "bush_growth"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());
	/** R196 {@code ItemReferencedBook} 的 {@code reference_index}（创世之书，工单 #33）。 */
	public static final DataComponentType<Integer> REFERENCE_INDEX = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "reference_index"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/** R196 {@code ItemReferencedBook} 的 {@code xp_reward}（每本 100）。 */
	public static final DataComponentType<Integer> REFERENCE_XP_REWARD = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "reference_xp_reward"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/** R196 {@code ItemReferencedBook} 的 {@code flavor_text}。 */
	public static final DataComponentType<String> REFERENCE_FLAVOR_TEXT = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath("mite", "reference_flavor_text"),
			DataComponentType.<String>builder()
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.build());

	public static void register() {
		// 静态初始化即注册
	}
}
