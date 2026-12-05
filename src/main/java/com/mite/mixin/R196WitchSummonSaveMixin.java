package com.mite.mixin;

import com.mite.content.MiteWitchSummonHolder;

import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 女巫「已召唤过狼」标记的持久化（{@code tv:305-309} / {@code tv:314-317}）。
 *
 * <p>canonical {@code tv:307-309}：{@code if (this.has_summoned_wolves) tag.a("has_summoned_wolves", true);}
 * —— 仅在 true 时写入；{@code tv:317} {@code this.has_summoned_wolves = tag.n("has_summoned_wolves");}
 * 缺省 false。语义：一局中召唤过一次后不再重复触发（{@code tv:160}）。
 *
 * <p>26.3 的 {@code addAdditionalSaveData}/{@code readAdditionalSaveData} 声明在 {@code Raider}
 * （与 {@code R196WitchCurseSaveMixin} 同理），故本 mixin 作用于 {@code Raider} 并以
 * {@code instanceof MiteWitchSummonHolder}（即 {@code Witch}）门控，不影响其它掠夺者。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Raider.class)
public abstract class R196WitchSummonSaveMixin {
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSummonedWolves(ValueOutput output, CallbackInfo ci) {
		// tv:307-309：只有 true 才写键（读回缺省 false，等价）。
		if (((Object) this) instanceof MiteWitchSummonHolder holder && holder.mite$hasSummonedWolves()) {
			output.putBoolean("has_summoned_wolves", true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readSummonedWolves(ValueInput input, CallbackInfo ci) {
		// tv:317：缺省 false。
		if (((Object) this) instanceof MiteWitchSummonHolder holder) {
			holder.mite$setHasSummonedWolves(input.getBooleanOr("has_summoned_wolves", false));
		}
	}
}
