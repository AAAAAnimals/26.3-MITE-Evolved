package com.mite.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

/**
 * R196 {@code ModelInvisibleStalker}（工单 O-198 · UV-163-R2）。
 *
 * <p><b>canonical 证据</b>：{@code ModelInvisibleStalker.java:1-3} = {@code extends bbj(ModelBiped, 0,0,64,32)}
 * （经典 biped 网格，贴图 64×32）；手臂摆动覆写见 {@code :7-23}（逐行）：
 * <pre>
 *    float var8 = ls.a(this.p * (float) Math.PI);                                    // :9
 *    float var9 = ls.a((1.0F - (1.0F - this.p) * (1.0F - this.p)) * (float) Math.PI); // :10
 *    this.f.h = 0.0F; this.g.h = 0.0F;                                               // :11-12
 *    this.f.g = -(0.1F - var8 * 0.6F); this.g.g = 0.1F - var8 * 0.6F;                // :13-14
 *    this.f.f = -PI/2; this.g.f = -PI/2;                                             // :15-16
 *    this.f.f -= var8 * 1.2F - var9 * 0.4F; this.g.f -= var8 * 1.2F - var9 * 0.4F;   // :17-18
 *    this.f.h += cos(par3*0.09F)*0.05F + 0.05F; this.g.h -= ...                      // :19-20
 *    this.f.f += sin(par3*0.067F)*0.05F; this.g.f -= ...                             // :21-22
 * </pre>
 * 其中 {@code f}/{@code g} = 右/左臂（{@code bbj}），{@code .f/.g/.h} = X/Y/Z 旋转（1.6.4 约定）；
 * {@code this.p} = 攻击挥动进度（{@code bhb.java:40,304-305 → of.java:2263-2269}），
 * 对应现代 {@code ArmedEntityRenderState.swingAnimation}（渲染器从 {@code LivingEntity.getSwingAnimation} 每帧提取）；
 * {@code par3} = {@code ageInTicks}。
 *
 * <p><b>端口实现（适配登记）</b>：网格复用现代人形网格（{@code ModelLayers.ZOMBIE} 的 box 布局与 1.6.4 biped 相同、
 * UV 也落在 64×32 上半区 ⇒ 与 R196 的 64×32 贴图兼容）；**动画按 canonical 逐行复刻**（不叠加基础走路摆动）。
 */
public class MiteInvisibleStalkerModel<S extends HumanoidRenderState> extends HumanoidModel<S> {
	/**
	 * canonical {@code ModelInvisibleStalker.java:1-3}：{@code ModelBiped(0,0,64,32)} ⇒ 纹理 **64×32**。
	 * 网格与 texOffs 沿用 {@link HumanoidModel#createMesh}（= 1.6.4 ModelBiped 的 head 0,0 / hat 32,0 / body 16,16 /
	 * arms 40,16 / legs 0,16），**只把高度改成 32**（O-310）。
	 */
	public static LayerDefinition createBodyLayer() {
		return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 32);
	}

	public MiteInvisibleStalkerModel(ModelPart root) {
		super(root);
	}

	@Override
	public void setupAnim(S state) {
		super.setupAnim(state);

		float swing = state.swingAnimation;      // canonical this.p：插值攻击挥动进度
		float age = state.ageInTicks;             // canonical par3
		float var8 = Mth.sin(swing * (float) Math.PI);
		float var9 = Mth.sin((1.0F - (1.0F - swing) * (1.0F - swing)) * (float) Math.PI);

		this.rightArm.zRot = 0.0F;
		this.leftArm.zRot = 0.0F;
		this.rightArm.yRot = -(0.1F - var8 * 0.6F);
		this.leftArm.yRot = 0.1F - var8 * 0.6F;
		this.rightArm.xRot = -((float) Math.PI / 2.0F);
		this.leftArm.xRot = -((float) Math.PI / 2.0F);
		this.rightArm.xRot -= var8 * 1.2F - var9 * 0.4F;
		this.leftArm.xRot -= var8 * 1.2F - var9 * 0.4F;
		this.rightArm.zRot += Mth.cos(age * 0.09F) * 0.05F + 0.05F;
		this.leftArm.zRot -= Mth.cos(age * 0.09F) * 0.05F + 0.05F;
		this.rightArm.xRot += Mth.sin(age * 0.067F) * 0.05F;
		this.leftArm.xRot -= Mth.sin(age * 0.067F) * 0.05F;
	}
}
