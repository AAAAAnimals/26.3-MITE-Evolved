package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code Item.canBeRenamed}（铁砧重命名门）。
 *
 * <p>canonical：默认 {@code yc.canBeRenamed:868-870} = {@code true}；**仅 4 处覆写为 false**：
 * <ul>
 *   <li>{@code ItemRunestone:20-23}（符文石，id 247/198 及 16 子类型）；</li>
 *   <li>{@code wn:16-19} = {@code yc.aN}(id 84)「书」({@code book_normal})；</li>
 *   <li>{@code zn:44-47} = {@code yc.bH}(id 130)「书与笔」({@code writingBook})；</li>
 *   <li>{@code zo:78-81} = {@code yc.bI}(id 131)「成书」({@code writtenBook})。</li>
 * </ul>
 * 消费点 {@code ye.canBeRenamed:618-619}＝{@code item.canBeRenamed()}；{@code ye.c(name):622-624} 在不可重命名时拒绝写入；
 * 铁砧界面 {@code awz:101-102/112/127} 据此禁用重命名框。
 *
 * <p>端口以物品**id**表达（R196 为「1 物品 + 16 子类型」，端口 runestone 展开为 {@code runestone_*_1..15}）。
 */
public final class MiteRenamable {
	private MiteRenamable() {
	}

	public static boolean isRenamable(ItemStack stack) {
		if (stack.isEmpty()) {
			return true;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return true;
		}

		String path = id.getPath();

		if (id.getNamespace().equals("minecraft")) {
			// R196 wn(id84 book) / zn(id130 writable_book) / zo(id131 written_book) canBeRenamed=false。
			return !(path.equals("book") || path.equals("writable_book") || path.equals("written_book"));
		}

		// R196 ItemRunestone canBeRenamed=false（端口 runestone_mithril[_n] / runestone_adamantium[_n]）。
		if (id.getNamespace().equals("mite") && path.startsWith("runestone_")) {
			return false;
		}

		return true;
	}
}
