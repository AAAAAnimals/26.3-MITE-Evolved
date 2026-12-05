package com.mite.content;

import java.util.Map;
import java.util.Set;

import com.mite.mixin.ItemEntityPickupDelayAccessor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196 凝胶方块对**物品实体**的溶解判定（{@code ss.isHarmedBy(pepsin/acid)} + {@code akc.isHarmedBy:654}）。
 *
 * <p>材质来源（按优先级）：
 * <ol>
 *   <li>{@code data/mite/reference/port_to_r196_ids.tsv} 的 {@code material} 列（{@code akc.<field>}）→ 经
 *       {@link #FIELD_NAME} 归一为材质名；</li>
 *   <li>为空且 {@code kind=item} 时，{@code data/mite/reference/r196_item_materials.tsv}（item id 同构造参数空间）
 *       → {@code materials} 首项（= {@code yc.getMaterialForDurability} 主材质，如 {@code iron,wood} 取 iron）；</li>
 *   <li>为空且 {@code kind=block} 时，{@code data/mite/reference/r196_block_props.tsv}（block id）→ {@code material}
 *       列（{@code akc.<field>}）→ 归一为材质名。</li>
 * </ol>
 * harm 标志按 {@code akc.java} 转写：{@code akc:130-131} 默认 pepsin=false/acid=true；
 * {@code setRockyMineral}/{@code setMetal(false)}/{@code setLiquid}/{@code setHarmedByAcid(false)} → acid=false；
 * {@code setHarmedByPepsin} → pepsin=true（含 {@code akd}="web"）。
 *
 * <p><b>登记（近似）</b>：① 三源皆无材质者**不溶解**（保守，避免误溶未分类物）；
 * ② per-subtype 材质（染色染料等）未细分；
 * ③ 拾取延迟：canonical {@code EntityGelatinousCube.c():386-388} 为「{@code b < 60} 才置 60」——已按
 * {@link ItemEntityPickupDelayAccessor} 只读接口**忠实实现**（不再无条件置 60；{@code 32767} 无限延迟等长冷却不被缩短）；
 * ④ 拆分出的溢出物品实体：canonical {@code ss.convertItem:241-259} 另拷贝 {@code a}（pickup 标志）与 {@code b}（拾取延迟），
 * 现代 {@code b} 已按父体现値拷贝、{@code a} 无可写 age ⇒ 不拷（登记）；
 * ⑤ 内容物转换覆盖**桶族与 R196 水碗**（{@code bowlWater} → 空碗）；其它 ItemVessel 内容仍需单独复核。
 */
public final class MiteItemDissolve {
	private MiteItemDissolve() {
	}

	/** {@code setHarmedByPepsin()} 的材质名（{@code akc:11,54,56(F web),58,71,74,76-80,82,84,88,91,93,95,104}）。 */
	private static final Set<String> PEPSIN = Set.of(
			"leather", "cloth", "carpet", "cake", "web", "milk", "beef_stew", "chicken_soup",
			"cream_of_mushroom_soup", "cream_of_vegetable_soup", "mashed_potato",
			"ice_cream", "meat", "pie", "cereal", "cheese", "feather");

	/** {@code is_harmed_by_acid=false} 的材质名（rocky mineral / 非酸蚀金属 / 雪 / 液体 / 传送门）。 */
	private static final Set<String> ACID_IMMUNE = Set.of(
			"flint", "stone", "obsidian", "netherrack", "glass", "quartz", "emerald", "diamond",
			"redstone", "redstone_light", "coral", "lapis_lazuli", "glowstone",
			"gold", "mithril", "adamantium",
			"snow", "crafted_snow", "water", "lava", "portal");

	/** {@code akc} 字段名 → 材质名（仅列出 field != name 者；见 {@code akc} 声明与 {@code r196_materials.tsv}）。 */
	private static final Map<String, String> FIELD_NAME = Map.ofEntries(
			Map.entry("d", "wood"), Map.entry("f", "iron"), Map.entry("s", "glass"), Map.entry("n", "cloth"),
			Map.entry("t", "redstone_light"), Map.entry("v", "coral"), Map.entry("x", "snow"),
			Map.entry("y", "crafted_snow"), Map.entry("w", "ice"), Map.entry("r", "carpet"),
			Map.entry("E", "cake"), Map.entry("F", "web"), Map.entry("h", "water"), Map.entry("i", "lava"),
			Map.entry("D", "portal"), Map.entry("m", "sponge"), Map.entry("p", "sand"), Map.entry("u", "tnt"),
			Map.entry("z", "cactus"), Map.entry("A", "clay"), Map.entry("B", "pumpkin"),
			Map.entry("C", "dragon_egg"), Map.entry("G", "piston"), Map.entry("b", "grass"),
			Map.entry("g", "anvil"), Map.entry("k", "plants"), Map.entry("l", "vine"),
			Map.entry("q", "circuits"), Map.entry("o", "fire"));

	private static volatile Map<String, String> PORT_MATERIAL_NAME;

	/** 端口 item id → 主材质名（由 port_to_r196_ids.tsv + r196_item_materials.tsv 惰性构建）。 */
	private static Map<String, String> portMaterialName() {
		Map<String, String> cached = PORT_MATERIAL_NAME;

		if (cached != null) {
			return cached;
		}

		synchronized (MiteItemDissolve.class) {
			if (PORT_MATERIAL_NAME != null) {
				return PORT_MATERIAL_NAME;
			}

			Map<Integer, String> itemPrimary = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/r196_item_materials.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 5 || !"item".equals(p[0].trim())) {
					return;
				}

				int id;
				try {
					id = Integer.parseInt(p[1].trim());
				} catch (NumberFormatException e) {
					return;
				}

				String materials = p[4].trim();

				if (!materials.isEmpty()) {
					itemPrimary.put(id, materials.split(",")[0].trim()); // 主材质 = 首项（getMaterialForDurability）
				}
			});

			Map<Integer, String> blockField = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/r196_block_props.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 3 || !p[2].trim().startsWith("akc.")) {
					return;
				}

				try {
					blockField.put(Integer.parseInt(p[0].trim()), p[2].trim().substring(4));
				} catch (NumberFormatException e) {
					// skip
				}
			});

			Map<String, String> map = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/port_to_r196_ids.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 5) {
					return;
				}

				String field = p[4].trim();
				String name = null;

				if (field.startsWith("akc.")) {
					String f = field.substring(4);
					name = FIELD_NAME.getOrDefault(f, f);
				} else {
					String kind = p[1].trim();

					try {
						int rid = Integer.parseInt(p[2].trim());

						if ("item".equals(kind)) {
							name = itemPrimary.get(rid);
						} else if ("block".equals(kind)) {
							String bf = blockField.get(rid);
							name = bf == null ? null : FIELD_NAME.getOrDefault(bf, bf);
						}
					} catch (NumberFormatException e) {
						return;
					}
				}

				if (name != null) {
					map.putIfAbsent(p[0], name);
				}
			});

			PORT_MATERIAL_NAME = map;
			return map;
		}
	}

	private static boolean hasItemMaterial(ItemStack stack, java.util.function.Predicate<String> predicate) {
		if (stack.isEmpty()) return false;
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (id == null) return false;
		java.util.List<String> materials = portMaterialList().get(id.toString());
		return materials != null && materials.stream().anyMatch(predicate);
	}

	/** R196 {@code yc.isHarmedByFire()} applies only to items with a known R196 material list. */
	public static boolean isR196FireImmune(ItemStack stack) {
		if (stack.isEmpty()) return false;
		var materials = portMaterials(BuiltInRegistries.ITEM.getKey(stack.getItem()));
		return !materials.isEmpty() && materials.stream().noneMatch(MiteMaterialProperties::isHarmedByFire);
	}

	/** R196 {@code yc.canDouseFire()} over the complete item material list (ANY match). */
	public static boolean canDouseFire(ItemStack stack) {
		return hasItemMaterial(stack, MiteMaterialProperties::canDouseFire);
	}

	/** canonical {@code ss.destroyItem}: vessel container survives fire only when its own material is fire-safe. */
	public static ItemStack itemProducedWhenDestroyedByFire(ItemStack stack) {
		if (stack.isEmpty()) return ItemStack.EMPTY;
		MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(stack.getItem());
		if (metal == null || MiteMaterialProperties.isHarmedByFire(metal.textureName())) return ItemStack.EMPTY;
		Item empty = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY);
		return empty == null ? ItemStack.EMPTY : new ItemStack(empty, stack.getCount());
	}

	/** R196 {@code ss.attackEntityFrom:379-380}; fire-dousing items are destroyed or converted before durability. */
	public static void destroyInFire(ServerLevel level, ItemEntity item) {
		if (item.isRemoved() || level.isClientSide()) return;
		ItemStack product = itemProducedWhenDestroyedByFire(item.getItem());
		if (product.isEmpty()) {
			item.discard();
			return;
		}
		MiteAncientMetalBucket.douseFire(level, item.blockPosition(), item);
		item.setItem(product);
	}

	private static void forEachLine(String path, java.util.function.Consumer<String> sink) {
		// OPT-26: shared read-once cache (same lines, same order, empty lines skipped as before).
		for (String line : MiteReferenceTables.lines(path)) {
			if (!line.isEmpty() && line.charAt(0) != '#') {
				sink.accept(line);
			}
		}
	}

	/** canonical {@code akc:63-64,94,96}：材质 {@code setDissolvesInWater()} = 雪 / 人造雪 / 糖 / 面粉。 */
	private static final Set<String> DISSOLVES_IN_WATER = Set.of("snow", "crafted_snow", "sugar", "flour");

	private static volatile Map<String, java.util.List<String>> PORT_MATERIAL_LIST;

	/**
	 * 端口 item id → **完整材质清单**（canonical {@code ye.materials}，多材质如 {@code iron,wood}）。
	 *
	 * <p>与 {@link #portMaterialName()} 的区别：后者只取首项（{@code getMaterialForDurability} 的用法）；
	 * {@code akc.doesMaterialListContainMaterialThatDissolvesInWater:629-641} 是**遍历整张表**，故这里保留全部项。
	 * 数据源与口径同 {@link #portMaterialName()}（{@code port_to_r196_ids.tsv} 优先，缺项回退
	 * {@code r196_item_materials.tsv} / {@code r196_block_props.tsv}）。
	 */
	private static Map<String, java.util.List<String>> portMaterialList() {
		Map<String, java.util.List<String>> cached = PORT_MATERIAL_LIST;

		if (cached != null) {
			return cached;
		}

		synchronized (MiteItemDissolve.class) {
			if (PORT_MATERIAL_LIST != null) {
				return PORT_MATERIAL_LIST;
			}

			Map<Integer, java.util.List<String>> itemMaterials = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/r196_item_materials.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 5 || !"item".equals(p[0].trim())) {
					return;
				}

				int id;
				try {
					id = Integer.parseInt(p[1].trim());
				} catch (NumberFormatException e) {
					return;
				}

				String materials = p[4].trim();

				if (!materials.isEmpty()) {
					java.util.List<String> list = new java.util.ArrayList<>();

					for (String m : materials.split(",")) {
						String t = m.trim();

						if (!t.isEmpty()) {
							list.add(t);
						}
					}

					itemMaterials.put(id, java.util.List.copyOf(list));
				}
			});

			Map<Integer, String> blockField = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/r196_block_props.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 3 || !p[2].trim().startsWith("akc.")) {
					return;
				}

				try {
					blockField.put(Integer.parseInt(p[0].trim()), p[2].trim().substring(4));
				} catch (NumberFormatException e) {
					// skip
				}
			});

			Map<String, java.util.List<String>> map = new java.util.HashMap<>();
			forEachLine("/data/mite/reference/port_to_r196_ids.tsv", line -> {
				String[] p = line.split("\t", -1);

				if (p.length < 5) {
					return;
				}

				String field = p[4].trim();
				java.util.List<String> list = null;
				if ("item".equals(p[1].trim())) {
					try { list = itemMaterials.get(Integer.parseInt(p[2].trim())); }
					catch (NumberFormatException ignored) { return; }
				}

				if (list != null && !list.isEmpty()) {
					// yc.materials: a primary-material crosswalk must not erase secondary wood/leather.
				} else if (field.startsWith("akc.")) {
					String f = field.substring(4);
					list = java.util.List.of(FIELD_NAME.getOrDefault(f, f));
				} else {
					String kind = p[1].trim();

					try {
						int rid = Integer.parseInt(p[2].trim());

						if ("item".equals(kind)) {
							list = itemMaterials.get(rid);
						} else if ("block".equals(kind)) {
							String bf = blockField.get(rid);

							if (bf != null) {
								list = java.util.List.of(FIELD_NAME.getOrDefault(bf, bf));
							}
						}
					} catch (NumberFormatException e) {
						return;
					}
				}

				if (list != null && !list.isEmpty()) {
					map.putIfAbsent(p[0], list);
				}
			});

			PORT_MATERIAL_LIST = map;
			return map;
		}
	}

	/**
	 * 端口 item id → canonical {@code ye.materials}（只读入口；{@code MiteRepairMaterial} 复用同一张表）。
	 *
	 * <p><b>为什么需要它</b>：R196 的修复材质来自 {@code yc.getMaterialForDurability():963-965}
	 * （默认 {@code getExclusiveMaterial():1514-1524}，多材质返回 null）与各类覆写
	 * （工具 {@code xj:14-19} 有木柄时把 wood 追加到清单末位、钓竿 {@code xv:114-125} 返回钩材质），
	 * **不是**按物品名做字符串匹配。端口若用名字模式推导，同一声明 id 的不同别名（例如
	 * {@code minecraft:silver_nugget} 与 {@code mite:silver_nugget}）会得出不同材质。
	 *
	 * @param id 端口物品 id；为 {@code null} 或未登记时返回不可变空表，调用方据此判 UNKNOWN（不进任何集合）
	 */
	public static java.util.List<String> portMaterials(Identifier id) {
		if (id == null) {
			return java.util.List.of();
		}

		java.util.List<String> list = portMaterialList().get(id.toString());
		return list == null ? java.util.List.of() : list;
	}

	/**
	 * R196 {@code yc.isDissolvedByWater()}（{@code yc.java}：{@code akc.doesMaterialListContainMaterialThatDissolvesInWater(this.materials)}）。
	 *
	 * <p><b>口径</b>：这是**物品侧**谓词——判据是「该物品的**材质清单里任一项**带 {@code dissolvesInWater()} 标志」，
	 * 不是「端口里我们的材质白名单」。canonical 带该标志的材质只有 4 个（{@code akc:63 'snow'}、{@code :64 'crafted_snow'}、
	 * {@code :94 'sugar'}、{@code :96 'flour'}），本类只**引用这 4 个 canonical 材质名**，物品到材质的对应仍走 canonical 数据表
	 * （{@code r196_item_materials.tsv} 的**完整** materials 列，含多材质项）。
	 */
	public static boolean isDissolvedByWater(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		java.util.List<String> materials = portMaterialList().get(id.toString());

		if (materials == null) {
			return false; // 无材质数据 ⇒ 不溶解（与 isHarmedBy 同口径，登记）
		}

		for (String material : materials) {
			if (DISSOLVES_IN_WATER.contains(material)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * canonical {@code ItemVessel.java:61-63} 的 {@code canContentsDouseFire()} = 内容物材质带 {@code canDouseFire()}。
	 *
	 * <p><b>口径</b>：canonical 判的是**内容物**材质，但容器本体材质（{@code akc.d} wood、各金属）都不带该标志，
	 * 而 {@code ItemVessel.java:6-19} 的构造把内容物材质加进了同一张 {@code materials} 表，故对本端口所有容器族
	 * 「清单里任一项带标志」与「内容物带标志」等价。数据源同 {@link #isDissolvedByWater}。
	 *
	 * <p>See {@link MiteMaterialProperties#canDouseFire(String)} for the complete material set.
	 */
	public static boolean canContentsDouseFire(ItemStack stack) {
		return canDouseFire(stack);
	}

	/**
	 * canonical {@code ss.spentTickInWater:279-282} 的谓词 {@code item.hasMaterial(akc.h, true)}。
	 *
	 * <p><b>口径</b>：{@code yc.java:1134-1146} 的 {@code exclusively = true} 分支要求材质清单
	 * <b>非空且每一项都等于</b>该材质（任何一项不同即 false），这里只认 {@code akc.h}
	 * （{@code akc.java:48 'water'}，即 {@code new akb("water", ake.n).n().setDrinkable()}）。
	 * 材质来源与 {@link #isDissolvedByWater} 同一套数据（{@code r196_item_materials.tsv} 的完整清单）。
	 *
	 * <p>canonical 里材质清单恰为 {@code {water}} 的物品只有 {@code yc.java:114 br}
	 * （{@code ghastTear}，id 114，见 {@code r196_item_materials.tsv:97}）；容器族一律两材质
	 * （{@code iron,water} / {@code copper,water} / {@code wood,water} / {@code wood,milk} …），
	 * 故永不命中——与 canonical 的 if/else 链一致：容器先走 {@code ss:265-278} 的两支。
	 */
	public static boolean isExclusivelyWaterMaterial(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		java.util.List<String> materials = portMaterialList().get(id.toString());

		if (materials == null || materials.isEmpty()) {
			return false; // yc:1135：materials.size() == 0 ⇒ false
		}

		for (String material : materials) {
			if (!"water".equals(material)) {
				return false; // yc:1139-1146：exclusively ⇒ 每一项都必须相等
			}
		}

		return true;
	}

	/**
	 * canonical {@code ss.spentTickInWater:283-289}（O-243 第 1 条「遇水溶解」半）。
	 *
	 * <pre>
	 * } else if (this.onServer() &amp;&amp; item.isDissolvedByWater() &amp;&amp; !this.M &amp;&amp; this.ac % 20 == 0) {
	 *    this.attackEntityFrom(new Damage(nb.melt, 1.0F));
	 *    if (this.M) {
	 *       this.entityFX(EnumEntityFX.item_vanish);
	 *    }
	 * }
	 * </pre>
	 *
	 * <p>{@code ac} = 全局实体年龄（{@code abw:2514/2678} 每 tick {@code ++}）= 现代 {@code tickCount}；
	 * {@code !this.M} = 现代 {@code !isRemoved()}；{@code nb.melt} = {@link MiteDamageSources#melt}；
	 * 物品生命仍是 5（{@code ss:4 private int d = 5}，现代 {@code ItemEntity.health} 同为 5）⇒ 5 秒化掉。
	 */
	public static void tickInWater(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.item.ItemEntity item) {
		if (item.isRemoved()) {                       // `!this.M`
			return;
		}

		ItemStack stack = item.getItem();

		if (stack.isEmpty()) {
			return;
		}

		// ss:279-282：容器分支之外的 else-if，**先于**溶解支（两条互斥）。
		// nn.x()（nn:174-183）不是"熄火"，而是 M = true 的静默丢弃：无掉落、无死亡特效、无音效；
		// 现代等价物就是 ItemEntity.discard()（Entity.discard() → remove(DISCARDED)）。
		if (isExclusivelyWaterMaterial(stack)) {
			item.discard();
			return;
		}

		if (!isDissolvedByWater(stack)) {             // `item.isDissolvedByWater()`
			return;
		}

		if (item.tickCount % 20 != 0) {               // `this.ac % 20 == 0`
			return;
		}

		item.hurtServer(level, MiteDamageSources.melt(level), 1.0F);

		if (item.isRemoved()) {                       // `if (this.M)`
			vanishFx(level, item);                    // `entityFX(EnumEntityFX.item_vanish)`
		}
	}

	/** yc:1715-1720/akc:589-626: any constituent can be harmed; ye:1292 exempts lapis subtype. */
	public static boolean isHarmedBy(ItemStack stack, boolean acidic) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		if (acidic && stack.is(net.minecraft.world.item.Items.LAPIS_LAZULI)) return false;
		java.util.List<String> materials = portMaterialList().get(id.toString());
		if (materials == null) return false;
		for (String material : materials) {
			if (acidic ? !ACID_IMMUNE.contains(material) : PEPSIN.contains(material)) return true;
		}
		return false;
	}

	/**
	 * {@code akc.java:30 / :35 / :49} —— R196 全库**只有三个**材质 {@code setHarmedByLava(false)}：
	 * {@code adamantium}（{@code akc:30}）、{@code netherrack}（{@code akc:35}，端口 {@code minecraft:netherrack}
	 * 经 {@code r196_block_props.tsv} 落到 {@code akc.netherrack}）、{@code lava}（{@code akc:49}，{@code akc.i}）。
	 * 其余材质沿用字段默认 {@code is_harmed_by_lava = true}（{@code akc:129}）。
	 */
	private static final Set<String> LAVA_IMMUNE = Set.of("adamantium", "netherrack", "lava");

	/**
	 * canonical {@code ss.isHarmedByLava():792-795} → {@code ye.isHarmedByLava():1108-1109} →
	 * {@code yc.isHarmedByLava():1501-1502} → {@code akc.doesMaterialListContainMaterialThatIsHarmedByLava():584-597}。
	 *
	 * <p><b>口径</b>：**任一**材质 {@code isHarmedByLava()} 即 true（canonical 是 any-match，不是 all-match）。
	 *
	 * <p><b>无材质数据时返回 true（登记，与 {@link #isHarmedBy}/{@link #isDissolvedByWater} 相反）</b>：
	 * canonical 里每个 {@code yc} 都有材质，{@code akc:589-591} 的「空清单报错 + false」是给编码错误用的
	 * 死支；端口「无数据」不等于「清单为空」，而是「尚未登记该物品」。而材质字段默认是
	 * {@code is_harmed_by_lava = true}（{@code akc:129}），且 canonical 除三材质外**一律**销毁 ——
	 * 若把未登记物判成免疫，岩浆里会永久堆积物品实体（比 canonical 与旧端口都更糟）。
	 */
	public static boolean isHarmedByLava(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		java.util.List<String> materials = portMaterialList().get(id.toString());

		if (materials == null || materials.isEmpty()) {
			return true; // 未登记 ⇒ 按 akc:129 字段默认「受岩浆伤害」处理（登记，见上）
		}

		for (String material : materials) {
			if (isHarmedByLava(material)) {
				return true;
			}
		}

		return false;
	}

	/** canonical {@code akc.isHarmedByLava():262-264}：材质级谓词（默认 true，只有 {@link #LAVA_IMMUNE} 三项 false）。 */
	public static boolean isHarmedByLava(String material) {
		return material != null && !LAVA_IMMUNE.contains(material);
	}

	/**
	 * canonical {@code yc.getItemProducedWhenDestroyed(ye, nb):1554-1556}（默认 {@code null}）的四个实现，
	 * 在**岩浆**伤害源下的取值：
	 * <ul>
	 *   <li>{@code yc:1554-1556} 默认 ⇒ {@code null}；</li>
	 *   <li>{@code xx:114-124}（食物）只在 {@code damage_source.m()}（火）时返回熟食，岩浆 ⇒ {@code null}；</li>
	 *   <li>{@code ws:80-83}（钓竿）只在 {@code damage_source == nb.pig_nibble} 时返回，岩浆 ⇒ {@code null}；</li>
	 *   <li>{@code ItemVessel:78-81}：{@code vessel_material.isHarmedBy(source) ? null : new ye(getEmptyVessel(), count)}。</li>
	 * </ul>
	 *
	 * <p><b>可达性</b>：岩浆下 {@code ItemVessel} 的非 null 支实际**不可达**——免疫岩浆的容器材质只有
	 * {@code adamantium}（{@code akc:30}），而「adamantium 容器 + 可灭火内容物」先走 {@code ss:299-304}
	 * 变空容器并 {@code return}；「adamantium 容器 + 石」走 {@code ss:307-309} 变成 adamantium **岩浆桶**
	 * （{@code adamantium}+{@code lava} 双免疫）⇒ 永不销毁。此处仍按 canonical 写出该支以便逐条对照。
	 *
	 * @return 销毁后的替换物；{@link ItemStack#EMPTY} 表示 canonical 的 {@code null}（无产出）
	 */
	public static ItemStack itemProducedWhenDestroyed(ItemStack stack) {
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}

		MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(stack.getItem());

		if (metal != null) {
			// ItemVessel:78-81：vessel_material = EnumEquipmentMaterial（name 即材质名，端口 textureName()）
			if (isHarmedByLava(metal.textureName())) {
				return ItemStack.EMPTY;
			}

			Item empty = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY);

			return empty == null ? ItemStack.EMPTY : new ItemStack(empty, stack.getCount());
		}

		// 碗族（ItemBowl）的 vessel_material = wood（akc.d）⇒ isHarmedBy(lava) = true ⇒ null
		return ItemStack.EMPTY;
	}

	/**
	 * canonical {@code ss.destroyItem(nb):322-353} + {@code nn.spentTickInLava():276-289} 的**岩浆销毁整段**：
	 *
	 * <pre>
	 * ss:327  ye item_stack = this.d().b().getItemProducedWhenDestroyed(this.d(), damage_source);
	 * ss:328  if (item_stack == null) { this.x(); }                  // 静默丢弃：无掉落、无死亡音效
	 * ss:331  else if (!this.q.I) {
	 * ss:337     if (damage_source.isLavaDamage()) {
	 * ss:338        if (this.canDouseFire()) this.causeQuenchEffect();
	 * ss:341        this.entityFX(EnumEntityFX.burned_up_in_lava);
	 * ss:345  this.a(item_stack);                                    // setItem
	 * nn:279  if (this.M && !this.q.I) {
	 * nn:280     if (this.canDouseFire()) this.causeQuenchEffect();
	 * nn:284     this.entityFX(EnumEntityFX.burned_up_in_lava);
	 * </pre>
	 *
	 * <p>顺序：**先** {@code steam_with_hiss}（仅当该物品 {@code canDouseFire()}）**再** {@code burned_up_in_lava}，
	 * 然后才是「丢弃」或「换成产出物」。无产出支的丢弃用 {@link net.minecraft.world.entity.Entity#discard()}，
	 * 即 {@code nn.x():174-183} 的现代等价物（{@code M = true} 的静默移除，见 {@link #tickInWater}）。
	 *
	 * <p>特效走 {@link MiteR196EntityFxPayload}（kind {@link MiteR196EntityFxClientFX#BURNED_UP_IN_LAVA}）：
	 * canonical 由客户端 {@code bcw.handleEntityFX:1787-1789} 解释成 {@code spawnSmokeParticles(10)} +
	 * {@code "random.fizz" 0.4F / 2.0F + nextFloat() * 0.4F}，音高随机在**客户端**抽取，服务端不得消耗随机。
	 */
	public static void destroyInLava(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.item.ItemEntity item) {
		if (item.isRemoved() || level.isClientSide()) {
			return;
		}

		ItemStack stack = item.getItem();
		ItemStack product = itemProducedWhenDestroyed(stack);

		if (canContentsDouseFire(stack)) {            // ss:338 / nn:280：this.canDouseFire()
			MiteEntityFX.steamWithHiss(level, item);  // causeQuenchEffect() → steam_with_hiss（bcw:1779-1781）
		}

		MiteR196EntityFxPayload.send(level, item, MiteR196EntityFxClientFX.BURNED_UP_IN_LAVA); // ss:341 / nn:284

		if (product.isEmpty()) {                      // ss:328-329 this.x()
			item.discard();
			return;
		}

		item.setItem(product);                        // ss:345
	}

	/**
	 * canonical {@code ud.takeDamage(ye item_stack, nb damage_source, float amount)}（{@code ud.java:1020-1072}）：
	 * 玩家背包/护甲里的一次「手持物受伤」结算。
	 *
	 * <p>调用方：{@code MiteGelatinousCube.mite$onMeleeAttacked}（{@code R196MeleeAttacked} 的覆写，
	 * 对应 canonical {@code EntityGelatinousCube.java:421-430} 的
	 * {@code player.bn.takeDamage(player.getHeldItemStack(), this.getDamageTypeVsItems(),
	 * this.getAttackStrengthMultiplierForType())}）。canonical 由 {@code uf:1224} 在每次近战命中后调用一次，
	 * 与是否造成伤害无关；接口调用点归 {@code PlayerAttackMixin}，本方法只结算「这一次受伤」，
	 * 不再扣血、不播特效（{@code steam_with_hiss} 由调用方在返回 true 时触发）。
	 *
	 * <p>逐行对应：
	 * <ol>
	 *   <li>{@code ud:1021-1024} 客户端调用 → false；</li>
	 *   <li>{@code ud:1026-1028} 创造模式（{@code inCreativeMode}）→ false；</li>
	 *   <li>{@code ud:1030-1036} pepsin/acid 材质门 → 未命中 false；</li>
	 *   <li>{@code ud:1038-1042} 主背包 + 装备槽按实例定位 → 找不到 false；</li>
	 *   <li>{@code ud:1044-1054} 可损耐久 → {@code getScaledDamage} 后扣耐久，摧毁则清槽，返回是否真的受伤；</li>
	 *   <li>{@code ud:1055-1068} 不可损耐久 → 玩家随机 {@code nextFloat() * 10 < amount} 才扣数量，归零清槽。</li>
	 * </ol>
	 *
	 * <p><b>登记（近似）</b>：① {@code ye.getScaledDamage}（{@code yc:1701-1709}）在端口以
	 * {@link #scaledCubeDamage} 取数量级（工具 ×100，其余按 1）；② canonical 的耐久层是
	 * {@code ye.tryDamageItem}（{@code ye:268-298}，附魔 unbreaking 用 {@code new Random()}），
	 * 端口改用 {@code ItemStack.hurtAndBreak}（宿主随机 + 附魔），属物品伤害层的既有已知差异；
	 * ③ {@code ud:1061-1066} 的容器回收（{@code ye.u()/t()}，碗/桶）在现代无逐栈容器物 API，未接；
	 * ④ {@code q.tryRemoveFromWorldUniques} 现代无对应登记表，未接。
	 */
	public static boolean takeDamageFromCube(Player player, ItemStack stack, boolean acidic, int amount) {
		if (player == null || stack == null || stack.isEmpty()) {
			return false;
		}

		if (player.level().isClientSide()) {
			return false;
		}

		if (player.hasInfiniteMaterials()) {
			return false;
		}

		if (!isHarmedBy(stack, acidic)) {
			return false;
		}

		Inventory inventory = player.getInventory();
		int slot = slotIndexFor(inventory, stack);

		if (slot < 0) {
			return false;
		}

		if (stack.isDamageableItem()) {
			int before = stack.getDamageValue();
			int scaled = scaledCubeDamage(stack, amount);

			if (scaled <= 0 || !(player.level() instanceof ServerLevel level)) {
				return false;
			}

			stack.hurtAndBreak(scaled, level, null, broken -> {
			});

			boolean destroyed = stack.isEmpty();

			if (destroyed) {
				inventory.setItem(slot, ItemStack.EMPTY);
			}

			return destroyed || stack.getDamageValue() != before;
		}

		if (player.getRandom().nextFloat() * 10.0F >= amount) {
			return false;
		}

		int remaining = stack.getCount() - 1;
		Item vesselItem = stack.getItem();

		if (remaining < 1) {
			inventory.setItem(slot, ItemStack.EMPTY);
		} else {
			stack.setCount(remaining);
		}

		// A-256：canonical ud:1061-1066 —— 扣减成功后，若该物品是「容器物」（yc.u()），取其空容器（yc.t()）；
		// 空容器本身不受该伤害源伤害（!container.isHarmedBy(source)）时，addItemStackToInventoryOrDropIt 交付一个。
		// 端口映射：金属桶族（MiteMetalBuckets.itemFor(metal, EMPTY)，含原版 iron water/lava/milk bucket 与
		// 古金属桶）与碗族（MiteBowlItem → 空碗 MiteFoods.miteBowl，= ItemBowl.getEmptyVessel）。
		Item emptyVessel = emptyVesselFor(vesselItem);

		if (emptyVessel != null) {
			ItemStack container = new ItemStack(emptyVessel);

			if (!isHarmedBy(container, acidic)) {
				// addItemStackToInventoryOrDropIt：先入包，失败则原地丢出（canonical 给的是掉落物路径）。
				if (!inventory.add(container)) {
					player.drop(container, false, net.minecraft.util.Prediction.SERVER_ONLY);
				}
			}
		}

		return true;
	}

	/** canonical {@code yc.u()/yc.t()}（ItemVessel:60-81）：容器物 → 同材质空容器；非容器返回 {@code null}。 */
	private static Item emptyVesselFor(Item item) {
		if (item == null) {
			return null;
		}

		MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(item);

		if (metal != null) {
			Item empty = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY);
			return empty == null || empty == item ? null : empty;
		}

		if (item instanceof MiteBowlItem && MiteFoods.miteBowl != null && item != MiteFoods.miteBowl) {
			return MiteFoods.miteBowl;
		}
		// Filled food/milk bowls use plain Item carriers; their canonical vessel is
		// already registered as the crafting remainder, rather than by Java subtype.
		if (item.getCraftingRemainder() != null && MiteFoods.miteBowl != null
				&& item.getCraftingRemainder().create().is(MiteFoods.miteBowl)) return MiteFoods.miteBowl;
		var remainder = item.components().get(net.minecraft.core.component.DataComponents.USE_REMAINDER);
		if (remainder != null && MiteFoods.miteBowl != null && remainder.convertInto().create().is(MiteFoods.miteBowl))
			return MiteFoods.miteBowl;

		return null;
	}

	private static int scaledCubeDamage(ItemStack stack, int amount) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);

		if (tool != null) {
			return amount * 100;
		}

		return amount;
	}

	private static int slotIndexFor(Inventory inventory, ItemStack stack) {
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot) == stack) {
				return slot;
			}
		}

		return -1;
	}

	/**
	 * R196 {@code EntityGelatinousCube.c():380-412}（每 20 tick）：对 {@code self} 包围盒内的物品实体施加
	 * {@code Damage(pepsin/acid, 1.0F)}——可损伤物按 {@code ss:392-413} 扣耐久（工具 {@code xj} 为
	 * {@code amount*20*5=100}，其它 {@code amount=1}）；非可损伤物按物品生命 {@code ss.d}（缺省 5）逐次扣 1，
	 * 归零销毁 {@code ss:464-496}。拾取延迟 {@code < 60} 时抬到 60（{@code :386-388}）。
	 *
	 * <p>抽为静态以便 `MiteGelatinousCube`（MITE 族）与原版史莱姆 `ts`（{@code R196AbstractCubeMobMixin}）复用。
	 * 登记：拾取延迟无读取接口统一置 60；拆分件的 age 不拷；碗类内容物转换未接；FX 近似。
	 *
	 * <p><b>时序（canonical）</b>：{@code EntityGelatinousCube.c():329} 的门是
	 * {@code getTicksExistedWithOffset() % 20 == 0}，即 {@code (ticks_existed + entity_id * 47) % 20}（{@code nn:308-310}）
	 * ——**按实体 id 错相**，不是全局 {@code tickCount % 20}。
	 *
	 * @return R196 {@code c():404-407} 的 {@code refresh_counter}——本回合是否存在
	 *         「被负面作用但未被销毁」的物品（供 {@code setItemFeedingCountdown(20)}）
	 */
	public static boolean dissolveItems(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Mob self, boolean acidic) {
		// canonical EntityGelatinousCube.c():329 + nn:308-310：getTicksExistedWithOffset() % 20 == 0。
		// 登记：R196 entity_id 自 0 起（nn:97 `this.k = b++`），现代 getId() 自 1 起 ⇒ 相位整体差 47%20=7 tick（分布不变）。
		if ((self.tickCount + self.getId() * 47) % 20 != 0) {
			return false;
		}

		boolean refreshCounter = false;

		for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(
				net.minecraft.world.entity.item.ItemEntity.class, self.getBoundingBox())) {
			ItemStack stack = item.getItem();

			if (stack.isEmpty()) {
				continue;
			}

			// canonical EntityGelatinousCube.c():386-388：**仅当**当前拾取延迟 < 60 才抬到 60
			//（32767 无限延迟等更长的冷却不得被缩短；现代无 getter ⇒ 由只读 accessor 读取）。
			if (((ItemEntityPickupDelayAccessor) item).mite$getPickupDelay() < 60) {
				item.setPickUpDelay(60);
			}

			// EntityGelatinousCube.c():390-402：**非空容器**内容物转换（先于损伤判定、不按 isHarmedBy 过滤）。
			if (convertVesselContents(level, self, item)) {
				stack = item.getItem();
			}

			if (!isHarmedBy(stack, acidic)) {
				continue;
			}

			if (stack.isDamageableItem()) {
				int previousDamage = stack.getDamageValue();
				if (MiteItemEntityDurability.apply(level, item, 1.0F)) {
					item.discard();
					dissolveFx(level, item, acidic);
				} else if (item.getItem().getDamageValue() > previousDamage) {
					vanishFx(level, item);
					refreshCounter = true; // entityWasNegativelyAffectedButNotDestroyed
				}
			} else {
				// ss:464-466: acid/pepsin and ordinary damage consume the same Health field.
				var healthAccess = (com.mite.mixin.ItemEntityHealthAccessor) (Object) item;
				int health = healthAccess.mite$getHealth() - 1;
				healthAccess.mite$setHealth(health);

				if (health <= 0) {
					{
						// ss:482-486 applies to pepsin as well as acid: only the contents perish.
						Item empty = acidic ? acidEmptyVessel(stack) : emptyVesselFor(stack.getItem());
						if (empty != null && isHarmedBy(new ItemStack(empty), acidic)) empty = null;
						if (empty != null) {
							convertItem(item, empty);
							refreshCounter = true;
							continue;
						}
					}

					item.discard();
					dissolveFx(level, item, acidic); // ss:469-471：acid → smoke_and_steam_with_hiss
				} else {
					vanishFx(level, item); // ss:472-473：item_vanish
					refreshCounter = true;
				}
			}
		}

		return refreshCounter;
	}

	/**
	 * canonical {@code EntityGelatinousCube.c():390-402}（**石桶的 R196 产出路径之一**）：
	 * 包围盒内**非空**容器物品 ——
	 * <ul>
	 *   <li>内容 = {@code akc.i}（岩浆）⇒ 立方体受 {@code Damage(nb.c, 5.0F)}（{@code nb.c} = "lava"，{@code nb:4}）
	 *       + {@code blockFX(EnumBlockFX.smoke_and_steam)} + {@code convertItem(getPeerForContents(akc.stone))}
	 *       ⇒ **岩浆桶 → 同材质石桶**（{@code wr:340-352}）；</li>
	 *   <li>内容 = {@code akc.h}（水）⇒ {@code convertItem(getEmptyVessel())} ⇒ **水桶 → 同材质空桶**。</li>
	 * </ul>
	 * 覆盖端口全部「非空桶」：{@link MiteAncientMetalBucket}（古金属 + 铜/银/金/秘银/艾德曼）与
	 * **原版铁桶**（{@code yc:66-68/76} = {@code minecraft:water_bucket/lava_bucket/milk_bucket}，经
	 * {@link MiteMetalBuckets#itemFor} 映射回 {@link MiteBucketMetal#IRON}）。
	 */
	private static boolean convertVesselContents(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Mob self, net.minecraft.world.entity.item.ItemEntity item) {
		Item held = item.getItem().getItem();
		if (held == MiteFoods.waterBowl && MiteFoods.miteBowl != null) {
			convertItem(item, MiteFoods.miteBowl); // ItemBowl: water -> empty bowl before pepsin damage
			return true;
		}

		MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(held);
		MiteAncientMetalBucket.Content content = MiteAncientMetalBucket.contentOf(held);

		if (metal == null || content == null || content == MiteAncientMetalBucket.Content.EMPTY) {
			return false;
		}

		if (content == MiteAncientMetalBucket.Content.LAVA) {                       // akc.i
			Item stone = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.STONE);

			if (stone == null || stone == held) {
				return false;
			}

			self.hurtServer(level, level.damageSources().lava(), 5.0F);             // nb.c = "lava"
			MiteAncientMetalBucket.smokeAndSteamFX(level, item.blockPosition());    // EnumBlockFX.smoke_and_steam
			convertItem(item, stone);
			return true;
		}

		if (content == MiteAncientMetalBucket.Content.WATER) {                      // akc.h
			Item empty = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY);

			if (empty == null || empty == held) {
				return false;
			}

			convertItem(item, empty);
			return true;
		}

		return false;                                                              // 牛奶/石：canonical 无此分支
	}

	/**
	 * ss:482-486 / ItemVessel:78-81：酸伤害归零时，若容器材质不受酸伤害，换成同材质空容器。
	 * 水/岩浆内容物在此前的容器内容转换分支处理；这里覆盖剩余的非空免疫容器（例如 gold milk bucket）。
	 */
	private static Item acidEmptyVessel(ItemStack stack) {
		MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(stack.getItem());
		if (metal == null || !ACID_IMMUNE.contains(metal.textureName())) {
			return null;
		}

		Item empty = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY);
		return empty == null || empty == stack.getItem() ? null : empty;
	}

	/** canonical {@code ss.convertItem(yc):241-259}：整叠换成同数量新物；超过其堆叠上限的余量拆为多个物品实体（沿用速度/拾取延迟）。 */
	private static void convertItem(net.minecraft.world.entity.item.ItemEntity item, Item newItem) {
		net.minecraft.world.level.Level level = item.level();
		int count = item.getItem().getCount();
		item.setItem(new ItemStack(newItem, count));
		((com.mite.mixin.ItemEntityHealthAccessor) (Object) item).mite$setHealth(5); // ss.convertItem -> ItemEntity.setItem resets d=5
		int max = new ItemStack(newItem).getMaxStackSize();

		while (item.getItem().getCount() > max) {
			int split = Math.min(item.getItem().getCount() - max, max);
			net.minecraft.world.entity.item.ItemEntity extra = new net.minecraft.world.entity.item.ItemEntity(
					level, item.getX(), item.getY(), item.getZ(), new ItemStack(newItem, split));
			extra.setDeltaMovement(item.getDeltaMovement());
			// canonical ss.convertItem:251-253：拆分件**拷父体当前 b**（本回合已 ≥60，或原样保留更长值）。
			extra.setPickUpDelay(((ItemEntityPickupDelayAccessor) item).mite$getPickupDelay());
			level.addFreshEntity(extra);
			item.getItem().shrink(split);
		}
	}

	/**
	 * canonical {@code bcw.handleEntityFX:1779-1781/1794-1797}：
	 * pepsin ⇒ {@code steam_with_hiss}（5/10×explode + fizz 0.7 / 1.6±0.4）；
	 * acid ⇒ {@code smoke_and_steam_with_hiss}（6×largesmoke + 6×explode + fizz 0.5 / 2.6±0.8）。
	 *
	 * <p><b>第45批 A-188 修正</b>：旧实现自造 8 颗近似粒子 + {@code FIRE_EXTINGUISH} 固定音高；
	 * 现按 canonical 走 {@link MiteR196EntityFxPayload}，由客户端 {@link MiteR196EntityFxClientFX} 逐颗抽取
	 * （实体 RNG 高斯 + 连接 RNG 音高），服务端不抽随机数。
	 */
	private static void dissolveFx(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.item.ItemEntity item, boolean acidic) {
		MiteR196EntityFxPayload.send(level, item, acidic
				? MiteR196EntityFxClientFX.SMOKE_AND_STEAM_WITH_HISS
				: MiteR196EntityFxClientFX.STEAM_WITH_HISS);
	}

	/** R196 {@code EnumEntityFX.item_vanish}（近似：小簇蒸汽粒子）。 */
	static void vanishFx(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.item.ItemEntity item) {
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
				item.getX(), item.getY() + 0.2, item.getZ(), 2, 0.1, 0.1, 0.1, 0.01);
	}
	/**
	 * canonical {@code ss:393-398}：{@code scaled = damage.getAmount() * 20 * 5}（=100）；
	 * {@code item instanceof wh}（护甲）再乘 {@code yc.ag.getMaxDamage(average) / yc.s.getMaxDamage(average)}；
	 * 否则非 {@code xj}（工具）时回落为 {@code damage.getAmount()}（=1）。
	 *
	 * <p>比值推导（{@code wh.getMultipliedDurability:32-38} = 部件数 × 材质耐久 ×（非链甲再 ×2），
	 * {@code zl.getNumComponentsForDurability:24-26} = 2）：铁胸甲 8×8×2 = 128、铁剑 2×8×2 = 32 ⇒ **4.0**。
	 * 旧实现只分「工具 100 / 其余 1」，护甲落入 1，抗腐蚀强度被放大约 400 倍（PORT-DISSOLVE-ARMOR-SCALE-O1）。
	 */
	private static final float ARMOR_DISSOLVE_SCALE = 4.0F;

	private static int dissolveDamageScale(ItemStack stack) {
		if (MiteArmor.ARMOR.containsValue(stack.getItem())) {
			return Math.round(100.0F * ARMOR_DISSOLVE_SCALE);
		}

		return MiteTools.TOOLS.containsValue(stack.getItem()) ? 100 : 1;
	}

}
