package com.mite.client;

import com.mite.content.MiteCreativeTabs;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;

/**
 * O-226：创造栏位置的**读取期**接管（忠实恢复 R196 单页 6+6）。
 *
 * <p>机制（D-0103，字节码确证）：Fabric {@code CreativeModeTabsMixin.paginateTabs} 在
 * {@code buildAllTabContents} 内每次都会：
 * <ol>
 *   <li>把 14 个原版页强制 {@code fabric_setPage(0)}（row/column 保留我们的字段）；</li>
 *   <li>把非原版页（我们的 {@code mite:*} 5 页）重写到第 2 页并重设 row/column；</li>
 *   <li>用 **getter**（{@code row()} / {@code column()} / {@code fabric_getPage()}）建
 *       {@code (row,column,page)} 表，重复即抛 {@code IllegalArgumentException}。</li>
 * </ol>
 * ⇒ 单靠 {@code place(...)} 无法恢复 R196 布局；必须在 getter 上接管。
 *
 * <p><b>映射</b>：
 * <ul>
 *   <li>5 个 R196 专属页 → **第 0 页** R196 单页 6+6 的对应格（canonical {@code ww.java:5-16}）；</li>
 *   <li>5 个现代隐藏页 → **第 1 页**，并让出第 0 页的格子（它们不显示，只需要不与第 0 页撞位）；</li>
 *   <li>其它页 → 不接管（沿用字段，即 {@code applyLayout} 写好的 R196 位置）。</li>
 * </ul>
 * 这样第 0 页 = 12 个 R196 页 + HOTBAR(TOP,6) + OP_BLOCKS(BOTTOM,6)，共 14 个互不相同的
 * {@code (row,column)}；第 1 页 = 5 个隐藏页（各自唯一），不会触发重复位置异常。
 */
public final class MiteCreativeTabPositions {
	private MiteCreativeTabPositions() {
	}

	public record Position(CreativeModeTab.Row row, int column, int page) {
	}

	/** 返回 null 表示"不接管"，沿用 tab 自身的 row/column/page。 */
	public static Position of(CreativeModeTab tab) {
		// 第 0 页：R196 单页 6+6（ww.java:6,8,9,14,15）
		if (tab == tab(MiteCreativeTabs.DECORATIONS)) {
			return new Position(CreativeModeTab.Row.TOP, 1, 0);
		}

		if (tab == tab(MiteCreativeTabs.TRANSPORTATION)) {
			return new Position(CreativeModeTab.Row.TOP, 3, 0);
		}

		if (tab == tab(MiteCreativeTabs.MISC)) {
			return new Position(CreativeModeTab.Row.TOP, 4, 0);
		}

		if (tab == tab(MiteCreativeTabs.BREWING)) {
			return new Position(CreativeModeTab.Row.BOTTOM, 3, 0);
		}

		if (tab == tab(MiteCreativeTabs.MATERIALS)) {
			return new Position(CreativeModeTab.Row.BOTTOM, 4, 0);
		}

		// 第 1 页：7 个现代隐藏页让位（不显示；只需唯一且不与第 0 页撞位）
		if (tab == tab(CreativeModeTabs.COLORED_BLOCKS)) {
			return new Position(CreativeModeTab.Row.TOP, 0, 1);
		}

		if (tab == tab(CreativeModeTabs.NATURAL_BLOCKS)) {
			return new Position(CreativeModeTab.Row.TOP, 1, 1);
		}

		if (tab == tab(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
			return new Position(CreativeModeTab.Row.TOP, 2, 1);
		}

		if (tab == tab(CreativeModeTabs.HOTBAR)) {
			return new Position(CreativeModeTab.Row.TOP, 3, 1);
		}

		if (tab == tab(CreativeModeTabs.INGREDIENTS)) {
			return new Position(CreativeModeTab.Row.BOTTOM, 0, 1);
		}

		if (tab == tab(CreativeModeTabs.SPAWN_EGGS)) {
			return new Position(CreativeModeTab.Row.BOTTOM, 1, 1);
		}

		if (tab == tab(CreativeModeTabs.OP_BLOCKS)) {
			return new Position(CreativeModeTab.Row.BOTTOM, 2, 1);
		}

		return null;
	}

	private static CreativeModeTab tab(ResourceKey<CreativeModeTab> key) {
		return BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key);
	}
}
