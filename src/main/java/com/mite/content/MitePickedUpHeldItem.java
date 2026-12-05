package com.mite.content;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;

/**
 * canonical {@code og.java:27 picked_up_a_held_item} 与 {@code og.java:546 e[var5] = 2.0F} 的端口载体。
 *
 * <p>R196 在生物拾取地面物品时做两件事（{@code og.java:546-555}）：
 * <ul>
 *   <li>{@code this.e[var5] = 2.0F;} —— 被填进去的<strong>那个槽位</strong>拾取概率变为「必掉」
 *       （{@code og:968 var5 = this.e[var3] > 1.0F}）；</li>
 *   <li>{@code if (var5 == 0) this.picked_up_a_held_item = true;} —— <strong>只有主手</strong>才置
 *       该布尔，它同时充当 {@code og:971}（重摔门的豁免）与 {@code og:973/984}（品质保护与 Longdead
 *       降级的豁免）以及 {@code og:988}（主手必掉的第三个条件）。</li>
 * </ul>
 *
 * <p>两者语义不同，故本类按<strong>槽位</strong>记录：主手布尔由
 * {@code isPickedUp(mob, EquipmentSlot.MAINHAND)} 派生，护甲位的「必掉」由各自槽位判定。
 *
 * <p>主手布尔由 {@code R196ZombieDropsMixin} 按 canonical 键 {@code picked_up_a_held_item} 持久化。
 * 按 {@code og:305-311,375-380}，R196 也独立保存槽位概率；端口用 Mob 原有的 {@code drop_chances}
 * 承载这些概率，不依赖此运行期集合来恢复护甲掉落概率。
 */
public final class MitePickedUpHeldItem {
	private static final Map<Mob, EnumSet<EquipmentSlot>> PICKED_UP =
			Collections.synchronizedMap(new WeakHashMap<>());

	private MitePickedUpHeldItem() {
	}

	/** canonical {@code og:546/553-555}：记录「该槽位是被捡来的」（主手位同时置 held 布尔）。 */
	public static void markPickedUp(Mob mob, EquipmentSlot slot) {
		if (mob == null || slot == null) {
			return;
		}

		synchronized (PICKED_UP) {
			PICKED_UP.computeIfAbsent(mob, ignored -> EnumSet.noneOf(EquipmentSlot.class)).add(slot);
		}
	}

	/** {@code true} = 该槽位当前物品是捡来的（{@code og:968 var5} 的 2.0F 必掉支路）。 */
	public static boolean isPickedUp(Mob mob, EquipmentSlot slot) {
		if (mob == null || slot == null) {
			return false;
		}

		synchronized (PICKED_UP) {
			EnumSet<EquipmentSlot> slots = PICKED_UP.get(mob);

			return slots != null && slots.contains(slot);
		}
	}

	/** canonical 只在生物实例存续期内有效；显式清理入口（如生物被转换/重新初始化时）。 */
	public static void clear(Mob mob) {
		if (mob == null) {
			return;
		}

		synchronized (PICKED_UP) {
			PICKED_UP.remove(mob);
		}
	}
}
