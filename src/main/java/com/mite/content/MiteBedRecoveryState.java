package com.mite.content;

/**
 * R196 睡床状态载体（服务端由 {@code ServerPlayer} mixin 实现）。
 *
 * <pre>
 * uf.java:63   public double pos_x_before_bed;   // 上床前的 v（= 眼高坐标，见 uf.getEyePosY:1054-1056）
 * jv.java:53   public boolean is_disconnecting_while_in_bed;   // 断线瞬间是否在床
 * jv.java:54   public boolean try_push_out_of_blocks;          // 下一 tick 挤压脱困
 * </pre>
 *
 * <p>端口把 canonical 的三份「眼高坐标」字段（{@code u/v/w} 口径）改存为 26.3 的**脚位坐标**，
 * 写入存档时再按 {@link MiteBedRecovery#R196_EYE_HEIGHT} 换算回 canonical 的 {@code v}，
 * 读取存档时反向换算（见 {@code R196BedRecoveryMixin}/{@code R196BedLoadWakeMixin}）。
 * 数值本身不做任何修剪或平滑。</p>
 */
public interface MiteBedRecoveryState {
	/** canonical {@code uf.pos_x_before_bed}（端口口径：脚位 x）。 */
	double mite$getPosXBeforeBed();

	/** canonical {@code uf.pos_y_before_bed}（端口口径：脚位 y；canonical 为眼高 y = 脚位 + 1.62）。 */
	double mite$getPosYBeforeBed();

	/** canonical {@code uf.pos_z_before_bed}（端口口径：脚位 z）。 */
	double mite$getPosZBeforeBed();

	void mite$setPosBeforeBed(double x, double y, double z);

	boolean mite$isDisconnectingWhileInBed();

	void mite$setDisconnectingWhileInBed(boolean value);

	boolean mite$isTryPushOutOfBlocks();

	void mite$setTryPushOutOfBlocks(boolean value);
}
