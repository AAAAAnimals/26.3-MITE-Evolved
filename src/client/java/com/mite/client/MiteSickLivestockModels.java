package com.mite.client;

import java.util.Set;
import net.minecraft.client.model.AdultAndBabyModelPair;
import net.minecraft.client.model.BabyModelTransform;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.animal.sheep.SheepFurModel;
import net.minecraft.client.model.animal.sheep.SheepModel;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** The R196 sick skins use the original 64x32 geometry, including on young animals. */
public final class MiteSickLivestockModels {
	private static final Set<String> HEAD = Set.of("head");

	private MiteSickLivestockModels() { }

	public static SheepModel sheep(boolean baby) {
		// bbv:5-11 and bbt:13-31: the same atlas is used at both ages.
		MeshDefinition mesh = QuadrupedModel.createBodyMesh(12, false, false, CubeDeformation.NONE);
		var root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-3, -4, -6, 6, 6, 8), PartPose.offset(0, 6, -8));
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(28, 8)
				.addBox(-4, -10, -7, 8, 16, 6), PartPose.offsetAndRotation(0, 5, 2, (float) (Math.PI / 2), 0, 0));
		return new SheepModel(sheepLayer(LayerDefinition.create(mesh, 64, 32), baby).bakeRoot()) {
			@Override public void setupAnim(SheepRenderState state) {
				super.setupAnim(state);
				this.head.y = (baby ? 14 : 6) + state.headEatPositionScale * 9.0F;
			}
		};
	}

	public static SheepFurModel sheepFur(boolean baby) {
		return new SheepFurModel(sheepLayer(SheepFurModel.createFurLayer(), baby).bakeRoot()) {
			@Override public void setupAnim(SheepRenderState state) {
				super.setupAnim(state);
				this.head.y = (baby ? 14 : 6) + state.headEatPositionScale * 9.0F;
			}
		};
	}

	private static LayerDefinition sheepLayer(LayerDefinition adult, boolean baby) {
		return baby ? adult.apply(new BabyModelTransform(false, 8, 4, HEAD)) : adult;
	}

	public static AdultAndBabyModelPair<ChickenModel> chicken() {
		// AdultChickenModel has the bbe:13-38 geometry and UVs; bbe:44-59 scales only the body.
		LayerDefinition adult = AdultChickenModel.createBodyLayer();
		return new AdultAndBabyModelPair<>(new AdultChickenModel(adult.bakeRoot()),
				new AdultChickenModel(adult.apply(new BabyModelTransform(HEAD)).bakeRoot()));
	}

	public static AdultAndBabyModelPair<CowModel> cow() {
		// bbf:2-21 and bbt:20-31,34-50. The host cow's muzzle and 64x64 atlas do not fit this skin.
		MeshDefinition mesh = new MeshDefinition();
		var root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
				.addBox(-4, -4, -6, 8, 8, 6).texOffs(22, 0).addBox(-5, -5, -4, 1, 3, 1)
				.texOffs(22, 0).addBox(4, -5, -4, 1, 3, 1), PartPose.offset(0, 4, -8));
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(18, 4)
				.addBox(-6, -10, -7, 12, 18, 10).texOffs(52, 0).addBox(-2, 2, -8, 4, 6, 1),
				PartPose.offsetAndRotation(0, 5, 2, (float) (Math.PI / 2), 0, 0));
		CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4);
		root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-4, 12, 7));
		root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(4, 12, 7));
		root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-4, 12, -6));
		root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(4, 12, -6));
		LayerDefinition adult = LayerDefinition.create(mesh, 64, 32);
		return new AdultAndBabyModelPair<>(new CowModel(adult.bakeRoot()),
				new CowModel(adult.apply(new BabyModelTransform(false, 8, 6, HEAD)).bakeRoot()));
	}
}
