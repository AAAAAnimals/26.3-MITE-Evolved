package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196 箱子蠕虫堆肥算法（{@code ary.checkForWormComposting:292-360} +
 * {@code convertAsMuchCompostAsPossible:362-374} + {@code getNumLiveWorms:278-290} +
 * {@code getIndexOfRandomWormFood:398-410} + {@code canChestAcceptOneItem:376-396} +
 * {@code getNumEmptySlots:412-420}），由箱子方块的**随机刻**驱动（{@code ank.updateTick:174-186}）。
 *
 * <p>作用对象为**单个**箱子 TE 的 27 槽物品表（R196 {@code ary.i}；双箱各半独立），直接读写原始列表
 * （不经 {@code Container} API，避免 {@code RandomizableContainerBlockEntity} 的 {@code unpackLootTable(null)}
 * 副作用；玩家放入物品时该表已解包，与 R196 语义一致）。随机数用箱子随机刻传入的 {@code RandomSource}
 * （即 {@code ServerLevel.random}，对应 R196 {@code world.s}）。
 *
 * <p><b>随机抽取顺序</b>（必须保持）：每个「活虫」循环一次，先
 * {@code indexOfRandomWormFood}（仅当存在可堆肥物品时抽 {@code nextInt(list.size())}），
 * 命中源物品后抽 {@code nextInt((int)(100*value))}；成功后再走转换（无随机）。
 *
 * <p><b>登记（未完成）</b>：R196 {@code yc.bi}/{@code bj} 为南瓜/西瓜种子物品；端口以
 * {@code minecraft:pumpkin_seeds}/{@code melon_seeds} 对应。R196 种子可种植方块映射未在此核对。
 */
public final class MiteChestComposting {
	private MiteChestComposting() {
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}

	/**
	 * 随机刻入口。{@code items} 为箱子原始 27 槽列表；{@code store} 承载 {@code compost} 浮点状态。
	 */
	public static void process(MiteCompostStore store, NonNullList<ItemStack> items, RandomSource random) {
		int numWorms = numLiveWorms(items);
		if (numWorms < 1) {
			return;
		}

		if (store.mite$getCompost() >= 1.0F) {
			convertAsMuchCompostAsPossible(store, items);
			return;
		}

		for (int i = 0; i < numWorms; i++) {
			int sourceIndex = indexOfRandomWormFood(items, random);
			if (sourceIndex < 0) {
				return; // ary:299-302：无源物品 → 直接返回
			}

			ItemStack source = items.get(sourceIndex);
			// ary retains source_item_stack.d after removal; modern empty stacks resolve to AIR.
			boolean givesExtraTorch = MiteComposting.givesExtraTorch(source);
			float compostingValue = MiteComposting.value(source);
			int chanceIn = (int) (100.0F * compostingValue);
			if (chanceIn <= 0) {
				continue; // 理论上不会发生（可堆肥 ⇒ value ≥ 0.1 ⇒ chanceIn ≥ 10）
			}

			if (random.nextInt(chanceIn) != 0) {
				continue;
			}

			Item manure = item("mite:manure");
			if (manure == null) {
				return;
			}

			int requiredEmptySlots = 0;
			int manureSlot = canChestAcceptOneItem(items, manure, true);
			if (manureSlot < 0) {
				requiredEmptySlots++;
			}

			MiteComposting.Remains remains = MiteComposting.remains(source);
			int remainsSlot = -1;
			if (remains != null) {
				remainsSlot = canChestAcceptOneItem(items, remains.item(), true);
				if (remainsSlot < 0) {
					requiredEmptySlots++;
				}
			}

			// ary:320：南瓜灯（aqz.bk）再按南瓜种子（yc.bi）计一个空槽（R196 的重复计数，照实保留）
			if (givesExtraTorch && canChestAcceptOneItem(items, remainsItem(), true) < 0) {
				requiredEmptySlots++;
			}

			if (requiredEmptySlots > 0 && source.getCount() == 1) {
				requiredEmptySlots--; // ary:324-326：源物品仅 1 个 → 消耗后腾出一个槽
			}

			if (numEmptySlots(items) >= requiredEmptySlots) {
				source.shrink(1); // ary:329 this.a(source_index, 1)
				store.mite$setCompost(store.mite$getCompost() + compostingValue);

				if (remains != null) {
					if (remainsSlot < 0) {
						remainsSlot = canChestAcceptOneItem(items, remains.item(), false);
					}
					addToSlot(items, remainsSlot, new ItemStack(remains.item(), remains.count()));
				}

				// ary:344-352：南瓜灯额外产 1 火把（aqz.av）
				if (givesExtraTorch) {
					int torchSlot = canChestAcceptOneItem(items, net.minecraft.world.item.Items.TORCH, false);
					if (torchSlot >= 0) {
						addToSlot(items, torchSlot, new ItemStack(net.minecraft.world.item.Items.TORCH));
					}
				}

				convertAsMuchCompostAsPossible(store, items); // ary:354
			}
		}
	}

