package com.mite.content;

/**
 * R196 {@code uf.conscious_state}（{@code uf:27}，默认 {@code fully_awake}）的端口载体：
 * 服务端由 {@code ServerPlayer} mixin 实现，客户端由 {@link MiteConsciousStateClient} 静态承载。
 */
public interface MiteConsciousStateHolder {
	MiteConsciousState mite$getConsciousState();

	void mite$setConsciousState(MiteConsciousState state);
}
