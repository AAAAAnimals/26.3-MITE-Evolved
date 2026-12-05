package com.mite.client;

import net.minecraft.client.model.VillagerLikeModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;

/**
 * R196 村民模型几何（F-0930）。
 *
 * <p><b>canonical 逐盒对照</b>（{@code reference/MITE-R196-verified-src/bch.java:9-37}，构造参数
 * {@code bch(0.0F)} —— {@code bhu.java:12-14} 成年与幼年共用**同一个**模型实例，幼年只靠渲染缩放）：
 * <pre>
 *   head      tex(0,0)   box(-4,-10,-4, 8,10,8)        rotationPoint (0, var2, 0)          :15-16
 *   nose      tex(24,0)  box(-1,-1,-6, 2,4,2)          rotationPoint (0, var2-2, 0)，head 子件 :18-20
 *   body      tex(16,20) box(-4,0,-3, 8,12,6)          rotationPoint (0, var2, 0)          :22-23
 *   jacket    tex(0,38)  box(-4,0,-3, 8,18,6, var1+0.5) —— 与 body **同一个** ModelRenderer  :24
 *   arms      tex(44,22) box(-8,-2,-2, 4,8,4) + box(4,-2,-2, 4,8,4) + tex(40,38) box(-4,2,-2, 8,4,4)  :27-29
 *   right_leg tex(0,22)  box(-2,0,-2, 4,12,4)          rotationPoint (-2, 12+var2, 0)      :30-32
 *   left_leg  tex(0,22)  box(-2,0,-2, 4,12,4) mirror   rotationPoint ( 2, 12+var2, 0)      :33-36
 * </pre>
 * 其中 {@code var1} 是构造时的成长变形量（这里的实例为 {@code 0.0F}）、{@code var2} 是 y 偏移（{@code 0.0F}）。
 *
 * <p><b>两处与 26.3 原版几何的实质差异</b>（正是本条要修的）：
 * <ol>
 *   <li>原版 {@code VillagerModel.java:50} 的 jacket 高 **20**（{@code box(-4,0,-3,8,20,6, deform 0.5)}），
 *       canonical 高 **18**（{@code bch.java:24}）——本类按 18；</li>
 *   <li>原版另有 {@code hat}（{@code VillagerModel.java:37-39}，tex(32,0) deform 0.51）与
 *       {@code hat_rim}（{@code :40-44}，tex(30,47) 旋转 -π/2），canonical 的 {@code bch} **没有**这两个部件
 *       ——本类不建。</li>
 * </ol>
 * 其余盒（head/nose/body/arms×3/legs×2）与原版同 texOffs 同尺寸，但 canonical 的**左臂未做 mirror**
 * （{@code bch.java:28} 无 {@code .i = true}，只有左腿 {@code :34} 置 mirror），故这里左臂不加 {@code .mirror()}。
 *
 * <p><b>动画</b>（{@code bch.java:49-60}）：head 的 yaw→{@code yRot}、pitch→{@code xRot}；两腿
 * {@code rotateAngleX = sin/cos(limbSwing*0.6662F)*1.4F*limbSwingAmount*0.5F}（左右反相、yRot 归零）；
 * 手臂不随动画摆动，而是每帧把**绝对**姿态写死为 rotationPoint {@code (0, 3, -1)} +
 * {@code rotateAngleX = -0.75}（{@code :53-55} 覆盖了 {@code :26} 的 {@code (0, var2+2, 0)}）
 * ——与原版 {@code VillagerModel.java:52-62} 的 {@code offsetAndRotation(0,3,-1,-0.75,0,0)} 同值。
 *
 * <p>无状态字段的 {@code setupAnim} 复用 {@link VillagerModel} 的实现（head/legs/arms 的命名与语义一致）。
 */
public class MiteVillagerModel extends VillagerModel implements VillagerLikeModel<VillagerRenderState> {
	public MiteVillagerModel(ModelPart root) {
		super(root);
	}

	/** canonical {@code bch.java:13-37}，{@code var1 = 0.0F}、{@code var2 = 0.0F}（{@code bhu.java:13}）。 */
	public static LayerDefinition createBodyLayer() {
		float growth = 0.0F;
		float yOffset = 0.0F;
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition head = root.addOrReplaceChild("head",
				CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 10.0F, 8.0F,
						new CubeDeformation(growth)),
				PartPose.offset(0.0F, yOffset, 0.0F));
		head.addOrReplaceChild("nose",
				CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -1.0F, -6.0F, 2.0F, 4.0F, 2.0F,
						new CubeDeformation(growth)),
				PartPose.offset(0.0F, -2.0F, 0.0F));
		root.addOrReplaceChild("body",
				CubeListBuilder.create()
						.texOffs(16, 20).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 12.0F, 6.0F, new CubeDeformation(growth))
						.texOffs(0, 38).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 18.0F, 6.0F,
								new CubeDeformation(growth + 0.5F)),
				PartPose.offset(0.0F, yOffset, 0.0F));
		root.addOrReplaceChild("arms",
				CubeListBuilder.create()
						.texOffs(44, 22).addBox(-8.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(growth))
						.texOffs(44, 22).addBox(4.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(growth))
						.texOffs(40, 38).addBox(-4.0F, 2.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(growth)),
				PartPose.offsetAndRotation(0.0F, 3.0F, -1.0F, -0.75F, 0.0F, 0.0F));
		root.addOrReplaceChild("right_leg",
				CubeListBuilder.create().texOffs(0, 22).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F,
						new CubeDeformation(growth)),
				PartPose.offset(-2.0F, 12.0F + yOffset, 0.0F));
		root.addOrReplaceChild("left_leg",
				CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F,
						new CubeDeformation(growth)),
				PartPose.offset(2.0F, 12.0F + yOffset, 0.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}
}
