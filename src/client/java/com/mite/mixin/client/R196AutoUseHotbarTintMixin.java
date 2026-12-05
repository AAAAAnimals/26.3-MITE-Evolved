package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.client.MiteAutoUseMode;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * #4 尾项（R196 自动使用模式）：**手持槽高亮着色**。
 *
 * <p>canonical {@code avj:120-131}（HUD 快捷栏绘制，外层门 `avj:113` `!chatOpen && gui_mode == 0`）：
 * <pre>
 * this.b(var6/2 - 91, var7 - 22, 0, 0, 182, 22);                       // 快捷栏背景（不染）
 * if (this.g.c.auto_use_mode_item != null) { GL11.glColor4f(0.8F, 1.0F, 0.7F, 1.0F); }
 * this.b(var6/2 - 91 - 1 + var31.c * 20, var7 - 22 - 1, 0, 22, 24, 22);// 手持槽**选中高亮**（染色层）
 * if (this.g.c.auto_use_mode_item != null) { GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F); }
 * </pre>
 * ⇒ 语义 = **仅**把「当前手持槽的高亮」染成 {@code (0.8, 1.0, 0.7)}，其余层与其它槽不染。
 *
 * <p>26.3 适配（`javap -c` 实核）：HUD = `net.minecraft.client.gui.Hud`；快捷栏本体在
 * {@code extractItemHotbar(GuiGraphicsExtractor, DeltaTracker)}，选中高亮 = `HOTBAR_SELECTION_SPRITE`
 * （`hud/hotbar_selection`），其 `blitSprite(RenderPipeline, Identifier, int,int,int,int)` 即以
 * {@code 0xFFFFFFFF} 绘制（无颜色参数）。26.3 无全局颜色态（无 `RenderSystem.setColor`；`RenderSystem` 类在本版不存在）
 * ⇒ 染色只能**按调用传 ARGB int**：`blitSprite(..., int color)` 重载经同一 `GuiSpriteScaling` 分派并写入
 * `BlitRenderState.color` → `VertexConsumer.setColor(int)`（**无需自定义 RenderPipeline**）。
 *
 * <p>本 mixin 用 MixinExtras `@WrapOperation` 拦该 `blitSprite` 调用点族（4 处同描述符调用：背景/选中/副手左/副手右），
 * **以精灵路径判定**只对选中高亮生效（不依赖 ordinal 假设）；未启用自动使用模式时**原样透传** ⇒ 零行为变更。
 *
 * <p>新增 mixin ⇒ 已登记启动期实测欠账；视觉项**无离线验收**（夜窗目视）。**未游戏验证。**
 */
@Mixin(Hud.class)
public class R196AutoUseHotbarTintMixin {
	/** R196 原版快捷栏选中高亮精灵路径（`Hud.HOTBAR_SELECTION_SPRITE` 的路径部分）。 */
	private static final String MITE_HOTBAR_SELECTION_PATH = "hud/hotbar_selection";

	/** canonical `avj:125` 的 `GL11.glColor4f(0.8F, 1.0F, 0.7F, 1.0F)`。 */
	private static final int MITE_AUTO_USE_TINT = ARGB.colorFromFloat(1.0F, 0.8F, 1.0F, 0.7F);

	@WrapOperation(method = "extractItemHotbar", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void mite$autoUseModeSelectionTint(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
			int x, int y, int width, int height, Operation<Void> original) {
		if (MiteAutoUseMode.autoUseModeItem() != null
				&& MITE_HOTBAR_SELECTION_PATH.equals(sprite.getPath())) {
			// canonical avj:124-126：auto_use_mode_item != null ⇒ 选中高亮着 (0.8, 1.0, 0.7)。
			graphics.blitSprite(pipeline, sprite, x, y, width, height, MITE_AUTO_USE_TINT);
			return;
		}

		original.call(graphics, pipeline, sprite, x, y, width, height);
	}
}
