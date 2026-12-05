package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteChestMetal;
import com.mite.client.MiteChestSprites;

import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 金属强箱**箱体渲染**（C 21:4x §2；GM 裁决归 B）。
 *
 * <p>R196：强箱 = 真箱子（`BlockStrongbox extends ank`），每金属独立渲染模型（`bfd.java:5-11/19-32`），
 * **永不双联**（`ary:207` 排除 `BlockStrongbox`）⇒ 只需 `entity/chest/<metal>_single.png`。
 *
 * <p>26.3 机制：`BlockEntityRenderers.register(MITE_CHEST, ChestRenderer::new)`（见 `MiteModClient`）+
 * 方块态指向**无元素**模型 ⇒ 由 `ChestRenderer` 画。`ChestRenderer.submit` 的贴图来自
 * `Sheets.chooseSprite(state.material, state.type)`，而 `ChestRenderState` **不含方块身份** ⇒
 * ① 在 `extractRenderState` 尾部把金属写进 `ChestRenderState`（经 {@link MiteChestMetal}）；
 * ② 在 `submit` 内把 `chooseSprite(...)` 的返回值换成金属 sprite。
 *
 * <p>本 mixin 在 **`required:false`** 配置（`mite.strongbox.mixins.json`）⇒ 万一注入失败**只告警**：
 * 此时强箱仍由 `ChestRenderer` 以**原版木箱**贴图渲染（可见、不崩），不会变隐形。
 *
 * <p><b>未游戏验证</b>：注入点已 **javap 自证** ——
 * ① {@code ChestRenderer.extractRenderState} 实字节码描述符 =
 * {@code (Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V}
 * （泛型 {@code T} 擦除为 {@code BlockEntity}）；
 * ② {@code ChestRenderer.submit} 内 {@code Sheets.chooseSprite(…)} 为**唯一**调用点（javap -c 行 47）。
 */
@Mixin(ChestRenderer.class)
public abstract class MiteChestRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
	private void mite$strongboxMetal(BlockEntity blockEntity, ChestRenderState state, float partialTicks,
			Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress, CallbackInfo ci) {
		((MiteChestMetal) (Object) state).mite$setMetal(MiteChestSprites.metalOf(blockEntity.getBlockState().getBlock()));
	}

	@ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/Sheets;chooseSprite(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState$ChestMaterialType;Lnet/minecraft/world/level/block/state/properties/ChestType;)Lnet/minecraft/client/resources/model/sprite/SpriteId;"))
	private SpriteId mite$strongboxSprite(SpriteId original, ChestRenderState state) {
		String metal = ((MiteChestMetal) (Object) state).mite$metal();

		return metal == null ? original : MiteChestSprites.sprite(metal);
	}
}
