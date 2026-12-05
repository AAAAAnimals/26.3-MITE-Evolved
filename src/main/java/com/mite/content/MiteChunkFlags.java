package com.mite.content;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.resources.Identifier;

/** R196 区块级标志（{@code adr} 字段，随区块 NBT 持久化）。 */
public final class MiteChunkFlags {
	private MiteChunkFlags() {
	}

	/**
	 * canonical {@code adr.had_naturally_occurring_mycelium}（{@code adr:55}；{@code setHadNaturallyOccurringMycelium:2150-2152}；
	 * NBT 键 {@code "had_naturally_occurring_mycelium"}，{@code aee:464-465/642}）。
	 *
	 * <p>置点：{@code BiomeGenUnderworld.placeMycelium:46}（天然菌丝放置后）。
	 * <b>读取点唯一</b>：{@code acu:260-269}——{@code acu.K}（{@code acu:46}）默认 {@code true} 且源码中
	 * **无任何 {@code K = false}** ⇒ 该 3×3 区块检查对**所有**群系生效。地下世界 {@code placeMycelium} 于装饰前
	 * 置位本区块标志，故其自身及相邻区块的液体泉段（{@code acu:271-309}，含 70 次随机消费）会被中止。
	 * 端口读取点见 {@code MiteBiomeDecorator.nearbyNaturalMycelium}。
	 */
	public static final AttachmentType<Boolean> HAD_NATURALLY_OCCURRING_MYCELIUM = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "had_naturally_occurring_mycelium"), Codec.BOOL);

	/**
	 * canonical {@code adr.last_total_world_time}（{@code adr:33}；NBT 键 {@code "last_total_world_time"}，
	 * 写 {@code aee:274}、读 {@code aee:486}）。默认 0（未 tick 过）；区块被 tick 时推进（{@code js:1025-1029}）。
	 */
	public static final AttachmentType<Long> LAST_TOTAL_WORLD_TIME = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "last_total_world_time"), Codec.LONG);

	/**
	 * canonical {@code adr.should_be_saved_once_time_forwarding_is_completed}（{@code adr:35}；消费点
	 * {@code adr:1499}：为真且 {@code current - last < 100} → 该区块需保存一次）。
	 */
	public static final AttachmentType<Boolean> SHOULD_BE_SAVED_ONCE_TIME_FORWARDING = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "should_be_saved_once_time_forwarding_is_completed"), Codec.BOOL);

	/** R196 {@code adr.k}: set before population and persisted with the owning chunk. */
	public static final AttachmentType<Boolean> UNDERWORLD_POPULATED = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "underworld_populated"), Codec.BOOL);

	/** R196 {@code adr.k} defaults to false when no persistent marker exists. */
	public static boolean isUnderworldPopulated(net.minecraft.world.level.chunk.ChunkAccess chunk) {
		return Boolean.TRUE.equals(chunk.getAttached(UNDERWORLD_POPULATED));
	}

	/** R196 sets {@code adr.k = true} before calling population, so reentrant callbacks see the marker. */
	public static void markUnderworldPopulated(net.minecraft.world.level.chunk.ChunkAccess chunk) {
		if (!isUnderworldPopulated(chunk)) {
			chunk.setAttached(UNDERWORLD_POPULATED, Boolean.TRUE);
		}
	}

	/** Triggers class loading so attachment types are registered before chunk load. */
	public static void register() {
	}
}
