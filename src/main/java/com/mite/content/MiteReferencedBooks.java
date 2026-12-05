package com.mite.content;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * R196 创世之书数据（canonical {@code ItemReferencedBook.java:26-235}）——工单 #33。
 *
 * <p>由 {@code tools/extract-referenced-books.ps1} 从 canonical **机械提取**的
 * {@code data/mite/referenced_books.json} 承载 **9 本书**的 `author`/`title`/`pages`/`xp_reward`/`flavor_text`
 * （O-177 已补 `index 9 = * Temple *`；`ItemReferencedBook.java:203` 的 `if (index != 9)` 证明 9 合法）。
 *
 * <p><b>登记（未做）</b>：① `mite:referenced_book` 物品注册（R196 `yc.referencedBook`=ItemBook → 复用原版书贴图）
 * 与右键读取（`addToReferencedBooksRead`）未接；② `tryAddArtifact` 的接线（成就门 + 签名表）**已接**
 * （O-287 mk：artifact 放入箱子前写世界签名，见 `R196ChestArtifactSignatureCheck`）。
 */
public final class MiteReferencedBooks {
	private MiteReferencedBooks() {
	}

	public record Book(String author, String title, int xpReward, String flavorText, List<String> pages) {
	}

	private static Map<Integer, Book> BOOKS;

	/** 惰性加载 {@code data/mite/referenced_books.json}。 */
	public static synchronized Map<Integer, Book> books() {
		if (BOOKS != null) {
			return BOOKS;
		}

		Map<Integer, Book> loaded = new LinkedHashMap<>();

		try (InputStream stream = MiteReferencedBooks.class.getResourceAsStream("/data/mite/referenced_books.json")) {
			if (stream != null) {
				JsonArray array = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
						.getAsJsonArray();

				for (JsonElement element : array) {
					JsonObject object = element.getAsJsonObject();
					int index = object.get("index").getAsInt();
					List<String> pages = new ArrayList<>();

					for (JsonElement page : object.getAsJsonArray("pages")) {
						pages.add(page.getAsString());
					}

					loaded.put(index, new Book(object.get("author").getAsString(), object.get("title").getAsString(),
							object.get("xpReward").getAsInt(), object.get("flavorText").getAsString(), pages));
				}
			}
		} catch (Exception error) {
			// 资源缺失/损坏 → 空表（generateBook 返回空书），不中断启动。
		}

		BOOKS = loaded;
		return BOOKS;
	}

	/** R196 {@code ItemReferencedBook.generateBookContents(index):26-235}。 */
	public static WrittenBookContent generateBookContents(int index) {
		Book book = books().get(index);

		if (book == null) {
			// canonical 无该 index 分支：仅 reference_index/flavor_text，无 author/title/pages。
			return null;
		}

		List<Filterable<Component>> pages = new ArrayList<>();

		for (String page : book.pages()) {
			pages.add(Filterable.passThrough(Component.literal(page)));
		}

		return new WrittenBookContent(Filterable.passThrough(book.title()), book.author(), 0, pages, true);
	}

	/** R196 {@code ItemReferencedBook.generateBook(index):237-239}。 */
	public static ItemStack generateBook(int index) {
		ItemStack stack = new ItemStack(MiteMisc.ITEMS.get("referenced_book"));

		WrittenBookContent content = generateBookContents(index);

		if (content != null) {
			stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
		}

		stack.set(MiteComponents.REFERENCE_INDEX, index);

		Book book = books().get(index);

		if (book != null) {
			stack.set(MiteComponents.REFERENCE_XP_REWARD, book.xpReward());
			stack.set(MiteComponents.REFERENCE_FLAVOR_TEXT, book.flavorText());
		}

		return stack;
	}

	/** R196 {@code ItemReferencedBook} 的世界级签名（= {@code reference_index}，对应「每世界≤9 不重复」）。 */
	public static int signature(int index) {
		return index;
	}

	/** R196 {@code ItemReferencedBook.getReferenceIndex:241-243}。 */
	public static int getReferenceIndex(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}

		Integer index = stack.get(MiteComponents.REFERENCE_INDEX);
		return index == null ? 0 : index;
	}

	/** R196 {@code ItemReferencedBook.isReferencedBook:245-...}。 */
	public static boolean isReferencedBook(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getItem() == MiteMisc.ITEMS.get("referenced_book");
	}

	/** R196 {@code ItemReferencedBook.getXPReward}（{@code xp_reward} 组件）。 */
	public static int getXPReward(ItemStack stack) {
		Integer reward = stack.get(MiteComponents.REFERENCE_XP_REWARD);
		return reward == null ? 0 : reward;
	}

	/**
	 * R196 {@code jv.addToReferencedBooksRead:287-309}（工单 #33）：未读过则记录 + 给经验；读满 1..9 →
	 * {@code kp.enlightenment}(120)。
	 */
	public static void addToReferencedBooksRead(net.minecraft.server.level.ServerPlayer player, ItemStack stack) {
		int index = getReferenceIndex(stack);

		if (index <= 0 || hasReadReferencedBook(player, index)) {
			return;
		}

		java.util.List<Integer> read = new java.util.ArrayList<>(readReferencedBooks(player));
		read.add(index);
		player.setAttached(MiteAttachments.REFERENCED_BOOKS_READ, read);

		int xpReward = getXPReward(stack);

		if (xpReward != 0) {
			player.giveExperiencePoints(xpReward);
		}

		for (int i = 1; i <= 9; i++) {
			if (!hasReadReferencedBook(player, i)) {
				return;
			}
		}

		MiteAchievementGrant.grant(player,
				MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 120)); // kp.enlightenment
	}

	public static java.util.List<Integer> readReferencedBooks(net.minecraft.server.level.ServerPlayer player) {
		java.util.List<Integer> read = player.getAttached(MiteAttachments.REFERENCED_BOOKS_READ);
		return read == null ? java.util.List.of() : read;
	}

	/** R196 {@code jv.hasReadReferencedBook}。 */
	public static boolean hasReadReferencedBook(net.minecraft.server.level.ServerPlayer player, int index) {
		return readReferencedBooks(player).contains(index);
	}
}
