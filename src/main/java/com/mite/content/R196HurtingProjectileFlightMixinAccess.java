package com.mite.content;

/**
 * SF-0074 的跨类访问器（duck interface）。
 *
 * <p><b>为什么不在 {@code com.mite.mixin} 包里</b>：26.3 的 Mixin 会拒绝直接引用
 * 位于已定义 mixin 包（{@code mite.mixins.json} 的 {@code package = "com.mite.mixin"}）里的类型 ——
 * {@code IllegalClassLoadError: ... is in a defined mixin package com.mite.mixin.* owned by
 * mite.mixins.json and cannot be referenced directly}。原先它是
 * {@code R196HurtingProjectileFlightMixin.java} 里的顶层包级接口，mixin 的 {@code implements} 子句
 * 直接引用了它 ⇒ 类一加载（{@code EntityTypes.<clinit>}）就 Bootstrap 崩。现移到 {@code com.mite.content}。
 */
public interface R196HurtingProjectileFlightMixinAccess {
	void mite$setHitPending();
	void mite$defineAccelerationData(net.minecraft.network.syncher.SynchedEntityData.Builder builder);
}
