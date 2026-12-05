package com.mite.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * R196 手持名（“MITE 样式显示名”）的端口等价（canonical {@code ye.getMITEStyleDisplayName:613-615}）。
 *
 * <pre>
 * standard_name = item.l(stack);                     // yc:872-873 = 译名(键 + ".name").trim()
 * return u() ? standard_name + " \"" + s() + "\"" : standard_name;   // u()/s() = NBT display.Name 键存在 / 其值
 * </pre>
 *
 * <p><b>现代适配禁令（已实证）</b>：现代 {@code ItemStack} 的 {@code getCustomName} **不止**读 {@code CUSTOM_NAME}，还会把
 * {@code WRITTEN_BOOK_CONTENT.title} 当自定义名回传 ⇒ 本类**显式**读 {@link DataComponents#CUSTOM_NAME}，
 * 其**调用**（前缀点）由守卫 {@code reject} 钉死。
 *
 * <p><b>逐族（§1.1）落地状态</b>：
 * <ul>
 *   <li><b>基类</b>：{@code item.l(stack)} = {@code translate(键 + ".name").trim()} ⇒ 端口用 {@code ItemStack.getItemName()}
 *       （= 描述 id 的译文，**不含**自定义名）+ {@code trim()}；</li>
 *   <li><b>成书</b>（canonical {@code zo:24-43}）：标题 {@code WRITTEN_BOOK_CONTENT.title}.trim()；
 *       **非** {@code ItemReferencedBook} 且非空 ⇒ 保证首尾双引号；**空标题 ⇒ 空串**（不回退物品默认名）；
 *       {@code MiteReferencedBookItem} 例外（只 trim、不补引号）；</li>
 *   <li><b>符文石</b>：canonical {@code ItemRunestone.l():16-18} 恒追加 {@code "魔法名"} ⇒ 端口**已由 lang 承载**
 *       （`runestone_*` 基名含 `"Nul"`、`_1.._15` 含各自魔法名，2026-10-14 B 窗批次三修正）⇒ {@code getItemName()} 即为忠实值，**不再**在显示层追加（否则双重追加）；</li>
 *   <li><b>工具台 / 刷怪蛋 / 头颅 / 药水</b>：canonical 各自覆写 {@code l()}（{@code zh:244-247} / {@code ze:12-23} /
 *       {@code zb:55-61} / {@code yp:191-209}）；端口**逐族键对照未完成** ⇒ 现以端口自身译文（{@code getItemName()}）表达，
 *       **登记为缺口**（不得冒称已完成；禁自造名）。</li>
 * </ul>
 */
public final class MiteItemStyleName {
	private MiteItemStyleName() {
	}

	/** canonical {@code ye:613-615}：标准名 + （{@code display.Name} 存在 ⇒ {@code " \"…\""}）。 */
	public static String displayName(ItemStack stack) {
		String standard = standardName(stack);

		if (stack.has(DataComponents.CUSTOM_NAME)) {
			net.minecraft.network.chat.Component custom = stack.get(DataComponents.CUSTOM_NAME);
			return standard + " \"" + (custom == null ? "" : custom.getString()) + "\"";
		}

		return standard;
	}

	/** canonical {@code ye:597-608 s()} 的 u() 判据（{@code display.Name} **键存在**）的现代等价。 */
	public static boolean hasDisplayName(ItemStack stack) {
		return stack.has(DataComponents.CUSTOM_NAME);
	}

	/** canonical 各 {@code l(stack)}：标准名。 */
	public static String standardName(ItemStack stack) {
		// zo:24-43：成书（标题分支）
		WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);

		if (content != null) {
			String title = content.title().raw().trim();   // zo:29 `var3.toString().trim()`

			if (isReferencedBook(stack) || title.isEmpty()) {
				return title;                              // ItemReferencedBook 例外 / 空标题 ⇒ 空串（zo:31/45）
			}

			title = stripTrailing(stripLeading(title, "\""), "\"").trim();   // zo:32-33 去首尾引号
			if (!title.startsWith("\"")) {
				title = "\"" + title;
			}

			if (!title.endsWith("\"")) {
				title = title + "\"";
			}

			return title;
		}

		// yc:872-873：translate(键 + ".name").trim()（端口以描述 id 译文表达）
		return stack.getItemName().getString().trim();
	}

	/** 端口 {@code MiteReferencedBookItem} = canonical {@code ItemReferencedBook}（只 trim、不补引号）。 */
	private static boolean isReferencedBook(ItemStack stack) {
		return stack.getItem() instanceof com.mite.content.MiteReferencedBookItem;
	}

	private static String stripLeading(String value, String prefix) {
		return value.startsWith(prefix) ? value.substring(prefix.length()) : value;
	}

	private static String stripTrailing(String value, String suffix) {
		return value.endsWith(suffix) && value.length() >= suffix.length()
				? value.substring(0, value.length() - suffix.length())
				: value;
	}
}
