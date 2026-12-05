package com.mite.mixin;

import com.mite.content.MiteBedRecovery;
import com.mite.content.MiteBedRecoveryState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 睡床状态在服务端玩家身上的载体与生命周期（A-70）。
 *
 * <p>逐条对应 canonical：</p>
 * <ul>
 * <li>{@code uf.java:63} 三个字段 {@code pos_x/y/z_before_bed}（眼高口径，端口存脚位，见
 * {@link MiteBedRecovery#R196_EYE_HEIGHT}）；</li>
 * <li>{@code jv.java:53-54} {@code is_disconnecting_while_in_bed}、{@code try_push_out_of_blocks}；</li>
 * <li>{@code ka.java:66}/{@code ka.java:380} 断线处理**先**置 {@code is_disconnecting_while_in_bed = inBed()}，
 * 之后才唤醒/移除实体 ⇒ 本 mixin 挂 {@code disconnect()} HEAD（26.3 的
 * {@code ServerPlayer.java:1617-1623} 在同一个方法里随后调用 {@code stopSleepInBed(true,false)}）；</li>
 * <li>{@code jv.java:243-248} 存档：{@code disconnected_while_in_bed} 总是写，三个坐标仅在该标志为真时写
 * （y 按 canonical 口径回写成眼高 = 脚位 + 1.62）；</li>
 * <li>{@code jv.java:563-568} tick：{@code try_push_out_of_blocks && ac > 1} ⇒ {@code pushOutOfBlocks()} 后清标志。</li>
 * </ul>
 */
@Mixin(ServerPlayer.class)
public abstract class R196BedRecoveryMixin implements MiteBedRecoveryState {
	/** uf:63（端口口径：脚位坐标）。 */
	@Unique
	private double mite$beforeBedX;
	@Unique
	private double mite$beforeBedY;
	@Unique
	private double mite$beforeBedZ;
	/** jv:53。 */
	@Unique
	private boolean mite$disconnectingWhileInBed;
	/** jv:54。 */
	@Unique
	private boolean mite$tryPushOutOfBlocks;

	@Override
	public double mite$getPosXBeforeBed() {
		return this.mite$beforeBedX;
	}

	@Override
	public double mite$getPosYBeforeBed() {
		return this.mite$beforeBedY;
	}

	@Override
	public double mite$getPosZBeforeBed() {
		return this.mite$beforeBedZ;
	}

	@Override
	public void mite$setPosBeforeBed(double x, double y, double z) {
		this.mite$beforeBedX = x;
		this.mite$beforeBedY = y;
		this.mite$beforeBedZ = z;
	}

	@Override
	public boolean mite$isDisconnectingWhileInBed() {
		return this.mite$disconnectingWhileInBed;
	}

	@Override
	public void mite$setDisconnectingWhileInBed(boolean value) {
		this.mite$disconnectingWhileInBed = value;
	}

	@Override
	public boolean mite$isTryPushOutOfBlocks() {
		return this.mite$tryPushOutOfBlocks;
	}

	@Override
	public void mite$setTryPushOutOfBlocks(boolean value) {
		this.mite$tryPushOutOfBlocks = value;
	}

	/** ka:66 / ka:380：断线瞬间是否在床（在 {@code stopSleepInBed} 之前判定）。 */
	@Inject(method = "disconnect", at = @At("HEAD"))
	private void mite$r196FlagDisconnectInBed(CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		this.mite$disconnectingWhileInBed = MiteBedRecovery.inBed(self);
	}

	/** jv:243-248：写档。 */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$r196SaveBedRecovery(ValueOutput output, CallbackInfo ci) {
		output.putBoolean("disconnected_while_in_bed", this.mite$disconnectingWhileInBed);
		if (this.mite$disconnectingWhileInBed) {
			output.putDouble("pos_x_before_bed", this.mite$beforeBedX);
			// canonical 存的是 uf.v（眼高）；端口内部存脚位 ⇒ 写档时换算回 canonical 口径。
			output.putDouble("pos_y_before_bed", this.mite$beforeBedY + MiteBedRecovery.R196_EYE_HEIGHT);
			output.putDouble("pos_z_before_bed", this.mite$beforeBedZ);
		}
	}

	/** jv:563-568。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196TryPushOutOfBlocks(CallbackInfo ci) {
		MiteBedRecovery.tickPushOutOfBlocks((ServerPlayer) (Object) this);
	}
}
