package com.mite.content;

/**
 * R196 {@code uf} 符文门传送状态（{@code uf:44 runegate_destination_coords}、
 * {@code uf:49 is_runegate_teleporting}、{@code uf:50 prevent_runegate_achievement}）的端口载体。
 *
 * <p>服务端由 {@link com.mite.mixin.MiteServerPlayerRunegateMixin}（挂 {@code ServerPlayer}）实现；
 * 客户端为纯本地状态，由 {@code com.mite.client.MiteRunegateClient} 静态承载。
 */
public interface MiteRunegateHolder {
	boolean mite$isRunegateTeleporting();

	void mite$setRunegateTeleporting(boolean value);

	/** R196 {@code int[3]}（{@code {x, y, z}}）；未发起时返回 null。 */
	int[] mite$getRunegateDestination();

	void mite$setRunegateDestination(int[] coords);

	boolean mite$isPreventRunegateAchievement();

	void mite$setPreventRunegateAchievement(boolean value);
}
