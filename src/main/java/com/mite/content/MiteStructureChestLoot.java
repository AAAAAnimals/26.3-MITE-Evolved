package com.mite.content;

import java.util.List;
import java.util.Random;

import net.minecraft.world.item.ItemStack;

/** mk.generateChestContents:68-143，供矿井/村庄/堡垒共享。防作弊锦标赛分支按用户要求不移植。 */
public final class MiteStructureChestLoot {
	public record Entry(String canonicalItem, int metadata, int min, int max, int weight,
			int maxStack, boolean signature, boolean disallowedBelow48, int minimumDay) { }
	public interface Inventory {
		int size();
		boolean signatureAdded(Entry entry);
		void addSignature(Entry entry);
		/** clone/applyRandomItemStackDamageForChest，先于nextInt(slot)。 */
		void prepare(Entry entry, int count, boolean damage);
		void write(int slot);
		/** 工单 #33：放置 artifact（创世之书）到指定槽；仅传非 null artifactChances 的调用点需覆盖。 */
		default void addArtifact(ItemStack stack, int slot) { }
	}
	/** R196 {@code mk.tryAddArtifact} 所需的 world 上下文（成就门 + 世界级签名表 + 天数）。 */
	public interface ArtifactContext {
		boolean bookcaseUnlocked();
		boolean signatureAdded(int signature);
		void addSignature(int signature);
		int dayOfWorld();
	}
	private MiteStructureChestLoot() { }
	/**
	 * R196 {@code mk.tryAddArtifact:22-66}（工单 #33）。逐项 {@code nextFloat()} 命中即 break；命中
	 * {@code artifact_type==0} 且 {@code dayOfWorld()>=40} 且 {@code bookcaseUnlocked()} 时，最多 10 次
	 * {@code index=nextInt(9)+1} + {@code generateBook(index)}，取签名未被加入世界者；命中则清零全部 chances。
	 *
	 * @return artifact 物品栈；未命中/无成/无签名 → {@code null}
	 */
	public static ItemStack tryAddArtifact(Random random, float[] chances, ArtifactContext context) {
		if (chances == null || context == null) {
			return null;
		}

		int artifactType = -1;

		for (int i = 0; i < chances.length; i++) {
			if (random.nextFloat() < chances[i]) {
				artifactType = i;
				break;
			}
		}

		if (artifactType < 0) {
			return null;
		}

		ItemStack stack = null;

		if (artifactType == 0 && context.dayOfWorld() >= 40 && context.bookcaseUnlocked()) {
			for (int attempt = 0; attempt < 10; attempt++) {
				int index = random.nextInt(9) + 1;
				ItemStack trial = MiteReferencedBooks.generateBook(index);

				if (!context.signatureAdded(MiteReferencedBooks.signature(index))) {
					stack = trial;
					break;
				}
			}
		}

		if (stack == null) {
			return null;
		}

		if (stack.getCount() >= 1 && stack.getCount() <= stack.getMaxStackSize()) {
			for (int i = 0; i < chances.length; i++) {
				chances[i] = 0.0F;
			}

			return stack;
		}

		return null;
	}

	/**
	 * R196 {@code mk.generateChestContents:68-143}，含 artifact 前置判定（先于 rolls 循环）。
	 * {@code rolls} 为调用点已求值的次数；命中 artifact 时 canonical 会 {@code rolls--}。
	 */
	public static void generateWithArtifact(Random random, List<Entry> entries, Inventory inventory, int rolls,
			boolean overworld, int day, int y, float[] artifactChances, ArtifactContext context) {
		int attempts = rolls;
		ItemStack artifact = null;

		if (attempts > 0 && artifactChances != null) {
			artifact = tryAddArtifact(random, artifactChances, context);

			if (artifact != null) {
				attempts--;
			}
		}

		generate(random, entries, inventory, attempts, overworld, day, y, artifact, context);
	}

	/** 当前调用矿井传null artifacts，无artifact RNG。 */
	public static void generate(Random random, List<Entry> entries, Inventory inventory, int rolls,
			boolean overworld, int day, int y) {
		generate(random, entries, inventory, rolls, overworld, day, y, null);
	}

	public static void generate(Random random, List<Entry> entries, Inventory inventory, int rolls,
			boolean overworld, int day, int y, ItemStack artifact) {
		generate(random, entries, inventory, rolls, overworld, day, y, artifact, null);
	}

	public static void generate(Random random, List<Entry> entries, Inventory inventory, int rolls,
			boolean overworld, int day, int y, ItemStack artifact, ArtifactContext context) {
		Entry unique = null;
		int total = 0;
		for (Entry entry : entries) total += entry.weight();
		for (int roll = 0; roll < rolls; roll++) {
			Entry selected = null;
			for (int attempt = 0; attempt < 4; attempt++) {
				int weight = random.nextInt(total);
				for (Entry entry : entries) {
					weight -= entry.weight();
					if (weight < 0) { selected = entry; break; }
				}
				if (selected.signature()) {
					if (unique == null && artifact == null && !inventory.signatureAdded(selected)) {
						unique = selected;
						selected = null;
					}
				} else if (selected.disallowedBelow48() && y < 48) {
					selected = null;
				} else if (overworld && day < selected.minimumDay()) {
					selected = null;
				} else break;
			}
			if (selected != null) {
				int count = selected.min() + random.nextInt(selected.max() - selected.min() + 1);
				if (selected.maxStack() >= count) {
					inventory.prepare(selected, count, true);
					inventory.write(random.nextInt(inventory.size()));
				} else for (int i = 0; i < count; i++) {
					inventory.prepare(selected, 1, true);
					inventory.write(random.nextInt(inventory.size()));
				}
			}
		}
		// R196 mk:138-142：unique_item_stack（artifact 优先于 rolls 的签名物品）→ 加签名 + 放置。
		// O-287 mk / U-A2：**artifact 路径与通用胸箱路径分开表述**——
		//   artifact（mk:41-49 的创世之书，signature = reference_index）走 addSignatureToTheWorld(world)，
		//   通用胸箱的 Entry 签名走 addSignature(Entry)（下方 else 分支），两者不是同一条规则。
		if (artifact != null) {
			// mk:140：先登记世界级签名，再取槽位（签名写入本身不消耗 RNG）。
			if (context != null) {
				context.addSignature(MiteReferencedBooks.getReferenceIndex(artifact));
			}

			int slot = random.nextInt(inventory.size());
			inventory.addArtifact(artifact, slot);
		} else if (unique != null) {
			inventory.addSignature(unique);
			// 原语句先取槽位后clone；签名无损伤，prepare不消费Random。
			int slot = random.nextInt(inventory.size());
			inventory.prepare(unique, 1, false);
			inventory.write(slot);
		}
	}
}
