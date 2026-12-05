package com.mite.mixin;

import com.mite.content.MiteCurses;
import com.mite.content.MiteWitchCurseHolder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 女巫诅咒的持久化与死亡清理（{@code tv:305-321} NBT 持久；{@code tv.a(nb):338-340} 死亡
 * {@code removeCursesForWitch(this)}）。
 *
 * <p><b>移植注</b>：26.3 的 {@code addAdditionalSaveData}／{@code readAdditionalSaveData}／{@code die}
 * 由 {@code Raider} 声明（{@code Witch} 未声明；{@code javap} 可证），Mixin 的 {@code method=} 不解析父类，
 * 故本 mixin 挂 {@code Raider} 并以 {@code instanceof MiteWitchCurseHolder}（即 {@code Witch}）门控，
 * 不影响掠夺者等同族实体。
 */
@Mixin(Raider.class)
public abstract class R196WitchCurseSaveMixin {
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveCurseSeed(ValueOutput output, CallbackInfo ci) {
		if (((Object) this) instanceof MiteWitchCurseHolder holder) {
			output.putInt("curse_random_seed", holder.mite$getCurseRandomSeed());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readCurseSeed(ValueInput input, CallbackInfo ci) {
		if (((Object) this) instanceof MiteWitchCurseHolder holder) {
			holder.mite$setCurseRandomSeed(input.getIntOr("curse_random_seed", holder.mite$getCurseRandomSeed()));
		}
	}

	@Inject(method = "die", at = @At("HEAD"))
	private void mite$removeCursesOnDeath(DamageSource source, CallbackInfo ci) {
		if (!(((Object) this) instanceof MiteWitchCurseHolder)) {
			return;
		}
		Raider self = (Raider) (Object) this;
		if (self.level() instanceof ServerLevel level) {
			MiteCurses.removeForWitch(level, self.getUUID());
		}
	}
}
