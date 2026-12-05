package com.mite.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.util.Mth;

/**
 * R196 bat model {@code baz} (64x64). The R196 bat textures (vampire / nightwing) are laid out
 * for this legacy geometry; the modern 32x32 BatModel samples the wrong UVs.
 * Geometry and animation follow baz.java:9-91 line by line.
 */
public class MiteLegacyBatModel extends EntityModel<BatRenderState> {
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart rightWing;
	private final ModelPart leftWing;
	private final ModelPart rightWingTip;
	private final ModelPart leftWingTip;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// baz:12-20 head + ears
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-3.0F, -3.0F, -3.0F, 6, 6, 6), PartPose.ZERO);
		head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(24, 0)
				.addBox(-4.0F, -6.0F, -2.0F, 3, 4, 1), PartPose.ZERO);
		head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(24, 0).mirror()
				.addBox(1.0F, -6.0F, -2.0F, 3, 4, 1), PartPose.ZERO);
		// baz:21-23 body (+ legs box at 0,34)
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16)
				.addBox(-3.0F, 4.0F, -3.0F, 6, 12, 6).texOffs(0, 34).addBox(-5.0F, 16.0F, 0.0F, 10, 6, 1),
				PartPose.ZERO);
		// baz:24-38 wings
		PartDefinition rightWing = body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(42, 0)
				.addBox(-12.0F, 1.0F, 1.5F, 10, 16, 1), PartPose.ZERO);
		rightWing.addOrReplaceChild("right_wing_tip", CubeListBuilder.create().texOffs(24, 16)
				.addBox(-8.0F, 1.0F, 0.0F, 8, 12, 1), PartPose.offset(-12.0F, 1.0F, 1.5F));
		PartDefinition leftWing = body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(42, 0).mirror()
				.addBox(2.0F, 1.0F, 1.5F, 10, 16, 1), PartPose.ZERO);
		leftWing.addOrReplaceChild("left_wing_tip", CubeListBuilder.create().texOffs(24, 16).mirror()
				.addBox(0.0F, 1.0F, 0.0F, 8, 12, 1), PartPose.offset(12.0F, 1.0F, 1.5F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	public MiteLegacyBatModel(ModelPart root) {
		super(root);
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.rightWing = this.body.getChild("right_wing");
		this.leftWing = this.body.getChild("left_wing");
		this.rightWingTip = this.rightWing.getChild("right_wing_tip");
		this.leftWingTip = this.leftWing.getChild("left_wing_tip");
	}

	@Override
	public void setupAnim(BatRenderState state) {
		super.setupAnim(state);
		float age = state.ageInTicks;
		float headYaw = state.yRot;
		float headPitch = state.xRot;
		if (state.isResting) {
			// baz:52-68 (hanging); offsets +/-0.0625 applied on top of rotation points
			this.head.xRot = headPitch * Mth.DEG_TO_RAD;
			this.head.yRot = (float) Math.PI - headYaw * Mth.DEG_TO_RAD;
			this.head.zRot = (float) Math.PI;
			this.head.setPos(0.0F, -2.0F + 0.0625F, 0.0F);
			this.rightWing.setPos(-3.0F, 0.0F - 0.0625F, 3.0F);
			this.leftWing.setPos(3.0F, 0.0F - 0.0625F, 3.0F);
			this.body.xRot = (float) Math.PI;
			this.body.yRot = 0.0F;
			this.rightWing.xRot = (float) (-Math.PI / 20);
			this.rightWing.yRot = (float) (-Math.PI * 2.0 / 5.0);
			this.rightWingTip.yRot = -1.7278761F;
			this.leftWing.xRot = this.rightWing.xRot;
			this.leftWing.yRot = -this.rightWing.yRot;
			this.leftWingTip.yRot = -this.rightWingTip.yRot;
		} else {
			// baz:69-81 (flying)
			this.head.xRot = headPitch * Mth.DEG_TO_RAD;
			this.head.yRot = headYaw * Mth.DEG_TO_RAD;
			this.head.zRot = 0.0F;
			this.head.setPos(0.0F, 0.0F, 0.0F);
			this.rightWing.setPos(0.0F, 0.0F, 0.0F);
			this.leftWing.setPos(0.0F, 0.0F, 0.0F);
			this.body.xRot = (float) (Math.PI / 4) + Mth.cos(age * 0.1F) * 0.15F;
			this.body.yRot = 0.0F;
			this.rightWing.yRot = Mth.cos(age * 1.3F) * (float) Math.PI * 0.25F;
			this.leftWing.yRot = -this.rightWing.yRot;
			this.rightWingTip.yRot = this.rightWing.yRot * 0.5F;
			this.leftWingTip.yRot = -this.rightWing.yRot * 0.5F;
		}
	}
}
