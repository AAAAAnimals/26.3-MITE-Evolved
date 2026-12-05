package com.mite.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.piglin.ZombifiedPiglinModel;
import net.minecraft.client.model.monster.zombie.GiantZombieModel;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.model.monster.zombie.ZombieVillagerModel;
import net.minecraft.client.renderer.entity.state.UndeadRenderState;
import net.minecraft.util.Mth;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 僵尸家族手臂姿态 = R196 {@code bcm.a:15-31}（僵尸/猪人/亡魂/巨人共用，见 {@code bgl:75}、{@code bhz:15}）
 * 与 {@code bci.a:25-41}（僵尸村民），两者逐行相同：
 * <pre>
 *   var8 = sin(p*PI); var9 = sin((1-(1-p)^2)*PI);
 *   右臂 yRot = -(0.1 - var8*0.6)，左臂 yRot = 0.1 - var8*0.6；zRot = 0
 *   xRot = -PI/2 - (var8*1.2 - var9*0.4)
 * </pre>
 * 宿主 {@code AnimationUtils.animateZombieArms:67-90} 偏差：抬臂角 = {@code -PI/(aggressive?1.5:2.25)}
 * （R196 固定 -PI/2，与是否仇恨无关）、挥击项 {@code +var8*1.2}（R196 为减）、幼年体持物放下手臂（R196 无）。
 * 呼吸摆动由宿主 {@code HumanoidModel.setupAnim:273-279 bobModelPart} 承载，与 R196 :27-30 同一公式且只叠加一次。
 * 保留宿主矛/三叉戟姿态保护（R196 无此物品，不影响原版内容）。
 */
@Mixin({ ZombieModel.class, ZombifiedPiglinModel.class, GiantZombieModel.class, ZombieVillagerModel.class })
public abstract class R196ZombieArmPoseMixin {
	@Redirect(method = "setupAttackAnimation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/AnimationUtils;animateZombieArms(Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;ZLnet/minecraft/client/renderer/entity/state/UndeadRenderState;)V"))
	private void mite$r196ZombieArms(ModelPart leftArm, ModelPart rightArm, boolean aggressive, UndeadRenderState state) {
		if (state.rightArmPose == HumanoidModel.ArmPose.SPEAR || state.leftArmPose == HumanoidModel.ArmPose.SPEAR) {
			return;
		}
		float p = state.swingAnimation;
		float var8 = Mth.sin(p * (float) Math.PI);
		float var9 = Mth.sin((1.0F - (1.0F - p) * (1.0F - p)) * (float) Math.PI);
		float xRot = (float) (-Math.PI / 2) - (var8 * 1.2F - var9 * 0.4F);
		if (state.rightArmPose != HumanoidModel.ArmPose.THROW_TRIDENT) {
			rightArm.zRot = 0.0F;
			rightArm.yRot = -(0.1F - var8 * 0.6F);
			rightArm.xRot = xRot;
		}
		if (state.leftArmPose != HumanoidModel.ArmPose.THROW_TRIDENT) {
			leftArm.zRot = 0.0F;
			leftArm.yRot = 0.1F - var8 * 0.6F;
			leftArm.xRot = xRot;
		}
	}
}
