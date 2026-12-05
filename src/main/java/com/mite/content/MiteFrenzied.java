package com.mite.content;


/**
 * O-297（FS-AI-FRZ-01）：「被骨骼领主点燃的狂暴」载体（canonical {@code tr:7-54}）。
 *
 * <pre>
 * tr:7   private int frenzied_by_bone_lord_countdown;
 * tr:42-50  setFrenziedByBoneLordCountdown(int)：值为正即狂暴；跨 0 边界时同步数据字节
 * tr:53-54  isFrenziedByBoneLord()：服务端读 countdown &gt; 0
 * tr:107-109 c()（每 tick）：countdown &gt; 0 时自减
 * tr:376-381 setFrenziedByBoneLord(target)：countdown = 20，且**无目标时**才 setTarget
 * tr:384-386 isFrenzied() = isFrenziedByBoneLord() || super.isFrenzied()      // super = tm:258-261 = world.isBloodMoon(true)
 * </pre>
 */
public interface MiteFrenzied {
	boolean mite$isFrenziedByBoneLord();

	void mite$setFrenziedByBoneLordCountdown(int countdown);

	int mite$getFrenziedByBoneLordCountdown();
}
