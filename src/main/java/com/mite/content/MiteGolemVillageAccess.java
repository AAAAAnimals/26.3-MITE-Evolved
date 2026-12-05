package com.mite.content;

/**
 * 铁傀儡的**村庄缓存**读取口（O-293）。
 *
 * <p>canonical {@code sd.bk():35-49}：每 {@code 70 + this.ab.nextInt(50)} tick 以 **32 格**重新找最近村庄并存进
 * {@code this.bp}；{@code qw.a():13} 每次选目标只读 {@code this.a.bT()}（缓存），**不重新找村**。
 * 端口用 {@code R196IronGolemVillageMixin} 在 {@code IronGolem.aiStep}（服务端）维护同样的缓存，并实现本接口供 goal 读取。
 */
public interface MiteGolemVillageAccess {
	/** canonical {@code sd.bT()}（缓存的村庄，可能为 null）。 */
	MiteVillageRuntime mite$village();
}
