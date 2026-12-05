package com.mite.mixin;

import com.mite.content.MiteBedRecovery;
import com.mite.content.MiteBedRecoveryState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 读档时的床位语义（{@code uf.java:972-976}，玩家 NBT 读取收尾）：
 *
 * <pre>
 * 973: if (this.inBed()) {
 * 974:    this.bed_location = new t(floor(u), floor(v), floor(w));   // 以当前坐标为床位
 * 975:    this.wakeUpPlayer(true, null);                              // 立刻下床（不保留睡眠姿态）
 * 976: }
 * </pre>
 *
 * <p>26.3 会把 {@code sleeping_pos} 原样读回，于是「床内存档 → 重进世界」会保留睡眠姿态与床位占用；R196 明确在读档末尾
 * 把人**叫醒**。本 mixin 在 {@code ServerPlayer.readAdditionalSaveData:396-416} TAIL 复刻该收尾：若仍有 sleepingPos 则
 * {@code stopSleepInBed(true,true)}（= wakeUpPlayer(true,null) 的端口落地）。注意 26.3 的
 * {@code ServerPlayer.java:404-406} 通常已在 super 内唤醒过，此处仅兜底。</p>
 *
 * <p>本批（A-70）在此 TAIL 追加 canonical {@code jv.java:183-189} 的断线在床恢复：</p>
 *
 * <pre>
 * 183: if (this.n("disconnected_while_in_bed")) {
 * 184:    this.pos_x_before_bed = this.h("pos_x_before_bed");
 * 185:    this.pos_y_before_bed = this.h("pos_y_before_bed");
 * 186:    this.pos_z_before_bed = this.h("pos_z_before_bed");
 * 187:    this.b(px, py, pz);                       // setPosition，py 为眼高口径
 * 188:    this.try_push_out_of_blocks = true;
 * 189: }
 * </pre>
 *
 * <p>注入点选 TAIL 而非原 NBT 位置，是因为 26.3 的读档唤醒发生在 {@code readAdditionalSaveData} **内部**
 * （{@code ServerPlayer.java:404-406}），而 canonical 的 {@code jv:183-189} 在 {@code super.a(...)} 之后
 * ——两者都位于「唤醒之后」，故语义位置一致。读档唤醒期间 {@code getOutOfBed} 读到的坐标仍是字段默认值 0.0
 * （canonical 相同：{@code pos_*_before_bed} 此时尚未被 {@code jv:184-186} 赋值），最终落点由这里覆盖。</p>
 */
@Mixin(ServerPlayer.class)
public abstract class R196BedLoadWakeMixin {
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$r196WakeUpOnLoad(ValueInput input, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;

		if (self.getSleepingPos().isPresent()) {
			self.stopSleepInBed(true, true); // uf:974-975
		}

		// jv:183-189
		if (!input.getBooleanOr("disconnected_while_in_bed", false)) {
			return;
		}

		MiteBedRecoveryState state = (MiteBedRecoveryState) self;
		double x = input.getDoubleOr("pos_x_before_bed", 0.0D);
		double eyeY = input.getDoubleOr("pos_y_before_bed", 0.0D);
		double z = input.getDoubleOr("pos_z_before_bed", 0.0D);
		// jv:187 `this.b(px, py, pz)`：canonical v 是眼高 ⇒ 26.3 setPos 需要脚位。
		double feetY = eyeY - MiteBedRecovery.R196_EYE_HEIGHT;

		self.setPos(x, feetY, z);
		state.mite$setPosBeforeBed(x, feetY, z);
		state.mite$setTryPushOutOfBlocks(true); // jv:188
	}
}
