package com.mite.mixin;

import com.mite.content.MiteBedRecoveryState;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code uf.getIntoBed:1422-1426} 的记录点：
 *
 * <pre>
 * 1422: if (this.onServer()) {
 * 1423:    this.pos_x_before_bed = this.u;
 * 1424:    this.pos_y_before_bed = this.v;
 * 1425:    this.pos_z_before_bed = this.w;
 * 1426: }
 * </pre>
 *
 * <p>canonical 的时机是「上床动作开始、任何位移/睡眠姿态之前」，因此注入 {@code LivingEntity.startSleeping:3796}
 * 内 **{@code setPosToBed(DLnet/minecraft/core/BlockPos;)V}（{@code LivingEntity.java:3808}）调用之前**：
 * 此时 ① 床合法性（{@code 3798-3802}）与 {@code stopRiding}（{@code 3804-3806}）已过，只有真正入睡的路径才会经过；
 * ② 玩家坐标仍是上床前的位置（{@code 3808} 才算睡姿落点）。</p>
 *
 * <p>端口内部按 26.3 口径存**脚位**（canonical 的 {@code v} 是眼高，写入存档时 +1.62 换算回去，
 * 见 {@code R196BedRecoveryMixin.mite$r196SaveBedRecovery}）。</p>
 */
@Mixin(LivingEntity.class)
public abstract class R196BedEntryRecordMixin {
	@Inject(
			method = "startSleeping",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/LivingEntity;setPosToBed(DLnet/minecraft/core/BlockPos;)V"))
	private void mite$r196RecordPosBeforeBed(BlockPos bedPosition, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer player) {
			((MiteBedRecoveryState) player).mite$setPosBeforeBed(player.getX(), player.getY(), player.getZ());
		}
	}
}
