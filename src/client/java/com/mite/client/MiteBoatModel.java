package com.mite.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.BoatRenderState;

/** Exact five-board, oarless R196 bbb model; UVs use the original 64x32 boat.png. */
public final class MiteBoatModel extends EntityModel<BoatRenderState> {
	public MiteBoatModel(ModelPart root) { super(root); }

	public static LayerDefinition createBodyLayer() {
		var mesh = new MeshDefinition();
		var root = mesh.getRoot();
		root.addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(0, 8)
				.addBox(-12, -8, -3, 24, 16, 4), PartPose.offsetAndRotation(0, 4, 0, (float) (Math.PI / 2), 0, 0));
		root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-10, -7, -1, 20, 6, 2), PartPose.offsetAndRotation(-11, 4, 0, 0, (float) (Math.PI * 3 / 2), 0));
		root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-10, -7, -1, 20, 6, 2), PartPose.offsetAndRotation(11, 4, 0, 0, (float) (Math.PI / 2), 0));
		root.addOrReplaceChild("front", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-10, -7, -1, 20, 6, 2), PartPose.offsetAndRotation(0, 4, -9, 0, (float) Math.PI, 0));
		root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-10, -7, -1, 20, 6, 2), PartPose.offset(0, 4, 9));
		return LayerDefinition.create(mesh, 64, 32);
	}
}
