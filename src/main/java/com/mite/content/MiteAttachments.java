package com.mite.content;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.resources.Identifier;

/** MITE 用的实体持久化附加数据（Fabric Data Attachment API）。 */
public final class MiteAttachments {
	private MiteAttachments() {
	}

	/** 蜘蛛剩余可投掷的网数（MITE EntityArachnid#num_webs，存档持久）。 */
	/** F6-06: api.java:25-27 spawner metadata = spawns killed (persisted with the spawner block entity). */
	public static final AttachmentType<Integer> SPAWNS_KILLED = AttachmentRegistry.<Integer>builder()
			.persistent(Codec.INT)
			.syncWith(new net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Integer>() {
				@Override
				public Integer decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
					return buf.readVarInt();
				}
				@Override
				public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, Integer value) {
					buf.writeVarInt(value);
				}
			}, (target, player) -> true)
			.buildAndRegister(Identifier.fromNamespaceAndPath("mite", "spawns_killed"));

	public static final AttachmentType<Integer> NUM_WEBS = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "num_webs"), Codec.INT);

	/** R196 {@code jv.referenced_books_read:57}（NBT 键同名，int 列表）：已读创世之书索引（工单 #33）。 */
	public static final AttachmentType<java.util.List<Integer>> REFERENCED_BOOKS_READ =
			AttachmentRegistry.createPersistent(
					Identifier.fromNamespaceAndPath("mite", "referenced_books_read"),
					Codec.INT.listOf());

	/** 末影人拾取的贵重物（MITE og 的 contained，存档持久）。 */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> ENDERMAN_ITEMS =
			AttachmentRegistry.createPersistent(
					Identifier.fromNamespaceAndPath("mite", "enderman_items"),
					net.minecraft.world.item.ItemStack.CODEC.listOf());

	/**
	 * R196 刷怪笼出生来源（{@code og.came_from_spawner} / {@code came_from_spawn_block} + 刷怪块坐标，
	 * {@code og:31,336-345,397-405,1499-1505}）——非空表示由刷怪笼/刷怪块生成（存档持久）。
	 */
	public static final AttachmentType<net.minecraft.core.BlockPos> SPAWNER_ORIGIN =
			AttachmentRegistry.createPersistent(
					Identifier.fromNamespaceAndPath("mite", "spawner_origin"),
					net.minecraft.core.BlockPos.CODEC);

	/** jv:199-200,259-263,1391-1416: per-player achievement stats persist separately from world-first records. */
	public static final AttachmentType<java.util.List<Integer>> PLAYER_ACHIEVEMENTS =
			AttachmentRegistry.createPersistent(Identifier.fromNamespaceAndPath("mite", "player_achievements"),
					Codec.INT.listOf());

	/** 触发类加载，确保附加类型在游戏初始化时注册。 */
	public static void register() {
	}

	/** R196 玩家死亡自动重生倒计时（秒，{@code jv.respawn_countdown:56/193-196/258}；存档持久）。 */
	public static final AttachmentType<Integer> RESPAWN_COUNTDOWN = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "respawn_countdown"), Codec.INT);

	/**
	 * R196 {@code of.has_taken_massive_fall_damage:69}（{@code of:1094-1097} 掉落伤害 ≥ 最大生命一半时置真；
	 * {@code of:887} 死亡掉落门：为真则仅 10% 概率掉 {@code dropFewItems}）。非持久（R196 未写入 NBT）。
	 */
	public static final AttachmentType<Boolean> MASSIVE_FALL_DAMAGE = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("mite", "massive_fall_damage"));

	/**
	 * O-262：同一次死亡的「巨型摔落掉落门」判定结果（{@code of:887} 只掷一次 {@code nextFloat}）。
	 * 由 {@code R196MassiveFallDropMixin} 在普通掉落虚调用前写入，供仍挂在
	 * {@code dropCustomDeathLoot} 的普通掉落适配读取，避免同一次死亡掷两次。非持久。
	 */
	public static final AttachmentType<Boolean> MASSIVE_FALL_LOOT_DENIED = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("mite", "massive_fall_loot_denied"));

	/**
	 * R196 {@code jv.last_skill_learned_on_day:55}（{@code jv:192/254-255} 存档持久；{@code aa:360-370}
	 * 每天只能学 1 个技能）。缺省 0（R196 仅在 {@code != 0} 时写 NBT）。
	 */
	public static final AttachmentType<Integer> LAST_SKILL_LEARNED_ON_DAY = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "last_skill_learned_on_day"), Codec.INT);

	/**
	 * R196 {@code ss.d}（EntityItem 生命，缺省 5；NBT 键 {@code "Health"}，{@code ss:4/464-466/477-496/506}）——
	 * 凝胶方块以 pepsin/acid 伤害物品实体时逐次扣减，归零即销毁。**持久**（R196 写入 NBT）。
	 */
	public static final AttachmentType<Integer> ITEM_DISSOLVE_HEALTH = AttachmentRegistry.createPersistent(
			Identifier.fromNamespaceAndPath("mite", "item_dissolve_health"), Codec.INT);
}
