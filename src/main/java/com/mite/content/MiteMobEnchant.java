package com.mite.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * R196 生物装备随机附魔（{@code og.enchantEquipment:1109-1114} + {@code aaw.a(Random, ye, levels):198-221}）。
 *
 * <pre>
 * og.enchantEquipment(item_stack):                       // og.java:1109-1114
 *   float tension = this.q.b(this.u, this.v, this.w);    // abw.I(x,y,z)（见 MiteMobArmor.tension）
 *   if (this.ab.nextFloat() &lt; 0.1F * tension) {
 *      aaw.a(this.ab, item_stack, (int)(5.0F + tension * this.ab.nextInt(18)));
 *   }
 *
 * aaw.a(random, item_stack, enchantment_levels):          // aaw.java:198-221
 *   levels = getEnchantmentLevelsAlteredByItemEnchantability(levels, item);   // MiteEnchantTable
 *   if (levels &lt; 1) return stack;
 *   list = b(random, item_stack, levels);                // MiteEnchantSelection.select
 *   boolean is_book = item_stack.d == yc.aN;             // 书 → 附魔书（yc.bY）
 *   if (is_book) item_stack.d = yc.bY;
 *   for (enchantment : list) { if (is_book) yc.bY.a(stack, e); else stack.a(e.b, e.c); }
 * </pre>
 *
 * <p>随机调用顺序与 canonical 一致：先判定用的一次 {@code nextFloat()}，命中后再 {@code nextInt(18)}，
 * 之后才进入 {@code MiteEnchantSelection.select} 的随机流。附魔在**随机损伤之前**应用（R196
 * {@code ye.randomizeForMob:992-998}），因为 {@code applyRandomItemStackDamageForMob} 的
 * {@code fraction_damaged} 依赖「是否已附魔」。
 */
public final class MiteMobEnchant {
	private MiteMobEnchant() {
	}

	/** R196 {@code og.enchantEquipment}。返回可能被替换的栈（书本 → 附魔书）。 */
	public static ItemStack equip(Mob owner, ItemStack stack) {
		float tension = MiteMobArmor.tension(owner);
		RandomSource random = owner.getRandom();

		// R196：无条件消费一次 nextFloat()（tension 为 0 时判定必为 false，但随机流仍推进）。
		if (random.nextFloat() < 0.1F * tension) {
			int enchantmentLevels = (int) (5.0F + tension * random.nextInt(18));
			return apply(random, owner.level().registryAccess(), stack, enchantmentLevels);
		}

		return stack;
	}

	/** R196 {@code aaw.a(Random, ye, enchantment_levels):198-221}。 */
	public static ItemStack apply(RandomSource random, RegistryAccess registryAccess, ItemStack stack,
			int enchantmentLevels) {
		int levels = MiteEnchantTable.alteredByItemEnchantability(enchantmentLevels,
				MiteEnchantTable.enchantability(stack));

		if (levels < 1) {
			return stack;
		}

		List<MiteEnchantData.Entry> entries = MiteEnchantData.candidates(registryAccess, stack);


		List<MiteEnchantSelection.Candidate> candidates = new ArrayList<>(entries.size());
		Map<Integer, Holder<Enchantment>> byId = new HashMap<>();
		Map<Integer, String> idStrings = new HashMap<>();

		for (MiteEnchantData.Entry entry : entries) {
			candidates.add(entry.candidate());
			byId.put(entry.id(), entry.holder());
			idStrings.put(entry.id(), entry.r196Id());
		}

		List<MiteEnchantSelection.Selected> selected = MiteEnchantSelection.select(random, candidates, levels,
				(chosenId, candidateId) -> MiteEnchantData.conflicts(idStrings.get(chosenId), idStrings.get(candidateId)));

		// R196 aaw.a:205-208：书 → 附魔书（现代换物品身份需 transmuteCopy）。
		boolean isBook = stack.is(Items.BOOK);
		ItemStack target = isBook ? stack.transmuteCopy(Items.ENCHANTED_BOOK) : stack;

		if (selected != null) { // aaw.a:210, after book identity conversion at :205-208.
			for (MiteEnchantSelection.Selected pick : selected) {
				target.enchant(byId.get(pick.id()), pick.level());
			}
		}

		return target;
	}

	/** R196 {@code yc.bY.a(new abb(enchantment, level))}（{@code yc.java:1032-1040}）：附魔书写入 STORED_ENCHANTMENTS。 */
	public static ItemStack enchantedBook(Holder<Enchantment> enchantment, int level) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
				new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
						book.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
								net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));
		mutable.set(enchantment, level);
		book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, mutable.toImmutable());
		return book;
	}
}
