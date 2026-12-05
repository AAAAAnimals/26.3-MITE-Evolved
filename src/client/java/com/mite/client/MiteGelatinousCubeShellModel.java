package com.mite.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * R196 凝胶立方体**外壳**模型（O-202 · UV-163-R6）。
 *
 * <p>canonical：{@code ModelGelatinousCube.java:7-9}（构造参数 {@code 0}，见 {@code bgl.java:56-59} 的第二模型）
 * ⇒ 单个 {@code box(-4.0F, 16.0F, -4.0F, 8,8,8)}、{@code texOffs(0, 0)}。
 *
 * <p>该外壳由 {@code RenderGelatinousCube.shouldRenderPass:30-36} 在 **pass 0** 以
 * {@code glEnable(GL_BLEND) + glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)} 绘制 ⇒ 半透明第二遍；
 * 端口落到渲染器的 {@code ShellLayer}（{@code RenderTypes.entityTranslucentCull}）。
 */
public class MiteGelatinousCubeShellModel extends EntityModel<MiteGelatinousCubeRenderState> {
	public MiteGelatinousCubeShellModel(ModelPart root) {
		super(root);
	}

	/** canonical {@code ModelGelatinousCube.java:7-9}（{@code par1 = 0}）。 */
	public static LayerDefinition createShellLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("cube",
				CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 16.0F, -4.0F, 8.0F, 8.0F, 8.0F),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void setupAnim(MiteGelatinousCubeRenderState state) {
		// canonical ModelGelatinousCube 无动画。
	}
}
