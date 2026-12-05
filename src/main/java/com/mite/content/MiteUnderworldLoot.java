package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * S1-066 主线01：地下世界宝箱内容（canonical {@code afp:164-169} + {@code mk:68-143} + {@code mi:15-34} + {@code xo:84-94}）。
 *
 * <p><b>Random 消费忠实</b>：
 * <ol>
 *   <li>{@code yc.bY.b(rand)}：{@code rand.nextInt(38)}（`aau.c` 38 项 id 序）→ {@code ls.a(rand,1,maxLevel)}（maxLevel==1 不消费）
 *       → 附魔书条目（携带选中 id/level 载荷）。</li>
 *   <li>{@code mk.generateChestContents(...,8,null)}：{@code chances_of_artifact==null} 不消费；每槽至多 4 次加权
 *       {@code nextInt(Σweight=74)}；签名物品（4 唱片）首次未加入世界时记 unique（该次不计数量/槽位）；接受者消费
 *       {@code nextInt(max-min+1)} 与 {@code nextInt(27)}；堆叠拆分；末尾 unique 再 {@code nextInt(27)} 并入签名集。</li>
 * </ol>
 *
	 * <p><b>标记未完成</b>：物品真实身份映射（少数古金属/唱片/ci 未注册，`MiteUnderworldItems` 记录）；签名状态已接入
	 * Overworld-owned {@link MiteSignatureData} SavedData，实际磁盘保存由 SavedDataStorage 生命周期承接；损伤
	 * {@code applyRandomItemStackDamageForChest} 用 {@code Math.random()}（不在地形 Random 流内）未接入。
 */
public final class MiteUnderworldLoot {
	private MiteUnderworldLoot() {
	}

	/** canonical `aau.c` 按 id 升序 38 项（Astra r16 核定）。 */
	public static final int[] ENCHANT_IDS = {
			0, 1, 2, 3, 4, 5, 6, 7, 16, 17, 18, 19, 20, 21, 32, 33, 34, 35, 48, 49, 50, 51,
			80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95
	};

	/** 各 id 的最大等级（Astra r16 核定，与 ENCHANT_IDS 一一对应）。 */
	public static final int[] ENCHANT_MAX_LEVELS = {
			4, 4, 4, 4, 4, 3, 1, 3, 5, 5, 5, 2, 2, 3, 5, 1, 5, 3, 5, 2, 1, 5,
			5, 5, 5, 5, 5, 5, 5, 4, 5, 5, 5, 5, 5, 5, 3, 4
	};

	/** 附魔书载荷（canonical {@code xo.a:88-93} 选中的 R196 附魔 id 与等级）。 */
	public record BookRoll(int enchantId, int level) {
	}

	/** 一个奖励条目（canonical {@code mk}）：key、权重、数量范围、是否签名、最大堆叠、附魔书载荷。 */
	public record Entry(String key, int weight, int minQty, int maxQty, boolean signature, int maxStack, BookRoll book) {
	}

	private static Entry item(String key, int weight, int minQty, int maxQty, boolean signature, int maxStack) {
		return new Entry(key, weight, minQty, maxQty, signature, maxStack, null);
	}

	/** canonical `chest_contents_for_underworld` 23 项（`afp:47-71`，权重和 73）。 */
	public static final Entry[] UNDERWORLD_CONTENTS = {
			item("ancient_metal_nugget", 10, 1, 4, false, 64),
			item("ancient_metal_ingot", 10, 1, 4, false, 8), // ItemIngot.d(8), canonical ItemIngot.java:1-6
			item("gunpowder", 10, 1, 4, false, 64),
			item("string", 10, 1, 4, false, 64),
			item("bowl", 3, 1, 1, false, 64),
			item("bucket_ancient_metal", 2, 1, 1, false, 1),
			item("ancient_metal_coin", 1, 1, 1, false, 64),
			item("record_underworld", 1, 1, 1, true, 1),
			item("record_descent", 1, 1, 1, true, 1),
			item("record_wanderer", 1, 1, 1, true, 1),
			item("record_legends", 1, 1, 1, true, 1),
			item("name_tag", 2, 1, 1, false, 1),
			item("horse_armor_ancient_metal", 1, 1, 1, false, 1),
			item("fishing_rod_ancient_metal", 2, 1, 1, false, 1),
			item("pickaxe_ancient_metal", 2, 1, 1, false, 1),
			item("shovel_ancient_metal", 2, 1, 1, false, 1),
			item("dagger_ancient_metal", 2, 1, 1, false, 1),
			item("sword_ancient_metal", 2, 1, 1, false, 1),
			item("bow_ancient_metal", 2, 1, 1, false, 1),
			item("boots_chain_ancient_metal", 2, 1, 1, false, 1),
			item("legs_chain_ancient_metal", 2, 1, 1, false, 1),
			item("plate_chain_ancient_metal", 2, 1, 1, false, 1),
			item("helmet_chain_ancient_metal", 2, 1, 1, false, 1),
	};

	/** 权重和：73 + 1（书）= 74。 */
	public static int totalWeight() {
		int sum = 1; // 附魔书 weight 1
		for (Entry e : UNDERWORLD_CONTENTS) {
			sum += e.weight();
		}
		return sum;
	}

	/** 槽位写入。book 载荷非空的条目为附魔书。 */
	public record Slot(int index, Entry entry, int quantity) {
	}

	/**
	 * 生产写入下沉：在**数量抽样后、槽位抽样前**材化并（applyDamage 时）施加 canonical 损伤，槽位抽样后写出。
	 * 保留 canonical {@code mk:119-133} 顺序（损伤在槽位 nextInt 之前）与 unique 分支 {@code mk:138-141}（无损伤）。
	 */
	public interface ChestSink {
		void prepare(Entry entry, int quantity, boolean applyDamage);

