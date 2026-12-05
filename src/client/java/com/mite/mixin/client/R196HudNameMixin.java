package com.mite.mixin.client;

import com.mite.client.MiteClientCurse;
import com.mite.client.MiteHeldItemName;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * #1(b) 手持名完整链（R196 {@code avj:234-263} 绘制 + {@code avj:1048-1064} 计时 + {@code avj:231} 诅咒互斥）。
 *
 * <p>现代 {@code Hud.extractSelectedItemName:632-654} 用 {@code getHoverName()} + rarity 色 + {@code CUSTOM_NAME} 斜体 +
 * **{@code textWithBackdrop}** 绘制 ⇒ 与 R196（MITE 样式名、无 backdrop、固定 40、{@code heldItemTooltips} 门）不同，
 * 故**无条件取消**现代绘制，改由 {@link MiteHeldItemName} 画（R196 关掉 {@code D} 后**完全没有**手持名）。
 *
 * <p>计时注入在现代 {@code Hud.tick()} TAIL（其 {@code toolHighlightTimer} 路径因绘制被取消而无副作用，不动它）。
 */
@Mixin(Hud.class)
public class R196HudNameMixin {
	/** canonical {@code avj:1048-1064}：每 tick 更新 {@code q}/{@code r}（比较键 = MITE 样式显示名文本，固定 40）。 */
	@Inject(method = "tick()V", at = @At("TAIL"))
	private void mite$r196HeldNameTick(CallbackInfo ci) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.player == null) {
			return;                                        // canonical：`if (this.g.h != null)`
		}

		ItemStack selected = minecraft.player.getInventory().getSelectedItem();   // R196 `getCurrentItemStack()`
		MiteHeldItemName.tick(selected.isEmpty() ? null : selected);
	}

	/**
	 * canonical {@code avj:234-263}（绘制）+ {@code avj:231}（诅咒互斥）。
	 * 现代绘制（含其 {@code toolHighlightTimer} 路径与 {@code textWithBackdrop}）**一律取消**。
	 */
	@Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true)
	private void mite$r196HeldNameDraw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		ci.cancel();

		if (MiteClientCurse.notifyCounter() > 0 && MiteClientCurse.cursed()) {
			MiteHeldItemName.markCurseDrawn();             // avj:231 `this.q = 0`
			return;
		}

		MiteHeldItemName.draw(graphics);
	}
}
