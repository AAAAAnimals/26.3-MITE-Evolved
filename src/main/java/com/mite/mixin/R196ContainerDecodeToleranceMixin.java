package com.mite.mixin;

import com.mojang.logging.LogUtils;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;

import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * <b>P0#5 H1（③ 容器 NBT）</b>：**未注册 id 不得 throw**；**跳过/降级 + 显式登记（禁静默吞）**，并做**同族载体迁移**。
 *
 * <p><b>证据（C 的 r7 实测）</b>：`latest.log`
 * <pre>
 * Serialization errors: minecraft:chest … Failed to decode value '{Slot:17b,count:1,id:"minecraft:bowl"}'
 *   … Unknown registry key … minecraft:bowl
 * </pre>
 * ⇒ 容器内 `minecraft:bowl`（端口已移除；自有载体 = `mite:bowl`）**解码失败 ⇒ 丢该格**（vanilla 已容错、有日志、不崩）。
 *
 * <p><b>机制</b>：{@code ContainerHelper.loadAllItems:40-45} 用
 * {@code input.listOrEmpty("Items", ItemStackWithSlot.CODEC)} 逐条解码（坏条目 ⇒ **跳过 + 由 codec 打日志**）。
 *
 * <p><b>本 mixin 做两件 R196 端口需要、vanilla 不做的事</b>（HEAD，早于解码 ⇒ 我们的槽位不会被覆盖，坏条目 vanilla 反正跳过）：
 * <ol>
 *   <li><b>显式登记（MITE 命名空间）</b>：对每个「id 不在 {@code BuiltInRegistries.ITEM}」的条目打一条 WARN（每 id 一次）；</li>
 *   <li><b>降级 = 同族载体迁移</b>：对有已知端口载体的 id（目前仅 {@code minecraft:bowl → mite:bowl}，**取证：`assets/mite/items/bowl.json` 存在**）
 *       ⇒ 直接按原 `count` 放入该格（**数据保全**，而不是丢格）；无映射者 ⇒ 只登记（vanilla 丢弃语义不变）。</li>
 * </ol>
 * <b>登记（可扩展）</b>：迁移表由证据驱动，新增映射须先证明端口存在同名载体。
 */
@Mixin(ContainerHelper.class)
public abstract class R196ContainerDecodeToleranceMixin {
	@Unique
	private static final Logger MITE$LOGGER = LogUtils.getLogger();

	/** 每 id 一次 WARN（禁静默吞 ⇒ 至少登记一次；也避免刷屏）。 */
	@Unique
	private static final Set<Identifier> MITE$WARNED = ConcurrentHashMap.newKeySet();

	/** 同族载体迁移表（证据驱动；当前仅经资产实证的一项）。 */
	@Unique
	private static final Map<Identifier, Identifier> MITE$MIGRATION =
			// R196-REF-INTENTIONAL: P0#5 same-family carrier migration table (minecraft:bowl -> mite:bowl); the removed id MUST be referenced here
			Map.of(Identifier.parse("minecraft:bowl"), Identifier.parse("mite:bowl"));

	@Inject(method = "loadAllItems", at = @At("HEAD"))
	private static void mite$r196TolerateUndecodableItems(ValueInput input, NonNullList<ItemStack> itemStacks,
			CallbackInfo ci) {
		for (ValueInput entry : input.childrenListOrEmpty("Items")) {
			String rawId = entry.getStringOr("id", "");

			if (rawId.isEmpty()) {
				continue;
			}

			Identifier id = Identifier.tryParse(rawId);

			if (id != null && BuiltInRegistries.ITEM.getOptional(id).isPresent()) {
				continue;   // 正常条目 ⇒ 交给 vanilla 解码
			}

			int slot = entry.getIntOr("Slot", -1);
			int count = Math.max(1, entry.getIntOr("count", 1));
			Identifier carrier = id == null ? null : MITE$MIGRATION.get(id);
			Item carrierItem = carrier == null ? null : BuiltInRegistries.ITEM.getOptional(carrier).orElse(null);

			if (carrierItem != null && slot >= 0 && slot < itemStacks.size()) {
				itemStacks.set(slot, new ItemStack(carrierItem, count));   // 降级：迁移为端口载体（数据保全）
				if (MITE$WARNED.add(id)) {
					MITE$LOGGER.warn("[MITE/P0H1] container: migrated undecodable item id {} -> {} (slot {})",
							id, carrier, slot);
				}
			} else if (id == null || MITE$WARNED.add(id)) {
				MITE$LOGGER.warn("[MITE/P0H1] container: skipping undecodable item id '{}' (slot {}, count {};"
						+ " vanilla drops this slot and logs)", rawId, slot, count);
			}
		}
	}
}
