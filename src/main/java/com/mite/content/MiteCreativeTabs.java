package com.mite.content;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.impl.creativetab.FabricCreativeModeTabImpl;
import net.fabricmc.fabric.mixin.creativetab.CreativeModeTabAccessor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * R196 创造栏 12 页结构（工单 O-207 · SC-04 批次 1；方案 = O-206 路线 A）。
 *
 * <p><b>canonical</b>：{@code ww.java:4-16} 12 个固定页 + {@code :76-82} 两行各 6 位
 * （{@code k() = idx % 6}、{@code l() = idx < 6}）；页图标 = 该页代表物品（{@code ww.java:41-47}，
 * 批次 2 落地）。页名/lang 键逐页一致（{@code itemGroup.buildingBlocks} … {@code itemGroup.inventory}）。
 *
 * <p><b>本批范围</b>：只建 5 个 R196 专属页（decorations/transportation/misc/brewing/materials）
 * + 把 12 页写成 {@code TOP,0..5} / {@code BOTTOM,0..5} 显式页位。**不注入物品、不改图标、不删注入**。
 *
 * <p><b>页位为何在客户端改写</b>：Fabric 在 {@code CreativeModeTabs.bootstrap} 末尾会给所有非原版页
 * 重新分配页位（{@code CreativeModeTabsMixin.paginateTabs}，page ≥ 1），并取消原版重复页位校验
 * （{@code deferDuplicateCheck}）。因此注册时只保证"存在且不崩"，R196 页位在客户端初始化后
 * 用 Fabric 的 {@code CreativeModeTabAccessor.setRow/setColumn} 覆盖写回。
 *
 * <p><b>4 个现代页去第 2 页（本批不删除）</b>：R196 12 页 + HOTBAR/OP_BLOCKS 已占满 6+6 两行，
 * 若把 COLORED_BLOCKS/NATURAL_BLOCKS/FUNCTIONAL_BLOCKS/SPAWN_EGGS 留在第 1 页会与 R196 页
 * 撞同一格（{@code CreativeModeInventoryScreen.getTabX:783-792} 只按 column 画）。本批把它们
 * {@code fabric_setPage(1)}（Fabric 的附加页），**页仍在、可翻页访问**；批次 3 物品重注入后再隐藏。
 */
public final class MiteCreativeTabs {
	private MiteCreativeTabs() {
	}

	public static final ResourceKey<CreativeModeTab> DECORATIONS = key("decorations");
	public static final ResourceKey<CreativeModeTab> TRANSPORTATION = key("transportation");
	public static final ResourceKey<CreativeModeTab> MISC = key("misc");
	public static final ResourceKey<CreativeModeTab> BREWING = key("brewing");
	public static final ResourceKey<CreativeModeTab> MATERIALS = key("materials");

	/** 5 个 R196 专属页（注册顺序 = canonical idx 1/3/4/9/10 的相对顺序）。 */
	private static final Map<ResourceKey<CreativeModeTab>, CreativeModeTab> R196_PAGES = new LinkedHashMap<>();

	/** 通用初始化（两端口一致）：注册 5 个空页；物品在批次 3 注入。 */
	public static void register() {
		// 图标 = canonical 代表物品（ww.java:41-47 d()/e()，批次 2）
		registerPage(DECORATIONS, "itemGroup.decorations",
				() -> new ItemStack(MiteBlocks.flower("rose")));              // xb.java:8 aqz.aj（BlockFlowerMulti meta 0 = rose）
		registerPage(TRANSPORTATION, "itemGroup.transportation",
				() -> new ItemStack(Blocks.POWERED_RAIL));                    // xd.java:8 aqz.Y goldenRail
		registerPage(MISC, "itemGroup.misc",
				() -> new ItemStack(Items.LAVA_BUCKET));                      // xe.java:8 yc.bucketIronLava
		registerPage(BREWING, "itemGroup.brewing",
				() -> new ItemStack(Items.POTION));                           // wy.java:8 yc.bu
		registerPage(MATERIALS, "itemGroup.materials",
				() -> new ItemStack(Items.STICK));                            // wz.java:8 yc.F
	}

