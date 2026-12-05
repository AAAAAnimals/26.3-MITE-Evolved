package com.mite.client;

import com.mite.content.MiteSessionStats;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * R196 统计界面（canonical {@code awr} GuiStats + {@code awg} 列表基类 + {@code awu} 通用 / {@code aws} 方块 /
 * {@code awv} 物品 / {@code awx} 方块物品列表基类 / {@code awt}/{@code aww} 排序器）。
 *
 * <p>26.3 宿主 {@link StatsScreen} 只有 通用/物品/生物 三个 Tab，物品页把方块与物品合并成 6 列，
 * 无法表达 R196 的 方块(合成/使用/开采) 与 物品(工具消耗/合成/使用) 两张表；并且宿主 {@code selectTab}
 * 在 Tab 栏持有焦点时只移动焦点不切页（导致“物品页点击无反应”）。故整体替换为本类。
 * 继承 {@link StatsScreen} 只为让 {@code ClientPacketListener.handleAwardStats} 的
 * {@code instanceof StatsScreen} 回调 {@link #onStatsUpdated()} 继续生效；宿主的 Tab/列表代码一概不调用。
 *
 * <p>取值：R196 {@code awr.this_world_only} 在 {@code A_()} 恒重置为 true，非开发模式无切换按钮
 * ⇒ 永远读 {@code PlayerStatsHelper.getValueOnClient}（客户端同步的当前世界统计）= 26.3 {@code player.getStats()}。
 *
 * <p>已知适配缺口：R196 {@code la.D}（合成统计）仅对可合成/可冶炼产物存在，否则显示 "-"；26.3 客户端没有
 * 完整配方表，合成列一律显示数值（0 也显示数值而不是 "-"）。没有物品形态的方块（火、水等）无法绘制图标，不列出。
 */
public class R196StatsScreen extends StatsScreen {
	/** avk.java:5 {@code l = new bjo("textures/gui/container/stats_icons.png")}，取自 R196 原包。 */
	private static final Identifier STATS_ICONS = Identifier.fromNamespaceAndPath("mite", "textures/gui/container/stats_icons.png");
	/** avk.k = textures/gui/options_background.png（awg 背景），取自 R196 原包。 */
	private static final Identifier OPTIONS_BACKGROUND = Identifier.fromNamespaceAndPath("mite", "textures/gui/options_background.png");

	/** R196 {@code la.c} 顺序（la.java:13-35）；与 R196StatisticsGeneralMixin.MITE_GENERAL_ORDER 一致。 */
	private static final List<String> GENERAL_ORDER = List.of(
			"mite:session_start_game", "mite:session_create_world", "mite:session_load_world", "mite:session_join_multiplayer",
			"minecraft:leave_game", "minecraft:play_time",
			"minecraft:walk_one_cm", "minecraft:swim_one_cm", "minecraft:fall_one_cm", "minecraft:climb_one_cm",
			"minecraft:fly_one_cm", "minecraft:walk_under_water_one_cm", "minecraft:minecart_one_cm",
			"minecraft:boat_one_cm", "minecraft:pig_one_cm",
			"minecraft:jump", "minecraft:drop",
			"minecraft:damage_dealt", "minecraft:damage_taken", "minecraft:deaths", "minecraft:mob_kills",
			"minecraft:player_kills", "minecraft:fish_caught");

	private final StatsCounter counter;
	private boolean requested;
	private @Nullable StatList general;
	private @Nullable StatList blocks;
	private @Nullable StatList items;
	private @Nullable StatList current;
	private @Nullable Button blocksButton;
	private @Nullable Button itemsButton;

	public R196StatsScreen(Screen lastScreen, StatsCounter counter) {
		super(lastScreen, counter);
		this.counter = counter;
	}

	public Screen mite$lastScreen() {
		return this.lastScreen;
	}

	/** awr.A_() + awr.g()。 */
	@Override
	protected void init() {
		this.general = new GeneralList();
		this.blocks = new BlockList();
		this.items = new ItemList();
		this.current = this.general;
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
				.bounds(this.width / 2 + 4, this.height - 28, 150, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("stat.generalButton"), b -> this.current = this.general)
				.bounds(this.width / 2 - 154, this.height - 52, 100, 20).build());
		this.blocksButton = this.addRenderableWidget(Button.builder(Component.translatable("stat.blocksButton"), b -> this.current = this.blocks)
				.bounds(this.width / 2 - 46, this.height - 52, 100, 20).build());
		this.itemsButton = this.addRenderableWidget(Button.builder(Component.translatable("stat.itemsButton"), b -> this.current = this.items)
				.bounds(this.width / 2 + 62, this.height - 52, 100, 20).build());
		this.checkButtonStates();
		if (!this.requested && this.minecraft.getConnection() != null) {
			this.requested = true;
			this.minecraft.getConnection().send(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS));
		}
	}

	/** awr.checkButtonStates()：blocks.h = aws.a() > 0，items.h = awv.a() > 0。 */
	private void checkButtonStates() {
		if (this.blocksButton != null) {
			this.blocksButton.active = this.blocks != null && this.blocks.size() > 0;
		}
		if (this.itemsButton != null) {
			this.itemsButton.active = this.items != null && this.items.size() > 0;
		}
	}

	/** 服务器统计到达：按当前计数重建方块/物品列表（R196 打开时统计已在客户端，等价于重新 A_ 的列表部分）。 */
	@Override
	public void onStatsUpdated() {
		boolean onBlocks = this.current == this.blocks;
		boolean onItems = this.current == this.items;
		this.blocks = new BlockList();
		this.items = new ItemList();
		this.checkButtonStates();
		if (onBlocks) {
			this.current = this.blocks.size() > 0 ? this.blocks : this.general;
		} else if (onItems) {
			this.current = this.items.size() > 0 ? this.items : this.general;
		}
	}

	@Override
	protected void repositionElements() {
		this.rebuildWidgets();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// awr 不画默认背景，整屏由 awg 的泥土背景覆盖（见 StatList.extract）。
	}

	/** awr.a(int,int,float)：列表 → 标题 → 按钮。 */
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (this.current != null) {
			this.current.extract(graphics, mouseX, mouseY);
		}
		graphics.nextStratum();
		graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
		for (var child : this.children()) {
			if (child instanceof Button button) {
				button.extractRenderState(graphics, mouseX, mouseY, a);
			}
		}
		if (this.current != null) {
			graphics.nextStratum();
			this.current.extractTooltip(graphics, mouseX, mouseY);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		// 26.3/SDL：左键 = InputConstants.MOUSE_BUTTON_LEFT(1)，不是 GLFW 的 0。
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.current != null) {
			this.current.mousePressed(event.x(), event.y());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.current != null && this.current.dragging) {
			this.current.drag(event.y());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.current != null) {
			this.current.dragging = false;
		}
		return super.mouseReleased(event);
	}

	/** awg.a(int,int,float) 滚轮分支：o += sign * e / 2（上滚为负）。 */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (this.current != null && scrollY != 0.0) {
			int dir = scrollY > 0.0 ? -1 : 1;
			this.current.scroll += dir * this.current.slotHeight / 2;
			this.current.clampScroll();
			return true;
		}
		return false;
	}

	/** awr.c(x,y,u,v)：从 stats_icons.png 取 18×18（128×128 贴图）。 */
	private void icon(GuiGraphicsExtractor graphics, int x, int y, int u, int v) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, STATS_ICONS, x, y, (float) u, (float) v, 18, 18, 128, 128);
	}

	/** awr.c(x,y,itemId)：槽位底 uv(0,0) 于 (x+1,y+1)，物品于 (x+2,y+2)。 */
	private void itemSlot(GuiGraphicsExtractor graphics, int x, int y, Item item) {
		this.icon(graphics, x + 1, y + 1, 0, 0);
		graphics.item(new ItemStack(item), x + 2, y + 2);
	}

	/** R196 自绘提示框（awx.b / awx.a(ks,int,int)）：0xC0000000 底，文字 (mx+12,my-12)。 */
	private void tooltipBox(GuiGraphicsExtractor graphics, String text, int mouseX, int mouseY) {
		text = text.trim();
		if (text.isEmpty()) {
			return;
		}
		int x = mouseX + 12;
		int y = mouseY - 12;
		int w = this.font.width(text);
		graphics.fillGradient(x - 3, y - 3, x + w + 3, y + 8 + 3, 0xC0000000, 0xC0000000);
		graphics.text(this.font, text, x, y, 0xFFFFFFFF);
	}

	/** awg 列表基类。 */
	private abstract class StatList {
		final int top = 32;
		final int bottom = R196StatsScreen.this.height - 64;
		final int slotHeight;
		final int headerHeight;
		float scroll;
		boolean dragging;
		float dragFactor;
		float lastY;

		StatList(int slotHeight, int headerHeight) {
			this.slotHeight = slotHeight;
			this.headerHeight = headerHeight;
		}

		abstract int size();

		abstract void extractRow(GuiGraphicsExtractor graphics, int index, int x, int y);

		void extractHeader(GuiGraphicsExtractor graphics, int x, int y) {
		}

		void headerClicked(int relX, int relY) {
		}

		void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		}

		/** awg.d()。 */
		int contentHeight() {
			return this.size() * this.slotHeight + this.headerHeight;
		}

		/** awg.e()。 */
		int maxScroll() {
			return this.contentHeight() - (this.bottom - this.top - 4);
		}

		/** awg.h()：注意 max<0 时取一半，且先夹 0 再夹 max ⇒ 短列表 scroll 为负（内容下移）。 */
		void clampScroll() {
			int max = this.maxScroll();
			if (max < 0) {
				max /= 2;
			}
			if (this.scroll < 0.0F) {
				this.scroll = 0.0F;
			}
			if (this.scroll > max) {
				this.scroll = max;
			}
		}

		/** awg.c(mx,my)。 */
		int rowAt(double mouseX, double mouseY) {
			int w = R196StatsScreen.this.width;
			int left = w / 2 - 110;
			int right = w / 2 + 110;
			int rel = (int) mouseY - this.top - this.headerHeight + (int) this.scroll - 4;
			int row = rel / this.slotHeight;
			return mouseX >= left && mouseX <= right && row >= 0 && rel >= 0 && row < this.size() ? row : -1;
		}

		/** awg.a(int,int,float) 按下分支（m == -1）。 */
		void mousePressed(double mouseX, double mouseY) {
			this.dragging = false;
			if (mouseY < this.top || mouseY > this.bottom) {
				return;
			}
			int w = R196StatsScreen.this.width;
			int left = w / 2 - 110;
			int right = w / 2 + 110;
			boolean drag = true;
			int rel = (int) mouseY - this.top - this.headerHeight + (int) this.scroll - 4;
			if (mouseX >= left && mouseX <= right && rel < 0) {
				this.headerClicked((int) mouseX - left, (int) mouseY - this.top + (int) this.scroll - 4);
				drag = false;
			}
			int barLeft = w / 2 + 124;
			int barRight = barLeft + 6;
			if (mouseX >= barLeft && mouseX <= barRight) {
				int max = this.maxScroll();
				if (max < 1) {
					max = 1;
				}
				int thumb = (int) ((float) ((this.bottom - this.top) * (this.bottom - this.top)) / this.contentHeight());
				if (thumb < 32) {
					thumb = 32;
				}
				if (thumb > this.bottom - this.top - 8) {
					thumb = this.bottom - this.top - 8;
				}
				this.dragFactor = -1.0F / ((float) (this.bottom - this.top - thumb) / max);
			} else {
				this.dragFactor = 1.0F;
			}
			if (drag) {
				this.dragging = true;
				this.lastY = (float) mouseY;
			}
		}

		/** awg：o -= (my - m) * n。 */
		void drag(double mouseY) {
			this.scroll -= ((float) mouseY - this.lastY) * this.dragFactor;
			this.lastY = (float) mouseY;
			this.clampScroll();
		}

		/** 泥土背景（awg.drawDarkenedBackground / awg.b）：UV = 坐标/32。 */
		void dirt(GuiGraphicsExtractor graphics, int y0, int y1, int color) {
			if (y1 <= y0) {
				return;
			}
			int w = R196StatsScreen.this.width;
			graphics.blit(RenderPipelines.GUI_TEXTURED, OPTIONS_BACKGROUND, 0, y0, 0.0F, (float) y0, w, y1 - y0, 32, 32, color);
		}

		/** awg.a(int,int,float) 绘制部分。 */
		void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
			this.clampScroll();
			int w = R196StatsScreen.this.width;
			int h = R196StatsScreen.this.height;
			this.dirt(graphics, this.top, this.bottom, 0xFF202020);
			int x0 = w / 2 - 92 - 16;
			int y0 = this.top + 4 - (int) this.scroll;
			graphics.enableScissor(0, this.top, w, this.bottom);
			if (this.headerHeight > 0) {
				this.extractHeader(graphics, x0, y0);
			}
			for (int i = 0; i < this.size(); i++) {
				int y = y0 + i * this.slotHeight + this.headerHeight;
				int rowH = this.slotHeight - 4;
				if (y <= this.bottom && y + rowH >= this.top) {
					this.extractRow(graphics, i, x0, y);
				}
			}
			graphics.disableScissor();
			graphics.nextStratum();
			this.dirt(graphics, 0, this.top, 0xFF404040);
			this.dirt(graphics, this.bottom, h, 0xFF404040);
			graphics.fillGradient(0, this.top, w, this.top + 4, 0xFF000000, 0x00000000);
			graphics.fillGradient(0, this.bottom - 4, w, this.bottom, 0x00000000, 0xFF000000);
			int max = this.maxScroll();
			if (max > 0) {
				int barLeft = w / 2 + 124;
				int barRight = barLeft + 6;
				int thumb = (this.bottom - this.top) * (this.bottom - this.top) / this.contentHeight();
				if (thumb < 32) {
					thumb = 32;
				}
				if (thumb > this.bottom - this.top - 8) {
					thumb = this.bottom - this.top - 8;
				}
				int thumbY = (int) this.scroll * (this.bottom - this.top - thumb) / max + this.top;
				if (thumbY < this.top) {
					thumbY = this.top;
				}
				graphics.fill(barLeft, this.top, barRight, this.bottom, 0xFF000000);
				graphics.fill(barLeft, thumbY, barRight, thumbY + thumb, 0xFF808080);
				graphics.fill(barLeft, thumbY, barRight - 1, thumbY + thumb - 1, 0xFFC0C0C0);
			}
		}
	}

	/** awu：通用统计，行高 10，无表头。 */
	private final class GeneralList extends StatList {
		private final List<Stat<Identifier>> rows = new ArrayList<>();

		GeneralList() {
			super(10, 0);
			for (String key : GENERAL_ORDER) {
				Identifier id = Identifier.parse(key);
				if (BuiltInRegistries.CUSTOM_STAT.containsKey(id)) {
					Identifier registered = BuiltInRegistries.CUSTOM_STAT.getValue(id);
					if (registered != null) {
						this.rows.add(Stats.CUSTOM.get(registered));
					}
				}
			}
		}

		@Override
		int size() {
			return this.rows.size();
		}

		/** awu.a(int,int,int,int,bfq)。 */
		@Override
		void extractRow(GuiGraphicsExtractor graphics, int index, int x, int y) {
			Stat<Identifier> stat = this.rows.get(index);
			int color = index % 2 == 0 ? 0xFFFFFFFF : 0xFF909090;
			Identifier id = stat.getValue();
			String label = I18n.get("stat." + id.toString().replace(':', '.'));
			graphics.text(R196StatsScreen.this.font, label, x + 2, y + 1, color);
			String value = stat.format(R196StatsScreen.this.counter.getValue(stat));
			if (id.equals(MiteSessionStats.CREATE_WORLD)) {
				value = R196StatsScreen.this.minecraft.getSingleplayerServer() == null ? "0" : "1";
			} else if (id.equals(Stats.LEAVE_GAME)) {
				value = "" + ((long) R196StatsScreen.this.counter.getValue(Stats.CUSTOM.get(MiteSessionStats.START_GAME)) - 1L);
			}
			graphics.text(R196StatsScreen.this.font, value, x + 2 + 213 - R196StatsScreen.this.font.width(value), y + 1, color);
		}
	}

	/** awx：方块/物品列表基类（行高 20，表头 20，三列可排序）。 */
	private abstract class ColumnList<T> extends StatList {
		final List<T> rows = new ArrayList<>();
		/** awx.b：按下的表头列。 */
		int pressed = -1;
		/** awx.j：排序列。 */
		int sortColumn = -1;
		/** awx.k：排序方向。 */
		int sortOrder;

		ColumnList() {
			super(20, 20);
		}

		@Override
		int size() {
			return this.rows.size();
		}

		abstract @Nullable Stat<?> column(T row, int column);

		abstract Item icon(T row);

		abstract int id(T row);

		abstract String columnKey(int column);

		abstract int columnIconU(int column);

		boolean hasAnyStat(T row) {
			for (int c = 0; c < 3; c++) {
				Stat<?> stat = this.column(row, c);
				if (stat != null && R196StatsScreen.this.counter.getValue(stat) > 0) {
					return true;
				}
			}
			return false;
		}

		/** awx.a(int,int,bfq) + aws/awv 的表头图标。 */
		@Override
		void extractHeader(GuiGraphicsExtractor graphics, int x, int y) {
			if (!R196StatsScreen.this.minecraft.mouseHandler.isLeftPressed()) {
				this.pressed = -1;
			}
			int[] cols = {115, 165, 215};
			for (int c = 0; c < 3; c++) {
				R196StatsScreen.this.icon(graphics, x + cols[c] - 18, y + 1, 0, this.pressed == c ? 0 : 18);
			}
			if (this.sortColumn != -1) {
				int ax = this.sortColumn == 1 ? 129 : (this.sortColumn == 2 ? 179 : 79);
				int au = this.sortOrder == 1 ? 36 : 18;
				R196StatsScreen.this.icon(graphics, x + ax, y + 1, au, 0);
			}
			for (int c = 0; c < 3; c++) {
				if (this.pressed == c) {
					R196StatsScreen.this.icon(graphics, x + cols[c] - 18 + 1, y + 1 + 1, this.columnIconU(c), 18);
				} else {
					R196StatsScreen.this.icon(graphics, x + cols[c] - 18, y + 1, this.columnIconU(c), 18);
				}
			}
		}

		/** awx.a(int,int)：表头点击。 */
		@Override
		void headerClicked(int relX, int relY) {
			this.pressed = -1;
			if (relX >= 79 && relX < 115) {
				this.pressed = 0;
			} else if (relX >= 129 && relX < 165) {
				this.pressed = 1;
			} else if (relX >= 179 && relX < 215) {
				this.pressed = 2;
			}
			if (this.pressed >= 0) {
				this.sortBy(this.pressed);
				R196StatsScreen.this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
			}
		}

		/** awx.e(int) + awt/aww 比较器。 */
		void sortBy(int column) {
			if (column != this.sortColumn) {
				this.sortColumn = column;
				this.sortOrder = -1;
			} else if (this.sortOrder == -1) {
				this.sortOrder = 1;
			} else {
				this.sortColumn = -1;
				this.sortOrder = 0;
			}
			this.rows.sort(this.comparator());
		}

		Comparator<T> comparator() {
			return (r1, r2) -> {
				int id1 = this.id(r1);
				int id2 = this.id(r2);
				Stat<?> s1 = null;
				Stat<?> s2 = null;
				if (this.sortColumn >= 0 && this.sortColumn <= 2) {
					s1 = this.column(r1, this.sortColumn);
					s2 = this.column(r2, this.sortColumn);
				}
				if (s1 != null || s2 != null) {
					if (s1 == null) {
						return 1;
					}
					if (s2 == null) {
						return -1;
					}
					int v1 = R196StatsScreen.this.counter.getValue(s1);
					int v2 = R196StatsScreen.this.counter.getValue(s2);
					if (v1 != v2) {
						return (v1 - v2) * this.sortOrder;
					}
				}
				return id1 - id2;
			};
		}

		/** aws/awv.a(int,int,int,int,bfq)。 */
		@Override
		void extractRow(GuiGraphicsExtractor graphics, int index, int x, int y) {
			T row = this.rows.get(index);
			R196StatsScreen.this.itemSlot(graphics, x + 40, y, this.icon(row));
			boolean even = index % 2 == 0;
			this.value(graphics, this.column(row, 0), x + 115, y, even);
			this.value(graphics, this.column(row, 1), x + 165, y, even);
			this.value(graphics, this.column(row, 2), x + 215, y, even);
		}

		/** awx.a(ks,int,int,boolean)：右对齐，null → "-"。 */
		void value(GuiGraphicsExtractor graphics, @Nullable Stat<?> stat, int x, int y, boolean even) {
			String text = stat != null ? stat.format(R196StatsScreen.this.counter.getValue(stat)) : "-";
			graphics.text(R196StatsScreen.this.font, text, x - R196StatsScreen.this.font.width(text), y + 5, even ? 0xFFFFFFFF : 0xFF909090);
		}

		/** awx.b(int,int)。 */
		@Override
		void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
			if (mouseY < this.top || mouseY > this.bottom) {
				return;
			}
			int row = this.rowAt(mouseX, mouseY);
			int x0 = R196StatsScreen.this.width / 2 - 92 - 16;
			if (row >= 0) {
				if (mouseX < x0 + 40 || mouseX > x0 + 40 + 20) {
					return;
				}
				Item item = this.icon(this.rows.get(row));
				R196StatsScreen.this.tooltipBox(graphics, new ItemStack(item).getHoverName().getString(), mouseX, mouseY);
			} else {
				String key;
				if (mouseX >= x0 + 115 - 18 && mouseX <= x0 + 115) {
					key = this.columnKey(0);
				} else if (mouseX >= x0 + 165 - 18 && mouseX <= x0 + 165) {
					key = this.columnKey(1);
				} else {
					if (mouseX < x0 + 215 - 18 || mouseX > x0 + 215) {
						return;
					}
					key = this.columnKey(2);
				}
				R196StatsScreen.this.tooltipBox(graphics, I18n.get(key), mouseX, mouseY);
			}
		}
	}

	/** aws：方块页。列 0 合成(la.D) / 1 使用(la.E) / 2 开采(la.C)。 */
	private final class BlockList extends ColumnList<Block> {
		BlockList() {
			for (Block block : BuiltInRegistries.BLOCK) {
				if (block.asItem() == Items.AIR) {
					continue;
				}
				if (this.hasAnyStat(block)) {
					this.rows.add(block);
				}
			}
		}

		@Override
		@Nullable Stat<?> column(Block block, int column) {
			Item item = block.asItem();
			return switch (column) {
				case 0 -> item == Items.AIR ? null : Stats.ITEM_CRAFTED.get(item);
				case 1 -> item == Items.AIR ? null : Stats.ITEM_USED.get(item);
				default -> Stats.BLOCK_MINED.get(block);
			};
		}

		@Override
		Item icon(Block block) {
			return block.asItem();
		}

		@Override
		int id(Block block) {
			return BuiltInRegistries.BLOCK.getId(block);
		}

		/** aws.c(int)。 */
		@Override
		String columnKey(int column) {
			return column == 0 ? "stat.crafted" : (column == 1 ? "stat.used" : "stat.mined");
		}

		@Override
		int columnIconU(int column) {
			return column == 0 ? 18 : (column == 1 ? 36 : 54);
		}
	}

	/** awv：物品页。列 0 工具消耗(la.F，仅可损耗物品) / 1 合成(la.D) / 2 使用(la.E)。 */
	private final class ItemList extends ColumnList<Item> {
		ItemList() {
			for (Item item : BuiltInRegistries.ITEM) {
				if (item == Items.AIR || item instanceof BlockItem) {
					continue;
				}
				if (this.hasAnyStat(item)) {
					this.rows.add(item);
				}
			}
		}

		@Override
		@Nullable Stat<?> column(Item item, int column) {
			return switch (column) {
				case 0 -> new ItemStack(item).isDamageableItem() ? Stats.ITEM_BROKEN.get(item) : null;
				case 1 -> Stats.ITEM_CRAFTED.get(item);
				default -> Stats.ITEM_USED.get(item);
			};
		}

		@Override
		Item icon(Item item) {
			return item;
		}

		@Override
		int id(Item item) {
			return BuiltInRegistries.ITEM.getId(item);
		}

		/** awv.c(int)。 */
		@Override
		String columnKey(int column) {
			return column == 1 ? "stat.crafted" : (column == 2 ? "stat.used" : "stat.depleted");
		}

		@Override
		int columnIconU(int column) {
			return column == 0 ? 72 : (column == 1 ? 18 : 36);
		}
	}
}
