package com.mite.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.util.Mth;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical R196 {@code bbj.java:103-107}（ModelBiped.setRotationAngles）：
 * <pre>
 * boolean adjust_cuirass_animation = par7Entity instanceof tr && par7Entity.getAsEntityLiving().isWearingCuirass(true);
 * if (adjust_cuirass_animation) { this.g.f = 0.0F; this.f.f = 0.0F; }
 * </pre>
 * 即 <b>骷髅（{@code tr} = EntitySkeleton）穿着胸甲（cuirass）时双臂摆臂量被清零</b>
 * （{@code of.java:1323-1326} {@code isWearingCuirass(boolean include_non_armor)}：胸甲槽非空即真，
 * 传 {@code true} 时不要求是护甲类 {@code wh}）。
 *
 * <p>现代 {@link HumanoidModel#setupAnim} 在 {@code :221-222} 用 {@link Mth#cos} 算双臂摆臂，
 * 无胸甲分支。这里在 {@code setupAnim} 头部记下 render state，再把<b>前两次</b> {@code Mth.cos}
 * （分别对应右/左臂；{@code :223-224} 是腿，不动）的返回值在“骷髅 + 胸甲槽非空”时置 0，
 * 使其与 R196 一致：只清零摆臂项，后续的骑乘/挥动/瞄准修正仍照常叠加。</p>
 */
@Mixin(HumanoidModel.class)
public class R196CuirassArmSwingMixin {
	private static final ThreadLocal<HumanoidRenderState> MITE_STATE = new ThreadLocal<>();

	@Inject(method = "setupAnim", at = @At("HEAD"))
	private void mite$captureState(HumanoidRenderState state, CallbackInfo ci) {
		MITE_STATE.set(state);
	}

	@Redirect(method = "setupAnim", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;cos(D)F", ordinal = 0))
	private float mite$rightArmSwing(double radians) {
		return mite$cuirass() ? 0.0F : Mth.cos(radians);
	}

	@Redirect(method = "setupAnim", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;cos(D)F", ordinal = 1))
	private float mite$leftArmSwing(double radians) {
		return mite$cuirass() ? 0.0F : Mth.cos(radians);
	}

	private static boolean mite$cuirass() {
		HumanoidRenderState state = MITE_STATE.get();
		if (state == null) {
			return false;
		}
		// canonical 只对 tr（EntitySkeleton）生效
		if (!(state instanceof SkeletonRenderState)) {
			return false;
		}
		return !state.chestEquipment.isEmpty();
	}
}
