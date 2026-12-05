package com.mite.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.EnchantmentMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 附魔台客户端（**单槽 UI**，{@code vm}）：
 * <ul>
 *   <li>按钮文字：R196 {@code axr:125-157} 显示 {@code aau.getExperienceCost(vm.g[slot])}
 *       的总经验点数（等级 × 100），并使用 {@code axq} 同种子词表及 alt 符文字体；</li>
 *   <li>按钮门槛：现代按 {@code player.experienceLevel < cost} 与青金石数量禁用；R196 为
 *       {@code player.bJ(totalExperience) >= cost×100} 且**无青金石**。此处把 {@code experienceLevel}
 *       读取替换为 {@code totalExperience/100}（因 cost 为整数级，{@code t/100 < c} ⟺ {@code t < c×100}），
 *       并把 {@code getGoldCount()} 视为足量；</li>
 *   <li>悬浮提示：移除现代的青金石行（{@code container.enchant.lapis.*}）与等级行
 *       （{@code container.enchant.level.one/many}）——R196 提示仅含附魔名与等级要求。</li>
 * </ul>
 *
 * <p>背景图已替换为 1.6.4 原版 {@code assets/minecraft/textures/gui/container/enchanting_table.png}
 * （取自 {@code 1.6.4-MITE.jar}，与 MITE 资源包一致——包内未覆盖该文件）；青金石槽已由
 * {@code MiteEnchantMenuMixin} 移除，物品槽移至 R196 的 {@code (25,47)}。
 *
 * <p>未完成（登记）：按钮底图仍为现代 sprite（{@code container/enchanting_table/level_*}），
 * R196/1.6.4 的按钮底图位于 {@code enchanting_table.png} 的 {@code y=185} 起。
 */
