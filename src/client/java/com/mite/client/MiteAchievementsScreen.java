package com.mite.client;

import java.util.List;
import java.util.Random;

import com.mite.content.MiteAchievement;
import com.mite.content.MiteWorldAchievementPayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * R196 成就屏（canonical {@code awq}）——工单 #38。
 *
 * <p>逐式复刻 {@code awq.java:1-512}：背景瓦片（每格 {@code new Random()} 播种
 * {@code 1234 + var10 + var22}）、连线（{@code awq.drawLines:458-501}）、26×26 图标槽、自定义 tooltip、
 * 拖拽惯性（{@code awq.a:88-125} + {@code awq.c:136-148}）、{@code view_mode} 按钮状态
 * （{@code awq.updateViewModeButtonState:37-48}）。
 *
 * <p><b>适配登记</b>：
 * <ol>
 *   <li>26.3 渲染入口为 {@code Screen.extractRenderState} + {@code GuiGraphicsExtractor}（无 GL 状态机）；</li>
 *   <li>背景瓦片从 R196 原包取（{@code assets/mite/textures/gui/achievement/tile_*.png}，见
 *       {@code tools/extract-r196-achievement-tiles.ps1}）；R196 {@code aqz.J/E/aB/aS/M/N/y/A} 的方块图标
 *       在 26.3 无法按方块取图集精灵，故以同源 PNG 直绘（非自造）；</li>
 *   <li>{@code view_mode 2}（All Worlds）在端口无全库 stat 文件 ⇒ 以本世界镜像近似；</li>
 *   <li>{@code view_mode 0}（本玩家）以「本世界记录中解锁者=本人」近似（见 {@code MiteAchievementClient} 登记）；</li>
 *   <li>图标灰度：R196 用 {@code glColor4f} 对渲染物品乘 0.1 灰（锁定项）；26.3 {@code GuiGraphicsExtractor.item}
 *       无颜色参数 ⇒ 以同值黑色叠加层（alpha 230 ≈ ×0.1）近似。</li>
 * </ol>
 */
public class MiteAchievementsScreen extends Screen {
	// ---- canonical awq:6-10 ----
	/** {@code u = kp.a * 24 - 112}（水平平移下限）。 */
	private static final int PAN_MIN_X = MiteAchievement.minX() * 24 - 112;
	/** {@code v = kp.b * 24 - 112}（垂直平移下限）。 */
	private static final int PAN_MIN_Y = MiteAchievement.minY() * 24 - 112;
	/** {@code w = kp.c * 24 - 77}（水平平移上限）。 */
	private static final int PAN_MAX_X = MiteAchievement.maxX() * 24 - 77;
	/** {@code x = kp.d * 24 - 77}（垂直平移上限）。 */
	private static final int PAN_MAX_Y = MiteAchievement.maxY() * 24 - 77;

	private static final Identifier BACKGROUND =
			Identifier.fromNamespaceAndPath("mite", "textures/gui/achievement/achievement_background.png");

	// canonical aqz 字段：J=sand、E=bedrock、aB=diamond_ore、aS=redstone_ore、M=iron_ore、N=coal_ore、y=stone、A=dirt
	private static final Identifier TILE_SAND = tile("sand");
	private static final Identifier TILE_BEDROCK = tile("bedrock");
	private static final Identifier TILE_DIAMOND_ORE = tile("diamond_ore");
	private static final Identifier TILE_REDSTONE_ORE = tile("redstone_ore");
	private static final Identifier TILE_IRON_ORE = tile("iron_ore");
	private static final Identifier TILE_COAL_ORE = tile("coal_ore");
	private static final Identifier TILE_STONE = tile("stone");
	private static final Identifier TILE_DIRT = tile("dirt");

	// canonical awq:23-26
	private static final int VIEW_MODE_PLAYER = 0;
	private static final int VIEW_MODE_THIS_WORLD = 1;
	private static final int VIEW_MODE_ALL_WORLDS = 2;
	private static int viewMode = 0;

	// canonical awq:11-21
	private static final int X_SIZE = 256;
	private static final int Y_SIZE = 202;

