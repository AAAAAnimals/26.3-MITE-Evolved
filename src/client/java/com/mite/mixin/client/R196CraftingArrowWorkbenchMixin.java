package com.mite.mixin.client;

import com.mite.content.MiteCraftingTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-242 · RS-013（工作台侧）：画出 R196 的持续制作进度箭头（此前端口只有数据、没有绘制）。
 *
 * <p><b>canonical 证据（逐行）</b>：{@code axk.java:26-28} —
 * {@code if (player.crafting_ticks > 0) this.b(var4 + 90, var5 + 34, 176, 0, player.crafting_ticks * 23 / player.crafting_period, 16);}
 * （{@code var4/var5} = GUI 左上角；源图 (u=176,v=0)，宽按进度缩放、高 16，贴图 = 该界面底图 {@code crafting_table.png}）。
 * 进度来源：{@code bcw.java:1336}（S2C 写入 {@code crafting_ticks}）⇒ 端口由 {@link com.mite.content.MiteCraftingProgressPayload} 补通道；
 * 递增见 {@code MITEContainerCrafting.java:93}。
 *
 * <p><b>登记</b>：R196 在 {@code crafting_ticks == 0} 时不画（照搬）；{@code period <= 0} 时跳过以免除零
 * （R196 该字段恒 &ge; 1，见 {@code bex.getCraftingPeriod()}）。
 */
@Mixin(CraftingScreen.class)
public abstract class R196CraftingArrowWorkbenchMixin {
	private static final Identifier MITE$CRAFTING_TABLE =
			Identifier.withDefaultNamespace("textures/gui/container/crafting_table.png");

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void mite$r196CraftArrow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;

		if (!(self.getMenu() instanceof MiteCraftingTier tier)) {
			return;
		}

		int ticks = tier.mite$getCraftingTicks();
		int period = tier.mite$getCraftingPeriod();

		if (ticks <= 0 || period <= 0) {
			return;
		}

		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
		// canonical axk:27 -- var4 + 90, var5 + 34, u=176, v=0, w = ticks*23/period, h=16
		graphics.blit(RenderPipelines.GUI_TEXTURED, MITE$CRAFTING_TABLE, accessor.mite$leftPos() + 90,
				accessor.mite$topPos() + 34, 176.0F, 0.0F, ticks * 23 / period, 16, 256, 256);
	}
}
