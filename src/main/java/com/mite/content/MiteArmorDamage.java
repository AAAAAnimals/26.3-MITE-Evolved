package com.mite.content;

import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import com.mite.content.R196DamageResults.Invocation;

/**
 * canonical 护甲受击耐久消耗：{@code Damage.java:213-214}
 * （{@code amount_dealt_to_armor = min(target.getProtectionFromArmor(source,false), amount);
 * target.tryDamageArmor(source, amount_dealt_to_armor, result);}）
 * → 玩家 {@code uf.tryDamageArmor:1094-1095} 委托 {@code ud.tryDamageArmor:668-707}。
 *
 * <p>R196 仅**玩家**（{@code ud} 为玩家背包）对护甲造成耐久损伤；怪物 {@code of.tryDamageArmor:1328-1329}
 * 为空实现。移植侧 {@code LivingEntityArmorMixin} 取消原版 {@code getDamageAfterArmorAbsorb}（其中含
 * 现代 {@code hurtArmor}），故须在此显式补回该消耗。
 *
 * <p>{@code ud.tryDamageArmor:668-707} 逐式：
 * <ul>
 *   <li>仅当 {@code isWearingDamageableItems(true) && !inCreativeMode}；{@code source == null || !source.e()}
 *       （绝对伤害除外——调用方已先行排除 absolute 分支）；</li>
 *   <li>{@code amount_remaining = max((int)amount, 1)}；</li>
 *   <li>循环（{@code amount_remaining > 0 && 仍穿着可损伤物品}）：{@code idx = rand.nextInt(4)} 取护甲槽
 *       （{@code b[0..3]} = 靴/腿/胸/头）；命中护甲则 {@code portion = 单件 ? amount_remaining :
 *       nextInt(amount_remaining)+1}，扣该件耐久 {@code portion}，否则 {@code amount_remaining -= nextInt(amount_remaining)+1}。</li>
 * </ul>
 */
public final class MiteArmorDamage {
	private MiteArmorDamage() {
	}

	/** R196 {@code getWornItems()[0..3]} = 靴/腿/胸/头，与 {@code ud.b} 下标一致。 */
	private static final EquipmentSlot[] WORN_SLOTS = {
			EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
	};

	/** canonical {@code of.isWearingDamageableItems(true):1266-1277}（{@code item_stack.g()}=可损伤）。 */
	private static final ThreadLocal<ItemStack> PROTECTED_WORN_STACK = new ThreadLocal<>();
	private static final Set<String> METALS = Set.of("rusted_iron", "copper", "silver", "gold",
			"iron", "ancient_metal", "mithril", "adamantium");

	/** ye:268-298: apply the limit after Unbreaking, before recording or applying any wear. */
	public static int capWornDamage(ItemStack stack, int proposedTotalDamage) {
		if (PROTECTED_WORN_STACK.get() != stack) return proposedTotalDamage;
		return clampWornDamage(true, stack.getDamageValue(), stack.getMaxDamage(), proposedTotalDamage);
	}

	public static int clampWornDamage(boolean protectedWornStack, int currentDamage, int maxDamage,
			int proposedDamage) {
		if (!protectedWornStack || proposedDamage <= currentDamage) return proposedDamage;
		return Math.max(currentDamage, Math.min(proposedDamage, maxDamage - 1));
	}

	/** Damage:213-214 uses incoming damage, not post-potion health damage. */
	public static float amountDealtToArmor(float armorProtection, float incomingDamage) {
		return Math.min(armorProtection, incomingDamage);
	}