		void write(int slot);
	}

	/** 签名世界状态（canonical `world.x` 的 hasSignatureBeenAdded/addSignature）。 */
	public interface SignatureState {
		boolean added(int signature);

		void add(int signature);
	}

	/** canonical {@code ls.a(Random,int,int):91-93}。 */
	public static int randomRange(Random rand, int min, int max) {
		return min >= max ? min : rand.nextInt(max - min + 1) + min;
	}

	/** 4 张唱片的签名（`yr.getSignature` = 101 + record_id - recordUnderworld_id）。 */
	private static int signatureOf(Entry e) {
		switch (e.key()) {
			case "record_underworld":
				return 101;
			case "record_descent":
				return 102;
			case "record_wanderer":
				return 103;
			case "record_legends":
				return 104;
			default:
				return 0;
		}
	}

	/**
	 * canonical {@code xo.b(rand)}：{@code rand.nextInt(38)} + {@code ls.a(rand,1,maxLevel)}，返回携带选中附魔 id/level 的条目。
	 * Random 消费与 canonical 相同（maxLevel==1 时 {@code ls.a} 不消费）。
	 */
	public static Entry rollEnchantedBook(Random rand) {
		int idx = rand.nextInt(ENCHANT_IDS.length);
		int maxLevel = ENCHANT_MAX_LEVELS[idx];
		int level = randomRange(rand, 1, maxLevel);
		return new Entry("enchanted_book", 1, 1, 1, false, 1, new BookRoll(ENCHANT_IDS[idx], level));
	}

	/** 24 项内容（23 物品 + 附魔书）。 */
	public static Entry[] contentsWith(Entry book) {
		Entry[] contents = new Entry[UNDERWORLD_CONTENTS.length + 1];
		System.arraycopy(UNDERWORLD_CONTENTS, 0, contents, 0, UNDERWORLD_CONTENTS.length);
		contents[UNDERWORLD_CONTENTS.length] = book;
		return contents;
	}

	/** 权重选取（canonical {@code mi.a(rand,contents,Σweight)}）：消费 {@code nextInt(Σweight)}。 */
	public static Entry pickWeighted(Random rand, Entry[] contents, int totalWeight) {
		int r = rand.nextInt(totalWeight);
		for (Entry e : contents) {
			r -= e.weight();
			if (r < 0) {
				return e;
			}
		}
		return null;
	}

	/**
	 * canonical {@code mk.generateChestContents(world,y,rand,contents,inv,8,null)}（地下世界：非主世界、y≥48、非锦标赛）。
	 * 返回槽位写入列表（顺序即写入顺序），消费与 canonical 相同的 Random 序列。
	 */
	public static List<Slot> generateChest(Random rand, Entry[] contents, int totalWeight, int slots,
			SignatureState signatures) {
		List<Slot> writes = new ArrayList<>();
		generateChest(rand, contents, totalWeight, slots, signatures, new ChestSink() {
			private Entry pendingEntry;
			private int pendingQty;

			@Override
			public void prepare(Entry entry, int quantity, boolean applyDamage) {
				this.pendingEntry = entry;
				this.pendingQty = quantity;
			}

			@Override
			public void write(int slot) {
				writes.add(new Slot(slot, this.pendingEntry, this.pendingQty));
			}
		});
		return writes;
	}

	/**
	 * canonical {@code mk.generateChestContents(world,y,rand,contents,inv,8,null)}（地下世界）。
	 * 经 {@link ChestSink} 保留写入序：普通接受分支 {@code mk:119-133} 数量 nextInt → prepare(损伤) → 槽位 nextInt → write；
	 * 拆分分支每 1 个各 prepare(损伤)+槽位 nextInt；unique 分支 {@code mk:138-141} 只 prepare(无损伤)+槽位 nextInt。
	 * 消费与 canonical 相同的 Random 序列（损伤用 {@code Math.random()}，不在地形 Random 流内）。
	 */
	public static void generateChest(Random rand, Entry[] contents, int totalWeight, int slots,
			SignatureState signatures, ChestSink sink) {
		Entry unique = null;

		for (int i = 0; i < 8; i++) {
			Entry sel = null;
			for (int attempt = 0; attempt < 4; attempt++) {
				sel = pickWeighted(rand, contents, totalWeight);
				if (sel.signature()) {
					int sig = signatureOf(sel);
					if (unique == null && !signatures.added(sig)) {
						unique = sel;
						sel = null;
					}
					// 无 break：签名分支继续重试（canonical 行为）
				} else {
					// 地下世界：非 (yb||xv)&&y<48、非主世界日数门、非锦标赛 → 接受并 break
					break;
				}
			}

			if (sel != null) {
				int qty = sel.minQty() + rand.nextInt(sel.maxQty() - sel.minQty() + 1);
				if (sel.maxStack() >= qty) {
					sink.prepare(sel, qty, true);
					sink.write(rand.nextInt(slots));
				} else {
					for (int q = 0; q < qty; q++) {
						sink.prepare(sel, 1, true);
						sink.write(rand.nextInt(slots));
					}
				}
			}
		}

		if (unique != null) {
			signatures.add(signatureOf(unique));
			sink.prepare(unique, 1, false); // unique 分支无损伤（mk:138-141）
			sink.write(rand.nextInt(slots));
		}
	}

	/** 便捷入口（BE 非空情形）：先 {@code yc.bY.b(rand)}，再 {@code generateChestContents(...,8,null)}。 */
	public static List<Slot> fillUnderworldChest(Random rand, int slots, SignatureState signatures) {
		Entry book = rollEnchantedBook(rand);
		return generateChest(rand, contentsWith(book), totalWeight(), slots, signatures);
	}
}
