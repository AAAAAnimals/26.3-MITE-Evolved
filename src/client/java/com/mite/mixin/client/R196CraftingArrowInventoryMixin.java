package com.mite.mixin.client;

import com.mite.content.MiteCraftingTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-242 · RS-013（生存物品栏 2x2 侧）：画出 R196 的持续制作进度箭头。
 *
 * <p><b>canonical 证据（逐行）</b>：{@code axv.java:55-57} —
 * {@code if (this.f.h.crafting_ticks > 0) this.b(var4 + 125, var5 + 36, 176, 0, this.f.h.crafting_ticks * 17 / this.f.h.crafting_period, 14);}
 * （{@code var4/var5} = GUI 左上角；源图 (u=176,v=0)，宽按进度缩放、高 14，贴图 = 该界面底图 {@code inventory.png}）。
 * 该坐标属于 R196 的 1.6.4 版式（2x2 合成格 (88,26) 起，见 {@link R196InventoryLayoutMixin}），故本 mixin 与
 * RS-011 是一对；若将来回退版式，必须同时回退本箭头。
 */
@Mixin(InventoryScreen.class)
public abstract class R196CraftingArrowInventoryMixin {
	private static final Identifier MITE$INVENTORY =
			Identifier.withDefaultNamespace("textures/gui/container/inventory.png");

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void mite$r196InventoryCraftArrow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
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
		// canonical axv:56 -- var4 + 125, var5 + 36, u=176, v=0, w = ticks*17/period, h=14
		graphics.blit(RenderPipelines.GUI_TEXTURED, MITE$INVENTORY, accessor.mite$leftPos() + 125,
				accessor.mite$topPos() + 36, 176.0F, 0.0F, ticks * 17 / period, 14, 256, 256);
	}
}