	/** {@code awq.c} / {@code awq.d}：上次拖拽鼠标位置。 */
	private int lastMouseX;
	private int lastMouseY;
	/** {@code awq.e} / {@code awq.p}：上一 tick 的平移（插值起点）。 */
	private double prevPanX;
	private double prevPanY;
	/** {@code awq.q} / {@code awq.r}：当前平移。 */
	private double panX;
	private double panY;
	/** {@code awq.s} / {@code awq.t}：目标平移。 */
	private double targetPanX;
	private double targetPanY;
	/** {@code awq.z}：0 = 未拖拽，1 = 拖拽中。 */
	private int dragState;

	/** 左键。R196 {@code Mouse.isButtonDown(0)}（LWJGL 编码 0=左）；26.3 {@code MouseButtonEvent.button()}
	 * 用 SDL 编码（{@code SDLEventHandler} 直传 {@code SDL_BUTTON_LEFT=1}；vanilla {@code AbstractWidget
	 * .isValidClickButton} 亦判 {@code == 1}）⇒ 左键 = 1。 */
	private static final int LEFT_BUTTON = 1;

	private Button buttonCycleViewMode;

	public MiteAchievementsScreen() {
		// canonical awq:153 的标题为字面量 "Achievements"；端口按用户要求走语言表（gui.achievements）。
		super(Component.translatable("gui.achievements"));
		MiteAchievement openInventory = MiteAchievement.byStatId(MiteAchievement.OPEN_INVENTORY_STAT_ID);
		// canonical awq:31-34：short var2 = var3 = 141，中心对准 kp.f（openInventory）。
		int center = 141;
		this.prevPanX = this.panX = this.targetPanX = openInventory.x() * 24 - center / 2 - 12;
		this.prevPanY = this.panY = this.targetPanY = openInventory.y() * 24 - center / 2;
	}

