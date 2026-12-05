package com.mite.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * R196 凝胶立方体**内层**模型（O-202 · UV-163-R6）。
 *
 * <p>canonical：{@code ModelGelatinousCube.java:10-19} 的 {@code par1 > 0} 分支
 * （构造参数 {@code 16}，见 {@code bgl.java:56-59} 的第一模型）：
 * <pre>
 *   bodies    = box(-3.0F, 17.0F, -3.0F, 6,6,6)  texOffs(0, 16)   // :11-12
 *   right_eye = box(-3.25F, 18.0F, -3.5F, 2,2,2) texOffs(32, 0)   // :13-14
 *   left_eye  = box( 1.25F, 18.0F, -3.5F, 2,2,2) texOffs(32, 4)   // :15-16
 *   mouth     = box( 0.0F, 21.0F, -3.5F, 1,1,1)  texOffs(32, 8)   // :17-18
 * </pre>
 * 坐标与 26.3 的方块生物模型空间一致（参考 {@code SlimeModel.createInnerBodyLayer}），可逐值直取。
 *
 * <p>canonical {@code ModelGelatinousCube.java:22-33} 只渲染静态部件（无旋转/摆臂）⇒ {@code setupAnim} 为空。
 */
public class MiteGelatinousCubeModel extends EntityModel<MiteGelatinousCubeRenderState> {
	public MiteGelatinousCubeModel(ModelPart root) {
		super(root);
	}

	/** canonical {@code ModelGelatinousCube.java:8-18}（{@code par1 = 16}）。 */
	public static LayerDefinition createInnerLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("cube",
				CubeListBuilder.create().texOffs(0, 16).addBox(-3.0F, 17.0F, -3.0F, 6.0F, 6.0F, 6.0F),
				PartPose.ZERO);
		root.addOrReplaceChild("right_eye",
				CubeListBuilder.create().texOffs(32, 0).addBox(-3.25F, 18.0F, -3.5F, 2.0F, 2.0F, 2.0F),
				PartPose.ZERO);
		root.addOrReplaceChild("left_eye",
				CubeListBuilder.create().texOffs(32, 4).addBox(1.25F, 18.0F, -3.5F, 2.0F, 2.0F, 2.0F),
				PartPose.ZERO);
		root.addOrReplaceChild("mouth",
				CubeListBuilder.create().texOffs(32, 8).addBox(0.0F, 21.0F, -3.5F, 1.0F, 1.0F, 1.0F),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void setupAnim(MiteGelatinousCubeRenderState state) {
		// canonical ModelGelatinousCube 无动画（:22-33 只做 render）。
	}
}
