package com.mite.client;

import com.mite.mixin.client.R196CreativeTabIconAccessor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * R196 创造栏图标/背景（O-209 / O-214 / **O-222 惰性化**）。
 *
 * <p><b>为什么图标是"映射表"而不是 ItemStack</b>：26.3 的物品 DataComponentMap 在数据包加载前未绑定，
 * 任何"启动/生命周期事件"里构造 ItemStack 都会抛 {@code Components not bound yet}
 * （O-221/O-222 两次实机崩溃）。⇒ 本类**只保存 tab→Item 的静态对应**，真正的 ItemStack 由
 * {@link com.mite.mixin.client.R196CreativeTabIconOverlayMixin} 在 {@code CreativeModeTab.getIconItem()}
 * 被创造界面调用时才构造（`CreativeModeTab.java:57-63` 的缓存字段，此时组件已绑定）。
 *
 * <p>背景贴图仍走 accessor（只写 Identifier，不构造 ItemStack），可在客户端事件里安全执行。
 */
public final class MiteCreativeTabIcons {
	private MiteCreativeTabIcons() {
	}

	/** canonical {@code ww.java:10}：{@code .a("item_search.png")} ⇒ 1.6.4 {@code tab_item_search.png}。 */
	public static final Identifier TAB_ITEM_SEARCH = Identifier.fromNamespaceAndPath("mite",
			"textures/gui/container/creative_inventory/tab_item_search.png");

	/** canonical {@code ww.java:16}：{@code .a("inventory.png")} ⇒ 1.6.4 {@code tab_inventory.png}。 */
	public static final Identifier TAB_INVENTORY = Identifier.fromNamespaceAndPath("mite",
			"textures/gui/container/creative_inventory/tab_inventory.png");

	/**
	 * 复用页的 R196 代表物品（canonical {@code ww.java:41-47}）：food=Apple（`xg.java:8 yc.l`）、
	 * tools=Iron Axe（`xh.java:8 yc.j`）、combat=Iron Sword（`xi.java:8 yc.s`）。
	 * 其余页图标已与 R196 相同（Bricks/Redstone/Compass/Chest）或由 {@link com.mite.content.MiteCreativeTabs}
	 * 的 {@code Builder.icon(...)} 提供，返回 null 表示"不覆盖"。
	 */
	public static Item overrideFor(CreativeModeTab tab) {
		if (tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.FOOD_AND_DRINKS)) {
			return Items.APPLE;
		}

		if (tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
			return Items.IRON_AXE;
		}

		if (tab == BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.COMBAT)) {
			return Items.IRON_SWORD;
		}

		return null;
	}

	/**
	 * 背景贴图：**只对 search 应用**。
	 *
	 * <p>O-228：R196 的 `inventory.png`（1.6.4 物品栏页背景）与现代创造界面的「人物预览 + 装备槽」
	 * 坐标系不同 —— 现代在 `CreativeModeInventoryScreen.java:776-779` 按 `tab_items.png` 布局把人物画在
	 * `leftPos+73..105 / topPos+6..49`；套用 1.6.4 背景会把人物与预览框错开（董事长实机截图：右偏 + 黑框）。
	 * ⇒ 物品栏页**不覆盖**背景（回退现代默认 `tab_items.png`），此偏差登记在 F1-228 报告。
	 * 贴图文件仍保留（后续若整体移植 1.6.4 物品栏页布局再启用）。
	 */
	public static void apply() {
		setBackground(CreativeModeTabs.SEARCH, TAB_ITEM_SEARCH);
	}

	private static void setBackground(ResourceKey<CreativeModeTab> key, Identifier texture) {
		CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key);
		((R196CreativeTabIconAccessor) tab).mite$setBackgroundTexture(texture);
	}
}