	// ---- canonical awq.A_:50-57 ----
	@Override
	protected void init() {
		viewMode = 0;
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.closeScreen())
				.bounds(this.width / 2 + 24, this.height / 2 + 74, 80, 20).build());
		this.buttonCycleViewMode = Button.builder(Component.literal(""), button -> this.cycleViewMode())
				.bounds(this.width / 2 - 24 - 80, this.height / 2 + 74, 80, 20).build();
		this.addRenderableWidget(this.buttonCycleViewMode);
		this.updateViewModeButtonState();
	}

	// ---- canonical awq.a(aut):60-73 ----
	private void closeScreen() {
		// canonical awq:62 `this.f.a((awe)null); this.f.g();`
		this.minecraft.gui.setScreen(null);
		this.minecraft.mouseHandler.grabMouse();
	}

	private void cycleViewMode() {
		if (++viewMode > VIEW_MODE_THIS_WORLD) {
			viewMode = 0;
		}

		this.updateViewModeButtonState();
	}

	// ---- canonical awq.updateViewModeButtonState:37-48 ----
	private void updateViewModeButtonState() {
		if (this.buttonCycleViewMode == null) {
			return;
		}

		// canonical：`button.i` = 可见性（aut:12/26，isClickable = i && h）⇒ 无他人成就时隐藏按钮并强制 view_mode=0。
		if (MiteAchievementClient.haveAchievementsBeenUnlockedByOtherPlayers(this.localUsername())) {
			this.buttonCycleViewMode.visible = true;
		} else {
			this.buttonCycleViewMode.visible = false;
			viewMode = VIEW_MODE_PLAYER;
		}

		this.buttonCycleViewMode.setMessage(Component.translatable(
				viewMode == VIEW_MODE_PLAYER ? "gui.stats.thisWorld"
						: (viewMode == VIEW_MODE_THIS_WORLD
								? "gui.stats.player"
								: "gui.stats.player")));
	}

	// ---- canonical awq.a(char,int):76-83 ----
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.minecraft.options.keyInventory.matches(event)) {
			this.closeScreen();
			return true;
		}

		return super.keyPressed(event);
	}

	// ---- canonical awq.c():136-148（拖拽惯性，逐 tick 20/s）----
	@Override
	public void tick() {
		this.prevPanX = this.panX;
		this.prevPanY = this.panY;
		double dx = this.targetPanX - this.panX;
		double dy = this.targetPanY - this.panY;

		if (dx * dx + dy * dy < 4.0) {
			this.panX += dx;
			this.panY += dy;
		} else {
			this.panX += dx * 0.85;
			this.panY += dy * 0.85;
		}
	}

	// ---- canonical awq.e()（awe:161-162 drawDefaultBackground → b(0) 世界暗化渐变）----
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		// canonical awe.b:166-167：世界存在时 `a(0,0,g,h,-1072689136,-804253680)`。
		this.extractTransparentBackground(graphics);
	}

	// ---- canonical awq.a(int,int,float):86-133 ----
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.updateViewModeButtonState();
		this.renderContent(graphics, mouseX, mouseY, partialTick);
		// canonical awq:130 `this.g()`（标题，绘制在内容/按钮之后）。
		this.renderTitle(graphics);
	}

	/**
	 * canonical {@code awq.a:88-125} 的拖拽（26.3 适配：R196 轮询 {@code Mouse.isButtonDown(0)}，但
	 * 26.3 的 {@code MouseHandler.isLeftPressed} **仅在无屏幕时更新**（{@code MouseHandler.onPress}：
	 * 该字段只在 {@code gui.screen() == null} 分支赋值）⇒ 屏幕内永远为 false。改用屏幕鼠标事件驱动，
	 * 平移量与「首帧记录 c/d、其后 {@code q -= mouseX - c}」的 canonical 语义一致。
	 */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == LEFT_BUTTON && this.mite$insideMap(event.x(), event.y())) {
			// canonical awq:94-95：首帧只置 z=1 并记录 c/d（不平移）。
			this.dragState = 1;
			this.lastMouseX = Mth.floor(event.x());
			this.lastMouseY = Mth.floor(event.y());
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.dragState != 1) {
			return super.mouseDragged(event, dragX, dragY);
		}

		// canonical awq:93-105：仅当光标仍在成就区内时才平移（离开则保持 z=1 并只夹取边界）。
		if (this.mite$insideMap(event.x(), event.y())) {
			int mouseX = Mth.floor(event.x());
			int mouseY = Mth.floor(event.y());
			this.panX -= mouseX - this.lastMouseX;
			this.panY -= mouseY - this.lastMouseY;
			this.targetPanX = this.prevPanX = this.panX;
			this.targetPanY = this.prevPanY = this.panY;
			this.lastMouseX = mouseX;
			this.lastMouseY = mouseY;
		}

		// canonical awq:107-121。
		if (this.targetPanX < PAN_MIN_X) {
			this.targetPanX = PAN_MIN_X;
		}

		if (this.targetPanY < PAN_MIN_Y) {
			this.targetPanY = PAN_MIN_Y;
		}

		if (this.targetPanX >= PAN_MAX_X) {
			this.targetPanX = PAN_MAX_X - 1;
		}

		if (this.targetPanY >= PAN_MAX_Y) {
			this.targetPanY = PAN_MAX_Y - 1;
		}

		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() == LEFT_BUTTON) {
			// canonical awq:122-124（else 分支 z=0）。
			this.dragState = 0;
		}

		return super.mouseReleased(event);
	}

	/** canonical {@code awq:89-92}：成就内容区（frame + 8 / + 17，224×155）。 */
	private boolean mite$insideMap(double mouseX, double mouseY) {
		int contentX = (this.width - X_SIZE) / 2 + 8;
		int contentY = (this.height - Y_SIZE) / 2 + 17;
		return mouseX >= contentX && mouseX < contentX + 224 && mouseY >= contentY && mouseY < contentY + 155;
	}

	// ---- canonical awq.b(int,int,float):193-456 ----
	private void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int panXInt = Mth.floor(this.prevPanX + (this.panX - this.prevPanX) * partialTick);
		int panYInt = Mth.floor(this.prevPanY + (this.panY - this.prevPanY) * partialTick);

		if (panXInt < PAN_MIN_X) {
			panXInt = PAN_MIN_X;
		}

		if (panYInt < PAN_MIN_Y) {
			panYInt = PAN_MIN_Y;
		}

		if (panXInt >= PAN_MAX_X) {
			panXInt = PAN_MAX_X - 1;
		}

		if (panYInt >= PAN_MAX_Y) {
			panYInt = PAN_MAX_Y - 1;
		}

		int frameX = (this.width - X_SIZE) / 2;
		int frameY = (this.height - Y_SIZE) / 2;
		int contentX = frameX + 16;
		int contentY = frameY + 17;

		this.renderBackgroundTiles(graphics, panXInt, panYInt, contentX, contentY);
		this.renderLinks(graphics, panXInt, panYInt, contentX, contentY);

		// canonical awq.b:326-396：图标槽 + 命中检测（`att.c()` 光照开关由 26.3 item 渲染接管）。
		MiteAchievement hovered = null;

		for (MiteAchievement achievement : MiteAchievement.all()) {
			int slotX = achievement.x() * 24 - panXInt;
			int slotY = achievement.y() * 24 - panYInt;

			if (slotX >= -24 && slotY >= -24 && slotX <= 224 && slotY <= 155) {
				int slotColor = slotTintColor(achievement);
				int iconX = contentX + slotX;
				int iconY = contentY + slotY;
				boolean locked = !this.canUnlockAchievement(achievement) && !this.hasAchievementUnlocked(achievement);

				// canonical awq:352-356：.f()（special）选择 uv (26,202) 否则 (0,202)，26×26，套用当前颜色。
				graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, iconX - 2, iconY - 2,
						achievement.isSpecial() ? 26.0F : 0.0F, 202.0F, 26, 26, 26, 26, 256, 256, slotColor);

				// canonical awq:366 `bgw.b(...)`：渲染物品（a=false 时保留前色 0.1 灰）。
				graphics.item(MiteAchievementIcons.icon(achievement.name()), iconX + 3, iconY + 3);

				if (locked) {
					// 适配：R196 以 glColor4f(0.1) 乘算物品；26.3 item 无颜色参数 ⇒ 等值黑叠加。
					graphics.fill(iconX + 3, iconY + 3, iconX + 19, iconY + 19, 0xE6000000);
				}

				if (mouseX >= contentX && mouseY >= contentY && mouseX < contentX + 224 && mouseY < contentY + 155
						&& mouseX >= iconX && mouseX <= iconX + 22 && mouseY >= iconY && mouseY <= iconY + 22) {
					hovered = achievement;
				}
			}
		}

		// canonical awq:386-390：面板贴图覆盖内容区（uv 0,0 / 256×202）。
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, frameX, frameY, 0.0F, 0.0F, X_SIZE, Y_SIZE, 256, 256);

		// canonical awq:396 `super.a(par1,par2,par3)`（按钮绘制）。
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		if (hovered != null) {
			this.renderTooltip(graphics, hovered, mouseX, mouseY);
		}
	}

	/** canonical awq:235-265：背景瓦片（随机播种 + 行亮度梯度）。 */
	private void renderBackgroundTiles(GuiGraphicsExtractor graphics, int panXInt, int panYInt, int contentX,
			int contentY) {
		int colIndex = panXInt + 288 >> 4;
		int rowIndex = panYInt + 288 >> 4;
		int offsetX = (panXInt + 288) % 16;
		int offsetY = (panYInt + 288) % 16;
		Random random = new Random();

		for (int row = 0; row * 16 - offsetY < 155; row++) {
			float shade = 0.6F - (rowIndex + row) / 25.0F * 0.3F;
			int tileColor = 0xFF000000 | (((int) (shade * 255.0F)) << 16)
					| (((int) (shade * 255.0F)) << 8) | ((int) (shade * 255.0F));

			for (int column = 0; column * 16 - offsetX < 224; column++) {
				random.setSeed(1234 + colIndex + column);
				random.nextInt();
				int value = random.nextInt(1 + rowIndex + row) + (rowIndex + row) / 2;
				Identifier tile = TILE_SAND;

				if (value > 37 || rowIndex + row == 35) {
					tile = TILE_BEDROCK;
				} else if (value == 22) {
					tile = random.nextInt(2) == 0 ? TILE_DIAMOND_ORE : TILE_REDSTONE_ORE;
				} else if (value == 10) {
					tile = TILE_IRON_ORE;
				} else if (value == 8) {
					tile = TILE_COAL_ORE;
				} else if (value > 4) {
					tile = TILE_STONE;
				} else if (value > 0) {
					tile = TILE_DIRT;
				}

				graphics.blit(RenderPipelines.GUI_TEXTURED, tile, contentX + column * 16 - offsetX,
						contentY + row * 16 - offsetY, 0.0F, 0.0F, 16, 16, 16, 16, tileColor);
			}
		}
	}

	/** canonical awq:271-324：连线（两遍 pass，第二遍只画已解锁）。 */
	private void renderLinks(GuiGraphicsExtractor graphics, int panXInt, int panYInt, int contentX, int contentY) {
		for (int pass = 0; pass < 2; pass++) {
			for (MiteAchievement achievement : MiteAchievement.all()) {
				MiteAchievement parent = achievement.parent();

				if (parent != null) {
					int childX = achievement.x() * 24 - panXInt + 11 + contentX;
					int childY = achievement.y() * 24 - panYInt + 11 + contentY;
					int parentX = parent.x() * 24 - panXInt + 11 + contentX;
					int parentY = parent.y() * 24 - panYInt + 11 + contentY;

					if (achievement.isFlipped()) {
						childX = parent.x() * 24 - panXInt + 11 + contentX;
						childY = parent.y() * 24 - panYInt + 11 + contentY;
						parentX = achievement.x() * 24 - panXInt + 11 + contentX;
						parentY = achievement.y() * 24 - panYInt + 11 + contentY;
					}

					boolean unlocked = this.hasAchievementUnlocked(achievement);
					boolean canUnlock = this.canUnlockAchievement(achievement);

					if (!this.haveAllParentAchievementsBeenUnlocked(achievement, false)) {
						if (!this.hasAchievementUnlocked(parent)) {
							unlocked = false;
						}

						canUnlock = false;
					}

					int color = resolveLineColor(pass, unlocked, canUnlock);

					if (color != 0) {
						if (achievement.hasSecondParent() && this.hasAchievementUnlocked(parent)) {
							this.drawLines(graphics, panXInt, panYInt, contentX, contentY, achievement,
									achievement.secondParent());
						}

						graphics.horizontalLine(childX, parentX, childY, color);
						graphics.verticalLine(parentX, childY, parentY, color);
					}
				}

				if (achievement.hasSecondParent() && !this.hasAchievementUnlocked(achievement.parent())) {
					this.drawLines(graphics, panXInt, panYInt, contentX, contentY, achievement,
							achievement.secondParent());
				}
			}
		}
	}

	/** canonical awq.drawLines:458-501。 */
	private void drawLines(GuiGraphicsExtractor graphics, int panXInt, int panYInt, int contentX, int contentY,
			MiteAchievement child, MiteAchievement parent) {
		for (int pass = 0; pass < 2; pass++) {
			if (parent == null) {
				continue;
			}

			int childX = child.x() * 24 - panXInt + 11 + contentX;
			int childY = child.y() * 24 - panYInt + 11 + contentY;
			int parentX = parent.x() * 24 - panXInt + 11 + contentX;
			int parentY = parent.y() * 24 - panYInt + 11 + contentY;

			if (child.isFlipped()) {
				childX = parent.x() * 24 - panXInt + 11 + contentX;
				childY = parent.y() * 24 - panYInt + 11 + contentY;
				parentX = child.x() * 24 - panXInt + 11 + contentX;
				parentY = child.y() * 24 - panYInt + 11 + contentY;
			}

			boolean unlocked = this.hasAchievementUnlocked(child);
			boolean canUnlock = this.canUnlockAchievement(child);

			if (!this.hasAchievementUnlocked(child.secondParent())
					|| !this.haveAllParentAchievementsBeenUnlocked(child.secondParent(), true)) {
				if (!this.hasAchievementUnlocked(parent)) {
					unlocked = false;
				}

				canUnlock = false;
			}

			int color = resolveLineColor(pass, unlocked, canUnlock);

			if (color != 0 && (pass != 1 || unlocked)) {
				graphics.horizontalLine(childX, parentX, childY, color);
				graphics.verticalLine(parentX, childY, parentY, color);
			}
		}
	}

	/**
	 * canonical 连线颜色：{@code pass 0 && 已解锁 → 跳过}；已解锁 {@code -9408400}；
	 * 可解锁（闪动）{@code -16728064/-16744448}；其余 {@code -16777216}。返回 0 表示跳过。
	 */
	private static int resolveLineColor(int pass, boolean unlocked, boolean canUnlock) {
		if (unlocked) {
			// canonical：pass 0 跳过；pass 1 用 -9408400。
			return pass == 0 ? 0 : -9408400;
		}

		// canonical：pass 1 且未解锁一律跳过（闪动色只在 pass 0）。
		if (pass == 1) {
			return 0;
		}

		return canUnlock ? (pulse() > 0.6 ? -16728064 : -16744448) : -16777216;
	}

	/** R196 {@code Math.sin(atv.F() % 600L / 600.0 * Math.PI * 2.0)}（{@code atv.F()} = 当前毫秒）。 */
	private static double pulse() {
		return Math.sin(Util.getMillis() % 600L / 600.0 * Math.PI * 2.0);
	}

	/** canonical awq:338-347：图标槽底色（已解锁 1.0 / 可解锁 0.6-0.8 闪动 / 其余 0.3）。 */
	private int slotTintColor(MiteAchievement achievement) {
		if (this.hasAchievementUnlocked(achievement)) {
			return 0xFFFFFFFF;
		}

		float shade;

		if (this.canUnlockAchievement(achievement)) {
			shade = pulse() < 0.6 ? 0.6F : 0.8F;
		} else {
			shade = 0.3F;
		}

		int channel = (int) (shade * 255.0F);
		return 0xFF000000 | (channel << 16) | (channel << 8) | channel;
	}

	// ---- canonical awq.g():150-154 ----
	private void renderTitle(GuiGraphicsExtractor graphics) {
		int frameX = (this.width - X_SIZE) / 2;
		int frameY = (this.height - Y_SIZE) / 2;
		// canonical 为字面量 "Achievements"（端口按用户要求走语言表 gui.achievements），无阴影，色 4210752。
		graphics.text(this.font, Component.translatable("gui.achievements"), frameX + 15, frameY + 5,
				argb(4210752), false);
	}

	// ---- canonical awq:397-451：自定义 tooltip ----
	private void renderTooltip(GuiGraphicsExtractor graphics, MiteAchievement achievement, int mouseX, int mouseY) {
		String title = MiteAchievementIcons.title(achievement.name());

		String description = MiteAchievementIcons.description(achievement.name());
		int textX = mouseX + 12;
		int textY = mouseY - 4;
		boolean locked = !this.canUnlockAchievement(achievement) && !this.hasAchievementUnlocked(achievement);

		if (locked) {
			int width = Math.max(this.font.width(title), 120);
			MiteAchievement referTo = achievement;

			while (!this.haveAllParentAchievementsBeenUnlocked(referTo, true)) {
				referTo = referTo.parent();
			}

			String see = Component.translatable("gui.achievement.see",
					Component.literal(MiteAchievementIcons.title(referTo.name()))).getString();
			int height = wrappedHeight(see, width);
			graphics.fill(textX - 3, textY - 3, textX + width + 3, textY + height + 12 + 3, argb(-1073741824));
			this.drawSplitString(graphics, see, textX, textY + 12, width, -9416624);
		} else {
			int width = Math.max(this.font.width(title), achievement.tooltipWidth());

			if (this.hasAchievementUnlocked(achievement) && viewMode == VIEW_MODE_THIS_WORLD) {
				width = Math.max(width, this.font.width(this.getTakenByText(achievement)));
			}

			int height = wrappedHeight(description, width);

			if (this.hasAchievementUnlocked(achievement)) {
				height += 12;
			}

			if (achievement == MiteAchievement.buildBetterPickaxe()) {
				height += 12;
			}

			graphics.fill(textX - 3, textY - 3, textX + width + 3, textY + height + 3 + 12, argb(-1073741824));
			this.drawSplitString(graphics, description, textX, textY + 12, width,
					locked ? 5263440 : -6250336);

			if (achievement == MiteAchievement.buildBetterPickaxe()) {
				// canonical `this.o.a(String,int,int,int)` = drawStringWithShadow；端口按用户要求走语言表
				//（R196 为字面量 "Unlocks villages"）。
				graphics.text(this.font, Component.translatable("gui.achievement.unlocksVillages"),
						textX, textY + height + 4 - (this.hasAchievementUnlocked(achievement) ? 12 : 0),
						argb(12619872));
			}

			if (this.hasAchievementUnlocked(achievement)) {
				graphics.text(this.font,
						viewMode == VIEW_MODE_THIS_WORLD ? this.getTakenByText(achievement)
								: Component.translatable("achievement.taken").getString(),
						textX, textY + height + 4, argb(-7302913));
			}
		}

		graphics.text(this.font, title, textX, textY,
				argb(locked ? (achievement.isSpecial() ? -8355776 : -8355712)
						: (achievement.isSpecial() ? -128 : -1)));
	}

	// ---- canonical awq:156-191 ----
	private boolean hasAchievementUnlocked(MiteAchievement achievement) {
		if (viewMode == VIEW_MODE_PLAYER) {
			return MiteAchievementClient.hasPlayerAchievementUnlocked(achievement.statId(), this.localUsername());
		}

		// 登记：view_mode 1 = 本世界镜像；view_mode 2（端口无全库 stat 文件）以本世界镜像近似。
		return MiteAchievementClient.hasWorldAchievementUnlocked(achievement.statId());
	}

	private boolean canUnlockAchievement(MiteAchievement achievement) {
		return this.haveAllParentAchievementsBeenUnlocked(achievement, true);
	}

	private boolean haveAllParentAchievementsBeenUnlocked(MiteAchievement achievement, boolean includeSecondParents) {
		if (includeSecondParents && achievement.hasSecondParent()
				&& this.hasAchievementUnlocked(achievement.secondParent())
				&& this.haveAllParentAchievementsBeenUnlocked(achievement.secondParent(), true)) {
			return true;
		}

		MiteAchievement current = achievement;

		while (current.parent() != null) {
			current = current.parent();

			if (!this.hasAchievementUnlocked(current)) {
				return false;
			}

			if (includeSecondParents && current.hasSecondParent()
					&& this.hasAchievementUnlocked(current.secondParent())
					&& this.haveAllParentAchievementsBeenUnlocked(current.secondParent(), true)) {
				return true;
			}
		}

		return true;
	}

	// ---- canonical awq.getTakenByText:503-506 ----
	private String getTakenByText(MiteAchievement achievement) {
		MiteWorldAchievementPayload payload = MiteAchievementClient.worldAchievement(achievement.statId());

		if (payload == null) {
			return "";
		}

		return Component.translatable("gui.achievement.takenBy", payload.username()).getString();
	}

	// ---- canonical awq.f():508-511 ----
	@Override
	public boolean isPauseScreen() {
		return true;
	}

	// ---- helpers ----

	private String localUsername() {
		return this.minecraft.player == null ? "" : this.minecraft.player.getName().getString();
	}

	/** R196 {@code avi.b(String,int)} = lineHeight × 行数。 */
	private int wrappedHeight(String text, int width) {
		return this.font.lineHeight * this.font.split(Component.literal(text), width).size();
	}

	/** R196 {@code avi.a(String,int,int,int,int)} = drawSplitString（无阴影）。 */
	private void drawSplitString(GuiGraphicsExtractor graphics, String text, int x, int y, int width, int color) {
		List<FormattedCharSequence> lines = this.font.split(Component.literal(text), width);
		int lineY = y;

		for (FormattedCharSequence line : lines) {
			graphics.text(this.font, line, x, lineY, argb(color), false);
			lineY += this.font.lineHeight;
		}
	}

	/** R196 FontRenderer 对 alpha==0 的颜色置 1.0（{@code avi} renderString）；26.3 text 需 ARGB。 */
	private static int argb(int color) {
		return (color & 0xFF000000) == 0 ? 0xFF000000 | color : color;
	}

	private static Identifier tile(String name) {
		return Identifier.fromNamespaceAndPath("mite", "textures/gui/achievement/tile_" + name + ".png");
	}
}
