package com.mite.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;

import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * <b>P0#5 H1（① 统计 save/load）</b>：**不可解析的 holder 不得 throw** —— 通用跳过 + 显式登记。
 *
 * <p><b>证据（C 的 r7 实测崩溃）</b>：`crash-2026-10-16_10.02.07-server.txt`
 * <pre>
 * java.lang.IllegalStateException: Unregistered holder in ResourceKey[minecraft:root / minecraft:entity_type]:
 *     Direct{entity.minecraft.phantom}
 *   at com.mojang.serialization.DataResult$Error.getOrThrow
 *   at net.minecraft.stats.ServerStatsCounter.toJson(ServerStatsCounter.java:131)
 *   at ServerStatsCounter.save:99 ← PlayerList.save:313 ← saveAll:647 ← saveEverything:630 ← autoSave:1023
 * </pre>
 * 触发 = **被移除的实体类型（phantom）进入玩家统计（`minecraft:killed`）** ⇒ **自动存档即崩**（世界保存不可用）。
 *
 * <p><b>机制</b>：`ServerStatsCounter.toJson:113-118` = `STATS_CODEC.encodeStart(...).getOrThrow()`；
 * `createTypedStatsCodec`（`:55-62`）用 `type.getRegistry().byNameCodec()` 作 **key codec** ⇒
 * 值（如 EntityType）**已从注册表移除** ⇒ encode 返回 error ⇒ `getOrThrow()` 抛。
 *
 * <p><b>修法（通用，不做 phantom 专用）</b>：
 * <ol>
 *   <li><b>保存</b>：`toJson` HEAD 先用**与 `toJson` 同一个 `STATS_CODEC` 逐条试编码**（`encodeStart(...).getOrThrow()`）⇒
 *       编不出来的条目（如持未注册 `Direct` holder）**剔除、不再持久化**（降级），并 **WARN 显式登记**（禁 throw / 禁静默吞）。
 *       **类型无关**（entity / item / block / 自定义统计同法）。</li>
 *   <li><b>读档</b>：`parse` 入口先**净化 JSON**（逐 stat-type 组 / 逐条目，判据 = 该 stat-type 注册表内是否存在该 id）⇒ 坏条目被丢弃并登记，
 *       避免 `Codec.unboundedMap` **因一条坏项而丢整表**（`resultOrPartial(...).orElse(Map.of())`）。</li>
 * </ol>
 * <b>回调类型（roll13 硬规则① 同族）</b>：`toJson` **返回 `JsonElement`** ⇒ 其 HEAD 注入的 handler 末参必须是
 * **`CallbackInfoReturnable<JsonElement>`**（不能是 `CallbackInfo`）；本方法**不**改返回值（`cir.setReturnValue` 不调用）。
 */
@Mixin(ServerStatsCounter.class)
public abstract class R196StatsToleranceMixin {
	@Unique
	private static final Logger MITE$LOGGER = LogUtils.getLogger();

	/** {@code ServerStatsCounter.STATS_CODEC}（同 `toJson:115` 所用）⇒ 逐条试编码以判定「会不会崩」。 */
	@Shadow
	@Final
	private static com.mojang.serialization.Codec<java.util.Map<Stat<?>, Integer>> STATS_CODEC;

	/** ① 保存：剔除不可编码（与 `toJson` 同 Codec 试编码失败）的统计条目 + WARN 登记。 */
	@Inject(method = "toJson", at = @At("HEAD"))
	private void mite$r196DropUnencodableStats(CallbackInfoReturnable<JsonElement> cir) {
		Object2IntMap<Stat<?>> stats = ((R196StatsCounterAccessor) (Object) this).mite$stats();

		if (stats.isEmpty()) {
			return;
		}

		for (Stat<?> stat : java.util.List.copyOf(stats.keySet())) {
			int value = stats.getInt(stat);

			if (!mite$encodable(stat, value)) {
				stats.removeInt(stat);
				MITE$LOGGER.warn("[MITE/P0H1] stats: skipping unencodable entry {}={} (would throw in toJson; not saved)",
						stat, value);
			}
		}
	}

	/** ② 读档：净化 JSON（丢弃未知 stat-type 组与未知值的条目），避免「一条坏项 ⇒ 丢整表」。 */
	@ModifyVariable(method = "parse", at = @At("HEAD"), argsOnly = true, index = 2)
	private JsonElement mite$r196SanitizeStatsJson(JsonElement element) {
		if (element == null || !element.isJsonObject()) {
			return element;
		}

		JsonObject root = element.getAsJsonObject();
		JsonElement statsElement = root.get("stats");

		if (statsElement == null || !statsElement.isJsonObject()) {
			return element;
		}

		JsonObject stats = statsElement.getAsJsonObject();

		for (String typeKey : java.util.List.copyOf(stats.keySet())) {
			Identifier typeId = Identifier.tryParse(typeKey);
			StatType<?> type = typeId == null ? null : BuiltInRegistries.STAT_TYPE.get(typeId).orElse(null).value();

			if (type == null) {
				stats.remove(typeKey);
				MITE$LOGGER.warn("[MITE/P0H1] stats: dropping unknown stat-type group '{}' on load", typeKey);
				continue;
			}

			JsonElement groupElement = stats.get(typeKey);

			if (groupElement == null || !groupElement.isJsonObject()) {
				continue;
			}

			JsonObject group = groupElement.getAsJsonObject();

			for (String entryKey : java.util.List.copyOf(group.keySet())) {
				Identifier entryId = Identifier.tryParse(entryKey);

				if (entryId == null || !type.getRegistry().containsKey(entryId)) {
					group.remove(entryKey);
					MITE$LOGGER.warn("[MITE/P0H1] stats: dropping unregistered stat entry '{}:{}' on load", typeKey,
							entryKey);
				}
			}
		}

		return element;
	}

	/**
	 * 通用判据：**用与 `toJson` 同一个 `STATS_CODEC` 逐条试编码** ⇒ 只有真正编不出来的条目才被剔除。
	 *
	 * <p>为什么不用「注册表成员」判据：A 的一手读证指出统计条目可能持 **`Direct` holder**（非 `Reference`）
	 * ⇒ 直接拿值去 `Registry#getKey` 可能既非「已注册」也不代表「会崩」。逐条试编码**与 toJson 完全同源**，
	 * 且**类型无关**（entity/item/block/自定义统计一律覆盖）。
	 *
	 * <p>**禁静默吞**：此方法只返回真假，剔除与 WARN 由调用方统一做。
	 */
	@Unique
	private static boolean mite$encodable(Stat<?> stat, int value) {
		try {
			STATS_CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, java.util.Map.of(stat, value)).getOrThrow();
			return true;
		} catch (RuntimeException e) {
			return false;   // 例如 `Unregistered holder … Direct{entity.minecraft.phantom}`
		}
	}
}