	private static ResourceKey<CreativeModeTab> key(String id) {
		return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath("mite", id));
	}

	private static void registerPage(ResourceKey<CreativeModeTab> key, String titleKey, Supplier<ItemStack> icon) {
		CreativeModeTab tab = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key,
				FabricCreativeModeTab.builder()
						.title(Component.translatable(titleKey))
						.icon(icon)
						.build());
		R196_PAGES.put(key, tab);
	}

	/** 批次 3c：R196 无对应页的 4 个现代页 ⇒ {@code shouldDisplay()} 返回 false（页签不显示）。 */

	/**
	 * 客户端页位（O-206 §1/§5）：R196 12 页 6+6，HOTBAR/OP_BLOCKS 占第 7 列；
	 * 4 个现代页移到 Fabric 附加页（page 1）。
	 */
	public static void applyLayout() {
		// 幂等：客户端初始化与 CLIENT_STARTED 各调一次，后者必须能覆盖 Fabric 的分页结果
		// （故不做"只应用一次"的闩锁）。

		// TOP,0..6（ww.java:5,6,7,8,9,10 + 现代 HOTBAR）
		// O-227：HOTBAR/OP_BLOCKS 不再属于可见布局 —— 它们被 isHiddenModernPage 隐藏，并由
		// MiteCreativeTabPositions 在读取期移到第 1 页；这里的 place 只是 Fabric 强制 page 0 时的字段值。
		place(CreativeModeTabs.BUILDING_BLOCKS, CreativeModeTab.Row.TOP, 0, 0);
		place(DECORATIONS, CreativeModeTab.Row.TOP, 1, 0);
		place(CreativeModeTabs.REDSTONE_BLOCKS, CreativeModeTab.Row.TOP, 2, 0);
		place(TRANSPORTATION, CreativeModeTab.Row.TOP, 3, 0);
		place(MISC, CreativeModeTab.Row.TOP, 4, 0);
		place(CreativeModeTabs.SEARCH, CreativeModeTab.Row.TOP, 5, 0);
		place(CreativeModeTabs.HOTBAR, CreativeModeTab.Row.TOP, 6, 0);

		// BOTTOM,0..6（ww.java:11..16 + 现代 OP_BLOCKS）
		place(CreativeModeTabs.FOOD_AND_DRINKS, CreativeModeTab.Row.BOTTOM, 0, 0);
		place(CreativeModeTabs.TOOLS_AND_UTILITIES, CreativeModeTab.Row.BOTTOM, 1, 0);
		place(CreativeModeTabs.COMBAT, CreativeModeTab.Row.BOTTOM, 2, 0);
		place(BREWING, CreativeModeTab.Row.BOTTOM, 3, 0);
		place(MATERIALS, CreativeModeTab.Row.BOTTOM, 4, 0);
		place(CreativeModeTabs.INVENTORY, CreativeModeTab.Row.BOTTOM, 5, 0);
		place(CreativeModeTabs.OP_BLOCKS, CreativeModeTab.Row.BOTTOM, 6, 0);

		// O-225：Fabric paginateTabs 会**强制 14 个原版页留在第 0 页**（`fabric_setPage(0)`，row/column 保留我们的），
		// 并把 `mite:*` 专属页统一挪到第 2 页。⇒ 第 2 页放不了原版页；5 个未隐藏的原版页必须占用
		// **被挪走的 5 个 mite 页留下的第 0 页空位**（TOP,1/3/4、BOTTOM,3/4），否则与已占位页撞 (row,column) 崩溃。
		// 已知偏差（登记）：5 个 mite 专属页会显示在第 2 页，不是 R196 的单页 6+6；后续单用客户端 mixin 接管位置。
		place(CreativeModeTabs.COLORED_BLOCKS, CreativeModeTab.Row.TOP, 1, 0);      // 隐藏
		place(CreativeModeTabs.NATURAL_BLOCKS, CreativeModeTab.Row.TOP, 3, 0);      // 隐藏
		place(CreativeModeTabs.FUNCTIONAL_BLOCKS, CreativeModeTab.Row.TOP, 4, 0);   // 隐藏
		place(CreativeModeTabs.INGREDIENTS, CreativeModeTab.Row.BOTTOM, 3, 0);      // 隐藏（R196 无此页）
		place(CreativeModeTabs.SPAWN_EGGS, CreativeModeTab.Row.BOTTOM, 4, 0);       // 隐藏
	}

	/**
	 * 批次 3c + O-225 + O-227：R196 无对应页的 **7 个**现代页 ⇒ {@code shouldDisplay()} 返回 false。
	 * 不注销注册项：搜索/配方等其它逻辑仍可看到它们。
	 */
	public static boolean isHiddenModernPage(CreativeModeTab tab) {
		return tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.COLORED_BLOCKS)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.NATURAL_BLOCKS)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.FUNCTIONAL_BLOCKS)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.INGREDIENTS)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.SPAWN_EGGS)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.HOTBAR)
				|| tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.OP_BLOCKS);
	}

	private static void place(ResourceKey<CreativeModeTab> key, CreativeModeTab.Row row, int column, int page) {
		place(BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key), row, column, page);
	}

	private static void place(CreativeModeTab tab, CreativeModeTab.Row row, int column, int page) {
		((CreativeModeTabAccessor) tab).setRow(row);
		((CreativeModeTabAccessor) tab).setColumn(column);
		((FabricCreativeModeTabImpl) tab).fabric_setPage(page);
	}
}