	/** {@code ary.convertAsMuchCompostAsPossible:362-374}：{@code compost ≥ 1} 且可容纳 manure 时反复转换。 */
	private static void convertAsMuchCompostAsPossible(MiteCompostStore store, NonNullList<ItemStack> items) {
		Item manure = item("mite:manure");
		if (manure == null) {
			return;
		}

		while (store.mite$getCompost() >= 1.0F) {
			int slot = canChestAcceptOneItem(items, manure, false);
			if (slot < 0) {
				return;
			}
			addToSlot(items, slot, new ItemStack(manure));
			store.mite$setCompost(store.mite$getCompost() - 1.0F);
		}
	}

	/** {@code ary.getNumLiveWorms:278-290}：统计 {@code wormRaw} 数量。 */
	public static int numLiveWorms(NonNullList<ItemStack> items) {
		Item worm = item("mite:worm_raw");
		if (worm == null) {
			return 0;
		}
		int total = 0;
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i);
			if (!stack.isEmpty() && stack.getItem() == worm) {
				total += stack.getCount();
			}
		}
		return total;
	}

	/** {@code ary.getIndexOfRandomWormFood:398-410}：随机取一个可堆肥槽位。 */
	private static int indexOfRandomWormFood(NonNullList<ItemStack> items, RandomSource random) {
		List<Integer> candidates = new ArrayList<>();
		for (int i = 0; i < items.size(); i++) {
			if (MiteComposting.canBeComposted(items.get(i))) {
				candidates.add(i);
			}
		}
		return candidates.isEmpty() ? -1 : candidates.get(random.nextInt(candidates.size()));
	}

	/** {@code ary.canChestAcceptOneItem:376-396}：优先并入同类未满堆；{@code !ignoreEmptySlots} 时再用空槽。 */
	private static int canChestAcceptOneItem(NonNullList<ItemStack> items, Item item, boolean ignoreEmptySlots) {
		int size = items.size();
		for (int i = 0; i < size; i++) {
			ItemStack stack = items.get(i);
			if (!stack.isEmpty() && stack.getItem() == item && stack.getCount() < stack.getMaxStackSize()) {
				return i;
			}
		}
		if (!ignoreEmptySlots) {
			for (int i = 0; i < size; i++) {
				if (items.get(i).isEmpty()) {
					return i;
				}
			}
		}
		return -1;
	}

	/** {@code ary.getNumEmptySlots:412-420}。 */
	private static int numEmptySlots(NonNullList<ItemStack> items) {
		int count = 0;
		for (int i = 0; i < items.size(); i++) {
			if (items.get(i).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	/** {@code ary:336-341/345-351}：目标槽为空则放入，否则同类堆叠 +1。 */
	private static void addToSlot(NonNullList<ItemStack> items, int slot, ItemStack stack) {
		if (slot < 0) {
			return;
		}
		ItemStack destination = items.get(slot);
		if (destination.isEmpty()) {
			items.set(slot, stack);
		} else {
			destination.grow(stack.getCount());
		}
	}

	private static Item remainsItem() {
		return net.minecraft.world.item.Items.PUMPKIN_SEEDS;
	}
}
