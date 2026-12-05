package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * canonical {@code og.java:964-999 a(boolean recently_hit_by_player, int par2)}：R196 生物装备掉落例程。
 *
 * <p>与 {@code of.java:886-893} 的调用位置一致——它位于 {@code if (!isChild && doMobLoot)} 内、
 * {@code dropFewItems} 与 {@code dropContainedItems} 之后，且不受 {@code has_taken_massive_fall_damage}
 * 的 0.1 次投掷门约束（重摔门只门 {@code dropFewItems}）。因此它必须独立于被取消的 few-items 注入点
 * 执行：现代 26.3 把装备掉落写在 {@code Mob.dropCustomDeathLoot}（{@code Mob.java:886-912}），
 * 一旦某个 mixin 在 HEAD {@code cancel()} 掉该方法，装备就彻底不掉——本类即为该路径的 canonical 替代。
 *
 * <p>逐槽位语义（canonical {@code var3}）：0 = 主手（{@code is_held_item}），其余为甲位；次序固定为
 * 主手 → 脚 → 腿 → 胸 → 头（{@code ae()} 的 {0..4}，见 {@code og:960-962}）。
 *
 * <p>{@code og:54-55} initializes slot chances to 0.085F; pickup writes 2.0F
 * ({@code og:546}), Halloween headgear writes 0.0F ({@code tr:237}, {@code tw:295}),
 * and Longdead armor uses 0.085F * 0.25F ({@code EntityLongdead:5-7}). The port stores
 * these values in {@code Mob.getDropChances()}, separately from the main-hand pickup flag,
 * matching R196's separate {@code DropChances} and {@code picked_up_a_held_item} fields.
 *
 * <p>随机抽取次序严格照 canonical 的短路结构，不能提前合并：
 * <ol>
 *   <li>重摔门（{@code og:971}）：仅当 {@code has_taken_massive_fall_damage && e < 1.0F &&
 *       !(主手 && picked_up)} 才抽 {@code nextFloat() < 0.9F}（抽到即跳过该槽）；</li>
 *   <li>主手品质保护（{@code og:972-982}）：{@code 主手 && !picked_up && 有耐久 && 物品带品质 &&
 *       品质低于 average} 时，磨损比例 {@code > 0.7F} 且 {@code nextFloat() < 0.75F} ⇒ 跳过该槽；</li>
 *   <li>Longdead 门（{@code og:984-986}）：品质 average 及以上且主手且未拾取 ⇒ 该槽按「非主手」处理；</li>
 *   <li>掉落判定（{@code og:988-995}）：{@code (主手 && (recently_hit_by_player || picked_up ||
 *       nextFloat() < 0.05F))} || {@code ((recently_hit_by_player || e > 1.0F) &&
 *       nextFloat() - luck * 0.01F < e)}。</li>
 * </ol>
 *
 * <p>{@code par2}（幸运修正）= {@code of:881-884} 的 {@code var4}：仅当击杀者是玩家
 * （{@code var2 instanceof uf}）时取 {@code aaw.g(player)} = 玩家<strong>手持物品</strong>的
 * {@code looting}（{@code aau.q}）等级；非玩家击杀恒 0。
 */
public final class MiteEquipmentDrops {
	private MiteEquipmentDrops() {
	}

	/** canonical {@code ae()} 的索引次序：0 主手，1..4 甲位。 */
	private static final EquipmentSlot[] R196_SLOT_ORDER = {
			EquipmentSlot.MAINHAND,
			EquipmentSlot.FEET,
			EquipmentSlot.LEGS,
			EquipmentSlot.CHEST,
			EquipmentSlot.HEAD
	};

	public static void drop(ServerLevel level, Mob self, DamageSource source, boolean recentlyHitByPlayer) {
		boolean massiveFall = Boolean.TRUE.equals(self.getAttached(MiteAttachments.MASSIVE_FALL_DAMAGE));
		boolean pickedUpHeldItem = MitePickedUpHeldItem.isPickedUp(self, EquipmentSlot.MAINHAND);
		int luckLevel = r196Luck(source);

		for (EquipmentSlot slot : R196_SLOT_ORDER) {
			ItemStack stack = self.getItemBySlot(slot);
			if (stack.isEmpty()) {
				continue;
			}

			float chance = self.getDropChances().byEquipment(slot);
			boolean guaranteed = chance > 1.0F;
			boolean isHeldSlot = slot == EquipmentSlot.MAINHAND;

			// og:971 重摔门 —— 短路结构必须保持：不满足前两项时不得抽 nextFloat。
			if (!massiveFall || !(chance < 1.0F) || !(self.getRandom().nextFloat() < 0.9F)
					|| (isHeldSlot && pickedUpHeldItem)) {
				// og:972-982 主手低品质且高磨损的保护
				if (isHeldSlot && !pickedUpHeldItem && !stack.isEnchanted() && stack.isDamageableItem()
						&& MiteItemQuality.hasQuality(stack)) {
					MiteQuality quality = MiteQuality.of(stack);
					if (quality != null && quality.isLowerThan(MiteQuality.AVERAGE)) {
						float fractionDamaged = (float) stack.getDamageValue() / (float) stack.getMaxDamage();
						if (fractionDamaged > 0.7F && self.getRandom().nextFloat() < 0.75F) {
							continue;
						}
					}
				}

				// og:984-986 Longdead：average 及以上的主手不按「主手必掉」处理
				boolean held = isHeldSlot;
				if (self instanceof MiteLongdead && held && !pickedUpHeldItem) {
					MiteQuality quality = MiteQuality.of(stack);
					if (quality != null && quality.isAverageOrHigher()) {
						held = false;
					}
				}

				// og:988-995 掉落判定（两支各自独立抽取，顺序不可交换）
				if (held && (recentlyHitByPlayer || pickedUpHeldItem || self.getRandom().nextFloat() < 0.05F)
						|| (recentlyHitByPlayer || guaranteed)
								&& self.getRandom().nextFloat() - luckLevel * 0.01F < chance) {
					self.spawnAtLocation(level, stack, 0.0F);
					self.setItemSlot(slot, ItemStack.EMPTY);
				}
			}
		}
	}

	/**
	 * canonical {@code of:881-884}：{@code int var4 = 0; if (var2 instanceof uf) var4 = aaw.g((of)var2);}
	 * —— 只有玩家击杀才取幸运（{@code aaw.g} = {@code aau.q}（looting）作用于手持物品，见
	 * {@code aaw.java:176-178}）。
	 */
	public static int r196Luck(DamageSource source) {
		if (source == null || !(source.getEntity() instanceof Player player)) {
			return 0;
		}

		return MiteLooting.level(player.getMainHandItem());
	}
}