	/** ye:301-335: protect only the exact worn stack. Corrosion uses its own item-damage path. */
	public static void damageWornStack(@Nullable Invocation invocation, ItemStack stack, int amount,
			LivingEntity owner, EquipmentSlot slot, @Nullable DamageSource source) {
		if (!stack.isDamageableItem() || amount <= 0) return;
		boolean preserve = slot.isArmor() && owner.getItemBySlot(slot) == stack;
		List<String> materials = null;
		if (source != null && MiteArmorProtection.isFireDamage(source)) {
			materials = MiteItemDissolve.portMaterials(BuiltInRegistries.ITEM.getKey(stack.getItem()));
			// R196 armor materials harmed by fire are leather; other armor materials return before damage.
			if (!materials.contains("leather")) return;
			preserve = false;
		} else if (source != null && source.is(DamageTypes.LAVA)) {
			if (!MiteItemDissolve.isHarmedByLava(stack)) return;
			if (preserve) {
				materials = MiteItemDissolve.portMaterials(BuiltInRegistries.ITEM.getKey(stack.getItem()));
				if (materials.stream().anyMatch(METALS::contains)) amount *= 10;
			}
			preserve = false;
		}

		ItemStack previous = PROTECTED_WORN_STACK.get();
		if (preserve) PROTECTED_WORN_STACK.set(stack);
		else PROTECTED_WORN_STACK.remove();
		try {
			if (invocation == null) stack.hurtAndBreak(amount, owner, slot);
			else R196DamageResults.damageItem(invocation, R196DamageResults.ItemRole.ARMOR, stack, amount, owner, slot);
		} finally {
			if (previous == null) PROTECTED_WORN_STACK.remove();
			else PROTECTED_WORN_STACK.set(previous);
		}
	}

	public static boolean isWearingDamageableItems(Player player) {
		for (EquipmentSlot slot : WORN_SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty() && stack.isDamageableItem()) {
				return true;
			}
		}
		return false;
	}

	/** canonical {@code ud.getNumberOfArmorPiecesEquipped:656-666}（{@code item instanceof wh}）。 */
	public static int numberOfArmorPiecesEquipped(Player player) {
		int number = 0;
		for (EquipmentSlot slot : WORN_SLOTS) {
			if (MiteArmorProtection.isR196Armor(player.getItemBySlot(slot))) {
				number++;
			}
		}
		return number;
	}

	/**
	 * canonical {@code ud.tryDamageArmor:668-707}。{@code amount} 已由调用方按
	 * {@code min(getProtectionFromArmor(source,false), damage)} 求得。
	 */
	public static void tryDamageArmor(Player player, DamageSource source, float amount) {
		tryDamageArmor(player, source, amount, R196DamageResults.currentFor(player));
	}

	/** ud:693-695 applies each individual ItemDamageResult to this same explicit attack result. */
	public static void tryDamageArmor(Player player, DamageSource source, float amount,
			@Nullable Invocation invocation) {
		if (player.level().isClientSide()) {
			return;
		}
		if (player.getAbilities().instabuild) {
			return; // canonical inCreativeMode()
		}
		if (!isWearingDamageableItems(player)) {
			return;
		}
		// canonical ud:674：damage_source == null || !damage_source.e()（absolute）；绝对伤害在调用方已排除。
		if (source != null && MiteArmorProtection.isAbsoluteOrUnblockable(source)) {
			return;
		}

		int amountRemaining = (int) amount;
		if (amountRemaining < 1) {
			amountRemaining = 1;
		}

		RandomSource random = player.getRandom();

		while (amountRemaining > 0 && isWearingDamageableItems(player)) {
			int armorIndex = random.nextInt(WORN_SLOTS.length); // canonical this.b.length == 4
			EquipmentSlot slot = WORN_SLOTS[armorIndex];
			ItemStack stack = player.getItemBySlot(slot);

			if (!stack.isEmpty() && MiteArmorProtection.isR196Armor(stack)) {
				int portion = numberOfArmorPiecesEquipped(player) == 1
						? amountRemaining
						: random.nextInt(amountRemaining) + 1;

				damageWornStack(invocation, stack, portion, player, slot, source);
				amountRemaining -= portion;
			} else {
				amountRemaining -= random.nextInt(amountRemaining) + 1;
			}
		}
	}
}