@Mixin(EnchantmentScreen.class)
public class EnchantmentScreenMixin {
	@Redirect(method = "mouseClicked", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/EnchantmentMenu;clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z"))
	private boolean mite$enchantingSkillGate(EnchantmentMenu menu, net.minecraft.world.entity.player.Player player, int slot) {
		// axr:43: this gate is client UI only; vm's server method has no added skill gate.
		return (!com.mite.client.MiteSkillSettingsClient.skillsEnabled()
				|| ((com.mite.player.MitePlayerData) player).mite$hasSkill(com.mite.content.MiteSkill.ENCHANTING))
				&& menu.clickMenuButton(player, slot);
	}

	// 26.3 字节码里该字段访问的 owner 是**静态接收者类型** LocalPlayer（javap: // Field
	// net/minecraft/client/player/LocalPlayer.experienceLevel:I），不是声明类 Player
	// ⇒ target owner 必须写 LocalPlayer（写 Player 会 0 匹配 → 打开附魔台时建类期崩）。
	@Redirect(method = "extractRenderState", at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I"))
	private int mite$xpGateTooltip(LocalPlayer player, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float ignored) {
		return player.totalExperience / 100;
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/EnchantmentMenu;getGoldCount()I"))
	private int mite$noLapisTooltip(EnchantmentMenu menu) {
		return 3;
	}

	/** R196 提示不含青金石/等级行（花费由按钮文字与等级要求行表达）。 */
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setComponentTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;II)V"), index = 1)
	private java.util.List<net.minecraft.network.chat.Component> mite$dropLapisAndLevelLines(
			java.util.List<net.minecraft.network.chat.Component> texts) {
		texts.removeIf(text -> {
			if (text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents) {
				String key = contents.getKey();
				return key.startsWith("container.enchant.lapis") || key.equals("container.enchant.level.one")
						|| key.equals("container.enchant.level.many");
			}

			return false;
		});
		return texts;
	}

	/**
	 * O-261 · RS-015：R196/1.6.4 的附魔按钮底图在 {@code enchanting_table.png} 里（{@code axr.java:129/144/151}）：
	 * 可用 = {@code (0,166,108,19)}、悬停 = {@code (0,204,108,19)}、不可用 = {@code (0,185,108,19)}，位置都是
	 * {@code (leftPos+60, topPos+14+19i)}、尺寸 {@code 108x19}（与 26.3 {@code EnchantmentScreen:80-121} 的按钮
	 * 命中框与 sprite 尺寸**逐项一致** ⇒ 几何安全）。保留底图和书之后，在现代按钮绘制前替换整段选项层，
	 * 避免现代档位图标与 R196 符文同时进入渲染队列。
	 *
	 * <p>可用判定直接用 R196 语义（{@code vm.a(player, slot)}）：{@code cost > 0 && (totalExperience >= cost*100 ||
	 * 创造) }——不引入现代的「青金石 ≥ i+1」条件（R196 无青金石）。
	 */
	@Inject(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentScreen;extractBook(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V",
			shift = At.Shift.AFTER), cancellable = true)
	private void mite$r196EnchantButtons(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;

		if (player == null) {
			return;
		}

		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
		int xo = accessor.mite$leftPos();
		int yo = accessor.mite$topPos();
		boolean creative = player.getAbilities() != null && player.getAbilities().instabuild;
		EnchantmentMenu menu = ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) (Object) this).getMenu() instanceof EnchantmentMenu enchantMenu ? enchantMenu : null;
		if (menu == null) return;
		// axr:118 / axq:27: each frame starts from the menu seed, using java.util.Random.
		java.util.Random names = new java.util.Random(menu.getEnchantmentSeed());
		var font = net.minecraft.client.Minecraft.getInstance().font;

		for (int i = 0; i < 3; i++) {
			StringBuilder words = new StringBuilder();
			int wordCount = names.nextInt(2) + 3;
			for (int word = 0; word < wordCount; word++) {
				if (word > 0) words.append(' ');
				words.append(MITE$RUNE_WORDS[names.nextInt(MITE$RUNE_WORDS.length)]);
			}
			int cost = menu.costs[i];
			boolean affordable = cost > 0 && (creative || player.totalExperience >= cost * 100);
			boolean hovered = mouseX - (xo + 60) >= 0 && mouseY - (yo + 14 + 19 * i) >= 0
					&& mouseX - (xo + 60) < 108 && mouseY - (yo + 14 + 19 * i) < 19;
			int v = !affordable ? 185 : (hovered ? 204 : 166);
			graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, MITE$ENCHANTING_TABLE,
					xo + 60, yo + 14 + 19 * i, 0.0F, (float) v, 108, 19, 256, 256);
			if (cost > 0) {
				var runes = net.minecraft.network.chat.Component.literal(words.toString()).withStyle(
						net.minecraft.network.chat.Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(
								net.minecraft.resources.Identifier.withDefaultNamespace("alt"))));
				int runeColor = !affordable ? (6839882 & 16711422) >> 1 : hovered ? 16777088 : 6839882;
				graphics.textWithWordWrap(font, runes, xo + 62, yo + 16 + 19 * i, 104, 0xFF000000 | runeColor, false);
				String xp = Integer.toString(com.mite.content.MiteEnchantments.experienceCost(cost));
				graphics.text(font, xp, xo + 166 - font.width(xp), yo + 23 + 19 * i,
						0xFF000000 | (affordable ? 8453920 : 4226832));
			}
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$requiredEnchantingProfession(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
		if (player == null || !com.mite.client.MiteSkillSettingsClient.skillsEnabled()
				|| ((com.mite.player.MitePlayerData) player).mite$hasSkill(com.mite.content.MiteSkill.ENCHANTING)) return;
		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
		EnchantmentMenu menu = (EnchantmentMenu) ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) (Object) this).getMenu();
		for (int i = 0; i < 3; i++) {
			int cost = menu.costs[i];
			if (cost > 0 && (player.totalExperience >= cost * 100 || player.getAbilities().instabuild)
					&& mouseX >= accessor.mite$leftPos() + 60 && mouseX < accessor.mite$leftPos() + 168
					&& mouseY >= accessor.mite$topPos() + 14 + 19 * i && mouseY < accessor.mite$topPos() + 33 + 19 * i) {
				graphics.setComponentTooltipForNextFrame(net.minecraft.client.Minecraft.getInstance().font,
						java.util.List.of(net.minecraft.network.chat.Component.literal("Requires ")
								.append(net.minecraft.network.chat.Component.translatable("skill.enchanting.profession"))
								.withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
				break;
			}
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private static final String[] MITE$RUNE_WORDS = ("the elder scrolls klaatu berata niktu xyzzy bless curse light darkness fire air earth water hot dry cold wet ignite snuff embiggen twist shorten stretch fiddle destroy imbue galvanize enchant free limited range of towards inside sphere cube self other ball mental physical grow shrink demon elemental spirit animal creature beast humanoid undead fresh stale").split(" ");

	private static final net.minecraft.resources.Identifier MITE$ENCHANTING_TABLE =
			net.minecraft.resources.Identifier.withDefaultNamespace("textures/gui/container/enchanting_table.png");
}
